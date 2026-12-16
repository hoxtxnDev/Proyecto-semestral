@echo off
setlocal enabledelayedexpansion
title TeqGastos - Microservicios + Tunel ngrok (TEQMED SPA)
cd /d "%~dp0"

echo ========================================================================
echo   TEQGASTOS - MICROSERVICIOS SPRING BOOT + TUNEL HTTPS NGROK
echo ========================================================================

where ngrok >nul 2>nul
if errorlevel 1 (
    echo ERROR: ngrok no esta instalado o no esta en PATH.
    echo Instala con: winget install ngrok.ngrok
    pause
    exit /b 1
)

ngrok config check >nul 2>nul
if errorlevel 1 (
    echo.
    echo [!] ngrok aun no tiene tu Authtoken configurado.
    echo     1. Abre https://dashboard.ngrok.com/get-started/your-authtoken
    echo     2. Copia tu token y pegalo aqui abajo:
    echo.
    set /p "NGROK_TOKEN=Authtoken de ngrok: "
    if "!NGROK_TOKEN!"=="" (
        echo Cancelado: no se ingreso token.
        pause
        exit /b 1
    )
    ngrok config add-authtoken "!NGROK_TOKEN!"
    if errorlevel 1 (
        echo ERROR al guardar el Authtoken de ngrok.
        pause
        exit /b 1
    )
)

powershell -NoProfile -Command "try { $h = Invoke-RestMethod 'http://localhost:8080/api/v1/health' -TimeoutSec 2; $c = Invoke-RestMethod 'http://localhost:8080/api/v1/catalogos' -TimeoutSec 2; if ($h.status -eq 'UP' -and $c.centros_costo.Count -gt 0) { exit 0 } else { exit 1 } } catch { exit 1 }"
if errorlevel 1 (
    echo [1/2] Microservicios no responden en :8080. Iniciando los 5 servicios...
    call "%~dp0iniciar-microservicios.bat" --no-pause
    echo Esperando que API Gateway :8080 y los 4 servicios queden UP...
    for /l %%i in (1,1,30) do (
        ping -n 3 127.0.0.1 >nul
        powershell -NoProfile -Command "try { $h = Invoke-RestMethod 'http://localhost:8080/api/v1/health' -TimeoutSec 2; $c = Invoke-RestMethod 'http://localhost:8080/api/v1/catalogos' -TimeoutSec 2; if ($h.status -eq 'UP' -and $c.centros_costo.Count -gt 0) { exit 0 } else { exit 1 } } catch { exit 1 }"
        if not errorlevel 1 goto gateway_ok
    )
    echo [!] El Gateway tardo mas de 60s. Revisa las 5 consolas Java abiertas.
    pause
    exit /b 1
) else (
    echo [1/2] API Gateway :8080 y los microservicios ya estan activos y respondiendo UP.
)

:gateway_ok
echo.
echo [2/2] Abriendo tunel ngrok hacia http://localhost:8080 ...
echo       Cuando cargue, copia la URL exacta de Forwarding ^(fijate si termina en .dev o .app^)
echo       y pegala en TeqGastos con /api/v1/ al final, por ejemplo:
echo       https://TU-DOMINIO.ngrok-free.dev/api/v1/
echo       Si quieres ver mas detalles sobre el backend: http://127.0.0.1:4040/inspect/http
echo       Consolas H2 ^(usuario sa, sin clave^):
echo         Auth        : http://localhost:8081/h2-console  ^(jdbc:h2:file:./data/teqgastos_auth_db^)
echo         Rendiciones : http://localhost:8082/h2-console  ^(jdbc:h2:file:./data/teqgastos_rendiciones_db^)
echo         TeqRuta     : http://localhost:8083/h2-console  ^(jdbc:h2:file:./data/teqgastos_teqruta_db^)
echo         Finanzas ERP: http://localhost:8084/h2-console  ^(jdbc:h2:file:./data/teqgastos_finanzas_erp_db^)
echo ========================================================================
ngrok http 8080
