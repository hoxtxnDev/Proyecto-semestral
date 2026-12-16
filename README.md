# 📱 TeqGastos — Sistema Móvil y Microservicios de Rendición de Gastos en Terreno (TEQMED SPA)

Aplicación móvil nativa para **Android (100% Kotlin + Jetpack Compose + Material Design 3)** integrada de extremo a extremo con **Microservicios propios en Spring Boot 3 (Java 17 + JPA + Base de Datos H2 persistente)** —incluyendo **todos los Combo Boxes alimentados desde base de datos vía API REST**— y **APIs REST externas (`mindicador.cl` y `OpenStreetMap Nominatim`)**, con persistencia **Offline-First en Room v2**, **123 pruebas unitarias Android (`JUnit 4 + MockK + MockWebServer`, 100% cobertura de líneas, métodos y clases y 99,68% de instrucciones JaCoCo) + 5 suites de pruebas Spring Boot (`mvnw test`)** y **APK de producción firmado digitalmente con llave `.jks`**.

> 🎯 **Acceso rápido para revisión y presentación:** consulta la [**Guía de Presentación y Evidencias Técnicas (`docs/07_GUIA_PRESENTACION_Y_EVIDENCIAS.md`)**](docs/07_GUIA_PRESENTACION_Y_EVIDENCIAS.md) con enlaces directos a todos los Combo Boxes desde API, las pruebas unitarias, el APK firmado y las 4 consolas `h2-console`.

---

## 1. 🏷️ Nombre del Proyecto y Contexto de Negocio

- **Nombre del Proyecto:** **TeqGastos** (*Sistema Corporativo de Rendición, Auditoría y Reembolso de Gastos en Terreno*).
- **Organización Caso de Estudio:** **TEQMED SPA** (Ingeniería Biomédica y Soporte Clínico en Hospitales del Sur de Chile — Sede Concepción, Región del Biobío).
- **Asignatura:** `DSY1105 — Desarrollo de Aplicaciones Móviles` (Duoc UC).

---

## 2. 👤 Propietario y Autor del Proyecto

| Propietario / Autor | Rol Técnico y Alcance Completo | Repositorio y Gestión |
| :--- | :--- | :--- |
| **Horacio Navarrete** (`hoxtxnDev`) | Desarrollo Full-Stack End-to-End: App Android Kotlin + Jetpack Compose (Material 3 / Cupertino), Arquitectura MVVM + `StateFlow`, Persistencia Room v2 Offline-First, Validaciones puras de Dominio, 5 Microservicios Spring Boot 3 + H2 (`api-gateway`, `auth-service`, `rendiciones-service`, `teqruta-service`, `finanzas-erp-service`), Integración APIs Externas (`mindicador.cl` y Nominatim), Recursos Nativos (Cámara/GPS), Pruebas Unitarias (`123` Android + `5` suites Spring Boot, JaCoCo `100%` líneas/métodos/clases) y Firma Digital `.jks` / APK Release | GitHub ([`hoxtxnDev/Proyecto-semestral`](https://github.com/hoxtxnDev/Proyecto-semestral)) |

---

## 3. ⚙️ Funcionalidades Principales y Operaciones CRUD Completas

La aplicación soporta **operaciones CRUD completas en tiempo real (`Create`, `Read`, `Update`, `Delete`)** conectadas tanto a la base local **Room SQLite** como a los **Microservicios Spring Boot**:

### Operaciones CRUD Integradas (Frontend Móvil ↔ Microservicios Spring Boot ↔ BD H2)
- **Create (`POST`):** Creación de carpetas de rendición (`POST /api/v1/rendiciones`), registro de boletas con foto y GPS (`POST /api/v1/rendiciones/{id}/gastos`), e importación automática de traslados TeqRuta.
- **Read (`GET`):** Consulta reactiva de rendiciones filtradas por rol/estado (`GET /api/v1/rendiciones`), último traslado clínico (`GET /api/v1/teqruta/traslados/ultimo`), indicadores económicos y salud del backend (`GET /api/v1/health`).
- **Update (`PUT` / `PATCH`):** Edición en vivo de Centro de Costo y Medio de Pago desde la tarjeta de carpeta (`PUT /api/v1/rendiciones/{id}`), más cambio de estado en flujo de aprobación y cierre contable (`PATCH /api/v1/rendiciones/{id}/estado`).
- **Delete (`DELETE`):** Eliminación física de carpetas editables en cascada (`DELETE /api/v1/rendiciones/{id}`) y eliminación individual de boletas (`DELETE /api/v1/rendiciones/{id}/gastos/{gastoId}`).

### Funcionalidades por Rol y Reglas Corporativas

| Rol | Usuario Demo | Correo | Clave | Funcionalidades Clave |
| :--- | :--- | :--- | :---: | :--- |
| **TÉCNICO** | Carlos Muñoz | `tecnico@teqmed.cl` | `123456` | Crear, editar y eliminar carpetas; importar traslado **TeqRuta**; capturar **Foto con Cámara (`FileProvider`)** y **GPS + Dirección Nominatim**; convertir **UF/USD en vivo (`mindicador.cl`)**; validar RUT, folio único, plazo de 5 días y topes CLP; enviar a Jefatura. |
| **JEFATURA** | Andrea Soto | `jefatura@teqmed.cl` | `123456` | Sincronizar bandeja con microservicio, auditar boletas con miniatura fotográfica, coordenadas GPS y cumplimiento automático de topes; **Aprobar**, **Observar** o **Rechazar** con comentario obligatorio validado. |
| **FINANZAS** | Roberto Gómez | `finanzas@teqmed.cl` | `123456` | Filtrar rendiciones `APROBADA` vs histórico `PAGADA_ERP`, validar código de transferencia, ejecutar cierre contable contra `finanzas-erp-service` y exportar nómina física **`.CSV`** mediante `Intent.ACTION_SEND`. |

**Topes Corporativos Validados Automáticamente en CLP (`GastoValidator`):**
- **Alimentación (`ALIMENTACION`):** `$15.000 CLP`
- **Peaje / Estacionamiento (`PEAJE_ESTACIONAMIENTO`):** `$25.000 CLP`
- **Insumos de Emergencia (`INSUMOS`):** `$50.000 CLP`
- **Combustible (`COMBUSTIBLE`):** `$60.000 CLP`
- **Alojamiento (`ALOJAMIENTO`):** `$65.000 CLP`

---

## 4. 🌐 Endpoints Utilizados (APIs Externas y Microservicios Propios)

### 4.1 APIs Externas Públicas (Consumidas con Retrofit 2.11 + Kotlinx Serialization)

| API Externa | Método y Endpoint | Propósito en la App Móvil | Integración UI y Resiliencia |
| :--- | :--- | :--- | :--- |
| **Mindicador Chile** | `GET https://mindicador.cl/api` | Obtiene valores oficiales del día para **UF** y **Dólar Observado (USD)** en CLP. | Tarjeta en vivo en `FormularioGastoScreen` y `Ajustes` para convertir boletas en UF/USD antes de evaluar topes. Caché Room con TTL de 6h + fallback offline. |
| **OpenStreetMap Nominatim** | `GET https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat={lat}&lon={lon}` | Geocodificación inversa de coordenadas GPS del técnico a calle, barrio y ciudad. | Se muestra bajo el mapa/coordenadas en `FormularioGastoScreen` y en la auditoría de Jefatura sin interferir con los datos locales ni microservicios propios. |

### 4.2 Microservicios Propios en Spring Boot 3.3.5 (`backend-microservicios/`)

El backend propio está construido como proyecto multimódulo Maven con **Java 17, Spring Boot 3.3.5, Spring Data JPA y Bases de Datos H2 persistentes en disco** (con consolas web `/h2-console` habilitadas):

| Módulo Spring Boot | Puerto | Base de Datos Activa | Endpoints Expuestos (vía API Gateway `:8080`) |
| :--- | :---: | :--- | :--- |
| **`api-gateway`** | `:8080` | — (Gateway MVC) | Punto único para la app Android (`http://10.0.2.2:8080/api/v1/` o túnel `ngrok`). Expone `GET /api/v1/health` y enruta hacia `:8081`–`:8084`. |
| **`auth-service`** | `:8081` | `jdbc:h2:file:./data/teqgastos_auth_db` | `POST /api/v1/auth/login` (emite token JWT y perfil por rol)<br>`GET /api/v1/auth/usuarios`<br>`GET /api/v1/auth/health` |
| **`rendiciones-service`** | `:8082` | `jdbc:h2:file:./data/teqgastos_rendiciones_db` | `GET /api/v1/catalogos` (**Combo Boxes dinámicos**: Centros de Costo, Medios de Pago, Categorías + Topes CLP, Monedas y Motivos de Revisión desde tabla `CATALOGO_OPCIONES`)<br>`POST /api/v1/catalogos` y `DELETE /api/v1/catalogos/{id}` (CRUD de opciones de Combo Box)<br>`GET /api/v1/rendiciones?rol={rol}&estado={estado}` (**Read**)<br>`GET /api/v1/rendiciones/{id}` (**Read**)<br>`POST /api/v1/rendiciones` (**Create**)<br>`PUT /api/v1/rendiciones/{id}` (**Update** Centro Costo / Medio Pago)<br>`PATCH /api/v1/rendiciones/{id}/estado` (**Update** Flujo Jefatura / Finanzas)<br>`DELETE /api/v1/rendiciones/{id}` (**Delete** carpeta + cascada)<br>`POST /api/v1/rendiciones/{id}/gastos` (**Create** boleta)<br>`DELETE /api/v1/rendiciones/{id}/gastos/{gastoId}` (**Delete** boleta) |
| **`teqruta-service`** | `:8083` | `jdbc:h2:file:./data/teqgastos_teqruta_db` | `GET /api/v1/teqruta/traslados/ultimo?tecnicoId={id}`<br>`GET /api/v1/teqruta/traslados` |
| **`finanzas-erp-service`** | `:8084` | `jdbc:h2:file:./data/teqgastos_finanzas_erp_db` | `POST /api/v1/finanzas/erp/exportar` (registra lote contable e invoca inter-servicio `PATCH` sobre `rendiciones-service` para marcar `PAGADA_ERP`)<br>`GET /api/v1/finanzas/erp/lotes` |

---

## 5. 🚀 Pasos para Ejecutar el Proyecto Completo

### Paso 1 — Clonar el Repositorio
```bash
git clone https://github.com/hoxtxnDev/Proyecto-semestral.git
cd Proyecto-semestral
```

### Paso 2 — Iniciar los Microservicios Spring Boot (Local o con `ngrok`)
En Windows, ejecuta con doble clic o desde terminal dentro de `backend-microservicios`:
```bat
# Opción A: Levantar los 5 microservicios + túnel HTTPS ngrok automáticamente (recomendado)
cd backend-microservicios
iniciar-con-ngrok.bat

# Opción B: Levantar solo los 5 microservicios locales (para usar 10.0.2.2:8080 sin ngrok)
cd backend-microservicios
iniciar-microservicios.bat
```
*(En Linux/macOS: `cd backend-microservicios && chmod +x iniciar-microservicios.sh && ./iniciar-microservicios.sh`. Para detener todo en Windows: `detener-microservicios.bat`.)*

- Verifica el Gateway en navegador o consola: `http://localhost:8080/api/v1/health` y `http://localhost:8080/api/v1/catalogos`
- Inspector de peticiones HTTP en vivo (`ngrok`): `http://127.0.0.1:4040/inspect/http`
- **Consolas Web H2 (`h2-console`) activas** *(Driver `org.h2.Driver`, usuario `sa`, contraseña vacía)*:
  - **Auth (`:8081`):** `http://localhost:8081/h2-console` → `jdbc:h2:file:./data/teqgastos_auth_db` (`USUARIOS`)
  - **Rendiciones y Catálogos (`:8082`):** `http://localhost:8082/h2-console` → `jdbc:h2:file:./data/teqgastos_rendiciones_db` (`CATALOGO_OPCIONES`, `RENDICIONES`, `GASTOS`)
  - **TeqRuta (`:8083`):** `http://localhost:8083/h2-console` → `jdbc:h2:file:./data/teqgastos_teqruta_db` (`TRASLADOS_BIOBIO`)
  - **Finanzas ERP (`:8084`):** `http://localhost:8084/h2-console` → `jdbc:h2:file:./data/teqgastos_finanzas_erp_db` (`LOTES_CONTABLES_ERP`)

### Paso 3 — Configurar tu Propia URL de `ngrok` y Ejecutar la App Móvil
1. Abre la carpeta raíz `Proyecto-semestral` en **Android Studio** (`gradle/gradle-daemon-jvm.properties` configura automáticamente **JDK 17**).
2. **Dónde poner tu propia URL de `ngrok` (2 opciones):**
   - **Opción 1 — Fija al compilar (`local.properties` en la raíz del proyecto):**
     ```properties
     TEQGASTOS_API_BASE_URL=https://<TU-URL-DE-NGROK>/api/v1/
     ```
     *(Leída automáticamente por [`app/build.gradle.kts`](app/build.gradle.kts) hacia `BuildConfig.TEQGASTOS_API_BASE_URL`.)*
   - **Opción 2 — En vivo dentro de la app (sin recompilar):** en **Login** (tarjeta *"API REST"*) o en **Ajustes**, pega tu URL exacta de `Forwarding` de `ngrok` terminada en `/api/v1/` (fijándote si termina en `.ngrok-free.dev` o `.ngrok-free.app`) y presiona **"Conectar ngrok"** *(o **"Spring Boot (10.0.2.2:8080)"** si pruebas local sin `ngrok`)*.
   - **En `backend-microservicios/` no debes cambiar ninguna URL.** Ver instructivo completo en [`docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md`](docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md).
3. Ejecuta la app (`Run 'app'`) en un emulador o dispositivo Android **API 26+**: al conectar, todos los **Combo Boxes** y el CRUD operan en vivo contra Spring Boot + H2.

### Paso 4 — Ejecutar las Pruebas Unitarias y el Reporte de Cobertura
```bash
# 1. Pruebas unitarias Android (123 tests con JUnit 4 + MockK + MockWebServer) + Reporte JaCoCo
./gradlew testDebugUnitTest jacocoLogicTestReport

# 2. Pruebas de integración y unitarias de los 5 microservicios Spring Boot (Maven Wrapper incluido)
cd backend-microservicios && ./mvnw test
```
*(En Windows también puedes ejecutar `backend-microservicios\run-tests.bat`.)*

**Resultados verificados de Cobertura de Lógica (`app/build/reports/jacoco/jacocoLogicTestReport/html/index.html`):**
- **Total de Pruebas Móviles:** `123 pruebas` en `18 suites` (`0 fallos`, `0 errores`) + **5 suites de pruebas Spring Boot** (`AuthControllerTest`, `RendicionesIntegrationTest`, `TeqRutaServiceTest`, `FinanzasErpServiceTest`, `ApiGatewayApplicationTest`).
- **Cobertura de Líneas (JaCoCo):** **`100,00%`** (`2.421 / 2.421` líneas cubiertas).
- **Cobertura de Métodos (JaCoCo):** **`100,00%`** (`489 / 489` métodos cubiertos).
- **Cobertura de Clases (JaCoCo):** **`100,00%`** (`62 / 62` clases de lógica evaluadas).
- **Cobertura de Instrucciones (JaCoCo):** **`99,68%`** (`16.327 / 16.379`).

### Paso 5 — Verificar Persistencia en Vivo con H2 Console (`h2-console`)
Con los microservicios levantados, abre cualquiera de las 4 consolas web H2 en tu navegador usando **`User Name: sa`** y **`Password:` vacía**:

| Microservicio | URL Consola H2 | JDBC URL | Consultas SQL de Verificación |
| :--- | :--- | :--- | :--- |
| **Auth (`:8081`)** | `http://localhost:8081/h2-console` | `jdbc:h2:file:./data/teqgastos_auth_db` | `SELECT * FROM USUARIOS;` |
| **Rendiciones + Catálogos (`:8082`)** | `http://localhost:8082/h2-console` | `jdbc:h2:file:./data/teqgastos_rendiciones_db` | `SELECT * FROM CATALOGO_OPCIONES;`<br>`SELECT * FROM RENDICIONES;`<br>`SELECT * FROM GASTOS;` |
| **TeqRuta (`:8083`)** | `http://localhost:8083/h2-console` | `jdbc:h2:file:./data/teqgastos_teqruta_db` | `SELECT * FROM TRASLADOS_BIOBIO;` |
| **Finanzas ERP (`:8084`)** | `http://localhost:8084/h2-console` | `jdbc:h2:file:./data/teqgastos_finanzas_erp_db` | `SELECT * FROM LOTES_CONTABLES_ERP;` |

---

## 6. 🔐 Generación de APK Firmado Digitalmente y Seguridad de Llaves (`.jks`)

Por buenas prácticas de seguridad en repositorios públicos, **ni la llave privada `.jks` ni las contraseñas en `keystore.properties` se exponen en Git** (excluidas en `.gitignore`). El repositorio incluye la plantilla segura, la configuración en Gradle leyendo credenciales locales/variables de entorno y el APK ya firmado y verificable:

| Artefacto | Ruta | Detalle Técnico |
| :--- | :--- | :--- |
| **APK Release Firmado** | [`apk-firmado/teqgastos-v1.0-release-signed.apk`](apk-firmado/teqgastos-v1.0-release-signed.apk) | Compilado en variante `release` y firmado con **APK Signature Scheme v2 y v3**. |
| **Plantilla de Firma Segura** | [`keystore.properties.example`](keystore.properties.example) | Copiar localmente como `keystore.properties` (ignorado por Git) o definir `TEQGASTOS_KEYSTORE_PASSWORD`, `TEQGASTOS_KEY_ALIAS` y `TEQGASTOS_KEY_PASSWORD`. |
| **Almacén de Claves Local (`.jks`)** | `app/keystore/teqgastos-release.jks` *(solo local, excluido por `.gitignore`)* | Keystore `PKCS12` RSA `2048 bits`, validez `10.000 días`, alias `teqgastos_key`. |
| **Configuración Gradle** | [`app/build.gradle.kts`](app/build.gradle.kts) | Bloque `signingConfigs` sin contraseñas hardcodeadas, asociado a `buildTypes.release` con `enableV1Signing`, `enableV2Signing` y `enableV3Signing`. |

### Huella Digital del Certificado y Comandos de Verificación
- **Propietario / Emisor (DN):** `CN=TeqGastos Mobile, OU=Desarrollo de Aplicaciones Moviles DSY1105, O=TEQMED SPA, L=Concepcion, ST=Biobio, C=CL`
- **Algoritmo:** `SHA256withRSA` (`RSA 2048 bits`)
- **SHA-256 Digest:** `33:86:87:2D:91:DE:BF:91:50:2C:EE:8E:F9:52:0D:48:85:70:D4:A1:EA:46:52:9A:8F:9B:92:53:76:F0:1E:0F`

Para regenerar y verificar el APK firmado desde terminal:
```bash
# Generar APK Release firmado
./gradlew assembleRelease

# Verificar firma digital con apksigner del Android SDK
apksigner verify --verbose --print-certs apk-firmado/teqgastos-v1.0-release-signed.apk
```

---

## 📚 Documentación Detallada en [`docs/`](docs/)

1. 🏛️ [**`docs/01_ARQUITECTURA_Y_PATRONES.md`**](docs/01_ARQUITECTURA_Y_PATRONES.md) — Patrones MVVM, StateFlow, Offline-First Repository, Validator, DI Container e Interceptors.
2. 📋 [**`docs/02_REQUERIMIENTOS_RF_RNF.md`**](docs/02_REQUERIMIENTOS_RF_RNF.md) — Requerimientos Funcionales (`RF-01` a `RF-15`) y No Funcionales (`RNF-01` a `RNF-10`).
3. 🔄 [**`docs/03_FLUJO_MVP_Y_TRAZABILIDAD_IEE.md`**](docs/03_FLUJO_MVP_Y_TRAZABILIDAD_IEE.md) — Máquina de estados, diagramas de secuencia y trazabilidad de indicadores.
4. 📱 [**`docs/04_ADAPTABILIDAD_ANDROID_IOS_Y_GUIA_TESTING.md`**](docs/04_ADAPTABILIDAD_ANDROID_IOS_Y_GUIA_TESTING.md) — Adaptabilidad Material 3 / Cupertino HIG y pruebas manuales.
5. 🌐 [**`docs/05_ARQUITECTURA_APIS_Y_MODULOS.md`**](docs/05_ARQUITECTURA_APIS_Y_MODULOS.md) — Contratos REST, serialización Kotlinx y cola `PENDIENTE_SYNC`.
6. 🔗 [**`docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md`**](docs/06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md) — Guía para exponer el API Gateway `:8080` hacia dispositivos físicos con `ngrok`.
7. 🎯 [**`docs/07_GUIA_PRESENTACION_Y_EVIDENCIAS.md`**](docs/07_GUIA_PRESENTACION_Y_EVIDENCIAS.md) — Índice rápido de evidencias técnicas: Combo Boxes desde API, 5 suites Spring Boot + 123 tests Android (JaCoCo `100%` líneas/métodos/clases, `99,68%` instrucciones), APK firmado y consolas `h2-console`.
