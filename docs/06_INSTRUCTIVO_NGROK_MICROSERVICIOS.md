# 🚀 6. Instructivo Paso a Paso: Probar Microservicios con `ngrok` en TeqGastos

**Proyecto:** TeqGastos — TEQMED SPA  
**Objetivo:** Conectar de extremo a extremo la aplicación Android (`AuthViewModel`, `TecnicoViewModel`, `JefaturaViewModel`, `FinanzasViewModel` y `ApiConfigViewModel`) con tus microservicios backend locales expuestos por HTTPS mediante **ngrok**, sin recompilar y con inspección de tráfico en vivo.

---

## 1. Requisitos Previos

1. **Instalar ngrok:**
   - **macOS (Homebrew):**
     ```bash
     brew install ngrok/ngrok/ngrok
     ```
   - **Windows (winget / Chocolatey):**
     ```powershell
     winget install ngrok.ngrok
     ```
2. **Vincular tu token gratuito de ngrok** (crea una cuenta en [ngrok.com](https://ngrok.com) y copia tu `Authtoken`):
   ```bash
   ngrok config add-authtoken TU_AUTHTOKEN_AQUI
   ```
3. **Android Studio + Emulador o Teléfono físico** con acceso a internet.

---

## 2. Levantar tus Microservicios y Exponerlos por `ngrok`

### Escenario A — API Gateway o Backend Unificado (Recomendado)
Si todos tus microservicios (Auth, Rendiciones, TeqRuta, Finanzas ERP) se exponen detrás de un **API Gateway** (Spring Cloud Gateway, Nginx, Express Gateway, Ktor) en un único puerto local (ej. `8080`):

```bash
# 1. Inicia tu API Gateway / Microservicios locales (ej. puerto 8080)
# 2. Abre el túnel HTTPS público con ngrok:
ngrok http 8080
```

Verás una salida similar a:
```text
Forwarding    https://a1b2-190-20-11-45.ngrok-free.app -> http://localhost:8080
Web Interface http://127.0.0.1:4040
```

Tu URL base para TeqGastos será:
```text
https://a1b2-190-20-11-45.ngrok-free.app/api/v1/
```
*(Si tus rutas no tienen prefijo `/api/v1/`, usa directamente `https://a1b2-190-20-11-45.ngrok-free.app/`).*

### Escenario B — Múltiples Microservicios sin Gateway (Enrutamiento Local Rápido)
Si tienes varios microservicios corriendo en distintos puertos locales (por ejemplo: `auth:8081`, `rendiciones:8082`, `teqruta:8083`, `erp:8084`), la mejor práctica es unificarlos bajo **un solo túnel ngrok** usando un reverse proxy local (Spring Cloud Gateway o Nginx) para que todos compartan la misma URL base y el mismo `Authorization: Bearer <JWT>`:

| Prefijo de Ruta en TeqGastos | Microservicio Destino (Ejemplo) | Método(s) HTTP |
| :--- | :--- | :---: |
| `/health` | Gateway / Health Check | `GET` |
| `/auth/login` | `auth-service` (`:8081`) | `POST` |
| `/rendiciones`, `/rendiciones/{id}/gastos`, `/rendiciones/{id}/estado` | `rendiciones-service` (`:8082`) | `GET`, `POST`, `PATCH`, `DELETE` |
| `/teqruta/traslados/ultimo` | `teqruta-service` (`:8083`) | `GET` |
| `/finanzas/erp/exportar` | `finanzas-erp-service` (`:8084`) | `POST` |

---

## 3. Contratos JSON Exactos que Espera `TeqGastos`

Todos los microservicios deben responder `Content-Type: application/json` con los siguientes esquemas (los campos desconocidos son ignorados de forma segura por Kotlinx Serialization):

### 3.1 `GET /health`
```json
{
  "status": "UP",
  "service": "TeqGastos Gateway",
  "version": "1.0.0",
  "mode": "NGROK",
  "timestamp": 1732380000000
}
```

### 3.2 `POST /auth/login`
**Request:**
```json
{
  "email": "tecnico@teqmed.cl",
  "password": "123456"
}
```
**Response (`200 OK`):**
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "token_type": "Bearer",
  "expires_in": 7200,
  "usuario": {
    "id": 1,
    "nombre": "Carlos Muñoz (Técnico Terreno)",
    "email": "tecnico@teqmed.cl",
    "rol": "TECNICO",
    "centro_costo_autorizado": "CC-MANT-CLINICO-01"
  }
}
```
*(Si las credenciales son incorrectas, devolver `HTTP 401 Unauthorized`; la app detecta 401 y rechaza el acceso sin hacer fallback silencioso).*

### 3.3 `GET /rendiciones?rol=TECNICO&estado=PENDIENTE_JEFATURA` y `POST /rendiciones`
**Request (`POST /rendiciones`):**
```json
{
  "tecnico_id": 1,
  "nombre_tecnico": "Carlos Muñoz",
  "centro_costo": "CC-104 · Operaciones Concepción",
  "medio_pago": "FONDO_POR_RENDIR",
  "fecha_creacion": 1732380000000,
  "monto_total_clp": 14990.0,
  "estado": "BORRADOR",
  "gastos": []
}
```
**Response (`201 Created`):**
```json
{
  "id": 101,
  "remote_id": "SRV-REND-101",
  "tecnico_id": 1,
  "nombre_tecnico": "Carlos Muñoz",
  "centro_costo": "CC-104 · Operaciones Concepción",
  "medio_pago": "FONDO_POR_RENDIR",
  "fecha_creacion": 1732380000000,
  "monto_total_clp": 14990.0,
  "estado": "BORRADOR",
  "comentario_revision": null,
  "codigo_pago_finanzas": null,
  "gastos": []
}
```

### 3.4 `POST /rendiciones/{id}/gastos`
```json
{
  "id": 0,
  "rendicion_id": 101,
  "rut_proveedor": "76.123.456-7",
  "folio_boleta": "008321",
  "fecha_gasto_millis": 1732380000000,
  "categoria": "ALIMENTACION",
  "moneda": "CLP",
  "monto_original": 12500.0,
  "monto_convertido_clp": 12500.0,
  "foto_uri": "content://cl.duoc.teqgastos.fileprovider/boletas_cache/boleta.jpg",
  "latitud": -36.8270,
  "longitud": -73.0503,
  "direccion_gps": "Av. Bernardo O'Higgins 450, Concepción",
  "origen_teqruta": false
}
```

### 3.5 `PATCH /rendiciones/{id}/estado`
**Request (Jefatura / Técnico / Finanzas):**
```json
{
  "nuevo_estado": "APROBADA",
  "comentario_revision": "Aprobado por Jefatura conforme a política TEQMED SPA",
  "codigo_pago_finanzas": null
}
```

### 3.6 `GET /teqruta/traslados/ultimo?tecnicoId=1`
**Response (`200 OK`):**
```json
{
  "codigo_ruta": "TEQRUTA-BIO-4021",
  "origen": "Base TEQMED Concepción",
  "destino": "Hospital Las Higueras, Talcahuano",
  "distancia_km": 34.8,
  "peaje_clp": 4800.0,
  "combustible_clp": 22500.0,
  "rut_peaje": "76.543.210-K",
  "rut_combustible": "99.520.000-7",
  "folio_peaje": "804021",
  "folio_combustible": "904021",
  "latitud": -36.8270,
  "longitud": -73.0503,
  "direccion_gps": "Autopista Concepción - Talcahuano, Biobío",
  "timestamp_millis": 1732380000000
}
```

### 3.7 `POST /finanzas/erp/exportar`
**Request:**
```json
{
  "codigo_pago_erp": "PAG-2026-0089",
  "rendicion_ids": [4, 101],
  "monto_total_clp": 33490.0
}
```
**Response (`200 OK`):**
```json
{
  "lote_id": "ERP-LOTE-90421",
  "codigo_pago_erp": "PAG-2026-0089",
  "cantidad_procesada": 2,
  "estado_erp": "PROCESADO_OK",
  "fecha_procesamiento": "2026-11-23T15:30:00"
}
```

---

## 4. Prueba Rápida del Túnel con `curl` (Antes de Abrir la App)

Verifica desde tu terminal que ngrok responde JSON correctamente:

```bash
# 1. Probar /health omitiendo la página intersticial de ngrok
curl -i -H "ngrok-skip-browser-warning: true" \
  https://TU-SUBDOMINIO.ngrok-free.app/api/v1/health

# 2. Probar /auth/login
curl -i -X POST \
  -H "Content-Type: application/json" \
  -H "ngrok-skip-browser-warning: true" \
  -d '{"email":"tecnico@teqmed.cl","password":"123456"}' \
  https://TU-SUBDOMINIO.ngrok-free.app/api/v1/auth/login
```

---

## 5. Conectar `TeqGastos` al Túnel `ngrok` (2 Formas)

### Opción 1 — En Vivo Desde la App (Sin Recompilar)
1. Abre **TeqGastos** en el emulador o dispositivo físico.
2. En **LoginScreen**, toca la tarjeta desplegable **"API REST: Mock Local Demo"** (o una vez dentro de cualquier rol, ve a la pestaña **Ajustes → Integración APIs REST & ngrok**).
3. Pega tu URL de ngrok (ej. `https://a1b2-190-20.ngrok-free.app/api/v1/`).
4. Toca **"Conectar ngrok"** (o **"Aplicar y probar /health"**):
   - Desactiva automáticamente el modo Mock.
   - `DynamicBaseUrlInterceptor` redirige todos los ViewModels al túnel ngrok.
   - `AuthInterceptor` inyecta automáticamente `ngrok-skip-browser-warning: true`, `X-Request-Id` y `Authorization: Bearer <JWT>`.
   - Muestra el resultado en verde: `Conexión OK (Túnel ngrok · UP · XXms)`.
5. Inicia sesión y recorre el flujo completo (**Técnico → Jefatura → Finanzas**), usando los botones **Sync API** en cada bandeja para verificar la sincronización en tiempo real.

### Opción 2 — Configurar por Defecto en `local.properties`
Agrega la siguiente línea en el archivo `local.properties` en la raíz del proyecto (no se sube a Git):

```properties
TEQGASTOS_API_BASE_URL=https://a1b2-190-20.ngrok-free.app/api/v1/
```

Luego recompila/ejecuta la app desde Android Studio: la app iniciará automáticamente apuntando al túnel ngrok.

---

## 6. Inspeccionar Peticiones en Vivo Durante la Defensa (`ngrok Inspector`)

Mientras pruebas la app en el emulador o celular, abre en tu navegador:
```text
http://127.0.0.1:4040
```
Desde el **ngrok Inspector** podrás mostrar al docente en tiempo real:
- Cada request HTTP (`POST /auth/login`, `POST /rendiciones`, `POST /rendiciones/{id}/gastos`, `PATCH /rendiciones/{id}/estado`, `GET /teqruta/traslados/ultimo`, `POST /finanzas/erp/exportar`).
- Los headers inyectados automáticamente: `Authorization: Bearer ...`, `ngrok-skip-browser-warning: true`, `X-Client-App: TeqGastos-Android` y `X-Request-Id`.
- Los cuerpos JSON enviados y recibidos junto al código HTTP y la latencia.

---

## 7. Solución de Problemas Comunes (Troubleshooting)

| Síntoma | Causa Probable | Solución |
| :--- | :--- | :--- |
| **Error `HTTP 404`** al presionar *"Aplicar y probar /health"* | Tu backend expone `/health` en la raíz y pegaste `/api/v1/` (o viceversa). | Ajusta la URL en Ajustes (`https://xxxx.ngrok-free.app/` vs `https://xxxx.ngrok-free.app/api/v1/`) y vuelve a probar. |
| **Respuesta HTML en lugar de JSON** | Plan gratuito de ngrok muestra página de advertencia si falta el header. | `AuthInterceptor` ya envía `ngrok-skip-browser-warning: true` automáticamente en todas las llamadas. Verifica si tu backend devolvió HTML de error (ej. Spring Whitelabel 404). |
| **La app muestra "Respaldo Offline" / `Sync ⏳`** | El túnel ngrok fue cerrado, cambió de subdominio al reiniciarse o no hay internet. | La app NO se cae: guarda todo en Room v2. Reinicia `ngrok`, actualiza la nueva URL en Ajustes y presiona **"Sincronizar"** para subir la cola `PENDIENTE_SYNC`. |
| **Error `HTTP 401`** en endpoints protegidos | El microservicio exige un JWT válido o el token expiró. | Cierra sesión y vuelve a iniciar sesión con tu túnel ngrok ya conectado para obtener el JWT fresco desde `POST /auth/login`. |
| **Tests unitarios en terminal fallan con versión de Java** | Gradle 8.12 requiere **JDK 21** (Android Studio JBR). | Ejecuta con JDK 21: `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew testDebugUnitTest`. |
