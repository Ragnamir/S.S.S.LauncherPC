REM Запуск команды открытия браузера с задержкой в фоне
start /B cmd /c "timeout /t 8 /nobreak >nul && start http://localhost:8080"

REM Запуск Java с настройками UTF-8 (блокирующий режим)
java -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU -jar target\fw-control-app-0.0.1-SNAPSHOT.jar

pause

