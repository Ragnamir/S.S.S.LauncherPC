# FW Control App

Система управления пусковыми блоками с поддержкой трех ролей: инженер, художник, пиротехник.

## Требования

- Java 17 или выше
- Maven 3.6+
- Node.js 18+ и npm (для сборки фронтенда)

## Быстрый старт

### Сборка проекта

**Windows:**
```cmd
build.bat
```

**Linux/Mac:**
```bash
chmod +x build.sh
./build.sh
```

Или через Maven (автоматически соберет фронтенд):
```bash
mvn clean package
```

### Запуск проекта

**Windows:**
```cmd
run.bat
```

**Linux/Mac:**
```bash
chmod +x run.sh
./run.sh
```

Приложение будет доступно по адресу: http://localhost:8080

### Режим разработки

Для разработки с hot-reload фронтенда:

**Windows:**
```cmd
run-dev.bat
```

**Linux/Mac:**
```bash
chmod +x run-dev.sh
./run-dev.sh
```

В режиме разработки:
- Backend: http://localhost:8080
- Frontend dev-сервер: http://localhost:5173

## Структура проекта

```
.
├── Arduino/              # Прошивки для Arduino
├── src/
│   ├── main/
│   │   ├── java/         # Backend (Spring Boot)
│   │   └── resources/
│   │       ├── static/   # Frontend (React)
│   │       └── application.yml
│   └── test/             # Тесты
├── docs/                 # Документация
├── build.sh / build.bat  # Скрипты сборки
├── run.sh / run.bat      # Скрипты запуска
└── pom.xml               # Maven конфигурация
```

## Настройка

Основные настройки находятся в `src/main/resources/application.yml`:

- База данных: H2 (файловая, в `./data/fwcontrol/db`)
- Serial порт: настройка в `serial.port.*`
- Порт приложения: 8080 (по умолчанию)

### Настройка кодировки UTF-8 (Windows)

Для правильного отображения русских символов в консоли Windows:

1. **Использование bat-файлов** (рекомендуется):
   - Скрипты `run.bat` и `run-dev.bat` автоматически настраивают UTF-8
   - Они устанавливают кодовую страницу 65001 и JVM параметры для UTF-8

2. **Использование PowerShell** (альтернативный способ):
   ```powershell
   .\run.ps1
   ```
   PowerShell лучше поддерживает UTF-8 по умолчанию

3. **Ручная настройка консоли** (если проблема сохраняется):
   - Откройте консоль Windows (CMD)
   - Выполните: `chcp 65001`
   - Настройте шрифт консоли на поддерживающий UTF-8 (например, Consolas или Lucida Console):
     - Правый клик на заголовке окна → Свойства → Шрифт → выберите Consolas или Lucida Console
   - Запустите приложение с параметрами:
     ```cmd
     java -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU -jar target\fw-control-app-0.0.1-SNAPSHOT.jar
     ```

## Документация

- Общая документация: `docs/project_overview.md`
- Задачи: `docs/tasks/*/README.md`
- Frontend: `src/main/resources/static/README.md`

## Разработка

### Backend

```bash
mvn spring-boot:run
```

### Frontend

```bash
cd src/main/resources/static
npm install
npm run dev
```

## Сборка для production

1. Соберите проект: `./build.sh` или `mvn clean package`
2. Запустите JAR: `java -jar target/fw-control-app-0.0.1-SNAPSHOT.jar`

Фронтенд автоматически включается в JAR файл и раздается через Spring Boot.

## Лицензия

Проект для внутреннего использования.

