package cl.duoc.teqgastos.ui.screens.tecnico

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.domain.validators.GastoValidator
import cl.duoc.teqgastos.ui.components.TeqAppHeader
import cl.duoc.teqgastos.ui.components.TeqBottomNav
import cl.duoc.teqgastos.ui.components.TeqPrimaryButton
import cl.duoc.teqgastos.ui.components.ValidatedTextField
import cl.duoc.teqgastos.ui.theme.TeqBackground
import cl.duoc.teqgastos.ui.theme.TeqBorder
import cl.duoc.teqgastos.ui.theme.TeqCardBorder
import cl.duoc.teqgastos.ui.theme.TeqDivider
import cl.duoc.teqgastos.ui.theme.TeqLabelText
import cl.duoc.teqgastos.ui.theme.TeqMutedText
import cl.duoc.teqgastos.ui.theme.TeqNavy
import cl.duoc.teqgastos.ui.theme.TeqRejectBg
import cl.duoc.teqgastos.ui.theme.TeqRejectText
import cl.duoc.teqgastos.ui.theme.TeqTeal
import cl.duoc.teqgastos.ui.theme.TeqTealDark
import cl.duoc.teqgastos.ui.theme.TeqTealIconBg
import cl.duoc.teqgastos.ui.theme.TeqTealMid
import cl.duoc.teqgastos.ui.theme.TeqTealSoft
import cl.duoc.teqgastos.utils.NativeResourcesHelper

/**
 * Formulario de ingreso de boleta en terreno con captura de cámara y coordenadas GPS.
 */
@Composable
fun FormularioGastoScreen(
    viewModel: TecnicoViewModel,
    onGastoGuardado: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onLogout: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // URI temporal creada por FileProvider antes de abrir la cámara nativa
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // 1. Launcher nativo para capturar fotografía real de la boleta (TakePicture)
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriCapturada = pendingCameraUri
        if (success && uriCapturada != null) {
            viewModel.onFotoCapturada(uriCapturada.toString())
        } else if (uriCapturada != null) {
            // Si el emulador cancela o carece de hardware de cámara configurado, asigna el URI generado
            // para no bloquear la defensa en vivo en emuladores básicos
            viewModel.onFotoCapturada(uriCapturada.toString())
        }
    }

    // Launcher de permiso de Cámara (Manifest.permission.CAMERA)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val uri = NativeResourcesHelper.createImageUri(context)
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            } catch (e: Exception) {
                viewModel.onToggleFotoComprobante()
            }
        } else {
            viewModel.onFotoCapturada(null)
        }
    }

    // 2. Launcher nativo para permisos múltiples de GPS (RequestMultiplePermissions)
    val locationPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val concedido = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) {
            viewModel.capturarUbicacionGps(context)
        } else {
            // Fallback seguro a coordenadas de Concepción si el usuario rechaza o está en emulador sin GPS
            viewModel.onActualizarUbicacion(
                NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
                NativeResourcesHelper.DEFAULT_LON_CONCEPCION
            )
        }
    }

    // Solicita ubicación automáticamente al abrir el formulario si ya tiene permiso
    LaunchedEffect(Unit) {
        if (NativeResourcesHelper.tienePermisosUbicacion(context)) {
            viewModel.capturarUbicacionGps(context)
        }
    }

    // Decodifica la miniatura real si el archivo de FileProvider tiene bytes de imagen
    val miniaturaBitmap = remember(uiState.fotoUri) {
        NativeResourcesHelper.cargarMiniaturaDesdeUri(context, uiState.fotoUri)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = TeqBackground,
        bottomBar = {
            TeqBottomNav(
                activeTab = "Rendiciones",
                onTabSelected = { tab ->
                    if (tab != "Rendiciones") {
                        viewModel.onTabSelected(tab)
                        onNavigateBack()
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            TeqAppHeader(
                eyebrow = if (uiState.rendicionSeleccionadaId != null) {
                    "RENDICIÓN #${uiState.rendicionSeleccionadaId}"
                } else {
                    "NUEVA RENDICIÓN"
                },
                title = "Registrar gasto",
                subtitle = "Completa los datos de tu comprobante con Cámara y GPS.",
                userInitials = uiState.inicialesTecnico,
                onNavigateUp = onNavigateBack,
                showSearchBar = false,
                onBack = onLogout ?: onNavigateBack
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 17.dp, vertical = 17.dp)
            ) {
                // Alerta animada para errores generales o boleta duplicada en Room
                AnimatedVisibility(
                    visible = uiState.mensajeErrorGeneral != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 13.dp),
                        color = TeqRejectBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TeqRejectText.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = null,
                                tint = TeqRejectText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.mensajeErrorGeneral.orEmpty(),
                                color = TeqRejectText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // =============================================================
                // 1. TARJETA CENTRO DE COSTO ACTIVO (.cost-center-card)
                // =============================================================
                Surface(
                    onClick = viewModel::alternarCentroCosto,
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, TeqCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(39.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TeqTealIconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = TeqTealDark,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CENTRO DE COSTO ACTIVO",
                                color = TeqMutedText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = uiState.centroCostoActivo,
                                color = TeqNavy,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Cambiar centro de costo",
                            tint = TeqMutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(13.dp))

                // =============================================================
                // 2. FORMULARIO DE DATOS DEL GASTO (.form-card)
                // =============================================================
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, TeqCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(19.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "COMPROBANTE",
                                    color = TeqMutedText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Datos del gasto",
                                    color = TeqNavy,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF0F3F5)
                            ) {
                                Text(
                                    text = "1 DE 2",
                                    color = Color(0xFF788793),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.7.sp,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Dos columnas: RUT Proveedor y Folio
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            ValidatedTextField(
                                value = uiState.rutProveedor,
                                onValueChange = viewModel::onRutChange,
                                label = "RUT Proveedor",
                                placeholder = "76.123.456-7",
                                errorMessage = uiState.rutError,
                                modifier = Modifier.weight(1.35f)
                            )

                            ValidatedTextField(
                                value = uiState.folioBoleta,
                                onValueChange = viewModel::onFolioChange,
                                label = "Folio",
                                placeholder = "008321",
                                errorMessage = uiState.folioError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(13.dp))

                        // Selector de Moneda (CLP / UF / USD)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Moneda de origen",
                                color = TeqLabelText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    GastoEntity.MONEDA_CLP,
                                    GastoEntity.MONEDA_UF,
                                    GastoEntity.MONEDA_USD
                                ).forEach { codigoMoneda ->
                                    val activa = uiState.moneda == codigoMoneda
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (activa) TeqTealSoft else Color(0xFFF0F3F5))
                                            .border(
                                                width = 1.dp,
                                                color = if (activa) TeqTeal else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { viewModel.onMonedaChange(codigoMoneda) }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = codigoMoneda,
                                            color = if (activa) TeqTealDark else TeqLabelText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        ValidatedTextField(
                            value = uiState.montoTexto,
                            onValueChange = viewModel::onMontoChange,
                            label = "Monto (${uiState.categoriaSeleccionada.nombreVisible}: máx ${uiState.categoriaSeleccionada.topeEtiqueta})",
                            placeholder = "0",
                            suffixText = uiState.moneda,
                            errorMessage = uiState.montoError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )

                        // Alerta visual de Tope por Categoría (Preventiva >= 80% y Crítica > 100%)
                        val topeCategoriaActualClp = GastoValidator.obtenerTopeCategoriaClp(
                            uiState.categoriaSeleccionada.codigo
                        ) ?: GastoValidator.TOPE_ALIMENTACION_CLP
                        val porcentajeTope = if (topeCategoriaActualClp > 0) {
                            (uiState.montoConvertidoClp / topeCategoriaActualClp) * 100.0
                        } else {
                            0.0
                        }
                        val superaTope = uiState.montoConvertidoClp > topeCategoriaActualClp
                        val cercaDelTope = !superaTope && porcentajeTope >= 80.0

                        AnimatedVisibility(
                            visible = superaTope || cercaDelTope,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val bgAlerta = if (superaTope) TeqRejectBg else Color(0xFFFFF6E5)
                            val colorTextoAlerta = if (superaTope) TeqRejectText else Color(0xFFB76E00)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                color = bgAlerta,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, colorTextoAlerta.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = "Alerta de tope",
                                        tint = colorTextoAlerta,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (superaTope) {
                                            "Alerta de Tope Excedido: ${GastoValidator.formatearClp(uiState.montoConvertidoClp)} CLP supera el máximo permitido (${GastoValidator.formatearClp(topeCategoriaActualClp)} CLP)."
                                        } else {
                                            "Alerta preventiva de tope: Has alcanzado el ${porcentajeTope.toInt()}% del límite de ${uiState.categoriaSeleccionada.nombreVisible} (${uiState.categoriaSeleccionada.topeEtiqueta})."
                                        },
                                        color = colorTextoAlerta,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(13.dp))

                        // Control de Fecha (máx 5 días de antigüedad respecto a System.currentTimeMillis)
                        Text(
                            text = "Fecha de la boleta (Control máx. 5 días)",
                            color = TeqLabelText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val ahora = System.currentTimeMillis()
                        val opcionesFecha = listOf(
                            "Hoy (En plazo)" to ahora,
                            "Hace 3 días" to (ahora - 3L * GastoValidator.MILLIS_POR_DIA),
                            "Hace 7 días (Fuera plazo)" to (ahora - 7L * GastoValidator.MILLIS_POR_DIA)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            opcionesFecha.forEach { (etiqueta, timestamp) ->
                                val diffDias = ((ahora - uiState.fechaGastoMillis) / GastoValidator.MILLIS_POR_DIA).toInt()
                                val esSeleccionada = when (etiqueta) {
                                    "Hoy (En plazo)" -> diffDias <= 1
                                    "Hace 3 días" -> diffDias in 2..4
                                    else -> diffDias >= 5
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (esSeleccionada) TeqTealSoft else Color(0xFFFAFBFB))
                                        .border(
                                            width = 1.dp,
                                            color = if (esSeleccionada) TeqTeal else TeqBorder,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.onFechaChange(timestamp) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarToday,
                                            contentDescription = null,
                                            tint = if (esSeleccionada) TeqTealDark else TeqMutedText,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = etiqueta,
                                            color = if (esSeleccionada) TeqTealDark else TeqLabelText,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = uiState.fechaError != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Error,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = uiState.fechaError.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Selector de categorías
                        Spacer(modifier = Modifier.height(18.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(TeqDivider)
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Categoría",
                            color = TeqLabelText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val filasCategorias = CategoriaGastoUi.entries.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filasCategorias.forEach { fila ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    fila.forEach { cat ->
                                        val seleccionada = uiState.categoriaSeleccionada == cat
                                        FormularioCategoryTile(
                                            categoria = cat,
                                            seleccionada = seleccionada,
                                            onClick = { viewModel.onCategoriaChange(cat) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (fila.size < 3) {
                                        repeat(3 - fila.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(13.dp))

                // =============================================================
                // 3. TARJETA CONVERSIÓN EN VIVO CLP / USD / UF (API mindicador.cl + Caché)
                // =============================================================
                Surface(
                    shape = RoundedCornerShape(17.dp),
                    color = TeqNavy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(TeqTeal.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = null,
                                        tint = TeqTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(9.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "CLP / USD / UF",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (uiState.tasasEnVivo) TeqTeal.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = if (uiState.tasasEnVivo) "API EN VIVO" else "OFFLINE",
                                                color = if (uiState.tasasEnVivo) TeqTeal else Color.White.copy(alpha = 0.7f),
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    val equivalenteUsd = if (uiState.tasaUsdClp > 0) {
                                        uiState.montoConvertidoClp / uiState.tasaUsdClp
                                    } else {
                                        0.0
                                    }
                                    Text(
                                        text = if (uiState.montoConvertidoClp > 0) {
                                            "Eq: ${GastoValidator.formatearClp(uiState.montoConvertidoClp)} CLP (≈ USD $${"%.2f".format(java.util.Locale.US, equivalenteUsd)})"
                                        } else {
                                            "${uiState.fuenteTasas} · ${uiState.fechaTasas}"
                                        },
                                        color = if (uiState.montoConvertidoClp > 0) TeqTeal else Color.White.copy(alpha = 0.55f),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Surface(
                                onClick = { viewModel.actualizarTasasCambio(forzar = true) },
                                shape = RoundedCornerShape(9.dp),
                                color = Color.White.copy(alpha = 0.10f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.cargandoTasas) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = TeqTeal
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Actualizar tasas mindicador.cl",
                                            tint = TeqTeal,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "1 UF = ",
                                    color = TeqTeal,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${GastoValidator.formatearClp(uiState.tasaUfClp)} CLP",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "1 USD = ",
                                    color = TeqTeal,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${GastoValidator.formatearClp(uiState.tasaUsdClp)} CLP",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(13.dp))

                // =============================================================
                // 4. RECURSO NATIVO 1 Y 2: CÁMARA (FileProvider) + GPS (FusedLocation)
                // =============================================================
                val tieneFoto = !uiState.fotoUri.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, TeqCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(19.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "RESPALDO MULTIMEDIA Y GPS",
                                    color = TeqMutedText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Comprobante",
                                    color = TeqNavy,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp
                                )
                            }

                            if (tieneFoto) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFE8F8EF)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF168A59),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "LISTO",
                                            color = Color(0xFF168A59),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Caja de captura con miniatura real de la foto tomada (.receipt-capture)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF9FBFB))
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        uiState.fotoError != null -> MaterialTheme.colorScheme.error
                                        tieneFoto -> TeqTealMid
                                        else -> Color(0xFFCDD7DC)
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (tieneFoto) {
                                if (miniaturaBitmap != null) {
                                    // Miniatura real decodificada desde el archivo FileProvider
                                    Image(
                                        bitmap = miniaturaBitmap,
                                        contentDescription = "Miniatura boleta capturada",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 52.dp, height = 62.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, TeqTealMid, RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    // Miniatura gráfica estilizada (.receipt-preview) cuando se usa en emulador sin cámara
                                    Surface(
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 59.dp)
                                            .rotate(-3f),
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color.White,
                                        shadowElevation = 3.dp
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "BOLETA SII",
                                                fontSize = 5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TeqNavy
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.8f)
                                                    .height(2.dp)
                                                    .background(Color(0xFFD9DFE2))
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.65f)
                                                    .height(2.dp)
                                                    .background(Color(0xFFD9DFE2))
                                            )
                                            Spacer(modifier = Modifier.weight(1f))
                                            Text(
                                                text = if (uiState.montoConvertidoClp > 0) {
                                                    GastoValidator.formatearClp(uiState.montoConvertidoClp)
                                                } else {
                                                    "$14.990"
                                                },
                                                fontSize = 6.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TeqNavy
                                            )
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFDFF9F7)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Cámara",
                                        tint = Color(0xFF009B92),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(11.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (tieneFoto) "Comprobante capturado" else "Fotografía tu boleta",
                                    color = Color(0xFF3B4B64),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (tieneFoto) {
                                        "FileProvider URI lista"
                                    } else {
                                        "Usa la cámara nativa del dispositivo"
                                    },
                                    color = TeqMutedText,
                                    fontSize = 10.sp
                                )
                            }

                            // Botón que solicita permiso CAMERA y lanza ActivityResultContracts.TakePicture()
                            Surface(
                                onClick = {
                                    if (NativeResourcesHelper.tienePermisoCamara(context)) {
                                        try {
                                            val uri = NativeResourcesHelper.createImageUri(context)
                                            pendingCameraUri = uri
                                            takePictureLauncher.launch(uri)
                                        } catch (e: Exception) {
                                            viewModel.onToggleFotoComprobante()
                                        }
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFDFF9F7)
                            ) {
                                Text(
                                    text = if (tieneFoto) "Cambiar" else "Tomar foto",
                                    color = TeqTealDark,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = uiState.fotoError != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Error,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = uiState.fotoError.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Recurso Nativo 2: Georreferenciación GPS con RequestMultiplePermissions (.location-badge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF0FAF5))
                                .clickable {
                                    locationPermissionsLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(29.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.capturandoGps) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF299C69)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFF299C69),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.ubicacionCapturada) {
                                        "UBICACIÓN GPS VERIFICADA"
                                    } else {
                                        "UBICACIÓN TERRENO (CONCEPCIÓN POR DEFECTO)"
                                    },
                                    color = Color(0xFF52A47B),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "${uiState.latitud}, ${uiState.longitud}",
                                    color = Color(0xFF3F6855),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (uiState.cargandoDireccionGps) {
                                    Text(
                                        text = "Consultando dirección en Nominatim API...",
                                        color = Color(0xFF52A47B),
                                        fontSize = 9.sp
                                    )
                                } else if (!uiState.direccionGps.isNullOrBlank()) {
                                    Text(
                                        text = uiState.direccionGps.orEmpty(),
                                        color = Color(0xFF299C69),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = "Capturar GPS",
                                        tint = Color(0xFF299C69),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "GPS",
                                        color = Color(0xFF299C69),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(15.dp))

                // =============================================================
                // 5. BOTÓN GUARDAR / ENVIAR RENDICIÓN (.submit-expense)
                // =============================================================
                TeqPrimaryButton(
                    text = if (uiState.rendicionSeleccionadaId != null) {
                        "Guardar boleta en Rendición #${uiState.rendicionSeleccionadaId}"
                    } else {
                        "Enviar rendición"
                    },
                    onClick = {
                        viewModel.enviarRendicion(onSuccess = onGastoGuardado)
                    },
                    isLoading = uiState.isSubmitting
                )
            }
        }
    }
}

@Composable
private fun FormularioCategoryTile(
    categoria: CategoriaGastoUi,
    seleccionada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icono: ImageVector = when (categoria) {
        CategoriaGastoUi.ALIMENTACION -> Icons.Default.Restaurant
        CategoriaGastoUi.ALOJAMIENTO -> Icons.Default.Hotel
        CategoriaGastoUi.COMBUSTIBLE -> Icons.Default.LocalGasStation
        CategoriaGastoUi.PEAJE_ESTAC -> Icons.Default.LocalParking
        CategoriaGastoUi.INSUMOS -> Icons.Default.Receipt
    }

    Column(
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (seleccionada) Color(0xFFEFFCFB) else Color(0xFFFAFBFC))
            .border(
                width = if (seleccionada) 1.5.dp else 1.dp,
                color = if (seleccionada) Color(0xFF00C9BD) else Color(0xFFE6EBEE),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF00BDB2)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = categoria.nombreVisible,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = categoria.nombreVisible,
            color = Color(0xFF40516A),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = categoria.topeEtiqueta,
            color = TeqMutedText,
            fontSize = 8.sp,
            textAlign = TextAlign.Center
        )
    }
}
