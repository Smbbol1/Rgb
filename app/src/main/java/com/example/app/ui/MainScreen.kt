package com.example.app.ui
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.app.data.*
import com.example.app.engine.*
import com.example.app.shell.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    params: CalibrationParams,
    onParamsChange: (CalibrationParams) -> Unit,
    onCompareHold: (Boolean) -> Unit,
    store: CalibrationDataStore
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val privMode by PrivilegedShellExecutor.privilegeMode.collectAsState()
    val customPresets by store.customPresets.collectAsState(initial = emptyList())
    val assignments by store.appAssignments.collectAsState(initial = emptyMap())
    val exclusive by store.exclusiveMode.collectAsState(initial = false)
    val reapplyBoot by store.reapplyOnScreenBoot.collectAsState(initial = false)
    val perApp by store.perAppEnabled.collectAsState(initial = false)
    val pureAmoled by store.pureAmoledTheme.collectAsState(initial = true)
    val baselineParams by store.baselineParams.collectAsState(initial = CalibrationParams())

    var tabIndex by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showSafeGuard by remember { mutableStateOf(false) }
    var safeCountdown by remember { mutableIntStateOf(10) }

    LaunchedEffect(params) {
        if (params.estimatedLuminance() < 0.38f && !showSafeGuard) {
            safeCountdown = 10
            showSafeGuard = true
        }
    }
    LaunchedEffect(showSafeGuard) {
        if (showSafeGuard) {
            while (safeCountdown > 0) { delay(1000L); safeCountdown-- }
            onParamsChange(CalibrationParams())
            scope.launch { store.saveActiveParams(CalibrationParams()) }
            showSafeGuard = false
        }
    }

    if (showSafeGuard) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("¿Se ve bien la pantalla?") },
            text = { Text("Luminancia muy baja detectada. Se revertirá al perfil Estándar automáticamente en $safeCountdown s.") },
            confirmButton = { Button(onClick = { showSafeGuard = false }) { Text("Mantener") } },
            dismissButton = { OutlinedButton(onClick = { showSafeGuard = false; onParamsChange(CalibrationParams()) }) { Text("Revertir ahora") } }
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("RgbPlus", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    val badgeColor = when (privMode) {
                        PrivilegeMode.ROOT -> Color(0xFF00E676)
                        PrivilegeMode.SHIZUKU -> Color(0xFF2997FF)
                        PrivilegeMode.OVERLAY -> Color(0xFF00E5FF)
                        PrivilegeMode.NONE -> Color(0xFFFF5252)
                    }
                    Surface(
                        onClick = {
                            if (privMode == PrivilegeMode.NONE && !Settings.canDrawOverlays(ctx)) {
                                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                            } else {
                                PrivilegedShellExecutor.requestShizukuPermissionIfAvailable()
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, badgeColor),
                        color = badgeColor.copy(alpha = 0.14f),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(privMode.label, color = badgeColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            )
        }
    ) { pad ->
        Column(modifier = Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp)) {
            TabRow(selectedTabIndex = tabIndex, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Calibrador", "Por App", "Sistema").forEachIndexed { idx, title ->
                    Tab(selected = tabIndex == idx, onClick = { tabIndex = idx }, text = { Text(title, fontSize = 13.sp) })
                }
            }
            Spacer(Modifier.height(8.dp))
            when (tabIndex) {
                0 -> CalibratorTab(
                    p = params,
                    baseline = baselineParams,
                    presets = BuiltInPresets.ALL + customPresets,
                    onChange = onParamsChange,
                    onCompareHold = onCompareHold,
                    onOpenSave = { showSaveDialog = true },
                    onRestoreBaseline = {
                        onParamsChange(baselineParams)
                        Toast.makeText(ctx, "Restaurado al patrón original guardado", Toast.LENGTH_SHORT).show()
                    },
                    onSaveBaseline = {
                        scope.launch { store.saveBaselineParams(params) }
                        Toast.makeText(ctx, "Patrón actual guardado como Original", Toast.LENGTH_SHORT).show()
                    }
                )
                1 -> PerAppTab(perApp, assignments, BuiltInPresets.ALL + customPresets,
                    onToggle = { enabled ->
                        scope.launch { store.setFlag("per_app_enabled", enabled) }
                        if (enabled) ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onAssign = { pkg, presetId -> scope.launch { store.assignAppPreset(pkg, presetId) } }
                )
                2 -> SystemTab(exclusive, reapplyBoot, pureAmoled, store)
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Guardar Perfil Personalizado") },
            text = { OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Nombre del perfil") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (presetName.isNotBlank()) scope.launch { store.addCustomPreset(presetName.trim(), params) }
                    showSaveDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar") } }
        )
    }
}
@Composable
private fun CalibratorTab(
    p: CalibrationParams,
    baseline: CalibrationParams,
    presets: List<ColorPreset>,
    onChange: (CalibrationParams) -> Unit,
    onCompareHold: (Boolean) -> Unit,
    onOpenSave: () -> Unit,
    onRestoreBaseline: () -> Unit,
    onSaveBaseline: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CalibrationPreviewCard(params = p, onCompareChange = onCompareHold)
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Perfiles Rápidos", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            OutlinedButton(onClick = onOpenSave, border = cardBorder(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                Text("+ Guardar actual", fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRestoreBaseline, border = cardBorder(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text("Volver al Original", fontSize = 11.sp)
            }
            OutlinedButton(onClick = onSaveBaseline, border = cardBorder(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text("Fijar como Original", fontSize = 11.sp)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { pr ->
                OutlinedButton(onClick = { onChange(pr.params) }, border = cardBorder(), shape = RoundedCornerShape(10.dp)) {
                    Text(pr.name, fontSize = 12.sp)
                }
            }
        }
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Canales RGB y Nitidez", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ParamSlider("Rojo (R)", p.red, 0.50f..1.50f, 1.00f, Color(0xFFFF4D6D)) { onChange(p.copy(red = it)) }
                ParamSlider("Verde (G)", p.green, 0.50f..1.50f, 1.00f, Color(0xFF00E676)) { onChange(p.copy(green = it)) }
                ParamSlider("Azul (B)", p.blue, 0.50f..1.50f, 1.00f, Color(0xFF409CFF)) { onChange(p.copy(blue = it)) }
                ParamSlider("Saturación", p.saturation, 0.00f..2.00f, 1.00f) { onChange(p.copy(saturation = it)) }
                ParamSlider("Contraste", p.contrast, 0.80f..1.40f, 1.00f) { onChange(p.copy(contrast = it)) }
                ParamSlider("Nitidez / Acutancia Vista", p.sharpness, 0.00f..1.50f, 0.00f) { onChange(p.copy(sharpness = it)) }
                HorizontalDivider(color = BorderDark, modifier = Modifier.padding(vertical = 4.dp))
                Text("Ajustes Avanzados (Blancos, Negros y Tono)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ParamSlider("Temperatura (${p.kelvin}K)", p.kelvin.toFloat(), 3500f..9000f, 6500f, isInt = true) { onChange(p.copy(kelvin = it.toInt())) }
                ParamSlider("Tinte (Verde / Magenta)", p.tint, -0.50f..0.50f, 0.00f) { onChange(p.copy(tint = it)) }
                ParamSlider("Gamma (Medios Tonos)", p.gamma, 0.70f..1.35f, 1.00f) { onChange(p.copy(gamma = it)) }
                ParamSlider("Punto Blanco (Altas Luces)", p.whitePoint, 0.80f..1.25f, 1.00f) { onChange(p.copy(whitePoint = it)) }
                ParamSlider("Punto Negro (Black Lift)", p.blackLift, 0.00f..0.12f, 0.00f) { onChange(p.copy(blackLift = it)) }
                ParamSlider("Extra Dim Hardware", p.extraDim, 0.35f..1.00f, 1.00f) { onChange(p.copy(extraDim = it)) }
            }
        }
        Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ParamSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, defVal: Float, tint: Color = MaterialTheme.colorScheme.primary, isInt: Boolean = false, onValue: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isInt) "${value.toInt()}" else String.format(Locale.US, "%.2f", value), fontSize = 12.sp, color = tint)
                IconButton(onClick = { onValue(defVal) }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(15.dp))
                }
            }
        }
        Slider(value = value, onValueChange = onValue, valueRange = range, colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint))
    }
}
@Composable
private fun PerAppTab(
    enabled: Boolean,
    assignments: Map<String, String>,
    presets: List<ColorPreset>,
    onToggle: (Boolean) -> Unit,
    onAssign: (String, String?) -> Unit
) {
    val ctx = LocalContext.current
    val installedApps = remember {
        val pm = ctx.packageManager
        pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != ctx.packageName }
            .map { it.packageName to pm.getApplicationLabel(it).toString() }
            .sortedBy { it.second.lowercase() }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Servicio Perfiles por App", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Apagado por defecto para 0% consumo de batería.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(installedApps) { (pkg, appName) ->
                var expanded by remember { mutableStateOf(false) }
                val currentName = presets.find { it.id == assignments[pkg] }?.name ?: "Global"
                Surface(shape = RoundedCornerShape(10.dp), border = cardBorder()) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(appName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(pkg, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, border = cardBorder()) { Text(currentName, fontSize = 11.sp) }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                DropdownMenuItem(text = { Text("Global (Por defecto)") }, onClick = { onAssign(pkg, null); expanded = false })
                                presets.forEach { pr ->
                                    DropdownMenuItem(text = { Text(pr.name) }, onClick = { onAssign(pkg, pr.id); expanded = false })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemTab(exclusive: Boolean, reapplyBoot: Boolean, pureAmoled: Boolean, store: CalibrationDataStore) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentDpi = remember { ctx.resources.displayMetrics.densityDpi }
    var targetDpi by remember { mutableFloatStateOf(currentDpi.toFloat()) }
    var jsonText by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Apariencia y Persistencia", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                SwitchRow("Tema Negro Puro AMOLED (#000000)", pureAmoled) { scope.launch { store.setFlag("pure_amoled_theme", it) } }
                SwitchRow("Modo Exclusivo (Bloquear filtro azul)", exclusive) { scope.launch { store.setFlag("exclusive_mode", it) } }
                SwitchRow("Reaplicar al encender pantalla / inicio", reapplyBoot) { scope.launch { store.setFlag("reapply_screen_boot", it) } }
            }
        }
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fabricante: ${UniversalDeviceAdapter.vendorDisplayName()}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                val vendorCmd = UniversalDeviceAdapter.buildVendorOptimizationCommand()
                if (vendorCmd != null) {
                    val label = if (UniversalDeviceAdapter.detectVendor() == DeviceVendor.SAMSUNG) "Desbloquear Cine AMOLED (DCI-P3)" else "Fijar Modo Estándar MIUI/HyperOS"
                    Button(onClick = { scope.launch { val ok = PrivilegedShellExecutor.executeCommand(vendorCmd); statusMsg = if (ok) "Aplicado: $label" else "Requiere Root/Shizuku" } }) {
                        Text(label, fontSize = 12.sp)
                    }
                } else {
                    Text("Dispositivo compatible con estándar puro SurfaceFlinger AOSP.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Densidad / DPI (Actual: $currentDpi dpi)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Slider(value = targetDpi, onValueChange = { targetDpi = it }, valueRange = 240f..640f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { scope.launch { PrivilegedShellExecutor.executeCommand("wm density ${targetDpi.toInt()}") } }) { Text("Aplicar ${targetDpi.toInt()} DPI", fontSize = 12.sp) }
                    OutlinedButton(onClick = { scope.launch { PrivilegedShellExecutor.executeCommand("wm density reset") } }, border = cardBorder()) { Text("Restaurar DPI", fontSize = 12.sp) }
                }
            }
        }
        Surface(shape = RoundedCornerShape(14.dp), border = cardBorder()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup JSON de Perfiles", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { scope.launch { jsonText = store.exportAllJson(); statusMsg = "JSON exportado" } }) { Text("Exportar JSON", fontSize = 12.sp) }
                    OutlinedButton(onClick = { scope.launch { val ok = store.importAllJson(jsonText); statusMsg = if (ok) "JSON importado" else "JSON inválido" } }, border = cardBorder()) { Text("Importar JSON", fontSize = 12.sp) }
                }
                OutlinedTextField(value = jsonText, onValueChange = { jsonText = it }, label = { Text("Contenido JSON") }, modifier = Modifier.fillMaxWidth().height(110.dp), textStyle = LocalTextStyle.current.copy(fontSize = 11.sp))
                if (statusMsg.isNotEmpty()) Text(statusMsg, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
