@echo off
REM Скрипт запуска проекта для Windows
REM Запускает Spring Boot приложение

REM Установка кодировки UTF-8 для консоли Windows
REM Важно: эта команда должна быть выполнена до любых операций вывода
chcp 65001 >nul 2>&1

REM Установка переменных окружения для Java
set JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU
set JAVA_OPTS=-Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU

echo =========================================
echo Запуск FW Control App
echo =========================================
echo.

REM Проверка наличия Java
where java >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Ошибка: Java не найдена. Установите Java 17 или выше.
    pause
    exit /b 1
)

for /f "tokens=*" %%i in ('java -version 2^>^&1 ^| findstr /C:"version"') do set JAVA_VERSION=%%i
echo Найдена Java: %JAVA_VERSION%
echo.

REM Проверка наличия JAR файла
set JAR_FILE=target\fw-control-app-0.0.1-SNAPSHOT.jar

if not exist "%JAR_FILE%" (
    echo JAR файл не найден. Запускаю сборку...
    echo.
    call build.bat
    if %ERRORLEVEL% NEQ 0 (
        echo Ошибка при сборке проекта.
        pause
        exit /b 1
    )
)

echo =========================================
echo Запуск приложения...
echo =========================================
echo.
echo Приложение будет доступно по адресу:
echo   http://localhost:8080
echo.
echo Для остановки нажмите Ctrl+C
echo.

REM Запуск команды открытия браузера с задержкой в фоне
start /B cmd /c "timeout /t 8 /nobreak >nul && start http://localhost:8080"

REM Запуск Java с настройками UTF-8 (блокирующий режим)
java -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU -jar "%JAR_FILE%"

pause

