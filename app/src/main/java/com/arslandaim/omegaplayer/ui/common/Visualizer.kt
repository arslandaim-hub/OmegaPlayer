/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MusicVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    barCount: Int = 4,
    barWidth: Dp = 3.dp,
    maxHeight: Dp = 18.dp
) {
    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        if (isPlaying) {
            val infiniteTransition = rememberInfiniteTransition(label = "visualizer")
            val durations = listOf(420, 580, 360, 510, 460)
            repeat(barCount) { index ->
                val heightFraction by infiniteTransition.animateFloat(
                    initialValue = 0.22f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = durations[index % durations.size],
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "bar_$index"
                )
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(barColor)
                )
            }
        } else {
            val staticFractions = listOf(0.35f, 0.55f, 0.25f, 0.45f, 0.30f)
            repeat(barCount) { index ->
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .fillMaxHeight(staticFractions[index % staticFractions.size])
                        .clip(RoundedCornerShape(percent = 50))
                        .background(barColor.copy(alpha = 0.5f))
                )
            }
        }
    }
}
