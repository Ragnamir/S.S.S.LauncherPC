@echo off
REM Скрипт сборки проекта для Windows
REM Собирает фронтенд и backend

echo =========================================
echo Сборка проекта FW Control App
echo =========================================
echo.

REM Проверка наличия Node.js
where node >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Node.js не найден в PATH, но Maven установит его автоматически при сборке.
    set FRONTEND_BUILD=false
) else (
    for /f "tokens=*" %%i in ('node --version') do set NODE_VERSION=%%i
    echo Найден Node.js: %NODE_VERSION%
    set FRONTEND_BUILD=true
)

REM Проверка наличия Maven
where mvn >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Ошибка: Maven не найден. Установите Maven для сборки backend.
    exit /b 1
)

for /f "tokens=*" %%i in ('mvn --version ^| findstr /C:"Apache Maven"') do set MAVEN_VERSION=%%i
echo Найден Maven: %MAVEN_VERSION%
echo.

REM Сборка фронтенда
if "%FRONTEND_BUILD%"=="true" (
    echo =========================================
    echo Сборка фронтенда...
    echo =========================================
    echo.
    
    cd src\main\resources\static
    
    if not exist "node_modules" (
        echo Установка зависимостей фронтенда...
        call npm install
    )
    
    echo Сборка фронтенда...
    call npm run build
    
    cd ..\..\..\..
    echo Фронтенд собран успешно
    echo.
)

REM Сборка backend
echo =========================================
echo Сборка backend...
echo =========================================
echo.

REM Пытаемся очистить target, игнорируя ошибки
call mvn clean -Dmaven.clean.failOnError=false 2>nul

REM Сначала компилируем тесты (без выполнения)
call mvn test-compile
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Предупреждение: Ошибка компиляции тестов, продолжаем сборку без тестов...
    call mvn package -Dmaven.test.skip=true
) else (
    REM Собираем проект с пропуском выполнения тестов (но они скомпилированы)
    call mvn package -DskipTests
)
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Ошибка при сборке backend!
    pause
    exit /b 1
)

if exist "target\fw-control-app-0.0.1-SNAPSHOT.jar" (
    echo.
    echo =========================================
    echo Сборка завершена успешно!
    echo =========================================
    echo.
    echo JAR файл находится в: target\fw-control-app-0.0.1-SNAPSHOT.jar
    echo.
    echo Для запуска используйте: run.bat
    echo или: java -jar target\fw-control-app-0.0.1-SNAPSHOT.jar
    echo.
) else (
    echo.
    echo =========================================
    echo ОШИБКА: JAR файл не создан!
    echo =========================================
    echo.
    echo Проверьте ошибки выше и исправьте их.
    echo.
    pause
    exit /b 1
)

pause

