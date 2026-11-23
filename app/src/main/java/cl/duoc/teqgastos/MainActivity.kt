package cl.duoc.teqgastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import cl.duoc.teqgastos.data.di.TeqGastosContainer
import cl.duoc.teqgastos.ui.navigation.AppNavGraph
import cl.duoc.teqgastos.ui.theme.TeqBackground
import cl.duoc.teqgastos.ui.theme.TeqGastosTheme

/**
 * Actividad principal (Single-Activity Architecture) de TeqGastos.
 * Inicializa el contenedor de dependencias [TeqGastosContainer] (Room v2 + Retrofit/OkHttp
 * para `mindicador.cl`, `OpenStreetMap Nominatim` y `TeqGastos API / ngrok`) e inyecta el
 * repositorio unificado en [AppNavGraph].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = TeqGastosContainer(applicationContext)

        setContent {
            TeqGastosTheme {
                val repoRemembered = remember { container.repository }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = TeqBackground
                ) {
                    AppNavGraph(repository = repoRemembered)
                }
            }
        }
    }
}
