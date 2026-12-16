# 🌐 5. Arquitectura de APIs REST, 5 Módulos de Implementación y Conexión con ngrok

**Proyecto:** TeqGastos — Sistema Móvil de Rendición de Gastos en Terreno (TEQMED SPA)  
**Autor / Propietario:** Horacio Navarrete (`hoxtxnDev`)  
**Stack de Red:** Retrofit 2.11 · OkHttp 4.12 · Kotlinx Serialization 1.7.3 · Room v2 · MockWebServer

---

## 1. Implementación Progresiva en 5 Módulos (Etapas)

La integración de APIs se diseñó e implementó de forma incremental en **5 módulos desacoplados**, siguiendo las mejores prácticas de ingeniería Android moderna:

| Módulo / Etapa | Paquetes y Archivos Clave | Responsabilidad y Buenas Prácticas Aplicadas |
| :---: | :--- | :--- |
| **Módulo 1**<br>Capa de Red Base | [`data/remote/core/`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/)<br>[`network_security_config.xml`](../app/src/main/res/xml/network_security_config.xml)<br>[`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml) | Permisos `INTERNET` y `ACCESS_NETWORK_STATE`, HTTPS obligatorio con `network_security_config` (cleartext solo para `localhost`/`10.0.2.2`), `ApiResult<T>` sellado, `safeApiCall` con backoff exponencial y respeto a `CancellationException`, `AuthInterceptor` (JWT Bearer + `ngrok-skip-browser-warning: true`), `UserAgentInterceptor`, `NetworkMonitor` (`ConnectivityManager`), `DynamicBaseUrlInterceptor` y `RetrofitClientFactory` con logging redactado solo en `DEBUG`. |
| **Módulo 2**<br>Contratos, DTOs y Mappers | [`domain/model/`](../app/src/main/java/cl/duoc/teqgastos/domain/model/)<br>[`data/remote/dto/`](../app/src/main/java/cl/duoc/teqgastos/data/remote/dto/)<br>[`data/remote/api/`](../app/src/main/java/cl/duoc/teqgastos/data/remote/api/)<br>[`data/remote/mapper/`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mapper/) | Modelos puros de dominio (`TasasCambio`, `UbicacionResuelta`, `SyncEstado`), DTOs `@Serializable` con `@SerialName`, interfaces Retrofit (`MindicadorApiService`, `NominatimApiService`, `TeqGastosApiService`) y mappers puros `DTO <-> Entity` para desacoplar el JSON remoto de la base SQLite local. |
| **Módulo 3**<br>Datos Remotos, Caché Room v2 y Offline-First | [`data/remote/datasource/`](../app/src/main/java/cl/duoc/teqgastos/data/remote/datasource/)<br>[`data/remote/mock/TeqGastosMockInterceptor.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mock/TeqGastosMockInterceptor.kt)<br>[`data/di/TeqGastosContainer.kt`](../app/src/main/java/cl/duoc/teqgastos/data/di/TeqGastosContainer.kt)<br>[`TeqGastosRepository.kt`](../app/src/main/java/cl/duoc/teqgastos/data/repository/TeqGastosRepository.kt) | Room v2 con tabla `indicadores_cache` (TTL 6h) y metadatos de sincronización (`syncStatus`, `remoteId`, `direccionGps`), `TeqGastosMockInterceptor` conmutable a servidor real / **ngrok**, contenedor DI manual (`TeqGastosContainer`) y repositorio **Offline-First** (escribe primero en Room, sincroniza con la API, mantiene cola `PENDIENTE_SYNC` si no hay red). |
| **Módulo 4**<br>ViewModels Unificados y UI Reactiva | [`ApiConfigViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModel.kt)<br>[`AuthViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/auth/AuthViewModel.kt)<br>[`TecnicoViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoViewModel.kt)<br>[`JefaturaViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/jefatura/JefaturaViewModel.kt)<br>[`FinanzasViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/finanzas/FinanzasViewModel.kt) | Todos los ViewModels comparten el mismo `TeqGastosRepository` y `ApiRuntimeConfig`: conversión de divisas con UF/USD en vivo (`FormularioGastoScreen`), dirección legible Nominatim junto al GPS, botones `Sync API` en Técnico/Jefatura/Finanzas, confirmación de lote ERP remoto y panel interactivo **ngrok / API REST** en Login y Ajustes. |
| **Módulo 5**<br>Testing `MockWebServer` y Documentación | [`app/src/test/.../data/remote/`](../app/src/test/java/cl/duoc/teqgastos/data/remote/)<br>[`TeqGastosApiRepositoryTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosApiRepositoryTest.kt)<br>[`ApiConfigViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModelTest.kt) | Pruebas unitarias deterministas con OkHttp `MockWebServer` que validan parsing JSON, códigos HTTP (`200`, `201`, `401`, `500`, `503`), reintentos con backoff, cabecera `ngrok-skip-browser-warning`, enrutamiento dinámico de URL base, caché TTL en Room, fallback offline y todos los ViewModels. |

---

## 2. Catálogo de APIs Integradas

| API | Tipo | Endpoint(s) Principales | Estrategia de Resiliencia (Offline-First) |
| :--- | :---: | :--- | :--- |
| **`mindicador.cl`** | Pública HTTPS en vivo | `GET https://mindicador.cl/api` | Persiste `UF` y `USD` en tabla Room `indicadores_cache` (TTL 6h). Sin internet usa caché Room y, si está vacía, fallback `$38.000 UF` / `$950 USD`. |
| **OpenStreetMap Nominatim** | Pública HTTPS en vivo | `GET https://nominatim.openstreetmap.org/reverse?lat=&lon=&format=jsonv2&addressdetails=1` | Incluye `User-Agent` corporativo obligatorio. Sin internet degrada a etiqueta legible de Concepción o coordenadas formateadas. |
| **TeqGastos REST API (Backend / ngrok)** | Corporativa RESTful | `GET /health`<br>`POST /auth/login`<br>`GET /rendiciones`<br>`POST /rendiciones`<br>`POST /rendiciones/{id}/gastos`<br>`PATCH /rendiciones/{id}/estado`<br>`DELETE /rendiciones/{id}/gastos/{gastoId}`<br>`GET /teqruta/traslados/ultimo`<br>`POST /finanzas/erp/exportar` | Opera en **Modo Mock Local** (`TeqGastosMockInterceptor`) por defecto para demos 100% funcionales sin servidor externo, o conectado en vivo a cualquier **túnel ngrok** / servidor externo. Si la red cae, guarda en Room con `PENDIENTE_SYNC` y reintenta al presionar **Sync API**. |

---

## 3. Flujo Unificado con Túnel `ngrok`

```mermaid
sequenceDiagram
    autonumber
    actor U as 👤 Usuario (Técnico / Jefatura / Finanzas)
    participant UI as 📱 Login / Ajustes / Pantallas
    participant VM as 🧠 ViewModels (Auth, Técnico, Jefatura, Finanzas, ApiConfig)
    participant Repo as 🗄️ TeqGastosRepository (Offline-First)
    participant OkHttp as 🛡️ OkHttp Pipeline (DynamicBaseUrl + AuthInterceptor)
    participant Ngrok as 🌐 Túnel ngrok / Backend REST
    participant Public as 🌎 APIs Públicas (mindicador.cl / Nominatim)

    U->>UI: Ingresa URL ngrok (https://xxxx.ngrok-free.app/api/v1/)
    UI->>VM: apiConfigViewModel.aplicarUrlNgrokYProbar()
    VM->>Repo: configurarConexionBackend(url, useMock = false)
    Repo->>OkHttp: GET /health (+ header ngrok-skip-browser-warning: true)
    OkHttp->>Ngrok: HTTPS GET https://xxxx.ngrok-free.app/api/v1/health
    Ngrok-->>VM: 200 OK {"status":"UP"}

    U->>UI: Inicia sesión (POST /auth/login)
    VM->>Repo: login(email, password)
    Repo->>Ngrok: POST /auth/login
    Ngrok-->>Repo: 200 OK + access_token (JWT)
    Repo->>Repo: Guarda JWT en SessionTokenProvider + sincroniza Room

    VM->>Public: GET mindicador.cl/api (UF/USD en vivo)
    Public-->>Repo: UF + USD -> guarda en Room indicadores_cache
    VM->>Public: GET nominatim.../reverse (GPS -> Dirección)
    Public-->>VM: "Av. Bernardo O'Higgins 450, Concepción"
```

---

## 4. Guía Paso a Paso para Conectar tu Backend Local con `ngrok`

Puedes unir toda la app a tu backend local expuesto con **ngrok** de **dos maneras** (sin modificar código fuente):

### Opción A — En vivo desde la aplicación (sin recompilar)
1. Levanta tu servidor REST local (Spring Boot / Ktor / Express / FastAPI) y expón el puerto con ngrok:
   ```bash
   ngrok http 8080
   ```
2. Copia la URL HTTPS generada por ngrok (ej. `https://a1b2-190-20.ngrok-free.app`).
3. En la app TeqGastos, abre **"API REST: Mock Local Demo"** en la pantalla de **Login** (o en la pestaña **Ajustes** de cualquier rol).
4. Pega la URL (ej. `https://a1b2-190-20.ngrok-free.app/api/v1/`) y presiona **"Conectar ngrok"** / **"Aplicar y probar /health"**.
5. `AuthInterceptor` inyectará automáticamente `ngrok-skip-browser-warning: true` y `Authorization: Bearer <JWT>` en todas las peticiones de `AuthViewModel`, `TecnicoViewModel`, `JefaturaViewModel` y `FinanzasViewModel`.

### Opción B — Por defecto al compilar (`local.properties`)
Agrega esta línea en el archivo `local.properties` en la raíz del proyecto (este archivo está en `.gitignore` para no subir URLs efímeras al repositorio):

```properties
TEQGASTOS_API_BASE_URL=https://a1b2-190-20.ngrok-free.app/api/v1/
```

Al compilar, `app/build.gradle.kts` detectará la propiedad, configurará `BuildConfig.TEQGASTOS_API_BASE_URL` y desactivará el modo Mock automáticamente (`DEFAULT_USE_MOCK_BACKEND = false`), manteniendo el fallback Offline-First a Room si el túnel no está activo.
