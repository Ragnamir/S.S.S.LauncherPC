#include <SPI.h>
#include "RF24.h"
#include <SoftwareSerial.h>
 
//Пин подключен к ST_CP входу 74HC595
#define latchPin A1
//Пин подключен к SH_CP входу 74HC595
#define clockPin 7
//Пин подключен к DS входу 74HC595
#define dataPin A0
//Пин подключен к MR входу 74HC595
#define mrPin A2
//Пин подключен к OE входу 74HC595
#define oePin 8
//Пин прозвонки
#define checkPin A4
//Пин тревоги АКБ
#define acbInd A3
//Пин связи
#define connInd A5
//Пин боя
#define firePin 2
//Пин тумблера проводной связи
#define wirePin 6

//Количество плат
#define bankDepth 8

//Порог напряжения акб в единицах АЦП
#define acbThreshhold 180

//Время прожига линии
#define fireLongevity 200

//Время ожидания связи линии
#define connBreakLongevity 50


byte currCheckPCB = 0;  //Номер проверяемой сейчас платы

byte currState[bankDepth];                //результат прозвонки

RF24 radio(9, 10);                        //инстанс радио на 9 и 10 пинах
byte addresses[][6] = {"1Node","2Node"};  //адреса нод

// 50, 78, 111, 100, 101
// 49, 78, 111, 100, 101

byte crypt_key_1[4] = {129, 65, 33, 17};    // уникальный ключ для защиты связи
byte crypt_key_2[4] = {130, 66, 34, 18};    // уникальный ключ для защиты связи

SoftwareSerial mySerial(3, 4); // RX, TX порт для проводной связи

boolean wired = false;      //режим провода?
boolean newData = false;    //есть новые данные?
boolean checkConn = false;  //есть подключение?
boolean checkAcb = false;   //напряжение акб в норме?

boolean firing = false;

byte receiv_data[1+bankDepth];

unsigned long lastFireTime = 0;
unsigned long currTime;
unsigned long lastConnTime = 0;

void setup() {
  // put your setup code here, to run once:

  pinMode(latchPin, OUTPUT);
  pinMode(clockPin, OUTPUT);
  pinMode(dataPin, OUTPUT);
  pinMode(mrPin, OUTPUT);
  pinMode(oePin, OUTPUT);

  pinMode(firePin, OUTPUT);

  pinMode(acbInd, OUTPUT);
  pinMode(connInd, OUTPUT);

  byte k = 0;
  digitalWrite(latchPin, LOW);
  digitalWrite(mrPin, HIGH);
  digitalWrite(oePin, LOW);

  for (int i=0; i<bankDepth; i++) {
    shiftOut(dataPin, clockPin, LSBFIRST, k);
  }

  digitalWrite(latchPin, HIGH);

  digitalWrite(firePin, LOW);

  digitalWrite(acbInd, LOW);
  digitalWrite(connInd, LOW);

  Serial.begin(115200);

  Serial.println("Ready to go!");

  for (int i=0; i<bankDepth; i++) {
    currState[i] = 0;
  }

  for (int i=0; i<sizeof(receiv_data); i++) {
    receiv_data[i] = 0;
  }

  radio.begin();  
  radio.openWritingPipe(addresses[0]);
  radio.openReadingPipe(1,addresses[1]);
  radio.startListening();

  radio.setPALevel (RF24_PA_MIN); //уровень мощности передатчика. На выбор RF24_PA_MIN, RF24_PA_LOW, RF24_PA_HIGH, RF24_PA_MAX
  radio.setDataRate (RF24_250KBPS); //скорость обмена. На выбор RF24_2MBPS, RF24_1MBPS, RF24_250KBPS

  radio.powerUp();

   mySerial.begin(9600);   //порт проводой связи
}

void check() {
  int acbValue = analogRead(checkPin);
  //Serial.println(acbValue);
  if (acbValue<acbThreshhold) {
    digitalWrite(acbInd, HIGH);
  } else {
    digitalWrite(acbInd, LOW);
  }

  if(digitalRead(wirePin)==HIGH){
    //Serial.println("Wired");
    wired = true;
  } else {
    //Serial.println("Not wired");
    wired = false;
  }
  
  byte t = 0;
  for (int currCheckCh=0; currCheckCh<8; currCheckCh++) {
    byte k = 0;

    digitalWrite(latchPin, LOW);
  
    for (int i=0; i<bankDepth; i++) {
      k = 0;  
      if (i==currCheckPCB) {
       k = 1 << currCheckCh;
      }
      shiftOut(dataPin, clockPin, LSBFIRST, k);
    }
    digitalWrite(latchPin, HIGH);
    delay(1);
    int value = analogRead(checkPin);

    if (value<10) {
      t += 1 << currCheckCh;

      /*Serial.print(currCheckPCB);
      Serial.print(" ");
      Serial.print(currCheckCh);
      Serial.print(" ");
      Serial.print(t);
      Serial.print(" ");
      Serial.print(k);
      Serial.print(" ");
      Serial.println(value);*/
    }
  }

  digitalWrite(latchPin, LOW);
  
  for (int i=0; i<bankDepth; i++) {
    shiftOut(dataPin, clockPin, LSBFIRST, 0);
  }
  digitalWrite(latchPin, HIGH);

  currState[currCheckPCB] = t;

  currCheckPCB++;

  if (currCheckPCB>=bankDepth) {
    currCheckPCB = 0;
  }
}

void destroyReceivedData() {
  checkConn = false;
  for(byte i = 0; i<sizeof(receiv_data); i++) {
    receiv_data[i] = 0;
  }
}

void dataTransmition() {
  if(!wired) {
    //Serial.print("Go radio! ");
    //Serial.println(millis());
    
    if( radio.available()){

      byte receivedKey[sizeof(crypt_key_1)];

     
      radio.read( &receivedKey, sizeof(receivedKey));
      radio.read( &receiv_data, sizeof(receiv_data) );             // Get the payload
      

      boolean passed = true;

      for (byte i=0; i < sizeof(receivedKey); i++) {
        if (receivedKey[i] != crypt_key_1[i]) passed = false;
      }

      for (byte i=0; i < sizeof(receiv_data); i++) {
         Serial.print(receiv_data[i]);
      }
      Serial.println();

      if (passed) {
        newData = true;
     
        radio.stopListening();                               // First, stop listening so we can talk  

        byte transm_data[1+bankDepth];

        byte k = 0;
        if (millis() - lastFireTime > fireLongevity) {
          k = k+1;
        }
        if (checkAcb) {
          k = k+2;
        }

        transm_data[0] = k;
      
        for (int i=0; i<bankDepth; i++) {
          transm_data[i+1] = currState[i];
        }
        
        radio.write( &crypt_key_1, sizeof(crypt_key_1) );
        radio.write( &transm_data, sizeof(transm_data) );              // Send the final one back.      
      
        radio.startListening();                              // Now, resume listening so we catch the next packets. 

        checkConn = true;
        newData = true;

        lastConnTime = currTime;
    } else {
      destroyReceivedData();
    }

      /*for (int i = 0; i<sizeof(transm_data); i++) {
        Serial.print(transm_data[i]); 
        Serial.print(" "); 
      }
      Serial.println();*/
    } else {
      //Serial.println("No radio available!");
      if (currTime - lastConnTime > connBreakLongevity) {
        checkConn = false;  
      }
    }
  } else {        
    Serial.println("Checking wire");
    unsigned long started_waiting_at = millis();
    boolean timeout = false;

    while ( ! mySerial.available() ){                             // While nothing is received
      if (millis() - started_waiting_at > 10 ){            // If waited longer than 200ms, indicate timeout and exit while loop
        timeout = true;
        break;
      }
    }

    if(!timeout) {
      boolean passed = false;

      started_waiting_at = millis();

      while (!passed) {
        Serial.println("Parsing started");
        
        if (mySerial.available()) {
        
          byte k = mySerial.read();

          int i = 0;
          while (i < sizeof(crypt_key_1)) { 
            if (k != crypt_key_1[i]) {
              break;
            }
          
            //b1[i] = k;

            i++;

            if (i < sizeof(crypt_key_1)) {
              if (mySerial.available()) {
                k = mySerial.read();
              } else {
                break;
              }
            }
          }

          if (i == sizeof(crypt_key_1)) {
            passed = true;
            Serial.println("Passed 1 !");
            Serial.println(i);
          } else {
            destroyReceivedData();
          }
        }

        if (millis() - started_waiting_at > 200 ){            // If waited longer than 200ms, indicate timeout and exit while loop
          timeout = true;
          break;
        }
      }
        
      if ( (passed) && (!timeout) && (mySerial.readBytes(receiv_data, sizeof(receiv_data)) == sizeof(receiv_data))) {

        Serial.println("Got data !");

        byte b1[sizeof(crypt_key_2)];
        mySerial.readBytes(b1, sizeof(crypt_key_2));

        boolean passed2 = true;

        for(byte i = 0; i<sizeof(b1); i++) {
          if (b1[i] != crypt_key_2[i]) passed2 = false;
        }

        for(byte i = 0; i<sizeof(receiv_data); i++) {
          Serial.print(receiv_data[i]);  
          Serial.print(" ");
        }

        for(byte i = 0; i<sizeof(b1); i++) {
          Serial.print(b1[i]);  
          Serial.print(" ");
        }

        Serial.println();

        if (passed2) {

          Serial.println("Passed 2 !");
          
          checkConn = true;

          byte transm_data[1+bankDepth];

          byte k = 0;
          if (millis() - lastFireTime > fireLongevity) {
            k = k+1;
          }
          if (checkAcb) {
            k = k+2;
          }

          transm_data[0] = k;
      
          for (byte i=0; i<bankDepth; i++) {
            transm_data[i+1] = currState[i];
          }

          for (byte i=0; i<sizeof(crypt_key_1); i++) {
            mySerial.write(crypt_key_1[i]);
            Serial.print(crypt_key_1[i]);
            Serial.print(" ");
          }
         
          for(byte i = 0; i < sizeof(transm_data); i++) {
            mySerial.write(transm_data[i]);
            Serial.print(transm_data[i]);
            Serial.print(" ");
          }

          for (byte i=0; i<sizeof(crypt_key_2); i++) {
            mySerial.write(crypt_key_2[i]);
            Serial.print(crypt_key_2[i]);
            Serial.print(" ");
          }
          
          Serial.println();
        } else {
          destroyReceivedData();
        }
      } else {
        destroyReceivedData();
      }
    } else {
      destroyReceivedData();
    }
  }
}

void fire() {
  if (receiv_data[0] % 2 > 0) {
    if (!firing) {
      boolean flag = false;

      for (int i=0; i<bankDepth; i++) {
        if (receiv_data[i+1] > 0) {
          flag = true;
        }
      }
      if (flag) {
        Serial.println("Firing!");
        firing = true;
        lastFireTime = millis();

        digitalWrite(latchPin, LOW);
  
        for (int i=0; i<bankDepth; i++) {
          shiftOut(dataPin, clockPin, LSBFIRST, receiv_data[i+1]);
        }

        digitalWrite(latchPin, HIGH);    

        digitalWrite(firePin, HIGH);  
      }  
    }
  } 

  unsigned long k = 0;
  if (currTime > lastFireTime) {
    k = currTime - lastFireTime;
  } else {
    k = lastFireTime - currTime;
  }

  if ( (firing) && (k > fireLongevity) ) {      
    digitalWrite(firePin, LOW);
    firing = false;
  }
}

void updateInd() {
  
  if (checkConn) {
    digitalWrite(connInd, HIGH);
  } else {
    digitalWrite(connInd, LOW);
  }
  if (checkAcb) {
    digitalWrite(acbInd, HIGH);
  } else {
    digitalWrite(acbInd, LOW);
  } 
}

void loop() {
  currTime = millis();

  if (!firing) {
    check();    
  }


  /*for (int i=0; i<bankDepth; i++) {
    Serial.print(currState[i]);
    Serial.print(" ");
  }
  Serial.println();*/

  dataTransmition();

  fire();
  
  updateInd();

  /*Serial.print("Response ");
  Serial.println(analogRead(checkPin));*/
}
