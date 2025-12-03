#include <SPI.h>
#include <RF24.h>
#include <string.h>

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

static const uint8_t MAX_RETRIES = 2;
static const unsigned long REQUEST_TIMEOUT_MS = 20;  // Оптимизировано: пускалка отвечает за ~11 мс
static const unsigned long RETRY_PAUSE_MS = 1;       // Минимальная задержка между попытками

// -----------------------------
// Пины NRF24
// -----------------------------
static const uint8_t CE_PIN = 9;
static const uint8_t CSN_PIN = 10;

RF24 radio(CE_PIN, CSN_PIN);

// -----------------------------
// Типы сообщений
// -----------------------------
enum MessageType : uint8_t {
  MESSAGE_CONFIG   = 0x00,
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
  ERROR_QUEUE_FULL     = 0x05,
  ERROR_NOT_CONFIGURED = 0x06
};

struct LauncherConfig {
  bool configured;
  uint8_t bankDepth;
  uint8_t rfChannel;
  uint8_t txAddress[PIPE_ADDRESS_SIZE];
  uint8_t rxAddress[PIPE_ADDRESS_SIZE];
  uint8_t cryptKey1[KEY_SIZE];
  uint8_t cryptKey2[KEY_SIZE];
};

struct BridgeRequest {
  MessageType type;
  uint8_t launcherId;
  uint8_t channelMask[MAX_BANK_DEPTH];
  uint8_t channelMaskLen;
};

// Хранилище конфигураций пускалок
static const uint8_t MAX_LAUNCHERS = 16;
LauncherConfig launcherConfigs[MAX_LAUNCHERS];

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

  // Оптимизация: буферизованная отправка для уменьшения задержек
  static const uint16_t MAX_FRAME_SIZE = 7 + MAX_PAYLOAD_SIZE + 2; // header(2) + type(1) + len(2) + payload + crc(2)
  uint8_t frameBuffer[MAX_FRAME_SIZE];
  uint16_t offset = 0;
  
  frameBuffer[offset++] = HEADER_BYTE_0;
  frameBuffer[offset++] = HEADER_BYTE_1;
  frameBuffer[offset++] = static_cast<uint8_t>(type);
  frameBuffer[offset++] = lengthLow;
  frameBuffer[offset++] = lengthHigh;
  if (length > 0) {
    memcpy(frameBuffer + offset, payload, length);
    offset += length;
  }
  frameBuffer[offset++] = static_cast<uint8_t>(crc & 0xFF);
  frameBuffer[offset++] = static_cast<uint8_t>((crc >> 8) & 0xFF);
  
  Serial.write(frameBuffer, offset);
}

void sendError(ErrorCode code, uint8_t detail) {
  uint8_t payload[2] = {static_cast<uint8_t>(code), detail};
  sendFrame(MESSAGE_ERROR, payload, sizeof(payload));
}

void parseFrame(MessageType type, const uint8_t *payload, uint16_t length);
void handleBridgeRequest(const BridgeRequest &req);
bool awaitLauncherResponse(const BridgeRequest &req, uint8_t &statusFlags, uint8_t *channels);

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
        parseFrame(incomingType, payloadBuffer, incomingLength);
      } else {
        sendError(ERROR_INVALID_CRC, 0x00);
      }
      resetParser();
      break;
  }
}

bool parseConfigMessage(const uint8_t *payload, uint16_t length) {
  const uint8_t requiredSize = 1 + 1 + 1 + PIPE_ADDRESS_SIZE * 2 + KEY_SIZE * 2;
  if (length < requiredSize) {
    return false;
  }

  uint8_t launcherId = payload[0];
  if (launcherId >= MAX_LAUNCHERS) {
    return false;
  }

  uint8_t bankDepth = payload[1];
  if (bankDepth == 0 || bankDepth > MAX_BANK_DEPTH) {
    return false;
  }

  uint8_t rfChannel = payload[2];
  if (rfChannel > 125) {
    return false;
  }

  LauncherConfig &config = launcherConfigs[launcherId];
  config.configured = true;
  config.bankDepth = bankDepth;
  config.rfChannel = rfChannel;

  uint16_t offset = 3;
  memcpy(config.txAddress, payload + offset, PIPE_ADDRESS_SIZE);
  offset += PIPE_ADDRESS_SIZE;

  memcpy(config.rxAddress, payload + offset, PIPE_ADDRESS_SIZE);
  offset += PIPE_ADDRESS_SIZE;

  memcpy(config.cryptKey1, payload + offset, KEY_SIZE);
  offset += KEY_SIZE;

  memcpy(config.cryptKey2, payload + offset, KEY_SIZE);

  return true;
}

bool parseRequestFields(const uint8_t *payload, uint16_t length, BridgeRequest &request) {
  if (length < 1) {
    return false;
  }

  request.launcherId = payload[0];
  
  if (request.launcherId >= MAX_LAUNCHERS) {
    return false;
  }

  LauncherConfig &config = launcherConfigs[request.launcherId];
  if (!config.configured) {
    return false;
  }

  request.channelMaskLen = 0;
  for (uint8_t i = 0; i < MAX_BANK_DEPTH; i++) {
    request.channelMask[i] = 0;
  }

  uint16_t remaining = length - 1;
  uint8_t expectedMask = config.bankDepth;

  if (remaining >= expectedMask && expectedMask <= MAX_BANK_DEPTH) {
    memcpy(request.channelMask, payload + 1, expectedMask);
    request.channelMaskLen = expectedMask;
  } else if (remaining == 0) {
    request.channelMaskLen = 0;
  } else {
    return false;
  }

  return true;
}

void parseFrame(MessageType type, const uint8_t *payload, uint16_t length) {
  switch (type) {
    case MESSAGE_CONFIG:
      if (!parseConfigMessage(payload, length)) {
        sendError(ERROR_BAD_PAYLOAD, 0x02);
        return;
      }
      // Отправляем подтверждение конфигурации
      {
        uint8_t responsePayload[1] = {payload[0]}; // launcherId
        sendFrame(MESSAGE_CONFIG, responsePayload, 1);
        // Отладочные сообщения убраны - они смешиваются с протокольными кадрами
      }
      break;

    case MESSAGE_TEL_REQ:
    case MESSAGE_FIRE_REQ: {
      BridgeRequest request;
      if (!parseRequestFields(payload, length, request)) {
        uint8_t launcherId = (length > 0) ? payload[0] : 0;
        if (launcherId < MAX_LAUNCHERS && !launcherConfigs[launcherId].configured) {
          sendError(ERROR_NOT_CONFIGURED, launcherId);
        } else {
          sendError(ERROR_BAD_PAYLOAD, 0x02);
        }
        return;
      }
      request.type = type;
      
      LauncherConfig &config = launcherConfigs[request.launcherId];
      if (type == MESSAGE_FIRE_REQ && request.channelMaskLen != config.bankDepth) {
        sendError(ERROR_BAD_PAYLOAD, 0x03);
        return;
      }
      handleBridgeRequest(request);
      break;
    }

    default:
      sendError(ERROR_UNSUPPORTED, static_cast<uint8_t>(type));
      break;
  }
}

bool configureRadioForRequest(const BridgeRequest &req) {
  LauncherConfig &config = launcherConfigs[req.launcherId];
  if (!config.configured) {
    return false;
  }
  
  // Устанавливаем канал RF24, если он отличается от текущего
  static uint8_t currentChannel = 255; // Начальное значение, которое гарантированно отличается
  if (config.rfChannel != currentChannel) {
    radio.setChannel(config.rfChannel);
    currentChannel = config.rfChannel;
  }
  
  radio.stopListening();
  radio.openWritingPipe(config.txAddress);
  radio.openReadingPipe(1, config.rxAddress);
  // Убраны лишние flush - они выполняются автоматически при необходимости
  radio.startListening();
  return true;
}

bool transmitRequest(const BridgeRequest &req) {
  LauncherConfig &config = launcherConfigs[req.launcherId];
  if (!config.configured) {
    return false;
  }

  uint8_t payloadSize = config.bankDepth + 1;
  uint8_t transmitBuffer[MAX_BANK_DEPTH + 1];

  uint8_t serviceByte = 0;
  if (req.type == MESSAGE_FIRE_REQ) {
    serviceByte |= 0x01;
  }
  transmitBuffer[0] = serviceByte;

  // Оптимизация: используем memcpy для заполнения буфера
  if (req.channelMaskLen > 0) {
    memcpy(transmitBuffer + 1, req.channelMask, req.channelMaskLen);
  }
  if (req.channelMaskLen < config.bankDepth) {
    memset(transmitBuffer + 1 + req.channelMaskLen, 0, config.bankDepth - req.channelMaskLen);
  }

  radio.stopListening();
  bool keySent = radio.write(config.cryptKey1, KEY_SIZE);
  bool payloadSent = false;
  if (keySent) {
    // Небольшая задержка между отправкой ключа и payload для стабильности
    delayMicroseconds(100);
    payloadSent = radio.write(transmitBuffer, payloadSize);
  }
  // Небольшая задержка перед переходом в режим приема, чтобы пакеты успели отправиться
  delayMicroseconds(200);
  radio.startListening();

  if (!keySent || !payloadSent) {
    radio.flush_tx();
    return false;
  }

  return true;
}

void handleBridgeRequest(const BridgeRequest &req) {
  LauncherConfig &config = launcherConfigs[req.launcherId];
  if (!config.configured) {
    sendError(ERROR_NOT_CONFIGURED, req.launcherId);
    return;
  }

  // Отладочные сообщения убраны из критического пути для ускорения

  if (!configureRadioForRequest(req)) {
    sendError(ERROR_NOT_CONFIGURED, req.launcherId);
    return;
  }

  uint8_t responseChannels[MAX_BANK_DEPTH];
  memset(responseChannels, 0, MAX_BANK_DEPTH);
  uint8_t statusFlags = 0;

  bool success = false;
  unsigned long startedAt = millis();

  for (uint8_t attempt = 0; attempt < MAX_RETRIES && !success; attempt++) {
    if (transmitRequest(req) && awaitLauncherResponse(req, statusFlags, responseChannels)) {
      success = true;
      break;
    }
    // Минимальная задержка только между попытками, не после успешной
    if (!success && attempt < MAX_RETRIES - 1) {
      delay(RETRY_PAUSE_MS);
    }
  }

  // Отладочные сообщения убраны из критического пути

  if (success) {
    sendTelemetryResponse(req, true, statusFlags, responseChannels);
  } else {
    uint8_t emptyChannels[MAX_BANK_DEPTH];
    memset(emptyChannels, 0, MAX_BANK_DEPTH);
    sendTelemetryResponse(req, false, statusFlags, emptyChannels);
  }
}

bool awaitLauncherResponse(const BridgeRequest &req, uint8_t &statusFlags, uint8_t *channels) {
  LauncherConfig &config = launcherConfigs[req.launcherId];
  unsigned long waitStarted = millis();
  unsigned long timeoutAt = waitStarted + REQUEST_TIMEOUT_MS;

  // Оптимизация: более эффективный цикл ожидания
  while (millis() < timeoutAt) {
    if (radio.available()) {
      uint8_t receivedKey[KEY_SIZE];
      radio.read(receivedKey, KEY_SIZE);

      // Оптимизация: быстрая проверка ключа через memcmp
      if (memcmp(receivedKey, config.cryptKey1, KEY_SIZE) == 0) {
        // Ключ верный, теперь ждем второй пакет с payload
        unsigned long payloadWaitStart = millis();
        unsigned long payloadTimeout = payloadWaitStart + 15; // Таймаут для второго пакета (пускалка отвечает быстро)
        
        while (millis() < payloadTimeout) {
          if (radio.available()) {
            uint8_t receivedPayload[MAX_BANK_DEPTH + 1];
            radio.read(receivedPayload, config.bankDepth + 1);
            
            statusFlags = receivedPayload[0];
            memcpy(channels, receivedPayload + 1, config.bankDepth);
            radio.flush_rx();
            return true;
          }
          delayMicroseconds(50);
        }
        
        // Ключ верный, но payload не пришел - очищаем и продолжаем
        radio.flush_rx();
      } else {
        // Неверный ключ - очищаем буфер и продолжаем ожидание
        radio.flush_rx();
      }
    }
    // Небольшая задержка для снижения нагрузки на CPU, но минимальная
    delayMicroseconds(100);
  }

  radio.flush_rx();
  return false;
}

void sendTelemetryResponse(const BridgeRequest &req,
                           bool connectionOk,
                           uint8_t statusFlags,
                           const uint8_t *channels) {
  LauncherConfig &config = launcherConfigs[req.launcherId];
  if (!config.configured) {
    return;
  }

  uint8_t payloadSize = 1 + 4 + 1 + 1 + config.bankDepth + (KEY_SIZE * 2);
  uint8_t payload[1 + 4 + 1 + 1 + MAX_BANK_DEPTH + KEY_SIZE * 2];

  uint16_t offset = 0;
  payload[offset++] = req.launcherId;

  uint32_t timestamp = millis();
  payload[offset++] = static_cast<uint8_t>(timestamp & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 8) & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 16) & 0xFF);
  payload[offset++] = static_cast<uint8_t>((timestamp >> 24) & 0xFF);

  payload[offset++] = statusFlags;
  payload[offset++] = connectionOk ? 1 : 0;

  // Оптимизация: используем memcpy вместо цикла
  memcpy(payload + offset, channels, config.bankDepth);
  offset += config.bankDepth;

  memcpy(payload + offset, config.cryptKey1, KEY_SIZE);
  offset += KEY_SIZE;
  memcpy(payload + offset, config.cryptKey2, KEY_SIZE);
  offset += KEY_SIZE;

  sendFrame(MESSAGE_TEL_RESP, payload, payloadSize);
}

void setup() {
  Serial.begin(115200);
  Serial.println(F("[BOOT] USB bridge ready"));

  // Инициализация конфигураций пускалок
  for (uint8_t i = 0; i < MAX_LAUNCHERS; i++) {
    launcherConfigs[i].configured = false;
    launcherConfigs[i].bankDepth = 0;
  }

  radio.begin();
  radio.setPALevel(RF24_PA_MIN);
  radio.setDataRate(RF24_250KBPS);
  radio.setRetries(5, 15);
  radio.stopListening();
  radio.startListening();
}

void loop() {
  while (Serial.available() > 0) {
    uint8_t byte = static_cast<uint8_t>(Serial.read());
    processByte(byte);
  }
}


