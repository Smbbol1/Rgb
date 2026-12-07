package com.example.app.ui
import android.content.*
import android.graphics.*
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.app.engine.*
import com.example.app.shell.PrivilegedShellExecutor
import java.io.File
import java.io.FileOutputStream

private fun loadScaledBitmap(file: File): Bitmap? {
    if (!file.exists()) return null
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var sample = 1
    while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) { sample *= 2 }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
}

private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
    if (amount <= 0.02f) return src
    val w = src.width; val h = src.height
    val orig = IntArray(w * h); val out = IntArray(w * h)
    src.getPixels(orig, 0, w, 0, 0, w, h)
    val k = amount * 0.45f
    for (y in 1 until h - 1) {
        val row = y * w
        for (x in 1 until w - 1) {
            val i = row + x
            val c = orig[i]; val t = orig[i - w]; val b = orig[i + w]; val l = orig[i - 1]; val r = orig[i + 1]
            val nr = (((c shr 16) and 0xFF) * (1f + 4f * k) - (((t shr 16) and 0xFF) + ((b shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) * k).toInt().coerceIn(0, 255)
            val ng = (((c shr 8) and 0xFF) * (1f + 4f * k) - (((t shr 8) and 0xFF) + ((b shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) * k).toInt().coerceIn(0, 255)
            val nb = ((c and 0xFF) * (1f + 4f * k) - ((t and 0xFF) + (b and 0xFF) + (l and 0xFF) + (r and 0xFF)) * k).toInt().coerceIn(0, 255)
            out[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

@Composable
fun CalibrationPreviewCard(params: CalibrationParams, onCompareChange: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val liveError by PrivilegedShellExecutor.lastError.collectAsState()
    val photoFile = remember { File(ctx.filesDir, "reference_photo.jpg") }
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showPattern by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val nextScale = (zoomScale * zoomChange).coerceAtLeast(1f)
        zoomScale = nextScale
        panOffset = if (nextScale <= 1.01f) Offset.Zero else panOffset + offsetChange
    }

    LaunchedEffect(Unit) { baseBitmap = loadScaledBitmap(photoFile) }
    LaunchedEffect(isPressed) { onCompareChange(isPressed) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(photoFile).use { out -> inp.copyTo(out) }
                }
                baseBitmap = loadScaledBitmap(photoFile)
                zoomScale = 1f
                panOffset = Offset.Zero
                showPattern = false
                Toast.makeText(ctx, "Fotografía guardada como referencia", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                Toast.makeText(ctx, "No se pudo cargar la imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val processedBitmap = remember(baseBitmap, params.sharpness, isPressed) {
        val bmp = baseBitmap ?: return@remember null
        if (isPressed || params.sharpness <= 0.02f) bmp else applyUnsharpMask(bmp, params.sharpness)
    }

    val liveColorFilter = remember(params, isPressed) {
        if (isPressed) null
        else {
            val m = DisplayCalibrationEngine.buildColorMatrix(params).array.copyOf()
            m[4] *= 255f; m[9] *= 255f; m[14] *= 255f
            ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(m))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (processedBitmap != null && !showPattern) "Vista Previa Real" else "Patrón en Vivo", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { picker.launch("image/*") }, border = cardBorder(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) {
                            Text(if (baseBitmap == null) "+ Foto" else "Cambiar", fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = {}, interactionSource = interaction, border = cardBorder(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) {
                            Text(if (isPressed) "Original..." else "Comparar", fontSize = 11.sp)
                        }
                    }
                }
                if (processedBitmap != null && !showPattern) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(265.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                            .transformable(state = transformState),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = processedBitmap.asImageBitmap(),
                            contentDescription = "Foto de calibración",
                            contentScale = ContentScale.Fit,
                            colorFilter = liveColorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                )
                        )
                        if (zoomScale > 1.02f) {
                            Surface(
                                onClick = { zoomScale = 1f; panOffset = Offset.Zero },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                            ) {
                                Text(String.format(java.util.Locale.US, "%.1fx • Reset", zoomScale), fontSize = 10.sp, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        Surface(
                            onClick = { showPattern = true },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        ) {
                            Text("Ver patrón", fontSize = 10.sp, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxWidth().height(76.dp)) {
                        val h = size.height / 3f
                        drawRect(Brush.horizontalGradient(listOf(Color(0xFF2B0008), Color(0xFF99001A), Color(0xFFFF1744), Color(0xFFFF8A80))), Offset.Zero, size.copy(height = h))
                        drawRect(Brush.horizontalGradient(listOf(Color(0xFF002611), Color(0xFF00E676), Color(0xFF001A4D), Color(0xFF2979FF))), Offset(0f, h), size.copy(height = h))
                        drawRect(Brush.horizontalGradient(listOf(Color.Black, Color(0xFF141414), Color(0xFF555555), Color(0xFFAAAAAA), Color.White)), Offset(0f, h * 2), size.copy(height = h))
                    }
                    if (baseBitmap != null) {
                        TextButton(onClick = { showPattern = false }, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(24.dp)) {
                            Text("Volver a fotografía guardada", fontSize = 11.sp)
                        }
                    }
                }
                Text(if (isPressed) "Mostrando imagen/pantalla original sin filtros" else "Toca '+ Foto' para guardar una captura y calibrar encima", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (liveError != null) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = Color(0xFF2A0810), border = BorderStroke(1.dp, Color(0xFFFF2A55))) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Auditor en Vivo — Error detectado:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6B8B))
                    Text(liveError ?: "", fontSize = 11.sp, color = Color.White, maxLines = 4)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("RgbPlusLiveError", liveError))
                            Toast.makeText(ctx, "Error copiado para enviar", Toast.LENGTH_SHORT).show()
                        }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("Copiar error", fontSize = 11.sp) }
                        OutlinedButton(onClick = { PrivilegedShellExecutor.clearError() }, border = cardBorder(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("Cerrar", fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}
