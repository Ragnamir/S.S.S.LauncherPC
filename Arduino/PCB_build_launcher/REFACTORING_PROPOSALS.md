# Предложения по рефакторингу PCB_build_launcher.ino

## Анализ проблем производительности

### Критические узкие места:

1. **Функция `check()` - блокирующая прозвонка**
   - `delay(1)` вызывается 8 раз = **8 мс блокировки** на каждую плату
   - Проверка одной платы занимает ~10-12 мс
   - Полная проверка всех 8 плат = 8 циклов loop() = ~80-96 мс

2. **Функция `dataTransmition()` - блокирующие циклы**
   - В проводном режиме: блокирующие `while` циклы до 200 мс
   - Обработка связи происходит **после** прозвонки в loop()

3. **Порядок выполнения в `loop()`**
   - Сначала `check()` (блокирует на 8+ мс)
   - Потом `dataTransmition()` (может заблокировать еще больше)
   - Связь обрабатывается с задержкой

---

## Варианты рефакторинга

### Вариант 1: Неблокирующая прозвонка с конечным автоматом (РЕКОМЕНДУЕТСЯ)

**Идея:** Разбить прозвонку на мелкие шаги, выполняемые по одному за цикл loop()

**Преимущества:**
- Минимальная блокировка (0 мс вместо 8+ мс)
- Связь обрабатывается каждый цикл
- Сохраняется полная функциональность

**Реализация:**
```cpp
// Состояния прозвонки
enum CheckState {
  CHECK_IDLE,
  CHECK_SETUP_CHANNEL,
  CHECK_WAIT_SETTLE,
  CHECK_READ_VALUE,
  CHECK_FINISH_CHANNEL,
  CHECK_RESET
};

CheckState checkState = CHECK_IDLE;
byte currCheckPCB = 0;
byte currCheckCh = 0;
byte checkResult = 0;
unsigned long checkWaitTime = 0;
const unsigned long CHECK_SETTLE_TIME = 1; // мс

void checkNonBlocking() {
  switch(checkState) {
    case CHECK_IDLE:
      // Проверка АКБ и режима связи
      int acbValue = analogRead(checkPin);
      checkAcb = (acbValue >= acbThreshhold);
      digitalWrite(acbInd, checkAcb ? LOW : HIGH);
      
      wired = (digitalRead(wirePin) == HIGH);
      
      // Начинаем прозвонку новой платы
      if (!firing) {
        checkResult = 0;
        currCheckCh = 0;
        checkState = CHECK_SETUP_CHANNEL;
      }
      break;
      
    case CHECK_SETUP_CHANNEL:
      // Устанавливаем канал на текущей плате
      digitalWrite(latchPin, LOW);
      for (int i=0; i<bankDepth; i++) {
        byte k = (i == currCheckPCB) ? (1 << currCheckCh) : 0;
        shiftOut(dataPin, clockPin, LSBFIRST, k);
      }
      digitalWrite(latchPin, HIGH);
      checkWaitTime = millis();
      checkState = CHECK_WAIT_SETTLE;
      break;
      
    case CHECK_WAIT_SETTLE:
      // Неблокирующее ожидание стабилизации
      if (millis() - checkWaitTime >= CHECK_SETTLE_TIME) {
        checkState = CHECK_READ_VALUE;
      }
      break;
      
    case CHECK_READ_VALUE:
      // Читаем значение
      int value = analogRead(checkPin);
      if (value < 10) {
        checkResult += 1 << currCheckCh;
      }
      checkState = CHECK_FINISH_CHANNEL;
      break;
      
    case CHECK_FINISH_CHANNEL:
      currCheckCh++;
      if (currCheckCh >= 8) {
        // Все каналы проверены
        currState[currCheckPCB] = checkResult;
        currCheckPCB++;
        if (currCheckPCB >= bankDepth) {
          currCheckPCB = 0;
        }
        checkState = CHECK_RESET;
      } else {
        // Переходим к следующему каналу
        checkState = CHECK_SETUP_CHANNEL;
      }
      break;
      
    case CHECK_RESET:
      // Сбрасываем все каналы
      digitalWrite(latchPin, LOW);
      for (int i=0; i<bankDepth; i++) {
        shiftOut(dataPin, clockPin, LSBFIRST, 0);
      }
      digitalWrite(latchPin, HIGH);
      checkState = CHECK_IDLE;
      break;
  }
}
```

**Изменения в loop():**
```cpp
void loop() {
  currTime = millis();
  
  // ПРИОРИТЕТ: Сначала обрабатываем связь
  dataTransmition();
  
  // Затем неблокирующая прозвонка
  checkNonBlocking();
  
  fire();
  updateInd();
}
```

**Ожидаемый эффект:**
- Блокировка снижена с 8+ мс до 0 мс
- Связь обрабатывается каждый цикл без задержек
- Отклик по связи улучшается в 10-20 раз

---

### Вариант 2: Уменьшение частоты прозвонки

**Идея:** Прозвонка не каждый цикл, а с интервалом

**Реализация:**
```cpp
unsigned long lastCheckTime = 0;
const unsigned long CHECK_INTERVAL = 50; // мс между проверками плат

void check() {
  // Проверяем только если прошло достаточно времени
  if (millis() - lastCheckTime < CHECK_INTERVAL) {
    return;
  }
  lastCheckTime = millis();
  
  // Остальной код check() без изменений, но убрать delay(1)
  // Использовать micros() для точной задержки или убрать совсем
  // ...
}
```

**Преимущества:**
- Простая реализация
- Меньше нагрузки на систему

**Недостатки:**
- Все еще блокирует на 8+ мс при проверке
- Менее точная прозвонка

---

### Вариант 3: Оптимизация проводной связи

**Идея:** Убрать блокирующие циклы в проводном режиме

**Реализация:**
```cpp
// Состояния обработки проводной связи
enum WireState {
  WIRE_IDLE,
  WIRE_WAIT_KEY1,
  WIRE_READ_DATA,
  WIRE_WAIT_KEY2,
  WIRE_SEND_RESPONSE
};

WireState wireState = WIRE_IDLE;
byte wireBuffer[sizeof(crypt_key_1) + sizeof(receiv_data) + sizeof(crypt_key_2)];
byte wireBufferPos = 0;
unsigned long wireTimeout = 0;

void dataTransmitionWireNonBlocking() {
  switch(wireState) {
    case WIRE_IDLE:
      if (mySerial.available() >= sizeof(crypt_key_1)) {
        wireBufferPos = 0;
        wireState = WIRE_WAIT_KEY1;
        wireTimeout = millis();
      }
      break;
      
    case WIRE_WAIT_KEY1:
      // Читаем первый ключ
      while (mySerial.available() > 0 && wireBufferPos < sizeof(crypt_key_1)) {
        wireBuffer[wireBufferPos++] = mySerial.read();
      }
      
      if (wireBufferPos == sizeof(crypt_key_1)) {
        // Проверяем ключ
        boolean passed = true;
        for (byte i=0; i<sizeof(crypt_key_1); i++) {
          if (wireBuffer[i] != crypt_key_1[i]) {
            passed = false;
            break;
          }
        }
        
        if (passed) {
          wireBufferPos = 0;
          wireState = WIRE_READ_DATA;
        } else {
          wireState = WIRE_IDLE;
          destroyReceivedData();
        }
      }
      
      if (millis() - wireTimeout > 200) {
        wireState = WIRE_IDLE;
        destroyReceivedData();
      }
      break;
      
    case WIRE_READ_DATA:
      // Читаем данные
      while (mySerial.available() > 0 && wireBufferPos < sizeof(receiv_data)) {
        receiv_data[wireBufferPos++] = mySerial.read();
      }
      
      if (wireBufferPos == sizeof(receiv_data)) {
        wireBufferPos = 0;
        wireState = WIRE_WAIT_KEY2;
      }
      
      if (millis() - wireTimeout > 200) {
        wireState = WIRE_IDLE;
        destroyReceivedData();
      }
      break;
      
    case WIRE_WAIT_KEY2:
      // Читаем второй ключ
      while (mySerial.available() > 0 && wireBufferPos < sizeof(crypt_key_2)) {
        wireBuffer[wireBufferPos++] = mySerial.read();
      }
      
      if (wireBufferPos == sizeof(crypt_key_2)) {
        // Проверяем ключ
        boolean passed2 = true;
        for (byte i=0; i<sizeof(crypt_key_2); i++) {
          if (wireBuffer[i] != crypt_key_2[i]) {
            passed2 = false;
            break;
          }
        }
        
        if (passed2) {
          checkConn = true;
          lastConnTime = currTime;
          // Отправляем ответ
          sendWireResponse();
          wireState = WIRE_IDLE;
        } else {
          wireState = WIRE_IDLE;
          destroyReceivedData();
        }
      }
      
      if (millis() - wireTimeout > 200) {
        wireState = WIRE_IDLE;
        destroyReceivedData();
      }
      break;
  }
}
```

**Ожидаемый эффект:**
- Блокировка в проводном режиме снижена с 200+ мс до 0 мс
- Связь обрабатывается каждый цикл

---

### Вариант 4: Комбинированный подход (ОПТИМАЛЬНЫЙ)

**Идея:** Объединить варианты 1 и 3

**Преимущества:**
- Максимальная отзывчивость системы
- Минимальные блокировки
- Сохранение всей функциональности

**Структура:**
```cpp
void loop() {
  currTime = millis();
  
  // ПРИОРИТЕТ 1: Обработка связи (критично для отклика)
  dataTransmition();
  
  // ПРИОРИТЕТ 2: Неблокирующая прозвонка
  if (!firing) {
    checkNonBlocking();
  }
  
  // ПРИОРИТЕТ 3: Обработка запуска
  fire();
  
  // ПРИОРИТЕТ 4: Обновление индикаторов
  updateInd();
}
```

---

## Дополнительные оптимизации

### 1. Убрать Serial.print() в рабочем коде
- Serial операции медленные (особенно на 115200)
- Оставить только для отладки

### 2. Оптимизация чтения АЦП
- `analogRead()` занимает ~100 мкс
- Можно кэшировать значение АКБ и проверять реже

### 3. Оптимизация проверки связи
- В радиорежиме проверять `radio.available()` чаще
- Использовать прерывания для RF24 (если поддерживается)

### 4. Уменьшение времени стабилизации
- Проверить, действительно ли нужен `delay(1)` для стабилизации
- Возможно, достаточно 100-500 мкс

---

## Ожидаемые результаты

### До рефакторинга:
- Блокировка в `check()`: **8+ мс** каждый цикл
- Блокировка в проводной связи: **до 200 мс**
- Задержка обработки связи: **8-200+ мс**

### После рефакторинга (Вариант 4):
- Блокировка в `check()`: **0 мс** (неблокирующая)
- Блокировка в проводной связи: **0 мс** (неблокирующая)
- Задержка обработки связи: **< 1 мс**

**Улучшение отклика: в 10-200 раз**

---

## Рекомендации по внедрению

1. **Начать с Варианта 1** (неблокирующая прозвонка)
   - Наибольший эффект при минимальных изменениях
   - Легко тестировать

2. **Затем Вариант 3** (оптимизация проводной связи)
   - Критично для проводного режима
   - Улучшает отклик в 100+ раз

3. **Дополнительные оптимизации** по необходимости
   - Убрать Serial.print()
   - Оптимизировать чтение АЦП

4. **Тестирование:**
   - Проверить точность прозвонки
   - Проверить стабильность связи
   - Измерить реальное время отклика


