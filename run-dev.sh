#!/bin/bash

# Скрипт запуска в режиме разработки
# Запускает Spring Boot и фронтенд dev-сервер параллельно

set -e

echo "========================================="
echo "Запуск FW Control App (режим разработки)"
echo "========================================="

# Проверка наличия Java
if ! command -v java &> /dev/null; then
    echo "Ошибка: Java не найдена. Установите Java 17 или выше."
    exit 1
fi

# Проверка наличия Node.js
if ! command -v node &> /dev/null; then
    echo "Ошибка: Node.js не найден. Установите Node.js для запуска фронтенда."
    exit 1
fi

# Проверка наличия Maven
if ! command -v mvn &> /dev/null; then
    echo "Ошибка: Maven не найден."
    exit 1
fi

echo ""
echo "Сборка backend..."
mvn clean package -DskipTests -q

echo ""
echo "Запуск backend на порту 8080..."
java -jar target/fw-control-app-0.0.1-SNAPSHOT.jar &
BACKEND_PID=$!

# Ждем запуска backend
sleep 5

# Открываем браузеры
echo "Открываю браузеры..."
if command -v xdg-open &> /dev/null; then
    xdg-open http://localhost:8080  # Linux
    sleep 1
    xdg-open http://localhost:5173
elif command -v open &> /dev/null; then
    open http://localhost:8080      # macOS
    sleep 1
    open http://localhost:5173
else
    echo "Не удалось открыть браузер автоматически. Откройте вручную:"
    echo "  Backend:  http://localhost:8080"
    echo "  Frontend: http://localhost:5173"
fi

echo "Запуск фронтенд dev-сервера на порту 5173..."
cd src/main/resources/static

# Установка зависимостей если нужно
if [ ! -d "node_modules" ]; then
    echo "Установка зависимостей фронтенда..."
    npm install
fi

echo ""
echo "========================================="
echo "Сервисы запущены:"
echo "  Backend:  http://localhost:8080"
echo "  Frontend: http://localhost:5173"
echo "========================================="
echo ""
echo "Для остановки нажмите Ctrl+C"
echo ""

# Запуск фронтенда (блокирующий)
npm run dev

# Остановка backend при выходе
trap "kill $BACKEND_PID 2>/dev/null" EXIT

