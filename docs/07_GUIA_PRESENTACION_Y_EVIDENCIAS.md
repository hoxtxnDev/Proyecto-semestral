# 🎯 7. Guía de Presentación y Evidencias Técnicas — TeqGastos (TEQMED SPA)

**Autor / Propietario:** Horacio Navarrete (`hoxtxnDev`)  

Documento índice de verificación rápida con **enlaces directos al código, comandos exactos y evidencias comprobables** de cada requisito técnico del proyecto **TeqGastos** (Android Kotlin/Compose + 5 Microservicios Spring Boot 3 + BD H2 + APIs externas + APK firmado).

> **Documentación relacionada del repositorio:**
> - [README principal](../README.md) · [01 Arquitectura y Patrones](01_ARQUITECTURA_Y_PATRONES.md) · [02 Requerimientos RF/RNF](02_REQUERIMIENTOS_RF_RNF.md) · [03 Flujo MVP](03_FLUJO_MVP_Y_TRAZABILIDAD_IEE.md) · [04 Testing y Adaptabilidad](04_ADAPTABILIDAD_ANDROID_IOS_Y_GUIA_TESTING.md) · [05 Arquitectura de APIs](05_ARQUITECTURA_APIS_Y_MODULOS.md) · [06 Instructivo ngrok y Microservicios](06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md)

---

## 1. 🔌 Funcionamiento End-to-End y Combo Boxes Alimentados desde la API (BD H2)

Todos los **Combo Boxes** de la aplicación móvil se cargan dinámicamente desde los microservicios Spring Boot y su base de datos H2 (sin listas fijas en la UI), usando el componente reutilizable [`TeqApiComboBox`](../app/src/main/java/cl/duoc/teqgastos/ui/components/TeqFigmaComponents.kt#L533).

### 1.1 Backend: Tabla H2 + Endpoints REST de Catálogos y Usuarios
| Elemento | Archivo en el Repositorio | Qué hace |
| :--- | :--- | :--- |
| **Entidad JPA `CATALOGO_OPCIONES`** | [`CatalogoOpcionJpaEntity.java`](../backend-microservicios/rendiciones-service/src/main/java/cl/duoc/teqgastos/rendiciones/entity/CatalogoOpcionJpaEntity.java) | Tabla H2 persistente con `tipo`, `codigo`, `etiqueta`, `tope_maximo_clp`, `subtitulo` y `orden`. |
| **Repositorio Spring Data JPA** | [`CatalogoOpcionRepository.java`](../backend-microservicios/rendiciones-service/src/main/java/cl/duoc/teqgastos/rendiciones/repository/CatalogoOpcionRepository.java) | Consulta y mantiene las opciones dinámicas en `teqgastos_rendiciones_db`. |
| **Lógica de Catálogos y Semilla** | [`TeqRendicionManager.java`](../backend-microservicios/rendiciones-service/src/main/java/cl/duoc/teqgastos/rendiciones/service/TeqRendicionManager.java) | Entrega `centros_costo`, `medios_pago`, `categorias_gasto` (con topes CLP), `monedas` y `motivos_revision`. |
| **Controlador REST (`/api/v1/catalogos`)** | [`TeqRendicionRoutes.java`](../backend-microservicios/rendiciones-service/src/main/java/cl/duoc/teqgastos/rendiciones/controller/TeqRendicionRoutes.java#L29-L36) | Expone `GET /api/v1/catalogos`, `POST /api/v1/catalogos` y `DELETE /api/v1/catalogos/{id}`. |
| **Enrutamiento en API Gateway (`:8080`)** | [`ApiGatewayApplication.java`](../backend-microservicios/api-gateway/src/main/java/cl/duoc/teqgastos/gateway/ApiGatewayApplication.java#L60) | Enruta `/api/v1/catalogos/**` hacia `rendiciones-service (:8082)` y `/api/v1/auth/**` hacia `auth-service (:8081)`. |
| **Interfaz Retrofit en Android** | [`TeqGastosApiService.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/api/TeqGastosApiService.kt) | Consume `GET catalogos`, `GET auth/usuarios` y todos los endpoints CRUD del backend. |

### 1.2 Dónde está cada Combo Box en las Pantallas de la App Android (`TeqApiComboBox`)
| Pantalla | Combo Box cargado desde API | Endpoint que lo alimenta | Ubicación Exacta en Código |
| :--- | :--- | :--- | :--- |
| **Login** | Selector de Usuario Corporativo | `GET /api/v1/auth/usuarios` | [`LoginScreen.kt#L296`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/auth/LoginScreen.kt#L296) |
| **Home Técnico** | Centro de Costo (Crear/Editar Carpeta) | `GET /api/v1/catalogos` (`CENTRO_COSTO`) | [`TecnicoHomeScreen.kt#L654`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoHomeScreen.kt#L654) |
| **Home Técnico** | Medio de Pago (Crear/Editar Carpeta) | `GET /api/v1/catalogos` (`MEDIO_PAGO`) | [`TecnicoHomeScreen.kt#L683`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoHomeScreen.kt#L683) |
| **Formulario de Gasto** | Carpeta de Rendición Destino | `GET /api/v1/rendiciones` | [`FormularioGastoScreen.kt#L258`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/FormularioGastoScreen.kt#L258) |
| **Formulario de Gasto** | Categoría de Gasto + Tope CLP | `GET /api/v1/catalogos` (`CATEGORIA_GASTO`) | [`FormularioGastoScreen.kt#L359`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/FormularioGastoScreen.kt#L359) |
| **Formulario de Gasto** | Moneda (`CLP`, `UF`, `USD`) | `GET /api/v1/catalogos` (`MONEDA`) | [`FormularioGastoScreen.kt#L536`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/FormularioGastoScreen.kt#L536) |
| **Auditoría Jefatura** | Motivo de Observación / Rechazo | `GET /api/v1/catalogos` (`MOTIVO_REVISION`) | [`JefaturaScreen.kt#L628`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/jefatura/JefaturaScreen.kt#L628) |
| **Cierre Finanzas ERP** | Filtro de Centro de Costo | `GET /api/v1/catalogos` (`CENTRO_COSTO`) | [`FinanzasScreen.kt#L355`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/finanzas/FinanzasScreen.kt#L355) |

> **Prueba en vivo del dinamismo:** si se agrega una opción con `POST /api/v1/catalogos` (o se revisa `CATALOGO_OPCIONES` en `h2-console`), aparece automáticamente en el Combo Box correspondiente al sincronizar.

---

## 2. ✅ Pruebas Unitarias y Cobertura de Código (Backend + Móvil)

### 2.1 Las 5 Suites de Pruebas de Microservicios Spring Boot (`mvnw test`)
Ejecutables sin instalar Maven global mediante el Maven Wrapper incluido ([`backend-microservicios/run-tests.bat`](../backend-microservicios/run-tests.bat) o `cd backend-microservicios && .\mvnw.cmd test`):

| # | Microservicio | Archivo de Prueba | Qué valida |
| :-: | :--- | :--- | :--- |
| **1** | `api-gateway` (`:8080`) | [`ApiGatewayApplicationTest.java`](../backend-microservicios/api-gateway/src/test/java/cl/duoc/teqgastos/gateway/ApiGatewayApplicationTest.java) | Salud del Gateway (`/api/v1/health`) y rutas configuradas. |
| **2** | `auth-service` (`:8081`) | [`AuthControllerTest.java`](../backend-microservicios/auth-service/src/test/java/cl/duoc/teqgastos/auth/AuthControllerTest.java) | Login JWT válido (`200`), contraseña errónea (`401`), catálogo de usuarios (`200`). |
| **3** | `rendiciones-service` (`:8082`) | [`RendicionesIntegrationTest.java`](../backend-microservicios/rendiciones-service/src/test/java/cl/duoc/teqgastos/rendiciones/RendicionesIntegrationTest.java) | CRUD completo (`POST/GET/PUT/PATCH/DELETE`) de rendiciones, gastos y catálogos `/api/v1/catalogos`. |
| **4** | `teqruta-service` (`:8083`) | [`TeqRutaServiceTest.java`](../backend-microservicios/teqruta-service/src/test/java/cl/duoc/teqgastos/teqruta/TeqRutaServiceTest.java) | Consulta de traslados clínicos y cálculo peaje/combustible. |
| **5** | `finanzas-erp-service` (`:8084`) | [`FinanzasErpServiceTest.java`](../backend-microservicios/finanzas-erp-service/src/test/java/cl/duoc/teqgastos/erp/FinanzasErpServiceTest.java) | Registro de lotes contables ERP e integración con rendiciones. |

### 2.2 Suite Completa de Pruebas Unitarias Android + Cobertura JaCoCo
Comando para ejecutar y regenerar el reporte HTML de cobertura:
```bash
./gradlew testDebugUnitTest jacocoLogicTestReport
```
- **Resultado verificado:** **`123` pruebas en `18` suites (`0` fallos, `0` errores)** con `JUnit 4`, `MockK`, `MockWebServer` y `kotlinx-coroutines-test`.
- **Cobertura JaCoCo (`app/build/reports/jacoco/jacocoLogicTestReport/html/index.html`):**
  - **Cobertura de Líneas:** **`100,00%`** (`2.421 / 2.421` líneas cubiertas).
  - **Cobertura de Métodos:** **`100,00%`** (`489 / 489` métodos cubiertos).
  - **Cobertura de Clases:** **`100,00%`** (`62 / 62` clases de lógica evaluadas).
  - **Cobertura de Instrucciones:** **`99,68%`** (`16.327 / 16.379` instrucciones).
- **Suites principales:**
  - Dominio y validadores: [`GastoValidatorTest.kt`](../app/src/test/java/cl/duoc/teqgastos/domain/validators/GastoValidatorTest.kt), [`AuthValidatorTest.kt`](../app/src/test/java/cl/duoc/teqgastos/domain/validators/AuthValidatorTest.kt), [`FullLogicCoverageTest.kt`](../app/src/test/java/cl/duoc/teqgastos/domain/FullLogicCoverageTest.kt)
  - APIs REST y Mappers (`MockWebServer`): [`TeqGastosApiServiceTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/api/TeqGastosApiServiceTest.kt), [`MindicadorApiServiceTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/api/MindicadorApiServiceTest.kt), [`NominatimApiServiceTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/api/NominatimApiServiceTest.kt), [`SafeApiCallTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/core/SafeApiCallTest.kt), [`RendicionMapperTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/mapper/RendicionMapperTest.kt), [`IndicadoresYGeocodingMapperTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/remote/mapper/IndicadoresYGeocodingMapperTest.kt)
  - Repositorio Offline-First y ViewModels: [`TeqGastosRepositoryTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosRepositoryTest.kt), [`TeqGastosApiRepositoryTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosApiRepositoryTest.kt), [`TeqGastosCrudAndMockKTest.kt`](../app/src/test/java/cl/duoc/teqgastos/data/repository/TeqGastosCrudAndMockKTest.kt), [`AuthViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/auth/AuthViewModelTest.kt), [`TecnicoViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoViewModelTest.kt), [`JefaturaViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/jefatura/JefaturaViewModelTest.kt), [`FinanzasViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/finanzas/FinanzasViewModelTest.kt), [`ApiConfigViewModelTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModelTest.kt), [`ViewModelsCoverageAndMockKTest.kt`](../app/src/test/java/cl/duoc/teqgastos/ui/screens/ViewModelsCoverageAndMockKTest.kt)

---

## 3. 🔐 APK Release Firmado Digitalmente y Seguridad de Credenciales

| Evidencia | Ubicación / Detalle |
| :--- | :--- |
| **APK Release Firmado (listo para instalar)** | [`apk-firmado/teqgastos-v1.0-release-signed.apk`](../apk-firmado/teqgastos-v1.0-release-signed.apk) (`12,58 MB`, APK Signature Scheme v2 y v3). |
| **Configuración de Firma en Gradle** | [`app/build.gradle.kts`](../app/build.gradle.kts) (bloque `signingConfigs` sin claves hardcodeadas; lee desde `keystore.properties` local o variables de entorno). |
| **Plantilla Segura de Keystore** | [`keystore.properties.example`](../keystore.properties.example) *(la llave privada `.jks` y `keystore.properties` están excluidos en [`.gitignore`](../.gitignore) por buenas prácticas en repositorios públicos)*. |
| **Certificado (DN)** | `CN=TeqGastos Mobile, OU=Desarrollo de Aplicaciones Moviles DSY1105, O=TEQMED SPA, L=Concepcion, ST=Biobio, C=CL` (`SHA256withRSA`, RSA `2048 bits`). |
| **Huella SHA-256 Verificada** | `3386872d91debf91502cee8ef9520d488570d4a1ea46529a8f9b925376f01e0f` |

**Comando para verificar la firma del APK en vivo:**
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs apk-firmado\teqgastos-v1.0-release-signed.apk
```

---

## 4. 🗄️ Bases de Datos H2 en Vivo (`h2-console`) e Inspector HTTP (`ngrok`)

Para auditar en tiempo real las peticiones desde el emulador y los registros guardados en las 4 bases de datos independientes:

- **Arranque en 1 clic:** [`backend-microservicios/iniciar-con-ngrok.bat`](../backend-microservicios/iniciar-con-ngrok.bat) *(para apagar: [`detener-microservicios.bat`](../backend-microservicios/detener-microservicios.bat))*.
- **Inspector de tráfico HTTP en vivo (`ngrok`):** `http://127.0.0.1:4040/inspect/http`
- **Dónde cambiar la URL de `ngrok` en el proyecto:** ver guía detallada en [`06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md`](06_INSTRUCTIVO_NGROK_MICROSERVICIOS.md) (`local.properties` al compilar o Login/Ajustes en vivo vía [`ApiConfig.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiConfig.kt)).

### Acceso a las 4 Consolas Web H2 (Usuario `sa`, Contraseña *vacía*)
| Microservicio | URL Consola H2 | `JDBC URL` Exacta | SQL de Verificación |
| :--- | :--- | :--- | :--- |
| **Auth (`:8081`)** | `http://localhost:8081/h2-console` | `jdbc:h2:file:./data/teqgastos_auth_db` | `SELECT * FROM USUARIOS;` |
| **Rendiciones + Catálogos (`:8082`)** | `http://localhost:8082/h2-console` | `jdbc:h2:file:./data/teqgastos_rendiciones_db` | `SELECT * FROM CATALOGO_OPCIONES;`<br>`SELECT * FROM RENDICIONES;`<br>`SELECT * FROM GASTOS;` |
| **TeqRuta (`:8083`)** | `http://localhost:8083/h2-console` | `jdbc:h2:file:./data/teqgastos_teqruta_db` | `SELECT * FROM TRASLADOS_BIOBIO;` |
| **Finanzas ERP (`:8084`)** | `http://localhost:8084/h2-console` | `jdbc:h2:file:./data/teqgastos_finanzas_erp_db` | `SELECT * FROM LOTES_CONTABLES_ERP;` |

---

## 5. 🌐 Integración de APIs Externas y Recursos Nativos

| Componente | Evidencia en Código | Descripción |
| :--- | :--- | :--- |
| **API `mindicador.cl` (UF/USD en vivo)** | [`MindicadorApiService.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/api/MindicadorApiService.kt) | Convierte montos en UF/USD a CLP en tiempo real con caché Room TTL 6h y fallback offline. |
| **API `OpenStreetMap Nominatim` (GPS → Dirección)** | [`NominatimApiService.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/api/NominatimApiService.kt) | Geocodificación inversa de latitud/longitud a dirección legible. |
| **Cámara (`FileProvider`) + GPS Nativo** | [`NativeResourcesHelper.kt`](../app/src/main/java/cl/duoc/teqgastos/utils/NativeResourcesHelper.kt) | Evidencia fotográfica obligatoria por boleta y captura de coordenadas reales. |
| **Exportación Física `.CSV` ERP** | [`CsvExporter.kt`](../app/src/main/java/cl/duoc/teqgastos/utils/CsvExporter.kt) | Genera nómina contable y dispara cierre contra `finanzas-erp-service (:8084)`, que actualiza `:8082` a `PAGADA_ERP`. |

---

## 6. 🧭 Guion Corto de Demostración en Vivo (5 minutos)

1. **Levantar Backend + `ngrok`:** ejecutar `backend-microservicios\iniciar-con-ngrok.bat`, abrir `http://127.0.0.1:4040/inspect/http` y `http://localhost:8082/h2-console`.
2. **Conectar App y demostrar Combo Boxes API:** pegar la URL `Forwarding` + `/api/v1/` en Login → *"Conectar ngrok"* → desplegar el selector de usuarios (`GET /api/v1/auth/usuarios`) y entrar como **Técnico** (`tecnico@teqmed.cl` / `123456`).
3. **Flujo CRUD End-to-End:** crear carpeta eligiendo **Centro de Costo** y **Medio de Pago** desde `GET /api/v1/catalogos`, registrar gasto con **Categoría/Tope** y **Moneda** desde API + foto + GPS + conversión UF/USD (`mindicador.cl`), importar **TeqRuta**, editar y enviar a **Jefatura**.
4. **Auditoría + Finanzas ERP + H2:** aprobar en **Jefatura** (`jefatura@teqmed.cl`), exportar lote en **Finanzas** (`finanzas@teqmed.cl`) y mostrar en `h2-console` (`:8084` y `:8082`) el lote guardado y el cambio a `PAGADA_ERP`.
5. **Pruebas y APK Firmado:** correr `backend-microservicios\run-tests.bat` (5 suites Spring Boot), `gradlew testDebugUnitTest jacocoLogicTestReport` (`123` tests, `100%` líneas/métodos/clases y `99,68%` instrucciones) y `apksigner verify` sobre `apk-firmado\teqgastos-v1.0-release-signed.apk`.
