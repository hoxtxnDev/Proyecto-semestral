# 🚀 6. Instructivo Completo: Microservicios Spring Boot, `ngrok` y Configuración de URLs

**Proyecto:** TeqGastos — TEQMED SPA  
**Autor / Propietario:** Horacio Navarrete (`hoxtxnDev`)  
**Arquitectura:** App Android (Kotlin + Jetpack Compose + Retrofit) ↔ Túnel HTTPS `ngrok` ↔ API Gateway Spring Boot (`:8080`) ↔ 4 Microservicios Spring Boot + BD H2 (`:8081`–`:8084`).

---

## 1. Cómo Viaja una Petición (Flujo Real del Proyecto)

Solo necesitas exponer **un único puerto (`8080`)** en `ngrok`. Los 4 microservicios de negocio se comunican internamente por `localhost` y **nunca necesitan conocer tu URL de `ngrok`**:

```text
[App Android TeqGastos (Emulador o Teléfono)]
        │  HTTPS  https://<TU-URL-NGROK>/api/v1/...
        │  Headers automáticos: Authorization: Bearer <JWT>, ngrok-skip-browser-warning: true
        ▼
[Nube ngrok] ──▶ [Agente ngrok en tu PC]   (Inspector HTTP en vivo: http://127.0.0.1:4040/inspect/http)
        │  Reenvía hacia http://localhost:8080
        ▼
[api-gateway :8080]
        ├── /api/v1/health          ──▶ Estado del Gateway
        ├── /api/v1/auth/**         ──▶ http://localhost:8081 (auth-service + H2)
        ├── /api/v1/catalogos/**    ──▶ http://localhost:8082 (rendiciones-service + H2 CATALOGO_OPCIONES)
        ├── /api/v1/rendiciones/**  ──▶ http://localhost:8082 (rendiciones-service + H2 CRUD)
        ├── /api/v1/teqruta/**      ──▶ http://localhost:8083 (teqruta-service + H2)
        └── /api/v1/finanzas/**     ──▶ http://localhost:8084 (finanzas-erp-service + H2 → PATCH a :8082)
```

---

## 2. Dónde Configurar o Cambiar tu URL de `ngrok` en el Proyecto

Cada vez que cambie la dirección que te asigna `ngrok` (por ejemplo, si abres una cuenta nueva o reinicias el túnel gratuito y cambia de `.ngrok-free.dev` a `.ngrok-free.app` u otro subdominio), **tienes 2 formas de actualizarla en la app Android** (en `backend-microservicios/` **no se cambia nada**):

### Opción A — En vivo dentro de la App (SIN recompilar — recomendado)
1. Abre la app **TeqGastos** en el emulador o celular.
2. En **Login**, toca la tarjeta desplegable **"API REST"** *(o ya autenticado, entra a **Ajustes → Integración APIs REST & ngrok**)*.
3. Borra la dirección anterior y pega la URL exacta que te mostró `ngrok` en `Forwarding`, **agregando siempre `/api/v1/` al final**:
   ```text
   https://<TU-SUBDOMINIO>.ngrok-free.dev/api/v1/
   ```
   *(o `.ngrok-free.app/api/v1/` según lo que imprima `ngrok` en tu consola).*
4. Presiona **"Conectar ngrok"**:
   - Internamente actualiza `ApiRuntimeConfig` en [`app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiConfig.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiConfig.kt).
   - `DynamicBaseUrlInterceptor` redirige inmediatamente todas las llamadas Retrofit de todos los ViewModels hacia la nueva URL.
   - Si todo está arriba, aparece **`Conexión OK (Túnel ngrok · UP)`** y los **Combo Boxes** cargan las opciones reales desde la API (`API · N`).

### Opción B — Fija por defecto al compilar o generar el APK (`local.properties`)
Si quieres que la app y el APK compilado arranquen conectados a **tu propia URL de `ngrok`** desde el primer segundo sin escribirla manualmente:

1. Abre (o crea) el archivo **`local.properties`** en la raíz del proyecto (`Proyecto-semestral/local.properties`, ignorado por Git):
   ```properties
   sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
   TEQGASTOS_API_BASE_URL=https://<TU-SUBDOMINIO>.ngrok-free.dev/api/v1/
   ```
2. Al compilar (`Run` o `./gradlew assembleRelease`), [`app/build.gradle.kts`](../app/build.gradle.kts) lee `TEQGASTOS_API_BASE_URL`, la inyecta en `BuildConfig.TEQGASTOS_API_BASE_URL` y deja `DEFAULT_USE_MOCK_BACKEND = false` automáticamente.

### Resumen de Ubicaciones Internas de URLs en el Código

| Qué controla | Archivo exacto en el proyecto | Para qué sirve |
| :--- | :--- | :--- |
| **URL por defecto de tu PC / APK** | `local.properties` (`TEQGASTOS_API_BASE_URL=...`) | Define la URL de `ngrok` con la que parte la app al compilar. |
| **Lectura en compilación y fallback** | [`app/build.gradle.kts`](../app/build.gradle.kts) (líneas 28–53) | Inyecta `BuildConfig.TEQGASTOS_API_BASE_URL` y `DEFAULT_USE_MOCK_BACKEND`. |
| **Cambio de URL en caliente y URL directa Emulador** | [`app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiConfig.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiConfig.kt) | `ApiRuntimeConfig` (URL activa en vivo) y `SPRING_BOOT_EMULATOR_URL = "http://10.0.2.2:8080/api/v1/"`. |
| **Backend Spring Boot** | *(No requiere cambios)* | Los 5 servicios siempre operan en `localhost:8080–8084`. |

---

## 3. Arranque Paso a Paso (Microservicios + `ngrok`)

### Requisitos Previos (una sola vez en el equipo)
1. **Instalar `ngrok`:**
   ```powershell
   winget install ngrok.ngrok
   ```
   *(macOS: `brew install ngrok/ngrok/ngrok`).*
2. **Configurar tu Authtoken gratuito** desde [dashboard.ngrok.com/get-started/your-authtoken](https://dashboard.ngrok.com/get-started/your-authtoken):
   ```powershell
   ngrok config add-authtoken TU_AUTHTOKEN_AQUI
   ```
3. **JDK 17:** Gradle y los scripts `.bat` detectan automáticamente el JDK 17 en `%USERPROFILE%\.gradle\jdks\` o el JBR de Android Studio. No necesitas instalar Maven global porque `backend-microservicios/` incluye **Maven Wrapper (`mvnw.cmd` / `mvnw`)**.

### Levantar Todo en 1 Clic (Windows)
1. Entra a `backend-microservicios\` y ejecuta con doble clic:
   ```bat
   iniciar-con-ngrok.bat
   ```
   - Verifica si hay conflictos en los puertos `8080–8084`.
   - Levanta las **5 ventanas de Spring Boot** (`auth-service :8081`, `rendiciones-service :8082`, `teqruta-service :8083`, `finanzas-erp-service :8084`, `api-gateway :8080`). **No cierres esas 5 ventanas.**
   - Espera automáticamente a que `http://localhost:8080/api/v1/health` y `http://localhost:8080/api/v1/catalogos` respondan `UP`.
   - Abre `ngrok http 8080` y muestra tu línea `Forwarding`:
     ```text
     Forwarding   https://tu-dominio.ngrok-free.dev -> http://localhost:8080
     ```
2. **Pega esa URL + `/api/v1/`** en la app Android y presiona **"Conectar ngrok"**.
   - *(Si solo pruebas en el emulador del mismo PC sin internet/ngrok, puedes presionar el botón **"Conectar Microservicios Spring Boot (10.0.2.2:8080)"**).*
3. **Al terminar**, cierra todo limpiamente con doble clic en:
   ```bat
   detener-microservicios.bat
   ```

---

## 4. Inspección de Tráfico HTTP y Bases de Datos H2 en Vivo

### Inspector Web de `ngrok` (Automático en cualquier PC)
Abre en tu navegador:
```text
http://127.0.0.1:4040/inspect/http
```
> **Nota:** `127.0.0.1` es la dirección local universal (`localhost`) en todos los computadores. No depende de tu Wi-Fi ni cambia de equipo a equipo; se habilita automáticamente cada vez que ejecutas `ngrok`.

Desde esa vista puedes auditar en tiempo real:
- Cada petición HTTP (`GET /api/v1/catalogos`, `GET /api/v1/auth/usuarios`, `POST /api/v1/auth/login`, `GET/POST/PUT/PATCH/DELETE /api/v1/rendiciones`, `GET /api/v1/teqruta/traslados/ultimo`, `POST /api/v1/finanzas/erp/exportar`).
- Headers automáticos (`Authorization: Bearer ...`, `ngrok-skip-browser-warning: true`, `X-Client-App: TeqGastos-Android`).
- Cuerpos JSON de entrada/salida, códigos HTTP (`200/201/204`) y latencia.

### Consolas Web de Base de Datos H2 (Usuario `sa`, contraseña vacía)

| Microservicio | URL Consola H2 | JDBC URL Exacta | Tablas Principales |
| :--- | :--- | :--- | :--- |
| **Auth (`:8081`)** | `http://localhost:8081/h2-console` | `jdbc:h2:file:./data/teqgastos_auth_db` | `USUARIOS` |
| **Rendiciones + Catálogos (`:8082`)** | `http://localhost:8082/h2-console` | `jdbc:h2:file:./data/teqgastos_rendiciones_db` | `CATALOGO_OPCIONES`, `RENDICIONES`, `GASTOS` |
| **TeqRuta (`:8083`)** | `http://localhost:8083/h2-console` | `jdbc:h2:file:./data/teqgastos_teqruta_db` | `TRASLADOS_BIOBIO` |
| **Finanzas ERP (`:8084`)** | `http://localhost:8084/h2-console` | `jdbc:h2:file:./data/teqgastos_finanzas_erp_db` | `LOTES_CONTABLES_ERP` |

---

## 5. Verificación Rápida por Consola y Catálogo de Endpoints

### Prueba rápida en PowerShell (pasando por tu túnel `ngrok` activo)
```powershell
$base = (Invoke-RestMethod http://127.0.0.1:4040/api/tunnels).tunnels[0].public_url
$h = @{ "ngrok-skip-browser-warning" = "true" }

foreach ($ruta in @("/api/v1/health", "/api/v1/catalogos", "/api/v1/auth/usuarios", "/api/v1/rendiciones", "/api/v1/teqruta/traslados/ultimo?tecnicoId=1", "/api/v1/finanzas/erp/lotes")) {
    $res = Invoke-WebRequest -Uri ($base + $ruta) -Headers $h -UseBasicParsing
    Write-Host "GET $ruta -> HTTP $($res.StatusCode)"
}
```

### Contratos Principales vía API Gateway (`:8080`)

| Endpoint | Método | Descripción |
| :--- | :---: | :--- |
| `/api/v1/health` | `GET` | Estado de salud del API Gateway (`{"status":"UP"}`). |
| `/api/v1/catalogos` | `GET` / `POST` | Catálogos de todos los Combo Boxes (`centros_costo`, `medios_pago`, `categorias_gasto` con `tope_maximo_clp`, `monedas`, `motivos_revision`). |
| `/api/v1/catalogos/{id}` | `DELETE` | Elimina una opción de catálogo de `CATALOGO_OPCIONES`. |
| `/api/v1/auth/usuarios` | `GET` | Lista usuarios corporativos para el Combo Box de Login. |
| `/api/v1/auth/login` | `POST` | Autenticación con `email` y `password`; retorna `access_token` JWT (`401` si es inválida). |
| `/api/v1/rendiciones` | `GET` / `POST` | Lista rendiciones (`?rol=&estado=`) o crea una carpeta nueva (`201 Created`). |
| `/api/v1/rendiciones/{id}` | `GET` / `PUT` / `DELETE` | Consulta, edita cabecera (`centro_costo`, `medio_pago`) o elimina una rendición. |
| `/api/v1/rendiciones/{id}/estado` | `PATCH` | Cambia estado (`PENDIENTE_JEFATURA`, `APROBADA`, `OBSERVADA`, `RECHAZADA`, `PAGADA_ERP`). |
| `/api/v1/rendiciones/{id}/gastos` | `POST` / `DELETE` | Agrega o elimina boletas/gastos recalculando `monto_total_clp`. |
| `/api/v1/teqruta/traslados/ultimo` | `GET` | Retorna el último traslado GPS (`peaje_clp` + `combustible_clp`). |
| `/api/v1/finanzas/erp/exportar` | `POST` | Registra lote ERP en `:8084` y actualiza vía `PATCH` interno en `:8082` a `PAGADA_ERP`. |

---

## 6. Solución de Problemas Comunes (Troubleshooting)

| Síntoma | Causa Exacta | Solución |
| :--- | :--- | :--- |
| **`HTTP 404`** en `ngrok` (`ERR_NGROK_3200` o Not Found) | Escribiste `.ngrok-free.app` cuando tu túnel real es `.ngrok-free.dev` (o viceversa), `ngrok` está cerrado, o faltó `/api/v1/` al final. | Copia exactamente la URL de `Forwarding` en `ngrok`, agrega `/api/v1/` y pégala en la app (o en `local.properties`). |
| **`HTTP 502 Bad Gateway`** en `ngrok` (`ERR_NGROK_8012`) | `ngrok` está vivo, pero el **API Gateway (`:8080`) está apagado**. | Ejecuta `backend-microservicios\iniciar-microservicios.bat` y deja abiertas las 5 ventanas negras de Java. |
| **`HTTP 503 Service Unavailable`** | El Gateway `:8080` está arriba, pero uno de los 4 microservicios (`:8081–:8084`) no inició. | Revisa cuál de las 4 ventanas Java cerró o revisa qué proceso ocupa ese puerto. |
| **Puertos `8080` o `8081` ya ocupados** (común en PCs de laboratorio con Oracle XE / Tomcat) | Otro programa del equipo ya está usando `8080` o `8081`. | Ejecuta `Get-NetTCPConnection -LocalPort 8080,8081 -State Listen` para ver el proceso. Si no puedes detenerlo, levanta los 5 JARs en puertos `9080–9084` pasando `--server.port=9081..9084` y en el Gateway `--server.port=9080 --teqgastos.gateway.auth-url=http://localhost:9081 --teqgastos.gateway.rendiciones-url=http://localhost:9082 --teqgastos.gateway.teqruta-url=http://localhost:9083 --teqgastos.gateway.finanzas-url=http://localhost:9084`, y abre `ngrok http 9080`. |
| **Falla `mvn` al correr pruebas en otro PC** | Maven no está instalado globalmente en `PATH`. | Usa el Maven Wrapper incluido en `backend-microservicios\`: `.\mvnw.cmd test` (o doble clic en `run-tests.bat`). |
| **Falla `gradlew` por versión de Java** | El equipo tiene Java 25/26 por defecto. | `gradle/gradle-daemon-jvm.properties` fuerza **JDK 17** automáticamente. En pruebas backend, `iniciar-microservicios.bat` y `run-tests.bat` también seleccionan JDK 17 automáticamente. |
