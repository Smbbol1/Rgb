package com.example.app.ui
import android.content.*
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.app.shell.PrivilegedShellExecutor

@Composable
fun CalibrationPreviewCard(onCompareChange: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val liveError by PrivilegedShellExecutor.lastError.collectAsState()
    LaunchedEffect(isPressed) { onCompareChange(isPressed) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Patrón de Calibración en Vivo", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = {}, interactionSource = interaction, border = cardBorder(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(30.dp)) {
                        Text(if (isPressed) "Mostrando Nativo..." else "Mantener para comparar", fontSize = 11.sp)
                    }
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    val h = size.height / 3f
                    drawRect(Brush.horizontalGradient(listOf(Color(0xFF2B0008), Color(0xFF99001A), Color(0xFFFF1744), Color(0xFFFF8A80))), Offset.Zero, size.copy(height = h))
                    drawRect(Brush.horizontalGradient(listOf(Color(0xFF002611), Color(0xFF00E676), Color(0xFF001A4D), Color(0xFF2979FF))), Offset(0f, h), size.copy(height = h))
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color(0xFF141414), Color(0xFF555555), Color(0xFFAAAAAA), Color.White)), Offset(0f, h * 2), size.copy(height = h))
                }
                Text("Acutancia 1px • Negros OLED 0% • Carmesí DCI-P3", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
