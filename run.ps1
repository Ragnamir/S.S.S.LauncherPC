# PowerShell скрипт запуска проекта для Windows
# Устанавливает UTF-8 кодировку и запускает Spring Boot приложение

# Установка кодировки UTF-8 для консоли PowerShell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8
$PSDefaultParameterValues['*:Encoding'] = 'utf8'

Write-Host "=========================================" -ForegroundColor Cyan
Write-Host "Запуск FW Control App" -ForegroundColor Cyan
Write-Host "=========================================" -ForegroundColor Cyan
Write-Host ""

# Проверка наличия Java
try {
    $javaVersion = java -version 2>&1 | Select-String "version"
    Write-Host "Найдена Java: $javaVersion" -ForegroundColor Green
} catch {
    Write-Host "Ошибка: Java не найдена. Установите Java 17 или выше." -ForegroundColor Red
    Read-Host "Нажмите Enter для выхода"
    exit 1
}

Write-Host ""

# Проверка наличия JAR файла
$jarFile = "target\fw-control-app-0.0.1-SNAPSHOT.jar"

if (-not (Test-Path $jarFile)) {
    Write-Host "JAR файл не найден. Запускаю сборку..." -ForegroundColor Yellow
    Write-Host ""
    if (Test-Path "build.bat") {
        & .\build.bat
        if ($LASTEXITCODE -ne 0) {
            Write-Host "Ошибка при сборке проекта." -ForegroundColor Red
            Read-Host "Нажмите Enter для выхода"
            exit 1
        }
    } else {
        Write-Host "Файл build.bat не найден. Запускаю Maven напрямую..." -ForegroundColor Yellow
        mvn clean package -DskipTests
        if ($LASTEXITCODE -ne 0) {
            Write-Host "Ошибка при сборке проекта." -ForegroundColor Red
            Read-Host "Нажмите Enter для выхода"
            exit 1
        }
    }
}

Write-Host "=========================================" -ForegroundColor Cyan
Write-Host "Запуск приложения..." -ForegroundColor Cyan
Write-Host "=========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Приложение будет доступно по адресу:" -ForegroundColor Green
Write-Host "  http://localhost:8080" -ForegroundColor Green
Write-Host ""
Write-Host "Для остановки нажмите Ctrl+C" -ForegroundColor Yellow
Write-Host ""

# Запуск Java в фоновом процессе
$env:JAVA_OPTS = "-Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU"
$javaProcess = Start-Process -FilePath "java" -ArgumentList "-Dfile.encoding=UTF-8","-Dconsole.encoding=UTF-8","-Duser.language=ru","-Duser.country=RU","-jar","$jarFile" -PassThru -NoNewWindow

# Ждем запуска приложения
Write-Host "Ожидание запуска приложения..." -ForegroundColor Yellow
Start-Sleep -Seconds 8

# Открываем браузер
Write-Host "Открываю браузер..." -ForegroundColor Green
Start-Process "http://localhost:8080"

# Ждем завершения процесса
Wait-Process -Id $javaProcess.Id

Read-Host "`nНажмите Enter для выхода"

