@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

if not exist "target\SpringbootLibrary2026.jar" (
    echo [ERROR] 未找到 target\SpringbootLibrary2026.jar
    echo 请先执行：mvn clean package -DskipTests
    pause
    exit /b 1
)

echo 启动 SpringbootLibrary2026 ...
echo 前端页面：http://localhost:8080/app/index.html
echo 局域网访问：http://本机IP:8080/app/index.html
echo.

java -Dfile.encoding=UTF-8 -jar "target\SpringbootLibrary2026.jar"
endlocal