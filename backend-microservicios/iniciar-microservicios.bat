@echo off
setlocal enabledelayedexpansion
title TeqGastos - Lanzador de Microservicios Spring Boot (TEQMED SPA)
echo ========================================================================
echo   TEQGASTOS - INICIANDO ARQUITECTURA DE MICROSERVICIOS SPRING BOOT 3
echo ========================================================================
cd /d "%~dp0"

set "NO_PAUSE=0"
set "DO_REBUILD=0"
for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" set "NO_PAUSE=1"
    if /i "%%~A"=="--rebuild" set "DO_REBUILD=1"
)

if exist "%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe" (
    set "JAVA_HOME=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2"
    set "PATH=!JAVA_HOME!\bin;%PATH%"
) else if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
    set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
    set "PATH=!JAVA_HOME!\bin;%PATH%"
)

set "MVN_CMD="
if exist "%~dp0mvnw.cmd" (
    set "MVN_CMD=%~dp0mvnw.cmd"
) else (
    where mvn >nul 2>nul
    if !errorlevel!==0 set "MVN_CMD=mvn"
)

set "JARS_LISTOS=1"
for %%J in (
    "auth-service\target\auth-service-1.0.0.jar"
    "rendiciones-service\target\rendiciones-service-1.0.0.jar"
    "teqruta-service\target\teqruta-service-1.0.0.jar"
    "finanzas-erp-service\target\finanzas-erp-service-1.0.0.jar"
    "api-gateway\target\api-gateway-1.0.0.jar"
) do (
    if not exist %%J set "JARS_LISTOS=0"
)

if "!DO_REBUILD!"=="1" (
    echo Deteniendo instancias Java previas en puertos 8080-8084 antes de recompilar...
    powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080,8081,8082,8083,8084 -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object { Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue }"
    timeout /t 2 /nobreak >nul
)

if not "!MVN_CMD!"=="" (
    if "!DO_REBUILD!"=="1" (
        echo [1/2] Recompilando los 5 modulos con Maven Wrapper ^(--rebuild^)...
        call "!MVN_CMD!" clean package -DskipTests
        if errorlevel 1 (
            echo ERROR al compilar los microservicios. Revise JDK 17.
            if "!NO_PAUSE!"=="0" pause
            exit /b 1
        )
    ) else if "!JARS_LISTOS!"=="0" (
        echo [1/2] Compilando los 5 modulos con Maven Wrapper ^(faltan JARs^)...
        call "!MVN_CMD!" clean package -DskipTests
        if errorlevel 1 (
            echo ERROR al compilar los microservicios. Revise JDK 17.
            if "!NO_PAUSE!"=="0" pause
            exit /b 1
        )
    ) else (
        echo [1/2] Los 5 JARs ya estan compilados. Saltando build ^(usa --rebuild para recompilar^).
    )
) else (
    if "!JARS_LISTOS!"=="1" (
        echo [1/2] Usando los 5 JARs precompilados...
    ) else (
        echo ERROR: No se encontro mvnw.cmd ni JARs en target\.
        if "!NO_PAUSE!"=="0" pause
        exit /b 1
    )
)

echo [2/2] Verificando disponibilidad de puertos 8080-8084...
powershell -NoProfile -Command "$busy = Get-NetTCPConnection -LocalPort 8080,8081,8082,8083,8084 -State Listen -ErrorAction SilentlyContinue | Sort-Object LocalPort; if ($busy) { Write-Host '[AVISO] Hay puertos ya ocupados (comun en PCs de laboratorio con Oracle/Tomcat en 8080/8081):' -ForegroundColor Yellow; foreach ($b in $busy) { $p = Get-Process -Id $b.OwningProcess -ErrorAction SilentlyContinue; Write-Host ('  - Puerto ' + $b.LocalPort + ' ocupado por ' + ($p.ProcessName) + ' (PID ' + $b.OwningProcess + ')') -ForegroundColor Yellow } }"
echo Levantando los 4 microservicios + API Gateway ^(:8080^)...
start "TeqGastos Auth (:8081)" cmd /k java -jar auth-service\target\auth-service-1.0.0.jar
start "TeqGastos Rendiciones + Catalogos (:8082)" cmd /k java -jar rendiciones-service\target\rendiciones-service-1.0.0.jar
start "TeqGastos TeqRuta (:8083)" cmd /k java -jar teqruta-service\target\teqruta-service-1.0.0.jar
start "TeqGastos Finanzas ERP (:8084)" cmd /k java -jar finanzas-erp-service\target\finanzas-erp-service-1.0.0.jar
ping -n 4 127.0.0.1 >nul
start "TeqGastos API Gateway (:8080)" cmd /k java -jar api-gateway\target\api-gateway-1.0.0.jar

echo.
echo Microservicios iniciados:
echo   - API Gateway Unificado : http://localhost:8080/api/v1/health
echo   - Catalogos ComboBox API: http://localhost:8080/api/v1/catalogos
echo   - Emulador Android URL  : http://10.0.2.2:8080/api/v1/
echo   - Auth Service + H2     : http://localhost:8081/h2-console
echo   - Rendiciones + H2      : http://localhost:8082/h2-console
echo   - TeqRuta + H2          : http://localhost:8083/h2-console
echo   - Finanzas ERP + H2     : http://localhost:8084/h2-console
echo ========================================================================
echo Para exponer por HTTPS con ngrok ejecuta: iniciar-con-ngrok.bat
if "!NO_PAUSE!"=="0" pause
