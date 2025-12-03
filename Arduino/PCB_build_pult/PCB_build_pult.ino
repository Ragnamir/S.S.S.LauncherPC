#include <Adafruit_NeoPixel.h>
#include <SoftwareSerial.h>
#include <SPI.h>
#include <RF24.h>

#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>

#define OLED_RESET -1 // значение по рекомендации с гита, хз зачем.
Adafruit_SSD1306 display(OLED_RESET);

#define LED_PIN 4         // пин управления WS2812
#define count_led 64      // количество светодиодов 
#define brightness 5      // яркость диодов
#define pulsePeriod 500   // период мерцания индикации

#define CHECK_PIN A7

//Клавиатура! Работает
//Сигнальные пины
#define CP 5                //SPI клоки клавиатуры
#define Q7 6                //входящие данные
#define CE 7                //SPI выбор клавиатуры
#define PL 8                //защёлка параллельных данных

#define CHIPS_AMMOUNT 9      // количесиво чипов клавиатуры

#define PRGBTN  2           //номер бита кнопки ПРОГ
#define NXTBTN  3           //номер бита кнопки СЛЕД
#define TMRBTN  7           //номер бита кнопки ТАЙМЕР
#define CMBTTM  6           //номер бита тумблера БОЙ
#define WRTM    5           //номер бита тумблера ПРОВ

//Количество плат пускалки
#define bankDepth 8

#define LOGO16_GLCD_HEIGHT 16   //размеры иконок
#define LOGO16_GLCD_WIDTH  16 

#define CONN_X 1          //координаты иконки подключения
#define CONN_Y 0 

#define FIRE_X 1           //координаты иконки боя
#define FIRE_Y 16 

#define TIMER_X 22        //координаты таймера
#define TIMER_Y 8 
#define TIMER_SIZE 3

#define ACB_X 114        //координаты батарейки
#define ACB_Y 5 

#define ACB_HIGH 800    //уровни батареи в единицах АЦП
#define ACB_LOW 100

#define LACB_X 114        //координаты батарейки пускалки
#define LACB_Y 17 

#define progShowTime 1000


#if (SSD1306_LCDHEIGHT != 32)
#error("Height incorrect, please fix Adafruit_SSD1306.h!");
#endif

static const unsigned char PROGMEM logo16_wire[] =
{ B00000000, B00000000,
  B00000000, B00111110,
  B00001111, B11100010,
  B00010000, B00100010,
  B00100000, B00111110,
  B00100000, B00000000,
  B00010000, B00000000,
  B00001111, B11000000,
  B00000000, B00100000,
  B00000000, B00010000,
  B00000000, B00010000,
  B01111100, B00010000,
  B01000100, B00100000,
  B01000111, B11000000,
  B01111100, B00000000,
  B00000000, B00000000 };

static const unsigned char PROGMEM logo16_radio[] =
{ B00000000, B00000000,
  B00000000, B00000000,
  B00000000, B11100000,
  B00000011, B00011000,
  B00000100, B01000100,
  B00000001, B10110000,
  B00000010, B00001000,
  B00000000, B11100000,
  B00000001, B00010000,
  B00000000, B01000000,
  B00000001, B01010000,
  B01111100, B11100000,
  B01000100, B01000000,
  B01000111, B11000000,
  B01111100, B00000000,
  B00000000, B00000000 };

static const unsigned char PROGMEM logo16_fire[] =
{ B00000000, B00000000,
  B00000001, B10000000,
  B00000010, B01000000,
  B00000010, B01000000,
  B00000100, B00100000,
  B00000101, B10100000,
  B00001001, B10010000,
  B00001001, B10010000,
  B00010001, B10001000,
  B00010001, B10001000,
  B00100000, B00000100,
  B00100001, B10000100,
  B01000001, B10000010,
  B01000000, B00000010,
  B00111111, B11111100,
  B00000000, B00000000 };


byte keys[CHIPS_AMMOUNT] = {0, 0, 0, 0, 0, 0, 0, 0, 0};       //свежие данные с клавиатуры
Adafruit_NeoPixel strip = Adafruit_NeoPixel(count_led, LED_PIN, NEO_GRB + NEO_KHZ800); //светодиоды индикатора

byte addresses[][6] = {"1Node","2Node"};  //радио адресация

byte crypt_key_1[4] = {129, 65, 33, 17};    // уникальный ключ для защиты связи
byte crypt_key_2[4] = {130, 66, 34, 18};    // уникальный ключ для защиты связи

byte programm[bankDepth*8];                        // тут мы храним программу для выполнения
int currProgDepth = -1;                   //длинна записанной программы
byte currProgPos = 0;                     //наша позиция в программе

int currNext = -1;                        //следующая точка запуска по кнопке Next, апдейтится при нажатии кнопки Next или ищется от нуля при переходе в бой

boolean wired = false;                    //мы работаем по проводу?
boolean fire = false;                     //мы работаем в боевом?
boolean newData = false;                  //у нас есть новые данные?
boolean checkConn = false;                //у нас есть подключение?
boolean checkACB = false;                 //у нас разряжен аккумулятор?
boolean progMode = false;                 //Мы в режиме программирования?
boolean progGenData = false;              //Данные для отправки из программы?
boolean nextGenData = false;              //Данные для отправки из кнопки некст?

boolean timerPressed = false;             //была ли нажата кнопка таймера?
boolean progPressed = false;             //была ли нажата кнопка таймера?
boolean nextPressed = false;             //была ли нажата кнопка таймера?

unsigned long progRelatedTime = 0;           //время последнего действия с программой

unsigned long timerStarted = 0;           //время в милах запуска таймера

unsigned long indTime = 0;         //времена для диодов
int indNum = -1;

byte bleeper = 0;

/*
  Описание получаемых данных.
  0-3 байты - уникальный ключ. На всякий случай
  4 байт - сервисный байт, описание ниже.
  5-12 байт - данный прозвонки от пускалки и данные пуска от пульта

  Сервисный байт:
  0 бит - 1 бой, 0 тест
  1 бит - состояние акб 1 - акб разряжен, 0 - Ок
  2 бит - резерв
  3 бит - резерв
  4 бит - резерв
  5 бит - резерв
  6 бит - резерв
  7 бит - резерв
*/

byte receiv_data[1+bankDepth];  //полученные данные
byte transm_data[1+bankDepth];  //отправляемые данные

boolean ind_data[count_led];    //был ли раньше сигнал на канале?

void setup() {
  pinMode(CP,OUTPUT);
  pinMode(PL,OUTPUT); 
  pinMode(CE,OUTPUT);
  pinMode(Q7,INPUT);

  //digitalWrite(CE, HIGH); //не выбираем клавиатуру
  digitalWrite(CP, HIGH); //не подаём импульсы
  digitalWrite(PL, HIGH); //не считываем параллельные данные
  digitalWrite(CE, LOW);

  Serial.begin(115200);
  Serial.println("Go!");  //отладочный серийный порт

  strip.begin();
  strip.show(); // Initialize all pixels to 'off'

  delay(200);

  display.begin(SSD1306_SWITCHCAPVCC, 0x3C);
  display.clearDisplay();
  display.display();

  for (int i; i<sizeof(programm); i++) {
    programm[i] = 0;
  }

  for (int i; i<sizeof(receiv_data); i++) {
    receiv_data[i] = 0;
  }

  for (int i; i<sizeof(transm_data); i++) {
    transm_data[i] = 0;
  }

  for (int i; i<sizeof(ind_data); i++) {
    ind_data[i] = false;
  }
  
  delay(200);

}

byte speedShift() { //сервисная функция для клавиатуры
  byte k = 0;
  for(int i = 0; i<8; i++) {
    digitalWrite(CP, LOW);
    byte c = digitalRead(Q7);
    k += c<<i;
    digitalWrite(CP, HIGH);
  }
  return k;
}

void updateKeyBoard() { //обновляем данные клавиатуры
  byte prevKeys[CHIPS_AMMOUNT] = {0, 0, 0, 0, 0, 0, 0, 0, 0};   //предыдущие данные с клавиатуры
  
  for(int i =0; i < CHIPS_AMMOUNT; i++) {
    prevKeys[i] = keys[i];
  }
  
  digitalWrite(PL, LOW); //считываем параллельные данные
  digitalWrite(PL, HIGH); //не считываем параллельные данные
  
  for(int i =0; i < CHIPS_AMMOUNT; i++) {
    keys[i] = speedShift();
  }

  
  for(int i =0; i < CHIPS_AMMOUNT; i++) {
    if ( (keys[i] != 0) && (keys[i] != prevKeys[i])) {
      int j=0;
      for (; j < 8; j++) {
        if ( ((keys[i] >> j) % 2) > 0 ) {
          break;
        }
      }

      indNum = i*8 + j;
      indTime = millis();
      
      if (progMode) {
        currProgDepth++;
        programm[currProgDepth] = indNum;
        progRelatedTime = indTime;  
      }
 
      break;
    }
  }
  

  //проверка дополнительных команд
  
  //проверка боя
  if (((keys[CHIPS_AMMOUNT-1]>>CMBTTM) % 2) == 1) {
    if (!fire) {
      fire = true;
      progMode=false;
      //Serial.println("Combat mode on!");
      currNext = -1;
      currProgPos = 0;
      updateNext();
    }
  } else {
    if (fire) {
      fire = false;
      progMode=false;
      currNext = -1;
      currProgPos = 0;
      updateNext();
      //Serial.println("Combat mode off!");
    }
  }

  //проверка проводного режима
  if (((keys[CHIPS_AMMOUNT-1]>>WRTM) % 2) == 1) {
    if (!wired) {
      wired = true;
      //Serial.println("Wire mode on!");
    }
  } else {
    if (wired) {
      wired = false;
      //Serial.println("Wire mode off!");
    }
  }

  //проверка кнопки следующий
  if (((keys[CHIPS_AMMOUNT-1]>>NXTBTN) % 2) == 1) {
    if (!nextPressed) {
      //Serial.println("Next button pressed"); 
      nextPressed = true;

      indNum = currNext;
      indTime = millis();

      updateNext();

      if(fire) {
        nextGenData = true;
      }
    }
  } else {
    nextPressed = false;
  }

  //проверка кнопки прог
  if (((keys[CHIPS_AMMOUNT-1]>>PRGBTN) % 2) == 1) {
    if (!progPressed) {

      if(fire) {
        progGenData = true;
        progRelatedTime = millis();
        indNum = programm[currProgPos];
        indTime = progRelatedTime;
      } else {
        if (!progMode) {
          currProgDepth = -1;
          currProgPos = 0;
          for (int i=0; i < sizeof(programm); i++) {
            programm[i] = 0;
          }
          progRelatedTime = millis();
        }
        progMode=!progMode;
      }
      
      progPressed = true;
    }
  } else {
    progPressed = false;
  }

  //проверка кнопки таймер
  if (((keys[CHIPS_AMMOUNT-1]>>TMRBTN) % 2) == 1) {
    if (!timerPressed) {
      timerPressed = true;
      if (timerStarted == 0) {
        timerStarted = millis();
        //Serial.print("Timer button pressed, timer started at ");
        //Serial.println(timerStarted);
      } else {
        //Serial.print("Timer button pressed, timer went ");
        //Serial.println(millis() - timerStarted);
        timerStarted = 0;
      }
    }
  } else {
    timerPressed = false;
  }

  /*for (int i=0; i<9; i++) {   //вывод данных клавиатуры в серийный порт
    Serial.print(keys[i]);
    if (keys[i]>=100) {
      Serial.print(" ");
    } else if (keys[i]>=10) {
      Serial.print("  ");
    } else {
      Serial.print("   ");
    }
  }
  Serial.print("   ");
  Serial.println();*/
}

void updateScreen() {
  //режим связи

  //display.fillRect(i, i, display.width(), display.height(), BLACK);
  display.clearDisplay();

  if (wired) {
    display.drawBitmap(CONN_X, CONN_Y, logo16_wire, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT, WHITE);
  } else {
    display.drawBitmap(CONN_X, CONN_Y, logo16_radio, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT, WHITE);
  }

  if (!checkConn) {
    display.drawLine(CONN_X+1, CONN_Y, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT-1, WHITE);
    display.drawLine(CONN_X, CONN_Y, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT, WHITE);
    display.drawLine(CONN_X, CONN_Y+1, LOGO16_GLCD_WIDTH-1, LOGO16_GLCD_HEIGHT, WHITE);
  }

  //режим боя

  if (fire) {
    display.drawBitmap(FIRE_X, FIRE_Y, logo16_fire, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT, WHITE);
  } /*else {
    display.drawBitmap(FIRE_X, FIRE_Y, logo16_fire, LOGO16_GLCD_WIDTH, LOGO16_GLCD_HEIGHT, BLACK);
  }*/

  //таймер
  display.setTextSize(TIMER_SIZE);
  display.setTextColor(WHITE);
  display.setCursor(TIMER_X,TIMER_Y);

  unsigned long curTime = millis();

  if (curTime - progRelatedTime < progShowTime) {   //недавно было событие программы
    if (progMode) {
      if (currProgDepth < 0) {                      //вошли в прог режим
        display.print("PROG");
      } else {                                      //задали канал
        if (currProgDepth+1 < 10) {
          display.print("0");
          display.print(currProgDepth+1);
        } else {
          display.print(currProgDepth+1);
        }
        
        display.print("=");
        
        if (programm[currProgDepth]+1 < 10) {
          display.print("0");
          display.print(programm[currProgDepth]+1);
        } else {
          display.print(programm[currProgDepth]+1);
        }
      }
    } else {                                        
      if (fire) {             // запуск по программе
        if (currProgPos <= currProgDepth) {
          if (currProgPos < 10) {
            display.print("0");
            display.print(currProgPos);
          } else {
            display.print(currProgPos);
          }
        
          display.print("!");
        
          if (programm[currProgPos-1]+1 < 10) {
            display.print("0");
            display.print(programm[currProgPos-1]+1);
          } else {
            display.print(programm[currProgPos-1]+1);
          } 
        } else {
          display.print("Done!");       //программа выполнена
        }
      } else {
        display.print("PrOff");                         //вышли из прог режима
      }
    }

  }else if (timerStarted > 0) {
  
    unsigned long timer = curTime - timerStarted;
    //Serial.print("timer ");
    //Serial.println(timer);
    unsigned long secondsT = timer / 1000;
    //Serial.print("secondsT ");
    //Serial.println(secondsT);
    unsigned long seconds = secondsT % 60;
    //Serial.print("seconds ");
    //Serial.println(seconds);
    unsigned long minutes = secondsT / 60;
    //Serial.print("minutes ");
    //Serial.println(minutes);

    if (minutes < 10) {
      display.print("0");
      display.print(minutes);
    } else {
      display.print(minutes);
    }
    if (timer-secondsT*1000 > 500) {
      display.print(":");  
    } else {
      display.print(" ");  
    }
    
    if (seconds < 10) {
      display.print("0");
      display.print(seconds);
    } else {
      display.print(seconds);
    }
  } else {
    display.print("00:00");
  }

  //рисуем батарейку 12*8
  display.drawLine(ACB_X, ACB_Y, ACB_X+11, ACB_Y, WHITE);
  display.drawLine(ACB_X, ACB_Y+8, ACB_X+11, ACB_Y+8, WHITE);
  display.drawLine(ACB_X, ACB_Y, ACB_X, ACB_Y+8, WHITE);
  display.drawLine(ACB_X+11, ACB_Y, ACB_X+11, ACB_Y+2, WHITE);
  display.drawLine(ACB_X+11, ACB_Y+6, ACB_X+11, ACB_Y+8, WHITE);
  display.drawLine(ACB_X+12, ACB_Y+2, ACB_X+12, ACB_Y+6, WHITE);

  int test = analogRead(CHECK_PIN);
  //Serial.println(test);
  if (test > ACB_HIGH) {
    display.fillRect(ACB_X+2, ACB_Y+2, 8, 5, WHITE);
    checkACB = false;
  } else if (test > ACB_LOW) {
    display.fillRect(ACB_X+2, ACB_Y+2, 4, 5, WHITE);
    checkACB = false;
  } else {
    display.fillRect(ACB_X+2, ACB_Y+2, 1, 5, WHITE);
    checkACB = true;
  }

  // рисуем акб пускалки 12*8

  if ( ((receiv_data[4] >> 1) % 2 > 0) && ((curTime % 1000)>500) ) {
    display.drawLine(LACB_X+1, LACB_Y, LACB_X+4, LACB_Y, WHITE);
    display.drawLine(LACB_X+7, LACB_Y, LACB_X+10, LACB_Y, WHITE);
    display.drawLine(LACB_X, LACB_Y+1, LACB_X+1, LACB_Y+1, WHITE);
    display.drawLine(LACB_X+4, LACB_Y+1, LACB_X+7, LACB_Y+1, WHITE);
    display.drawLine(LACB_X+10, LACB_Y+1, LACB_X+11, LACB_Y+1, WHITE);
    display.drawLine(LACB_X, LACB_Y+1, LACB_X, LACB_Y+7, WHITE);
    display.drawLine(LACB_X+11, LACB_Y+1, LACB_X+11, LACB_Y+7, WHITE);
    display.drawLine(LACB_X, LACB_Y+7, LACB_X+11, LACB_Y+7, WHITE);

    display.drawLine(LACB_X+2, LACB_Y+3, LACB_X+4, LACB_Y+3, WHITE);
    display.drawLine(LACB_X+3, LACB_Y+2, LACB_X+3, LACB_Y+4, WHITE);

    display.drawLine(LACB_X+7, LACB_Y+3, LACB_X+9, LACB_Y+3, WHITE);
  }
    
  display.display();
}

void updateTransmittingData() {
  //кладём ключ
  /*for (int i = 0; i<4; i++) {
    transm_data[i] = crypt_key[i];
  }*/
  //создаём сервисный байт
  
  byte k = 0;
  if (fire) {
    k = k+1;
  }
  if (checkACB) {
    k = k+2;
  }
  transm_data[0] = k;

    //пишем данные клавиатуры для стрельбы c клавиатуры, программы или кнопки Next, если мы в бою, иначе умножаем на 0
  byte f = 0;
  if (fire) {
    f = 1;
  }
  if (progGenData) {                        //отправляем в бой данные из программы
    progGenData = false;

    if (currProgPos <= currProgDepth) {
      for (int i = 0; i < bankDepth; i++) {
        if ( i == programm[currProgPos] / 8) {
          transm_data[i+1] = 1 << (programm[currProgPos] % 8);
        } else {
          transm_data[i+1] = 0;  
        }
      }
    } else {
      for (int i = 0; i < bankDepth; i++) {
        transm_data[i+1] = 0;  
      }
    }

    currProgPos ++;
  } else if (nextGenData) {                  //отправляем в бой данные кнопки Next
    nextGenData = false;

    if (currNext > 0) {
      for (int i = 0; i < bankDepth; i++) {
        if ( i ==currNext / 8) {
          transm_data[i+1] = 1 << (currNext % 8);
        } else {
          transm_data[i+1] = 0;  
        }
      }
    } else {
      for (int i = 0; i < bankDepth; i++) {
        transm_data[i+1] = 0;  
      }
    }

  } else {                                  //отправляем в бой данные с клавиатуры
    for (int i = 0; i < bankDepth; i++) {
      transm_data[i+1] = keys[i]*f;
    }
  }
}

void updateNext() {
  int i = 0;
  if (currNext>=0) {
    i = currNext+1;
  }
  boolean flag = false;
  for (;i < bankDepth*8; i++) {
    if ( ( (receiv_data[5+(i / 8)] >> (i%8)) % 2) > 0 ) {
      currNext = i;
      flag = true;
      /*Serial.print("New Next is set to ");
      Serial.println(currNext);*/
      break;
    }
  }

  if (!flag) {
    currNext = -1;
    /*Serial.print("Haven't found new Next, setting ");
    Serial.println(currNext);*/
  }
}

void loop() {
  Serial.println("Enter loop");
  if (wired) {
    //Serial.println("Enter wired");
    SoftwareSerial mySerial(2, 3); // RX, TX порт для проводной связи
    mySerial.begin(9600);   //порт проводой связи
    
    while (wired) {
      updateKeyBoard();
      updateTransmittingData();
      wireDataTransmittion(mySerial);
      updateScreen();
      updateInd();   
    }
  } else {
    //Serial.println("Enter radio");
    RF24 radio(9, 10);                        //инстанс модуля радио

    radio.begin(); //активировать модуль
    radio.openWritingPipe(addresses[1]);
    radio.openReadingPipe(1,addresses[0]);
    radio.startListening();

    radio.powerUp();

    radio.setPALevel (RF24_PA_MIN); //уровень мощности передатчика. На выбор RF24_PA_MIN, RF24_PA_LOW, RF24_PA_HIGH, RF24_PA_MAX
    radio.setDataRate (RF24_250KBPS); //скорость обмена. На выбор RF24_2MBPS, RF24_1MBPS, RF24_250KBPS

    while (!wired) {
      updateKeyBoard();
      updateTransmittingData();
      radioDataTransmittion(radio);
      updateScreen();
      updateInd();  
    }

    radio.powerDown();
  }
}

void updateInd() {
  // данные прозвонки
  long unsigned currTime = millis();

  for (int i = 0; i < count_led; i++) {
    
    byte r = 0;
    byte g = 0;
    byte b = 0;

    if ((i==indNum) && (currTime - indTime < pulsePeriod)) {
        r = (byte) (brightness * (1 - ((double) (currTime - indTime))/pulsePeriod));
      if (fire) {
        g = (byte) (brightness * (1 - ((double) (currTime - indTime))/pulsePeriod));
        b = (byte) (brightness * (1 - ((double) (currTime - indTime))/pulsePeriod));  
      } else {
        g = 0;
        b = 0;
      }
    } else {
      if ( ((receiv_data[(i/8)+1] >> (i % 8)) % 2) > 0 ) {
        if (i == currNext) {
          g = (byte) (brightness * (1 - ((double) (currTime % pulsePeriod))/pulsePeriod));
        } else {
          g = brightness;
        }
        ind_data[i] = true;
      } else {
        if (ind_data[i]) {
          r = brightness;
        }
      }

      for (int j = currProgPos; j <= currProgDepth; j++) {
        if (programm[j]==i) {
          if (j == currProgPos) {
            b = (byte) (brightness * (1 - ((double) (currTime % pulsePeriod))/pulsePeriod)); 
          } else {
            b = brightness;  
          }
          break;
        }
      }
    }

    strip.setPixelColor(i, strip.Color(r, g, b));
  }

  /*for (int i = 0; i < count_led; i++) {
    strip.setPixelColor(i, strip.Color(currTime % pulsePeriod, currTime % pulsePeriod, currTime % pulsePeriod));
  }*/
  
  strip.show();
}

void destroyReceivedData() {
  checkConn = false;
  for(byte i = 0; i<sizeof(receiv_data); i++) {
    receiv_data[i] = 0;
  }
   //Serial.print("Data destroyed");
}

void wireDataTransmittion(SoftwareSerial &mySerial) {
  
  for(byte i = 0; i < sizeof(crypt_key_1); i++) {
      mySerial.write(crypt_key_1[i]);
      //Serial.print(crypt_key_1[i]);
      //Serial.print(" ");
  }
  for(byte i = 0; i < sizeof(transm_data); i++) {
      mySerial.write(transm_data[i]);
      //Serial.print(transm_data[i]);
      //Serial.print(" ");
  }
  for(byte i = 0; i < sizeof(crypt_key_2); i++) {
      mySerial.write(crypt_key_2[i]);
      //Serial.print(crypt_key_2[i]);
      //Serial.print(" ");
  }
  //Serial.println();
        
  unsigned long started_waiting_at = millis();
  boolean timeout = false;

  while ( ! mySerial.available() ){                             // While nothing is received
    if (millis() - started_waiting_at > 200 ){            // If waited longer than 200ms, indicate timeout and exit while loop
      timeout = true;
      break;
    }
  }

  if(!timeout) {
    boolean passed = false;
    started_waiting_at = millis();

    //byte b1[sizeof(crypt_key_1)];
    byte b2[sizeof(crypt_key_2)];

    while (!passed) {
      //Serial.println("Parsing started");
        
        if (mySerial.available()) {
        
          byte k = mySerial.read();

          int i = 0;
          while (i < sizeof(crypt_key_1)) {
            delay(1);
            if (k != crypt_key_1[i]) {
              //Serial.println("Wrong!");
              break;
            }
          
            //b1[i] = k;

            i++;

            if (i < sizeof(crypt_key_1)) {
              if (mySerial.available()) {
                k = mySerial.read();  
              } else {
                //Serial.println("Slow!");
                break;
              }
            }
          }

          if (i == sizeof(crypt_key_1)) {
            passed = true;
            //Serial.println("Crypt key passed!");
          } else {
            destroyReceivedData();
          }
        }

        if (millis() - started_waiting_at > 200 ){            // If waited longer than 200ms, indicate timeout and exit while loop
          timeout = true;
          break;
        }
      }
        
      if ( (passed) && (!timeout) && (mySerial.readBytes(receiv_data, sizeof(receiv_data)) == bankDepth+1)) {

        mySerial.readBytes(b2, sizeof(b2));

        boolean passed2 = true;

        for(byte i = 0; i<sizeof(b2); i++) {
          if (b2[i] != crypt_key_2[i]) passed2 = false;
        }

        if (passed2) {
          //Serial.println("Second crypt key passed!");
          checkConn = true;
        } else {
          //Serial.println("Second crypt key wrong");
          destroyReceivedData();
        }
      }
    } else {
      //Serial.println("Connection timeout!");
      destroyReceivedData();
    }
}

void radioDataTransmittion(RF24 &radio) { //обмен данными с пускалкой
  //Serial.println("Got here");
  radio.stopListening();                                    // First, stop listening so we can talk.

  if ( !radio.write( &crypt_key_1, sizeof(crypt_key_1)) ||
        !radio.write( &transm_data, sizeof(transm_data)) ){
    checkConn = false;
    for(byte i = 0; i<sizeof(receiv_data); i++) {
      receiv_data[i] = 0;
    }
    //Serial.println("No radio!");
  } else {
    //Serial.println("Sent data");
  }
        
  radio.startListening();                                    // Now, continue listening
    
  unsigned long started_waiting_at = millis();               // Set up a timeout period, get the current microseconds
  boolean timeout = false;                                   // Set up a variable to indicate if a response was received or not
    
  while ( ! radio.available() ){                             // While nothing is received
    if (millis() - started_waiting_at > 20 ){            // If waited longer than 200ms, indicate timeout and exit while loop
      timeout = true;
      break;
    }      
  }
        
  if ( timeout ){                                             // Describe the results
    checkConn = false;
    for(byte i = 0; i<sizeof(receiv_data); i++) {
      receiv_data[i] = 0;
    }
    //Serial.println("No radio response!");
  }else{
    byte receivedKey[sizeof(crypt_key_1)];
    
    radio.read( &receivedKey, sizeof(receivedKey));
    radio.read( &receiv_data, sizeof(receiv_data) );                    // Grab the response, compare, and send to debugging spew
    
    //Serial.println("Radio response!");
    /*Serial.println(receiv_data[0]); 
    Serial.println(receiv_data[1]);*/

    boolean flag = true;

    for (int i = 0; i < sizeof(crypt_key_1); i++) {           //проверяем ключ
      //Serial.print(crypt_key_1[i]);
      //Serial.print(" ");
      if (receivedKey[i] != crypt_key_1[i]) {
        flag = false;
      }
    }
    //Serial.println();

    /*for (int i = 0; i < sizeof(receiv_data); i++) {
      Serial.print(receiv_data[i]);
      Serial.print(" ");
    }
    Serial.println();*/
      
      
    if (flag) {
      checkConn = true;                                     //всё ок
    }  else {
      for (int i = 0; i < sizeof(receiv_data); i++) {       //стираем даныне из-за несовпадения ключа
       receiv_data[i] = 0;
      }
      checkConn = false;
    }
  }
}
