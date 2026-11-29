#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"

echo "========================================================================"
echo "  TEQGASTOS - INICIANDO ARQUITECTURA DE MICROSERVICIOS SPRING BOOT 3"
echo "========================================================================"

mvn clean package -DskipTests

java -jar auth-service/target/auth-service-1.0.0.jar &
PID_AUTH=$!
java -jar rendiciones-service/target/rendiciones-service-1.0.0.jar &
PID_REND=$!
java -jar teqruta-service/target/teqruta-service-1.0.0.jar &
PID_RUTA=$!
java -jar finanzas-erp-service/target/finanzas-erp-service-1.0.0.jar &
PID_ERP=$!
sleep 3
java -jar api-gateway/target/api-gateway-1.0.0.jar &
PID_GW=$!

echo "Todos los microservicios están ejecutándose (Gateway en http://localhost:8080/api/v1/health)."
echo "Presiona Ctrl+C para detener todos los procesos."
trap "kill $PID_AUTH $PID_REND $PID_RUTA $PID_ERP $PID_GW 2>/dev/null" EXIT
wait
