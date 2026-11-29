# 📱 TeqGastos — Sistema Móvil de Rendición de Gastos en Terreno (TEQMED SPA)

Aplicación móvil nativa para **Android (100% Kotlin + Jetpack Compose + Material Design 3)** con arquitectura **Offline-First + APIs REST (Retrofit 2.11, OkHttp 4.12, Kotlinx Serialization y Room v2)** desarrollada para digitalizar, auditar y reembolsar el flujo completo de **Rendición de Gastos en Terreno** de los técnicos de servicio de **TEQMED SPA** (Región del Biobío / Concepción).

---

## 👥 Integrantes del Equipo

| Integrante | Rol en el Proyecto | Institución / Asignatura |
| :--- | :--- | :--- |
| **Horacio Navarrete** | Arquitectura MVVM, Persistencia Room v2, Capa de Red/APIs REST + ngrok, Recursos Nativos (Cámara/GPS) y Flujo Técnico / TeqRuta | Duoc UC — Desarrollo de Aplicaciones Móviles |
| **Maximiliano Ojeda** | Diseño UI Jetpack Compose (Figma), Validaciones Desacopladas, Flujo Jefatura, Cierre Finanzas ERP y Pruebas Unitarias | Duoc UC — Desarrollo de Aplicaciones Móviles |

---

## 📚 Documentación de Ingeniería en Carpeta [`docs/`](docs/)

Toda la fundamentación arquitectónica, los 5 módulos de APIs, requerimientos y guía de pruebas se encuentra documentada en [`docs/`](docs/):

1. 🏛️ [**`docs/01_ARQUITECTURA_Y_PATRONES.md`**](docs/01_ARQUITECTURA_Y_PATRONES.md) — Patrones de diseño (**MVVM, UDF + StateFlow, Repository Offline-First, Pure Domain Validator, Singleton Room v2, DI Container, Interceptor Chain, DTO/Mapper, Typed ApiResult**).
2. 📋 [**`docs/02_REQUERIMIENTOS_RF_RNF.md`**](docs/02_REQUERIMIENTOS_RF_RNF.md) — Especificación completa de **Requerimientos Funcionales (`RF-01` a `RF-15`)** y **Requerimientos No Funcionales (`RNF-01` a `RNF-10`)**.
3. 🔄 [**`docs/03_FLUJO_MVP_Y_TRAZABILIDAD_IEE.md`**](docs/03_FLUJO_MVP_Y_TRAZABILIDAD_IEE.md) — Máquina de estados de la rendición, secuencia End-to-End entre los 3 roles y matriz de cumplimiento de **Indicadores de Evaluación (`IE 2.1.1` a `IE 3.2.1`)**.
4. 📱🍏 [**`docs/04_ADAPTABILIDAD_ANDROID_IOS_Y_GUIA_TESTING.md`**](docs/04_ADAPTABILIDAD_ANDROID_IOS_Y_GUIA_TESTING.md) — Adaptabilidad en vivo **Android (Material Design 3) / iOS (Cupertino HIG)**, paleta corporativa y **Guía Paso a Paso de Testing en Android Studio**.
5. 🌐 [**`docs/05_ARQUITECTURA_APIS_Y_MODULOS.md`**](docs/05_ARQUITECTURA_APIS_Y_MODULOS.md) — Detalle técnico de los **5 Módulos de Implementación de APIs**, contratos REST, resiliencia Offline-First y arquitectura de red.
6. 🚀 [**`docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md`**](docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md) — **Instructivo paso a paso para probar los microservicios con `ngrok`** (instalación, mapeo de microservicios/Gateway, contratos JSON exactos, pruebas `curl`, conexión en vivo desde la app, inspector `127.0.0.1:4040` y troubleshooting).

---

## 🌐 Implementación de APIs REST en 5 Módulos (Etapas)

El consumo y sincronización de APIs se implementó mediante **5 módulos arquitectónicos progresivos** (con 1 commit verificado por etapa):

| Etapa | Módulo | Qué implementa |
| :---: | :--- | :--- |
| **1** | **Capa de Red Base y Seguridad (`data/remote/core/`)** | Permisos `INTERNET` + `ACCESS_NETWORK_STATE`, `network_security_config.xml` (HTTPS obligatorio + excepción local `localhost`/`10.0.2.2`), `RetrofitClientFactory` (Kotlinx Serialization + logging redactado solo en `DEBUG`), `ApiResult<T>`, `safeApiCall` con backoff exponencial, `AuthInterceptor` (JWT Bearer + `ngrok-skip-browser-warning: true`), `UserAgentInterceptor`, `DynamicBaseUrlInterceptor` y `NetworkMonitor`. |
| **2** | **Modelos de Dominio, DTOs y Contratos Retrofit (`domain/model/`, `data/remote/dto/`, `api/`, `mapper/`)** | Modelos puros (`TasasCambio`, `UbicacionResuelta`, `SyncEstado`), DTOs `@Serializable` para **`mindicador.cl`**, **OpenStreetMap Nominatim** y **TeqGastos API** (Auth, Rendiciones, Gastos, TeqRuta, ERP, Health), contratos Retrofit y mappers desacoplados `DTO <-> Entity`. |
| **3** | **Fuentes Remotas, Caché Room v2 y Offline-First (`data/remote/datasource/`, `mock/`, `data/di/`, `data/repository/`)** | Room v2 con tabla `indicadores_cache` (TTL 6h) y metadatos de sincronización (`syncStatus`, `remoteId`, `direccionGps`), `TeqGastosMockInterceptor` conmutable a servidor real / **ngrok**, contenedor DI [`TeqGastosContainer.kt`](app/src/main/java/cl/duoc/teqgastos/data/di/TeqGastosContainer.kt) y `TeqGastosRepository` Offline-First con cola `PENDIENTE_SYNC`. |
| **4** | **Unificación de ViewModels para `ngrok` y UI Reactiva (`ui/`)** | Nuevo [`ApiConfigViewModel.kt`](app/src/main/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModel.kt) compartido en `AppNavGraph` junto a `AuthViewModel`, `TecnicoViewModel`, `JefaturaViewModel` y `FinanzasViewModel`. Integra tasas UF/USD en vivo en `FormularioGastoScreen`, dirección Nominatim junto al GPS, botones `Sync API` por rol, confirmación de lote ERP remoto y panel interactivo **ngrok / Mock REST** en Login y Ajustes. |
| **5** | **Suite de Pruebas Unitarias con `MockWebServer` y Documentación (`app/src/test/`, `docs/`, `README.md`)** | Cobertura completa con OkHttp `MockWebServer` (parsing JSON, HTTP 200/201/401/500/503, reintentos, header `ngrok-skip-browser-warning`, enrutamiento dinámico de URL base, caché Room, fallback offline y ViewModels) más documentación actualizada. |

### 🔗 Instructivo Rápido: Conectar Microservicios con `ngrok`

> 📘 Ver guía completa con todos los contratos JSON, comandos `curl`, inspección en `http://127.0.0.1:4040` y troubleshooting en [**`docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md`**](docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md).

1. **Levanta tus microservicios / API Gateway local** (ej. puerto `8080`) y abre el túnel HTTPS con **ngrok**:
   ```bash
   ngrok http 8080
   ```
2. **Verifica que el túnel responde JSON** antes de probar desde la app:
   ```bash
   curl -i -H "ngrok-skip-browser-warning: true" https://TU-SUBDOMINIO.ngrok-free.app/api/v1/health
   ```
3. **Conecta todos los ViewModels en vivo (sin recompilar):**
   - Abre la tarjeta **"API REST: Mock Local Demo"** en [`LoginScreen.kt`](app/src/main/java/cl/duoc/teqgastos/ui/screens/auth/LoginScreen.kt) o ve a la pestaña **Ajustes → Integración APIs REST & ngrok** en cualquier rol.
   - Pega tu URL (ej. `https://xxxx.ngrok-free.app/api/v1/`) y presiona **"Conectar ngrok"** / **"Aplicar y probar /health"**.
4. **Opcional — Configurar por defecto vía `local.properties` (al compilar):**
   ```properties
   TEQGASTOS_API_BASE_URL=https://xxxx.ngrok-free.app/api/v1/
   ```
5. **Audita las llamadas en vivo:** abre `http://127.0.0.1:4040` en tu navegador para ver cada petición (`POST /auth/login`, `POST /rendiciones`, `PATCH /estado`, `GET /teqruta/traslados/ultimo`, `POST /finanzas/erp/exportar`) con sus headers automáticos (`ngrok-skip-browser-warning: true` y `Authorization: Bearer <JWT>`). Si el túnel se desconecta, la app continúa operando en modo **Offline-First** con Room v2 y sincroniza al presionar **Sync API**.

---

## 🏢 Descripción del Caso de Negocio: "TeqGastos - TEQMED SPA"

**TEQMED SPA** es una empresa de ingeniería biomédica y soporte técnico en terreno cuyos especialistas realizan mantenciones preventivas y reparaciones de equipamiento clínico en hospitales y centros de salud del sur de Chile.

**TeqGastos** digitaliza de principio a fin las rendiciones de viáticos mediante:
- Conversión en vivo de **UF** y **USD** vía `https://mindicador.cl/api` (con caché local Room y fallback offline).
- Evidencia fotográfica con **Cámara Nativa (`FileProvider`)** y **GPS (`FusedLocationProviderClient`)** enriquecido con dirección postal real desde **OpenStreetMap Nominatim**.
- Validación preventiva de RUT, folios únicos anti-duplicidad, antigüedad máxima de 5 días y topes por categoría.
- Sincronización REST con **TeqRuta**, auditoría de **Jefatura** y cierre contable **Finanzas** (`.CSV` + `POST /finanzas/erp/exportar`).

---

## 📏 Reglas de Negocio y Topes Corporativos Evaluados

| Categoría | Tope Máximo (CLP) | Validación Aplicada |
| :--- | :---: | :--- |
| **Alimentación** (`ALIMENTACION`) | `$15.000 CLP` | Conversión previa a CLP con tasa en vivo `mindicador.cl` (o respaldo offline) + tope |
| **Alojamiento** (`ALOJAMIENTO`) | `$65.000 CLP` | Conversión previa a CLP + validación de tope |
| **Peaje / Estacionamiento** (`PEAJE_ESTACIONAMIENTO`) | `$25.000 CLP` | Conversión previa a CLP + validación de tope |
| **Combustible** (`COMBUSTIBLE`) | `$60.000 CLP` | Conversión previa a CLP + validación de tope |
| **Insumos de Emergencia** (`INSUMOS`) | `$50.000 CLP` | Conversión previa a CLP + validación de tope |

---

## 🔑 Credenciales de Prueba por Rol (Defensa en Vivo)

La pantalla de inicio de sesión ([`LoginScreen.kt`](app/src/main/java/cl/duoc/teqgastos/ui/screens/auth/LoginScreen.kt)) incluye el **Selector Rápido de Rol** y el panel desplegable de conexión **Mock / ngrok**:

| Rol | Usuario | Correo Electrónico | Contraseña | Funcionalidades Principales |
| :--- | :--- | :--- | :--- | :--- |
| **TÉCNICO** | Carlos Muñoz | `tecnico@teqmed.cl` | `123456` | Crear carpetas de rendición, **Importar Traslado TeqRuta (API/Offline)**, capturar **Foto con Cámara**, capturar **GPS + Dirección Nominatim**, convertir **UF/USD en vivo (`mindicador.cl`)**, sincronizar con servidor y enviar a Jefatura. |
| **JEFATURA** | Andrea Soto | `jefatura@teqmed.cl` | `123456` | Sincronizar bandeja API, auditar rendiciones con desglose de fotos, coordenadas + dirección GPS y cumplimiento de topes; **Aprobar**, **Observar** o **Rechazar** vía `PATCH /rendiciones/{id}/estado`. |
| **FINANZAS** | Roberto Gómez | `finanzas@teqmed.cl` | `123456` | Filtrar rendiciones `APROBADA`, sincronizar aprobaciones, registrar código de transferencia, notificar lote vía `POST /finanzas/erp/exportar` y **Exportar a ERP (`.CSV`)** con `Intent.ACTION_SEND`. |

---

## 📂 Estructura de Paquetes del Proyecto

```text
app/src/main/java/cl/duoc/teqgastos/
├── MainActivity.kt                                # Inicializa TeqGastosContainer y monta AppNavGraph
├── data/
│   ├── di/TeqGastosContainer.kt                   # Contenedor DI unificado (Room v2 + 3 clientes Retrofit + ngrok)
│   ├── local/
│   │   ├── AppDatabase.kt                         # Room Database v2 + SeedCallback
│   │   ├── dao/TeqGastosDao.kt                    # Flows reactivos, anti-duplicados, caché UF/USD y Sync Queue
│   │   └── entities/                              # UsuarioEntity, RendicionEntity, GastoEntity, IndicadorCacheEntity
│   ├── remote/
│   │   ├── core/                                  # ApiResult, SafeApiCall, ApiConfig/ApiRuntimeConfig, AuthInterceptor,
│   │   │                                          # UserAgentInterceptor, SessionTokenProvider, NetworkMonitor, RetrofitClientFactory
│   │   ├── dto/                                   # MindicadorDtos, NominatimDtos, TeqGastosApiDtos (@Serializable)
│   │   ├── api/                                   # MindicadorApiService, NominatimApiService, TeqGastosApiService
│   │   ├── mapper/                                # IndicadoresMapper, GeocodingMapper, RendicionMapper
│   │   ├── datasource/                            # IndicadoresRemoteDataSource, GeocodingRemoteDataSource, TeqGastosRemoteDataSource
│   │   └── mock/TeqGastosMockInterceptor.kt       # Interceptor REST demo autónomo (se desactiva al conectar ngrok)
│   └── repository/TeqGastosRepository.kt          # Fuente única de verdad Offline-First + sincronización APIs
├── domain/
│   ├── model/                                     # TasasCambio, UbicacionResuelta, SyncStatus
│   └── validators/                                # AuthValidator, GastoValidator
├── ui/
│   ├── components/                                # TeqFigmaComponents, ValidatedTextField, TeqAdaptiveSections (Panel API/ngrok)
│   ├── navigation/AppNavGraph.kt                  # Grafo Compose con ApiConfigViewModel y Repository compartidos
│   ├── screens/
│   │   ├── api/ApiConfigViewModel.kt              # Control central de URL ngrok, /health, tasas en vivo y Sync global
│   │   ├── auth/                                  # AuthViewModel + LoginScreen (con panel rápido ngrok)
│   │   ├── tecnico/                               # TecnicoViewModel + TecnicoHomeScreen + FormularioGastoScreen
│   │   ├── jefatura/                              # JefaturaViewModel + JefaturaScreen
│   │   └── finanzas/                              # FinanzasViewModel + FinanzasScreen
│   └── theme/TeqTheme.kt                          # Tokens visuales corporativos Figma
└── utils/                                         # NativeResourcesHelper (Cámara/GPS) + CsvExporter

app/src/test/java/cl/duoc/teqgastos/               # Suite completa de Pruebas Unitarias (JUnit 4 + Coroutines + MockWebServer)
├── data/
│   ├── remote/
│   │   ├── core/SafeApiCallTest.kt                # Reintentos backoff, mapeo HTTP/Red/JSON, URLs ngrok y JWT provider
│   │   ├── api/MindicadorApiServiceTest.kt        # MockWebServer: parsing UF/USD, headers y errores 500/JSON
│   │   ├── api/NominatimApiServiceTest.kt         # MockWebServer: reverse geocoding, User-Agent y fallbacks
│   │   ├── api/TeqGastosApiServiceTest.kt         # MockWebServer: ngrok-skip-browser-warning, DynamicBaseUrl y MockInterceptor
│   │   ├── mapper/RendicionMapperTest.kt          # Mappers bidireccionales DTO <-> Entity y TeqRuta
│   │   └── mapper/IndicadoresYGeocodingMapperTest.kt # Mappers mindicador.cl, Nominatim y SyncEstado
│   └── repository/
│       ├── FakeTeqGastosDao.kt                    # Double en memoria con soporte Room v2 (caché + sync)
│       ├── TeqGastosRepositoryTest.kt             # Consultas por rol, anti-duplicidad y lotes ERP
│       └── TeqGastosApiRepositoryTest.kt          # Caché TTL mindicador, login JWT/offline, cola PENDIENTE_SYNC -> SINCRONIZADO
├── domain/validators/                             # AuthValidatorTest, GastoValidatorTest
├── ui/screens/
│   ├── api/ApiConfigViewModelTest.kt              # Validación URL ngrok, prueba /health, tasas en vivo y sync global
│   ├── auth/AuthViewModelTest.kt                  # Login offline + JWT API y revocación al cerrar sesión
│   ├── tecnico/TecnicoViewModelTest.kt            # Formulario, tasas dinámicas, Nominatim GPS, TeqRuta y duplicados
│   ├── jefatura/JefaturaViewModelTest.kt          # Auditoría de topes, resoluciones y sync API
│   └── finanzas/FinanzasViewModelTest.kt          # Consolidado, cierre ERP API con lote remoto y filtros
└── utils/MainDispatcherRule.kt                    # Regla JUnit 4 para Dispatchers.Main en pruebas de ViewModels
```

---

## 🧪 Suite de Pruebas Unitarias (Kotlin + `MockWebServer`)

| Componente Evaluado | Archivo(s) de Prueba | Casos Verificados |
| :--- | :--- | :--- |
| **Core de Red y `ngrok`** | [`SafeApiCallTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/core/SafeApiCallTest.kt) | `ApiResult`, no-reintento en `HTTP 401`, recuperación con backoff en `HTTP 503` / `IOException`, `SerializationException`, detección/normalización de URLs `ngrok` y `InMemorySessionTokenProvider`. |
| **API `mindicador.cl`** | [`MindicadorApiServiceTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/api/MindicadorApiServiceTest.kt) | `MockWebServer`: parsing real de `UF` y `USD`, headers `User-Agent`/`Accept-Language`, fallback ante nulos, `HTTP 500` y JSON corrupto. |
| **API `Nominatim` GPS** | [`NominatimApiServiceTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/api/NominatimApiServiceTest.kt) | `MockWebServer`: query params `lat`/`lon`/`format=jsonv2`, `User-Agent`, mapeo de calle+ciudad y fallback a `display_name`. |
| **API `TeqGastos` + `ngrok`** | [`TeqGastosApiServiceTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/api/TeqGastosApiServiceTest.kt) | `MockWebServer`: verificación de `ngrok-skip-browser-warning: true`, `Authorization: Bearer`, `DynamicBaseUrlInterceptor`, y flujo completo sobre `TeqGastosMockInterceptor`. |
| **Mappers DTO ↔ Entity** | [`RendicionMapperTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/mapper/RendicionMapperTest.kt)<br>[`IndicadoresYGeocodingMapperTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/remote/mapper/IndicadoresYGeocodingMapperTest.kt) | Conversión bidireccional de Usuarios, Rendiciones (`remoteId`, `syncStatus`), Gastos (`direccionGps`), TeqRuta, tasas `mindicador.cl` y direcciones `Nominatim`. |
| **Repositorio Offline-First** | [`TeqGastosRepositoryTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosRepositoryTest.kt)<br>[`TeqGastosApiRepositoryTest.kt`](app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosApiRepositoryTest.kt) | Caché TTL de `mindicador.cl`, fallback offline, login híbrido JWT/Room, cola `PENDIENTE_SYNC` → `SINCRONIZADO`, anti-duplicidad y exportación ERP API. |
| **Validadores de Dominio** | [`AuthValidatorTest.kt`](app/src/test/java/cl/duoc/teqgastos/domain/validators/AuthValidatorTest.kt)<br>[`GastoValidatorTest.kt`](app/src/test/java/cl/duoc/teqgastos/domain/validators/GastoValidatorTest.kt) | Correos corporativos, RUT chileno, folios numéricos, regla de 5 días, conversor multimoneda y topes por categoría. |
| **ViewModels (Todos los Roles + API)** | [`ApiConfigViewModelTest.kt`](app/src/test/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModelTest.kt)<br>[`AuthViewModelTest.kt`](app/src/test/java/cl/duoc/teqgastos/ui/screens/auth/AuthViewModelTest.kt)<br>[`TecnicoViewModelTest.kt`](app/src/test/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoViewModelTest.kt)<br>[`JefaturaViewModelTest.kt`](app/src/test/java/cl/duoc/teqgastos/ui/screens/jefatura/JefaturaViewModelTest.kt)<br>[`FinanzasViewModelTest.kt`](app/src/test/java/cl/duoc/teqgastos/ui/screens/finanzas/FinanzasViewModelTest.kt) | Configuración y `/health` de `ngrok`, sesión JWT, tasas dinámicas UF/USD, dirección GPS Nominatim, TeqRuta, auditoría de topes y cierre ERP API. |

### 🏃‍♂️ Ejecución de las Pruebas Unitarias desde Terminal

```bash
# Ejecutar la suite completa de pruebas unitarias (Debug)
./gradlew testDebugUnitTest

# Ejecutar únicamente las pruebas de la capa de APIs (Retrofit + MockWebServer + ngrok)
./gradlew testDebugUnitTest --tests "cl.duoc.teqgastos.data.remote.*"
```

---

## 🛠️ Pasos para Compilar y Ejecutar en Android Studio

1. **Clonar el repositorio:**
   ```bash
   git clone https://github.com/hoxtxnDev/Proyecto-semestral.git
   cd Proyecto-semestral
   ```
2. **Abrir en Android Studio:**
   - Seleccionar **File → Open** y elegir la carpeta raíz del proyecto.
   - El proyecto incluye `gradle/gradle-daemon-jvm.properties` (`toolchainVersion=17`) + `foojay-resolver`, por lo que **Gradle 8.12 (AGP 8.7.2 / Kotlin 2.0.21 / KSP)** selecciona o descarga automáticamente un JDK 17 compatible incluso si el equipo tiene Java 25/26 por defecto.
3. **Opcional — Configurar túnel `ngrok`:**
   - Agregar `TEQGASTOS_API_BASE_URL=https://xxxx.ngrok-free.app/api/v1/` en `local.properties`, o ingresarlo directamente en vivo dentro de la app (**Login** o **Ajustes**).
4. **Ejecutar Pruebas Unitarias:**
   ```bash
   ./gradlew testDebugUnitTest
   ```
5. **Compilar y Ejecutar la Aplicación:**
   - Seleccionar un dispositivo físico o emulador con **API 26 (Android 8.0)** o superior (recomendado API 34/35 con acceso a internet para ver `mindicador.cl` y `Nominatim` en vivo) y presionar **Run (`Shift + F10` / `Ctrl + R`)**.
