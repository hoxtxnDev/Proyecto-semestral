@echo off
title TeqGastos - Detener Microservicios
echo Deteniendo microservicios Spring Boot (puertos 8080-8084) y ngrok...
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080,8081,8082,8083,8084 -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object { Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue; Write-Host ('Detenido PID ' + $_) }; Get-Process -Name ngrok -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue"
echo Listo.
pause
