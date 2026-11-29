@echo off
title TeqGastos - Lanzador de Microservicios Spring Boot (TEQMED SPA)
echo ========================================================================
echo   TEQGASTOS - INICIANDO ARQUITECTURA DE MICROSERVICIOS SPRING BOOT 3
echo ========================================================================
cd /d "%~dp0"

if exist "%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe" (
    set "JAVA_HOME=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2"
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)
if exist "C:\apache-maven-3.9.16\bin\mvn.cmd" (
    set "PATH=C:\apache-maven-3.9.16\bin;%PATH%"
)

echo [1/2] Compilando los 5 modulos Maven (skipTests para arranque rapido)...
call mvn clean package -DskipTests
if errorlevel 1 (
    echo ERROR al compilar los microservicios. Revise JDK 17 y Maven.
    pause
    exit /b 1
)

echo [2/2] Levantando los 4 microservicios + API Gateway (:8080)...
start "TeqGastos Auth (:8081)" cmd /k "java -jar auth-service\target\auth-service-1.0.0.jar"
start "TeqGastos Rendiciones (:8082)" cmd /k "java -jar rendiciones-service\target\rendiciones-service-1.0.0.jar"
start "TeqGastos TeqRuta (:8083)" cmd /k "java -jar teqruta-service\target\teqruta-service-1.0.0.jar"
start "TeqGastos Finanzas ERP (:8084)" cmd /k "java -jar finanzas-erp-service\target\finanzas-erp-service-1.0.0.jar"
timeout /t 3 /nobreak >nul
start "TeqGastos API Gateway (:8080)" cmd /k "java -jar api-gateway\target\api-gateway-1.0.0.jar"

echo.
echo Microservicios activos:
echo   - API Gateway Unificado : http://localhost:8080/api/v1/health
echo   - Emulador Android URL  : http://10.0.2.2:8080/api/v1/
echo   - Auth Service + H2     : http://localhost:8081/h2-console
echo   - Rendiciones + H2      : http://localhost:8082/h2-console
echo   - TeqRuta + H2          : http://localhost:8083/h2-console
echo   - Finanzas ERP + H2     : http://localhost:8084/h2-console
echo ========================================================================
pause
