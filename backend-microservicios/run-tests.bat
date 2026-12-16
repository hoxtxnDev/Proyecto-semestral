@echo off
setlocal
title TeqGastos - Suite de Pruebas Spring Boot
cd /d "%~dp0"

if exist "%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe" (
    set "JAVA_HOME=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2"
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)

echo ========================================================================
echo   TEQGASTOS - PRUEBAS AUTOMATIZADAS DE MICROSERVICIOS SPRING BOOT
echo ========================================================================
call "%~dp0mvnw.cmd" test --no-transfer-progress
echo.
if errorlevel 1 (
    echo [ERROR] Revisa el detalle de la ejecucion.
    pause
    exit /b 1
)
echo [OK] Todas las pruebas de los 5 modulos Spring Boot finalizaron correctamente.
pause
