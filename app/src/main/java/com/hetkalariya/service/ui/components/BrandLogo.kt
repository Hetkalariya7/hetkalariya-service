package com.hetkalariya.service.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hetkalariya.service.ui.theme.BrandBlue
import com.hetkalariya.service.ui.theme.BrandIndigo
import com.hetkalariya.service.ui.theme.BrandPurple

@Composable
fun BrandLogoMark(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    colors = listOf(BrandBlue, BrandIndigo, BrandPurple)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.68f)) {
            val w = this.size.width
            val h = this.size.height

            // Document body
            val docPath = Path().apply {
                moveTo(w * 0.14f, h * 0.08f)
                lineTo(w * 0.64f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.32f)
                lineTo(w * 0.88f, h * 0.88f)
                quadraticBezierTo(w * 0.88f, h * 0.94f, w * 0.80f, h * 0.94f)
                lineTo(w * 0.18f, h * 0.94f)
                quadraticBezierTo(w * 0.10f, h * 0.94f, w * 0.10f, h * 0.86f)
                lineTo(w * 0.10f, h * 0.14f)
                quadraticBezierTo(w * 0.10f, h * 0.08f, w * 0.14f, h * 0.08f)
                close()
            }
            drawPath(docPath, color = Color.White)

            // Folded corner
            val fold = Path().apply {
                moveTo(w * 0.64f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.32f)
                lineTo(w * 0.68f, h * 0.32f)
                quadraticBezierTo(w * 0.64f, h * 0.32f, w * 0.64f, h * 0.28f)
                close()
            }
            drawPath(fold, color = Color(0xFFC7D2FE))

            // Accent lines
            drawRoundRect(
                color = BrandBlue,
                topLeft = Offset(w * 0.24f, h * 0.44f),
                size = Size(w * 0.36f, h * 0.07f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = BrandPurple,
                topLeft = Offset(w * 0.24f, h * 0.59f),
                size = Size(w * 0.50f, h * 0.07f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = Color(0xFFA78BFA),
                topLeft = Offset(w * 0.24f, h * 0.74f),
                size = Size(w * 0.32f, h * 0.07f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            // Tiny check badge
            drawCircle(
                color = BrandBlue,
                radius = w * 0.18f,
                center = Offset(w * 0.77f, h * 0.78f)
            )
            val check = Path().apply {
                moveTo(w * 0.69f, h * 0.78f)
                lineTo(w * 0.75f, h * 0.84f)
                lineTo(w * 0.86f, h * 0.72f)
            }
            drawPath(
                check,
                color = Color.White,
                style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun BrandHeader(
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogoMark(size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Hetkalariya Service",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "All Your Document Tools. One Free Platform.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}
