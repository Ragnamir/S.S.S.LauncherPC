# Инструкция по сборке и запуску

## Скрипты сборки и запуска

Проект включает скрипты для автоматизации сборки и запуска:

### Windows

- `build.bat` - сборка проекта (фронтенд + backend)
- `run.bat` - запуск собранного приложения
- `run-dev.bat` - запуск в режиме разработки (backend + frontend dev-сервер)

### Linux/Mac

- `build.sh` - сборка проекта (фронтенд + backend)
- `run.sh` - запуск собранного приложения
- `run-dev.sh` - запуск в режиме разработки (backend + frontend dev-сервер)

Перед использованием на Linux/Mac сделайте скрипты исполняемыми:
```bash
chmod +x build.sh run.sh run-dev.sh
```

## Сборка проекта

### Автоматическая сборка (рекомендуется)

**Windows:**
```cmd
build.bat
```

**Linux/Mac:**
```bash
./build.sh
```

Скрипт:
1. Проверяет наличие Node.js и Maven
2. Устанавливает зависимости фронтенда (если нужно)
3. Собирает фронтенд (`npm run build`)
4. Собирает backend (`mvn clean package`)

### Сборка через Maven

Maven автоматически соберет фронтенд при сборке проекта (благодаря `frontend-maven-plugin`):

```bash
mvn clean package
```

Это установит Node.js, npm, зависимости и соберет фронтенд автоматически.

### Ручная сборка

Если нужно собрать компоненты отдельно:

**Фронтенд:**
```bash
cd src/main/resources/static
npm install
npm run build
```

**Backend:**
```bash
mvn clean package
```

## Запуск проекта

### Production режим

После сборки запустите JAR файл:

**Windows:**
```cmd
run.bat
```

**Linux/Mac:**
```bash
./run.sh
```

Или напрямую:
```bash
java -jar target/fw-control-app-0.0.1-SNAPSHOT.jar
```

Приложение будет доступно по адресу: **http://localhost:8080**

### Режим разработки

Для разработки с hot-reload фронтенда:

**Windows:**
```cmd
run-dev.bat
```

**Linux/Mac:**
```bash
./run-dev.sh
```

В этом режиме:
- Backend запускается на порту **8080**
- Frontend dev-сервер (Vite) на порту **5173**
- Изменения в коде фронтенда применяются автоматически

**Важно:** В режиме разработки используйте фронтенд через Vite dev-сервер (http://localhost:5173), так как он имеет hot-reload.

## Структура сборки

После сборки:

```
target/
├── fw-control-app-0.0.1-SNAPSHOT.jar  # Готовый JAR
└── classes/
    └── static/
        └── dist/                       # Собранный фронтенд
            ├── index.html
            └── assets/
                ├── index-*.js
                └── index-*.css
```

Фронтенд автоматически включается в JAR файл и раздается через Spring Boot.

## Устранение проблем

### Node.js не найден

Если при сборке через Maven возникает ошибка "Node.js not found":
- Установите Node.js 18+ вручную
- Или используйте скрипты `build.sh`/`build.bat`, которые проверяют наличие Node.js

### Фронтенд не отображается

1. Убедитесь, что фронтенд собран: проверьте наличие `src/main/resources/static/dist/index.html`
2. Если файла нет, запустите сборку фронтенда вручную:
   ```bash
   cd src/main/resources/static
   npm run build
   ```
3. Пересоберите backend: `mvn clean package`

### Порт занят

Если порт 8080 занят, измените его в `src/main/resources/application.yml`:
```yaml
server:
  port: 8081
```

## Переменные окружения

Можно настроить через переменные окружения:

- `SPRING_PROFILES_ACTIVE` - профиль Spring (например, `dev`, `prod`)
- `SERIAL_PORT_NAME` - имя COM-порта для Arduino (например, `COM5`)

Пример:
```bash
export SERIAL_PORT_NAME=COM5
./run.sh
```






