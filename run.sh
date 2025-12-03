#!/bin/bash

# Скрипт запуска проекта
# Запускает Spring Boot приложение

set -e

echo "========================================="
echo "Запуск FW Control App"
echo "========================================="

# Проверка наличия Java
if ! command -v java &> /dev/null; then
    echo "Ошибка: Java не найдена. Установите Java 17 или выше."
    exit 1
fi

JAVA_VERSION=$(java -version 2>&1 | head -n 1)
echo "Найдена Java: $JAVA_VERSION"

# Проверка наличия JAR файла
JAR_FILE="target/fw-control-app-0.0.1-SNAPSHOT.jar"

if [ ! -f "$JAR_FILE" ]; then
    echo ""
    echo "JAR файл не найден. Запускаю сборку..."
    echo ""
    ./build.sh
fi

echo ""
echo "========================================="
echo "Запуск приложения..."
echo "========================================="
echo ""
echo "Приложение будет доступно по адресу:"
echo "  http://localhost:8080"
echo ""
echo "Для остановки нажмите Ctrl+C"
echo ""

# Запуск Java в фоновом режиме
java -jar "$JAR_FILE" &
JAVA_PID=$!

# Ждем запуска приложения
echo "Ожидание запуска приложения..."
sleep 8

# Открываем браузер
echo "Открываю браузер..."
if command -v xdg-open &> /dev/null; then
    xdg-open http://localhost:8080  # Linux
elif command -v open &> /dev/null; then
    open http://localhost:8080      # macOS
else
    echo "Не удалось открыть браузер автоматически. Откройте http://localhost:8080 вручную."
fi

# Ждем завершения процесса
wait $JAVA_PID

