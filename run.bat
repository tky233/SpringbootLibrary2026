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

rem ============================================================
rem 作业四：大模型密钥（不配置也能运行，会自动使用本地语义引擎）
rem 把下面一行前面的 rem 去掉，填入自己的密钥后即可启用大模型
rem set LIBRARY_AI_API_KEY=sk-xxxxxxxxxxxxxxxx
rem ============================================================

if "%LIBRARY_AI_API_KEY%"=="" (
    echo [提示] 未设置 LIBRARY_AI_API_KEY，AI 功能将使用本地语义引擎
) else (
    echo [提示] 已设置 LIBRARY_AI_API_KEY，AI 功能将调用大模型
)
echo.

java -Dfile.encoding=UTF-8 -jar "target\SpringbootLibrary2026.jar"
endlocal