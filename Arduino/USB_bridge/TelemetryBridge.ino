#include <SPI.h>
#include <RF24.h>

// Пины NRF24 (такие же, как у пульта)
#define CE_PIN 9
#define CSN_PIN 10

// Количество плат пускалки
#define bankDepth 8

// Адреса радио (такие же, как в пульте и пускалке)
byte addresses[][6] = {"1Node","2Node"};

// Ключи шифрования (такие же, как в пульте и пускалке)
byte crypt_key_1[4] = {129, 65, 33, 17};
byte crypt_key_2[4] = {130, 66, 34, 18};

// Инстанс радио модуля
RF24 radio(CE_PIN, CSN_PIN);

// Буферы для передачи и приёма данных
byte transm_data[1 + bankDepth];
byte receiv_data[1 + bankDepth];

// Состояние связи
boolean checkConn = false;
unsigned long lastRequestTime = 0;
unsigned long requestInterval = 1000; // Интервал запросов в миллисекундах

void setup() {
  Serial.begin(115200);
  Serial.println("=== Телеметрический мост ===");
  Serial.println("Инициализация радио модуля...");
  
  // Инициализация радио (настройки как у пульта)
  radio.begin();
  radio.openWritingPipe(addresses[1]);  // Отправляем на "2Node" (пускалка читает с "1Node")
  radio.openReadingPipe(1, addresses[0]); // Читаем с "1Node" (пускалка отправляет на "2Node")
  radio.startListening();
  
  radio.setPALevel(RF24_PA_MIN);
  radio.setDataRate(RF24_250KBPS);
  radio.powerUp();
  
  // Инициализация данных для передачи
  transm_data[0] = 0; // Не в боевом режиме (бит 0 = 0)
  for (int i = 0; i < bankDepth; i++) {
    transm_data[i + 1] = 0; // Нет каналов для стрельбы
  }
  
  Serial.println("Радио модуль инициализирован");
  Serial.println("Начало запроса телеметрии...");
  Serial.println();
}

void requestTelemetry() {
  // Останавливаем прослушивание для отправки
  radio.stopListening();
  
  // Отправляем ключ и данные
  bool keySent = radio.write(&crypt_key_1, sizeof(crypt_key_1));
  bool dataSent = false;
  if (keySent) {
    dataSent = radio.write(&transm_data, sizeof(transm_data));
  }
  
  // Возобновляем прослушивание
  radio.startListening();
  
  if (!keySent || !dataSent) {
    Serial.println("[ОШИБКА] Не удалось отправить запрос");
    checkConn = false;
    return;
  }
  
  // Ждём ответа
  unsigned long started_waiting_at = millis();
  boolean timeout = false;
  
  while (!radio.available()) {
    if (millis() - started_waiting_at > 50) { // Таймаут 50мс
      timeout = true;
      break;
    }
  }
  
  if (timeout) {
    Serial.println("[ОШИБКА] Таймаут ожидания ответа");
    checkConn = false;
    return;
  }
  
  // Читаем ответ
  byte receivedKey[sizeof(crypt_key_1)];
  radio.read(&receivedKey, sizeof(receivedKey));
  radio.read(&receiv_data, sizeof(receiv_data));
  
  // Проверяем ключ
  boolean keyValid = true;
  for (byte i = 0; i < sizeof(crypt_key_1); i++) {
    if (receivedKey[i] != crypt_key_1[i]) {
      keyValid = false;
      break;
    }
  }
  
  if (keyValid) {
    checkConn = true;
    printTelemetry();
  } else {
    Serial.println("[ОШИБКА] Неверный ключ шифрования");
    checkConn = false;
  }
}

void printTelemetry() {
  Serial.println("========================================");
  Serial.print("Время: ");
  Serial.print(millis() / 1000);
  Serial.println(" сек");
  
  // Статус связи
  Serial.print("Связь: ");
  if (checkConn) {
    Serial.println("ОК");
  } else {
    Serial.println("ОТСУТСТВУЕТ");
  }
  
  // Анализ сервисного байта
  byte serviceByte = receiv_data[0];
  Serial.print("Сервисный байт: 0x");
  if (serviceByte < 16) Serial.print("0");
  Serial.println(serviceByte, HEX);
  
  // Готовность к стрельбе (бит 0)
  boolean readyToFire = (serviceByte % 2) == 0;
  Serial.print("Готовность к стрельбе: ");
  Serial.println(readyToFire ? "ДА" : "НЕТ (идет стрельба)");
  
  // Состояние АКБ пускалки (бит 1)
  boolean acbLow = ((serviceByte >> 1) % 2) > 0;
  Serial.print("АКБ пускалки: ");
  Serial.println(acbLow ? "РАЗРЯЖЕНА" : "НОРМА");
  
  // Состояние каналов прозвонки
  Serial.println();
  Serial.println("Состояние каналов прозвонки:");
  Serial.println("Плата | Каналы (1-8)");
  Serial.println("------|----------------");
  
  for (int i = 0; i < bankDepth; i++) {
    Serial.print("  ");
    Serial.print(i + 1);
    Serial.print("   | ");
    
    byte channelState = receiv_data[i + 1];
    boolean hasActiveChannels = false;
    
    for (int ch = 0; ch < 8; ch++) {
      boolean isActive = ((channelState >> ch) % 2) > 0;
      if (isActive) {
        Serial.print(ch + 1);
        Serial.print(" ");
        hasActiveChannels = true;
      }
    }
    
    if (!hasActiveChannels) {
      Serial.print("нет активных");
    }
    
    Serial.println();
  }
  
  // Детальная информация по каналам
  Serial.println();
  Serial.println("Детальная информация:");
  int totalActiveChannels = 0;
  for (int i = 0; i < bankDepth; i++) {
    byte channelState = receiv_data[i + 1];
    for (int ch = 0; ch < 8; ch++) {
      boolean isActive = ((channelState >> ch) % 2) > 0;
      if (isActive) {
        int channelNumber = i * 8 + ch + 1;
        Serial.print("  Канал ");
        if (channelNumber < 10) Serial.print("0");
        Serial.print(channelNumber);
        Serial.print(" (Плата ");
        Serial.print(i + 1);
        Serial.print(", позиция ");
        Serial.print(ch + 1);
        Serial.println("): АКТИВЕН");
        totalActiveChannels++;
      }
    }
  }
  
  if (totalActiveChannels == 0) {
    Serial.println("  Нет активных каналов");
  } else {
    Serial.print("  Всего активных каналов: ");
    Serial.println(totalActiveChannels);
  }
  
  Serial.println("========================================");
  Serial.println();
}

void loop() {
  unsigned long currentTime = millis();
  
  // Запрашиваем телеметрию с заданным интервалом
  if (currentTime - lastRequestTime >= requestInterval) {
    requestTelemetry();
    lastRequestTime = currentTime;
  }
  
  // Небольшая задержка для стабильности
  delay(10);
}






