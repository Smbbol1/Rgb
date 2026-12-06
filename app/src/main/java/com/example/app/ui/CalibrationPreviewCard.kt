package com.example.app.ui
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
fun CalibrationPreviewCard(onCompareChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    LaunchedEffect(isPressed) { onCompareChange(isPressed) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Patrón de Calibración en Vivo", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = {},
                    interactionSource = interaction,
                    border = cardBorder(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Text(if (isPressed) "Mostrando Nativo..." else "Mantener para comparar", fontSize = 11.sp)
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                val h = size.height / 3f
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF2B0008), Color(0xFF99001A), Color(0xFFFF1744), Color(0xFFFF8A80))), Offset.Zero, size.copy(height = h))
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF002611), Color(0xFF00E676), Color(0xFF001A4D), Color(0xFF2979FF))), Offset(0f, h), size.copy(height = h))
                drawRect(Brush.horizontalGradient(listOf(Color.Black, Color(0xFF141414), Color(0xFF555555), Color(0xFFAAAAAA), Color.White)), Offset(0f, h * 2), size.copy(height = h))
                for (i in 0..16) {
                    val x = size.width * 0.65f + (i * 4f)
                    if (x < size.width) drawLine(Color.White.copy(alpha = 0.7f), Offset(x, h * 2), Offset(x, size.height), strokeWidth = 1f)
                }
            }
            Text("Acutancia 1px • Negros OLED 0% • Carmesí DCI-P3", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
