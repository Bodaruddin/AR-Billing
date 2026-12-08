package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adds a layered 3D drop shadow and subtle depth lift around a card so it pops
 * in both light mode and dark mode.
 */
fun Modifier.card3DShadow(
    cornerRadius: Dp = 18.dp,
    isDark: Boolean = false,
    elevation: Dp = 10.dp,
    glowColor: Color? = null,
    shape: Shape = RoundedCornerShape(cornerRadius)
): Modifier {
    val ambient = when {
        glowColor != null -> glowColor.copy(alpha = if (isDark) 0.70f else 0.55f)
        isDark -> Color(0xFF38BDF8).copy(alpha = 0.26f)
        else -> Color(0xFF1E3A8A).copy(alpha = 0.26f)
    }
    val spot = when {
        glowColor != null -> glowColor.copy(alpha = if (isDark) 0.92f else 0.78f)
        isDark -> Color.Black
        else -> Color(0xFF0A1D4E).copy(alpha = 0.45f)
    }
    return this
        .drawBehind {
            val r = cornerRadius.toPx()
            val cr = CornerRadius(r, r)

            // Soft 3D base-depth cast directly below the card
            val baseColor = when {
                glowColor != null -> Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f)
                isDark -> Color.Black.copy(alpha = 0.75f)
                else -> Color(0xFF0F2B6B).copy(alpha = 0.14f)
            }
            drawRoundRect(
                color = baseColor,
                topLeft = Offset(0f, 3.5.dp.toPx()),
                size = Size(size.width, size.height),
                cornerRadius = cr
            )

            // Subtle ambient outer halo on dark surfaces or colored tiles for clear 3D edge separation
            if (isDark || glowColor != null) {
                val rimGlow = glowColor?.copy(alpha = 0.28f) ?: Color(0xFF60A5FA).copy(alpha = 0.16f)
                drawRoundRect(
                    color = rimGlow,
                    topLeft = Offset(-0.5.dp.toPx(), -0.5.dp.toPx()),
                    size = Size(size.width + 1.dp.toPx(), size.height + 1.dp.toPx()),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = ambient,
            spotColor = spot
        )
}

/**
 * 3D directional-lighting border: bright top specular edge transitioning to a darker bottom bevel.
 */
fun card3DBorder(
    isDark: Boolean,
    isColoredCard: Boolean = false,
    accent: Color? = null
): BorderStroke {
    val brush = when {
        isColoredCard -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.78f),
                Color.White.copy(alpha = 0.26f),
                Color.Black.copy(alpha = 0.28f)
            )
        )
        isDark -> Brush.verticalGradient(
            listOf(
                (accent ?: Color(0xFF93C5FD)).copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.12f),
                Color.Black.copy(alpha = 0.65f)
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                Color.White,
                (accent ?: Color(0xFF93C5FD)).copy(alpha = 0.55f),
                Color(0xFF64748B).copy(alpha = 0.34f)
            )
        )
    }
    return BorderStroke(1.3.dp, brush)
}

/**
 * Adds a subtle inner 3D top specular highlight and bottom thickness lip inside a card.
 */
fun Modifier.inner3DBevel(
    isDark: Boolean = false,
    isColoredCard: Boolean = false
): Modifier = this.drawBehind {
    // Top specular highlight
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(
                    alpha = when {
                        isColoredCard -> 0.26f
                        isDark -> 0.08f
                        else -> 0.65f
                    }
                ),
                Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.38f
        )
    )
    // Bottom inner 3D depth lip
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(
                    alpha = when {
                        isColoredCard -> 0.22f
                        isDark -> 0.28f
                        else -> 0.07f
                    }
                )
            ),
            startY = size.height * 0.78f,
            endY = size.height
        )
    )
}

@Composable
fun isThemeDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
