#!/bin/bash

# Скрипт сборки проекта
# Собирает фронтенд и backend

set -e

echo "========================================="
echo "Сборка проекта FW Control App"
echo "========================================="

# Цвета для вывода
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Проверка наличия Node.js
if ! command -v node &> /dev/null; then
    echo -e "${YELLOW}Node.js не найден в PATH, но Maven установит его автоматически при сборке.${NC}"
    FRONTEND_BUILD=false
else
    NODE_VERSION=$(node --version)
    echo -e "${GREEN}Найден Node.js: $NODE_VERSION${NC}"
    FRONTEND_BUILD=true
fi

# Проверка наличия Maven
if ! command -v mvn &> /dev/null; then
    echo -e "${YELLOW}Ошибка: Maven не найден. Установите Maven для сборки backend.${NC}"
    exit 1
fi

MAVEN_VERSION=$(mvn --version | head -n 1)
echo -e "${GREEN}Найден Maven: $MAVEN_VERSION${NC}"

# Сборка фронтенда
if [ "$FRONTEND_BUILD" = true ]; then
    echo ""
    echo "========================================="
    echo "Сборка фронтенда..."
    echo "========================================="
    
    cd src/main/resources/static
    
    if [ ! -d "node_modules" ]; then
        echo "Установка зависимостей фронтенда..."
        npm install
    fi
    
    echo "Сборка фронтенда..."
    npm run build
    
    cd ../../../../..
    echo -e "${GREEN}Фронтенд собран успешно${NC}"
fi

# Сборка backend
echo ""
echo "========================================="
echo "Сборка backend..."
echo "========================================="

# Пытаемся очистить target, игнорируя ошибки
mvn clean -Dmaven.clean.failOnError=false 2>/dev/null || true

# Собираем проект
if ! mvn package -DskipTests; then
    echo ""
    echo "Ошибка при сборке backend!"
    exit 1
fi

if [ -f "target/fw-control-app-0.0.1-SNAPSHOT.jar" ]; then
    echo ""
    echo -e "${GREEN}=========================================${NC}"
    echo -e "${GREEN}Сборка завершена успешно!${NC}"
    echo -e "${GREEN}=========================================${NC}"
    echo ""
    echo "JAR файл находится в: target/fw-control-app-0.0.1-SNAPSHOT.jar"
    echo ""
    echo "Для запуска используйте: ./run.sh"
    echo "или: java -jar target/fw-control-app-0.0.1-SNAPSHOT.jar"
else
    echo ""
    echo "========================================="
    echo "ОШИБКА: JAR файл не создан!"
    echo "========================================="
    echo ""
    echo "Проверьте ошибки выше и исправьте их."
    exit 1
fi

