/*
 * USB Bridge Test Firmware
 * 
 * Тестовая прошивка для Arduino моста, которая не связывается с реальными пускалками,
 * а генерирует случайные данные прозвонки в ответ на запросы от ПК.
 * 
 * Использование:
 * - Загрузите эту прошивку на Arduino вместо USB_bridge.ino
 * - Приложение будет получать случайные данные телеметрии
 * - Полезно для тестирования UI и логики приложения без реального оборудования
 * 
 * Отличия от оригинальной прошивки:
 * - Не использует RF24 модуль (не требуется подключение NRF24L01+)
 * - Не требует реальных пускалок
 * - Генерирует случайные данные прозвонки для каждого запроса
 * - Всегда отвечает успешно (connectionOk = true)
 * - Минимальная задержка обработки (10ms) для имитации реальной связи
 */

// -----------------------------
// Константы протокола USB-CDC
// -----------------------------
static const uint8_t HEADER_BYTE_0 = 0xAA;
static const uint8_t HEADER_BYTE_1 = 0x55;

static const uint16_t CRC16_INIT = 0xFFFF;

// -----------------------------
// Константы радиопротокола
// -----------------------------
static const uint8_t PIPE_ADDRESS_SIZE = 5;
static const uint8_t KEY_SIZE = 4;
static const uint8_t MAX_BANK_DEPTH = 8;

// -----------------------------
// Типы сообщений
// -----------------------------
enum MessageType : uint8_t {
  MESSAGE_TEL_REQ  = 0x01,
  MESSAGE_FIRE_REQ = 0x02,
  MESSAGE_TEL_RESP = 0x81,
  MESSAGE_ERROR    = 0xFF
};

enum ErrorCode : uint8_t {
  ERROR_INVALID_HEADER = 0x01,
  ERROR_INVALID_CRC    = 0x02,
  ERROR_UNSUPPORTED    = 0x03,
  ERROR_BAD_PAYLOAD    = 0x04,
  ERROR_QUEUE_FULL     = 0x05
};

struct BridgeRequest {
  MessageType type;
  uint8_t launcherId;
  uint8_t bankDepth;
  uint8_t txAddress[PIPE_ADDRESS_SIZE];
  uint8_t rxAddress[PIPE_ADDRESS_SIZE];
  uint8_t cryptKey1[KEY_SIZE];
  uint8_t cryptKey2[KEY_SIZE];
  uint8_t channelMask[MAX_BANK_DEPTH];
  uint8_t channelMaskLen;
};

// -----------------------------
// Парсер входящих кадров
// -----------------------------
enum ParserState : uint8_t {
  PARSER_WAIT_HEADER_AA,
  PARSER_WAIT_HEADER_55,
  PARSER_READ_TYPE,
  PARSER_READ_LEN_L,
  PARSER_READ_LEN_H,
  PARSER_READ_PAYLOAD,
  PARSER_READ_CRC_L,
  PARSER_READ_CRC_H
};

ParserState parserState = PARSER_WAIT_HEADER_AA;
MessageType incomingType = MESSAGE_TEL_REQ;
uint16_t incomingLength = 0;
uint16_t incomingOffset = 0;
uint16_t incomingCrc = 0;
uint16_t crcAccumulator = CRC16_INIT;

static const uint16_t MAX_PAYLOAD_SIZE = 64;
uint8_t payloadBuffer[MAX_PAYLOAD_SIZE];

// Флаг для предотвращения одновременной обработки нескольких запросов
bool isProcessing = false;

// -----------------------------
// Утилиты CRC16 (polynomial 0xA001)
// -----------------------------
uint16_t crc16Update(uint16_t crc, uint8_t data) {
  crc ^= data;
  for (uint8_t i = 0; i < 8; i++) {
    if (crc & 0x0001) {
      crc = (crc >> 1) ^ 0xA001;
    } else {
      crc >>= 1;
    }
  }
  return crc;
}

void resetParser() {
  parserState = PARSER_WAIT_HEADER_AA;
  incomingLength = 0;
  incomingOffset = 0;
  incomingCrc = 0;
  crcAccumulator = CRC16_INIT;
}

void sendFrame(MessageType type, const uint8_t *payload, uint16_t length) {
  uint8_t lengthLow = static_cast<uint8_t>(length & 0xFF);
  uint8_t lengthHigh = static_cast<uint8_t>((length >> 8) & 0xFF);

  uint16_t crc = CRC16_INIT;
  crc = crc16Update(crc, static_cast<uint8_t>(type));
  crc = crc16Update(crc, lengthLow);
  crc = crc16Update(crc, lengthHigh);

  for (uint16_t i = 0; i < length; i++) {
    crc = crc16Update(crc, payload[i]);
  }

  Serial.write(HEADER_BYTE_0);
  Serial.write(HEADER_BYTE_1);
  Serial.write(static_cast<uint8_t>(type));
  Serial.write(lengthLow);
  Serial.write(lengthHigh);
  if (length > 0) {
    Serial.write(payload, length);
  }
  Serial.write(static_cast<uint8_t>(crc & 0xFF));
  Serial.write(static_cast<uint8_t>((crc >> 8) & 0xFF));
  Serial.flush(); // Гарантируем, что все данные отправлены сразу
}

void sendError(ErrorCode code, uint8_t detail) {
  uint8_t payload[2] = {static_cast<uint8_t>(code), detail};
  sendFrame(MESSAGE_ERROR, payload, sizeof(payload));
}

void parseFrame(MessageType type, const uint8_t *payload, uint16_t length);

void processByte(uint8_t byte) {
  switch (parserState) {
    case PARSER_WAIT_HEADER_AA:
      if (byte == HEADER_BYTE_0) {
        parserState = PARSER_WAIT_HEADER_55;
      }
      break;

    case PARSER_WAIT_HEADER_55:
      if (byte == HEADER_BYTE_1) {
        parserState = PARSER_READ_TYPE;
      } else {
        parserState = PARSER_WAIT_HEADER_AA;
        sendError(ERROR_INVALID_HEADER, 0x00);
      }
      break;

    case PARSER_READ_TYPE:
      incomingType = static_cast<MessageType>(byte);
      crcAccumulator = crc16Update(CRC16_INIT, byte);
      parserState = PARSER_READ_LEN_L;
      break;

    case PARSER_READ_LEN_L:
      incomingLength = byte;
      crcAccumulator = crc16Update(crcAccumulator, byte);
      parserState = PARSER_READ_LEN_H;
      break;

    case PARSER_READ_LEN_H:
      incomingLength |= static_cast<uint16_t>(byte) << 8;
      crcAccumulator = crc16Update(crcAccumulator, byte);
      if (incomingLength > MAX_PAYLOAD_SIZE) {
        sendError(ERROR_BAD_PAYLOAD, 0x01);
        resetParser();
      } else {
        incomingOffset = 0;
        if (incomingLength == 0) {
          parserState = PARSER_READ_CRC_L;
        } else {
          parserState = PARSER_READ_PAYLOAD;
        }
      }
      break;

    case PARSER_READ_PAYLOAD:
      payloadBuffer[incomingOffset++] = byte;
      crcAccumulator = crc16Update(crcAccumulator, byte);
      if (incomingOffset >= incomingLength) {
        parserState = PARSER_READ_CRC_L;
      }
      break;

    case PARSER_READ_CRC_L:
      incomingCrc = byte;
      parserState = PARSER_READ_CRC_H;
      break;

    case PARSER_READ_CRC_H:
      incomingCrc |= static_cast<uint16_t>(byte) << 8;
      if (incomingCrc == crcAccumulator) {
        // Проверяем флаг обработки перед вызовом parseFrame
        // Это предотвращает обработку нескольких запросов одновременно
        if (!isProcessing) {
          parseFrame(incomingType, payloadBuffer, incomingLength);
        }
        // В любом случае сбрасываем парсер, чтобы не застрять
        resetParser();
      } else {
        sendError(ERROR_INVALID_CRC, 0x00);
        resetParser();
      }
      break;
  }
}

bool parseCommonFields(const uint8_t *payload, uint16_t length, BridgeRequest &request) {
  const uint8_t baseSize = 1 + 1 + PIPE_ADDRESS_SIZE * 2 + KEY_SIZE * 2;
  if (length < baseSize) {
    return false;
  }

  request.launcherId = payload[0];
  request.bankDepth = payload[1];

  if (request.bankDepth == 0 || request.bankDepth > MAX_BANK_DEPTH) {
    return false;
  }

  uint16_t offset = 2;
  memcpy(request.txAddress, payload + offset, PIPE_ADDRESS_SIZE);
  offset += PIPE_ADDRESS_SIZE;

  memcpy(request.rxAddress, payload + offset, PIPE_ADDRESS_SIZE);
  offset += PIPE_ADDRESS_SIZE;

  memcpy(request.cryptKey1, payload + offset, KEY_SIZE);
  offset += KEY_SIZE;

  memcpy(request.cryptKey2, payload + offset, KEY_SIZE);
  offset += KEY_SIZE;

  request.channelMaskLen = 0;
  for (uint8_t i = 0; i < MAX_BANK_DEPTH; i++) {
    request.channelMask[i] = 0;
  }

  uint16_t remaining = length - offset;
  uint8_t expectedMask = request.bankDepth;

  if (remaining >= expectedMask && expectedMask <= MAX_BANK_DEPTH) {
    memcpy(request.channelMask, payload + offset, expectedMask);
    request.channelMaskLen = expectedMask;
  } else if (remaining == 0) {
    request.channelMaskLen = 0;
  } else {
    return false;
  }

  return true;
}

// -----------------------------
// Генератор случайных данных для тестирования
// -----------------------------
uint8_t generateRandomByte() {
  // Используем analogRead на неподключенном пине для получения шума
  // и комбинируем с millis() для большей случайности
  static uint16_t seed = 0;
  seed = (seed * 1103515245 + 12345) ^ (analogRead(A0) << 8) ^ (millis() & 0xFF);
  return static_cast<uint8_t>(seed & 0xFF);
}

void generateRandomChannels(uint8_t *channels, uint8_t bankDepth) {
  for (uint8_t i = 0; i < bankDepth; i++) {
    // Генерируем случайные байты для прозвонки
    // Каждый байт представляет 8 каналов (биты)
    channels[i] = generateRandomByte();
  }
}

void sendTelemetryResponse(const BridgeRequest &req,
                           bool connectionOk,
                           uint8_t statusFlags,
                           const uint8_t *channels) {
  uint8_t payloadSize = 1 + 4 + 1 + 1 + 1 + (req.bankDepth) + (KEY_SIZE * 2);
  uint8_t payload[1 + 4 + 1 + 1 + 1 + MAX_BANK_DEPTH + KEY_SIZE * 2];

  uint16_t offset = 0;
  payload[offset++] = req.launcherId;

  uint32_t timestamp = millis();
  payload[offset++] = static_cast<uint8_t>(timestamp & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 8) & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 16) & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 24) & 0xFF);

  payload[offset++] = req.bankDepth;
  payload[offset++] = statusFlags;
  payload[offset++] = connectionOk ? 1 : 0;

  for (uint8_t i = 0; i < req.bankDepth; i++) {
    payload[offset++] = channels[i];
  }

  memcpy(payload + offset, req.cryptKey1, KEY_SIZE);
  offset += KEY_SIZE;
  memcpy(payload + offset, req.cryptKey2, KEY_SIZE);
  offset += KEY_SIZE;

  sendFrame(MESSAGE_TEL_RESP, payload, payloadSize);
}

void handleRequest(const BridgeRequest &req) {
  // В тестовом режиме всегда отвечаем успешно
  // Генерируем случайные данные прозвонки
  uint8_t channels[MAX_BANK_DEPTH];
  generateRandomChannels(channels, req.bankDepth);

  // Генерируем случайные флаги статуса
  // Бит 0: готовность к бою (всегда 1 в тесте)
  // Бит 1: состояние АКБ (случайно)
  uint8_t statusFlags = 0x01; // Готов к бою
  if (generateRandomByte() > 128) {
    statusFlags |= 0x02; // АКБ в норме (случайно)
  }

  // Всегда отвечаем как успешное подключение
  sendTelemetryResponse(req, true, statusFlags, channels);
}

void parseFrame(MessageType type, const uint8_t *payload, uint16_t length) {
  // Дополнительная проверка (на случай, если вызов пришел из другого места)
  if (isProcessing) {
    // Игнорируем запрос, если уже обрабатываем другой
    return;
  }

  BridgeRequest request;
  switch (type) {
    case MESSAGE_TEL_REQ:
    case MESSAGE_FIRE_REQ:
      if (!parseCommonFields(payload, length, request)) {
        sendError(ERROR_BAD_PAYLOAD, 0x02);
        return;
      }
      request.type = type;
      if (type == MESSAGE_FIRE_REQ && request.channelMaskLen != request.bankDepth) {
        sendError(ERROR_BAD_PAYLOAD, 0x03);
        return;
      }
      
      // Устанавливаем флаг обработки
      isProcessing = true;
      
      // В тестовом режиме сразу обрабатываем запрос
      // Небольшая задержка для имитации реальной связи
      delay(10);
      handleRequest(request);
      
      // Убеждаемся, что ответ отправлен полностью
      Serial.flush();
      
      // Дополнительная задержка для гарантии передачи данных по USB
      // Это особенно важно при высоких скоростях передачи
      delay(5);
      
      // Сбрасываем флаг обработки
      isProcessing = false;
      break;

    default:
      sendError(ERROR_UNSUPPORTED, static_cast<uint8_t>(type));
      break;
  }
}

void setup() {
  Serial.begin(115200);
  
  // Инициализация генератора случайных чисел
  randomSeed(analogRead(A0) ^ millis());
  
  // Небольшая задержка для стабилизации Serial
  delay(100);
}

void loop() {
  // Читаем все доступные байты, но обрабатываем запросы только последовательно
  // Это позволяет накапливать данные в парсере, но не обрабатывать несколько запросов одновременно
  while (Serial.available() > 0) {
    uint8_t byte = static_cast<uint8_t>(Serial.read());
    processByte(byte);
    
    // Если мы не обрабатываем запрос, можно читать дальше
    // Если обрабатываем - прерываем чтение, чтобы не накапливать запросы
    if (isProcessing) {
      break;
    }
  }
  
  // Небольшая задержка для снижения нагрузки на CPU
  // Увеличена задержка, чтобы дать время на отправку ответа
  delay(2);
}

