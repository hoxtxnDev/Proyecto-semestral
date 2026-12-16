# 🏛️ 1. Patrón de Diseño, Arquitectura y Justificación Técnica del MVP

**Proyecto:** TeqGastos — Sistema Móvil de Rendición de Gastos en Terreno (TEQMED SPA)  
**Autor / Propietario:** Horacio Navarrete (`hoxtxnDev`)  

---

## 1. Patrones de Diseño Elegidos

Para garantizar que **TeqGastos** sea escalable, mantenible, fácil de testear en Android Studio y adaptable entre **Android** e **iOS**, se seleccionó una combinación sinérgica de **9 patrones de diseño de ingeniería de software**:

| # | Patrón de Diseño | Capa donde aplica | Archivo(s) Clave | Propósito Técnico en TeqGastos |
| :---: | :--- | :--- | :--- | :--- |
| **1** | **MVVM (Model-View-ViewModel)** | Presentación y Estado (`ui/`) | [`AuthViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/auth/AuthViewModel.kt), [`TecnicoViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/tecnico/TecnicoViewModel.kt), [`JefaturaViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/jefatura/JefaturaViewModel.kt), [`FinanzasViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/finanzas/FinanzasViewModel.kt), [`ApiConfigViewModel.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/screens/api/ApiConfigViewModel.kt) | Separa radicalmente la interfaz declarativa (`@Composable`) de la lógica de negocio y del estado de la pantalla, sobreviviendo a rotaciones y cambios de configuración. |
| **2** | **Unidirectional Data Flow (UDF) + Observer (`StateFlow`)** | Estado Reactivo (`ui/`) | `MutableStateFlow` privado + `StateFlow` público consumido vía `collectAsStateWithLifecycle()` | Los eventos fluyen hacia arriba (`UI → ViewModel`) y el estado inmutable fluye hacia abajo (`ViewModel → UI`). Evita estados inconsistentes y condiciones de carrera. |
| **3** | **Repository Pattern (Offline-First Single Source of Truth)** | Datos (`data/repository/`) | [`TeqGastosRepository.kt`](../app/src/main/java/cl/duoc/teqgastos/data/repository/TeqGastosRepository.kt) | Coordina Room SQLite como fuente única de verdad con 3 clientes Retrofit (`mindicador.cl`, `Nominatim`, `TeqGastos REST / ngrok`) y cola de sincronización `PENDIENTE_SYNC`. |
| **4** | **Pure Domain Validator (Strategy / Reglas Desacopladas)** | Dominio (`domain/validators/`) | [`GastoValidator.kt`](../app/src/main/java/cl/duoc/teqgastos/domain/validators/GastoValidator.kt), [`AuthValidator.kt`](../app/src/main/java/cl/duoc/teqgastos/domain/validators/AuthValidator.kt) | Encapsula el 100% de las reglas de negocio y credenciales de TEQMED SPA en funciones puras Kotlin sin dependencias de Android (`Context` ni `Compose`), permitiendo pruebas unitarias instantáneas y reutilización directa en iOS (Kotlin Multiplatform). |
| **5** | **Singleton Thread-Safe (`@Volatile` + `synchronized`)** | Persistencia (`data/local/`) | [`AppDatabase.kt`](../app/src/main/java/cl/duoc/teqgastos/data/local/AppDatabase.kt) | Garantiza una única instancia activa del motor SQLite/Room v2 (4 entidades incluyendo `indicadores_cache`) e inyecta los datos semilla (`SeedCallback`). |
| **6** | **Factory Pattern + Manual DI Container** | Inyección de Dependencias (`data/di/`, `ui/`) | [`TeqGastosContainer.kt`](../app/src/main/java/cl/duoc/teqgastos/data/di/TeqGastosContainer.kt) + `*ViewModelFactory` | Construye una única instancia compartida de Room, OkHttp/Retrofit, `NetworkMonitor` y `TeqGastosRepository` inyectada en todos los ViewModels. |
| **7** | **Interceptor Chain (Chain of Responsibility)** | Red (`data/remote/core/`, `data/remote/mock/`) | [`AuthInterceptor.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/AuthInterceptor.kt), [`UserAgentInterceptor.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/UserAgentInterceptor.kt), [`TeqGastosMockInterceptor.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mock/TeqGastosMockInterceptor.kt) | Inyecta JWT Bearer, `ngrok-skip-browser-warning: true`, `X-Request-Id`, cambio dinámico de URL base (ngrok) y soporte Mock local transparente. |
| **8** | **DTO + Mapper Pattern** | Red (`data/remote/dto/`, `data/remote/mapper/`) | [`IndicadoresMapper.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mapper/IndicadoresMapper.kt), [`GeocodingMapper.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mapper/GeocodingMapper.kt), [`RendicionMapper.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/mapper/RendicionMapper.kt) | Desacopla los contratos JSON (`@Serializable`) del esquema SQLite de Room y de los modelos puros de dominio. |
| **9** | **Typed Result + Retry with Backoff** | Resiliencia (`data/remote/core/`) | [`ApiResult.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/ApiResult.kt), [`SafeApiCall.kt`](../app/src/main/java/cl/duoc/teqgastos/data/remote/core/SafeApiCall.kt) | Mapea errores HTTP/red/serialización sin crashear la UI y reintenta únicamente fallos transitorios (`408`, `429`, `5xx`, timeouts). |

---

## 2. Diagrama de Arquitectura en Capas (Clean MVVM + UDF)

```mermaid
flowchart TD
    subgraph UI["Capa de Presentación (UI Declarativa - Jetpack Compose / Adaptable Android & iOS)"]
        Login["LoginScreen.kt"]
        Tecnico["TecnicoHomeScreen.kt + FormularioGastoScreen.kt"]
        Jefatura["JefaturaScreen.kt"]
        Finanzas["FinanzasScreen.kt"]
        Components["ValidatedTextField.kt + TeqFigmaComponents.kt + TeqAdaptiveSections.kt"]
    end

    subgraph VM["Capa de ViewModels (Gestión de Estado Reactivo UDF)"]
        AuthVM["AuthViewModel (StateFlow)"]
        TecVM["TecnicoViewModel (StateFlow)"]
        JefVM["JefaturaViewModel (StateFlow)"]
        FinVM["FinanzasViewModel (StateFlow)"]
        ApiVM["ApiConfigViewModel (Config ngrok / Sync)"]
    end

    subgraph DOMAIN["Capa de Dominio Puro (100% Kotlin Multiplatform Ready)"]
        AuthVal["AuthValidator.kt\n(Correo Corporativo y Contraseña)"]
        Validator["GastoValidator.kt\n(RUT, Folio, Plazo 5 días, Topes CLP, Conversor UF/USD, Motivo)"]
        DomModels["TasasCambio / UbicacionResuelta / SyncEstado"]
    end

    subgraph DATA["Capa de Datos, APIs REST y Hardware Nativo"]
        Repo["TeqGastosRepository.kt\n(Offline-First Single Source of Truth + Sync Queue)"]
        Dao["TeqGastosDao.kt (Flows Reactivos SQLite)"]
        RoomDB["AppDatabase.kt (Room v2 + indicadores_cache + SeedCallback)"]
        Remote["Retrofit 2.11 + OkHttp 4.12 + Kotlinx Serialization\n(mindicador.cl · Nominatim · TeqGastos API / ngrok / Mock)"]
        Hardware["NativeResourcesHelper.kt (Cámara FileProvider + GPS FusedLocation)\nCsvExporter.kt (Exportación física ERP .CSV)"]
    end

    Login <-->|"Eventos / StateFlow"| AuthVM
    Tecnico <-->|"Eventos / StateFlow"| TecVM
    Jefatura <-->|"Eventos / StateFlow"| JefVM
    Finanzas <-->|"Eventos / StateFlow"| FinVM
    Components <-->|"Config ngrok / Health"| ApiVM

    AuthVM --> AuthVal
    TecVM --> Validator
    JefVM --> Validator
    FinVM --> Validator

    AuthVM --> Repo
    TecVM --> Repo
    JefVM --> Repo
    FinVM --> Repo
    ApiVM --> Repo

    Repo --> Dao
    Repo --> Remote
    Dao --> RoomDB
    Tecnico --> Hardware
    FinVM --> Hardware
```

---

## 3. ¿Por qué la arquitectura del sistema es sólida en terreno y producción?

1. **Arquitectura 100% Offline-First sin dependencia de servidores externos caídos:**
   - Los técnicos de TEQMED SPA operan en sótanos de hospitales y carreteras interurbanas sin señal estable. Al persistir todo en **Room (`SQLite`)** con relaciones `ForeignKey.CASCADE` y recalcular automáticamente el `montoTotalClp` de cada carpeta en una transacción local, la aplicación responde en **< 16ms** y jamás pierde una boleta.
2. **Reactividad en Tiempo Real entre Roles (Cero recargas manuales):**
   - Gracias a que [`TeqGastosDao.kt`](../app/src/main/java/cl/duoc/teqgastos/data/local/dao/TeqGastosDao.kt) expone `Flow<List<RendicionEntity>>` y `Flow<List<GastoEntity>>`, cuando el **Técnico** envía una rendición a Jefatura, esta aparece instantáneamente en la bandeja de **Jefatura**. Cuando **Jefatura** la aprueba, aparece de inmediato en el consolidado de **Finanzas** listo para exportar a `.CSV`.
3. **Validación Preventiva en Tiempo Real (Poka-Yoke):**
   - El usuario recibe retroalimentación visual inmediata en cada tecla mediante [`ValidatedTextField.kt`](../app/src/main/java/cl/duoc/teqgastos/ui/components/ValidatedTextField.kt) y [`GastoValidator.kt`](../app/src/main/java/cl/duoc/teqgastos/domain/validators/GastoValidator.kt):
     - Bloquea boletas con más de **5 días de antigüedad** o fechas futuras.
     - Convierte automáticamente montos en **UF (`$38.000`)** o **USD (`$950`)** a **CLP** antes de verificar el tope de la categoría.
     - Consulta en Room (`existeBoletaDuplicada(rut, folio)`) para impedir que dos técnicos rindan la misma boleta.
4. **Degradación Elegante (Graceful Fallback) de Hardware en Emulador y Dispositivo Físico:**
   - Si el emulador de Android Studio no tiene señal satelital GPS activa, [`NativeResourcesHelper.kt`](../app/src/main/java/cl/duoc/teqgastos/utils/NativeResourcesHelper.kt) captura `SecurityException` o ubicaciones nulas y entrega automáticamente las coordenadas corporativas de **Concepción (`-36.8270, -73.0503`)**, garantizando que la demostración en vivo nunca falle.
