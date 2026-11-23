package cl.duoc.teqgastos.data.di

import android.content.Context
import cl.duoc.teqgastos.data.local.AppDatabase
import cl.duoc.teqgastos.data.remote.api.MindicadorApiService
import cl.duoc.teqgastos.data.remote.api.NominatimApiService
import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.AndroidNetworkMonitor
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.AuthInterceptor
import cl.duoc.teqgastos.data.remote.core.InMemorySessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.NetworkMonitor
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.SessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.UserAgentInterceptor
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.mock.TeqGastosMockInterceptor
import cl.duoc.teqgastos.data.repository.TeqGastosRepository

/**
 * Contenedor manual de inyección de dependencias (AppContainer / Service Locator limpio).
 * Unifica en una única instancia compartida la base Room v2, el monitor de conectividad,
 * el proveedor de JWT y los 3 clientes Retrofit (`mindicador.cl`, `Nominatim` y `TeqGastos / ngrok`),
 * inyectándolos de forma coherente en todos los ViewModels de la aplicación.
 */
class TeqGastosContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(appContext)
    }

    val networkMonitor: NetworkMonitor by lazy {
        AndroidNetworkMonitor(appContext)
    }

    val tokenProvider: SessionTokenProvider by lazy {
        InMemorySessionTokenProvider()
    }

    private val publicApisClient by lazy {
        RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(UserAgentInterceptor())
        )
    }

    private val corporateApiClient by lazy {
        RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(
                RetrofitClientFactory.createDynamicBaseUrlInterceptor(),
                AuthInterceptor(tokenProvider),
                TeqGastosMockInterceptor()
            )
        )
    }

    val mindicadorApiService: MindicadorApiService by lazy {
        RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.MINDICADOR_BASE_URL,
            okHttpClient = publicApisClient
        ).create(MindicadorApiService::class.java)
    }

    val nominatimApiService: NominatimApiService by lazy {
        RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.NOMINATIM_BASE_URL,
            okHttpClient = publicApisClient
        ).create(NominatimApiService::class.java)
    }

    val teqGastosApiService: TeqGastosApiService by lazy {
        RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.TEQGASTOS_API_BASE_URL,
            okHttpClient = corporateApiClient
        ).create(TeqGastosApiService::class.java)
    }

    val repository: TeqGastosRepository by lazy {
        TeqGastosRepository(
            dao = database.teqGastosDao(),
            indicadoresRemote = IndicadoresRemoteDataSource(mindicadorApiService),
            geocodingRemote = GeocodingRemoteDataSource(nominatimApiService),
            teqGastosRemote = TeqGastosRemoteDataSource(teqGastosApiService),
            tokenProvider = tokenProvider,
            networkMonitor = networkMonitor
        )
    }
}
