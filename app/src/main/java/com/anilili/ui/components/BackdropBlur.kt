package com.anilili.ui.components

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import com.anilili.data.settings.GlassSection
import com.anilili.data.settings.LiquidGlassIntensity
import com.anilili.data.settings.SettingsStore

/**
 * Whether a live blur can be drawn here: RenderEffect arrived in Android 12, and below it Haze can
 * only lay a flat scrim, which is worse than the painted translucency every caller already has.
 */
val backdropBlurAvailable: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Whether [section] draws live Liquid Glass right now on both mobile and television.
 */
@Composable
fun glassEnabled(section: GlassSection): Boolean {
    val on by SettingsStore.glass.getValue(section).collectAsState()
    return on && backdropBlurAvailable
}

/**
 * Frosted glass over whatever [state]'s `hazeSource` draws, tinted with [tint] on top of the blur.
 */
@OptIn(ExperimentalHazeApi::class)
fun Modifier.backdropBlur(
    state: HazeState?,
    tint: Color,
    radius: Dp = 16.dp,
    intensity: LiquidGlassIntensity = SettingsStore.liquidGlassIntensity.value,
): Modifier =
    if (state == null || !backdropBlurAvailable) {
        this
    } else {
        hazeEffect(
            state,
            HazeStyle(
                backgroundColor = Color.Black,
                tint = HazeTint(tint),
                blurRadius = radius * intensity.blurScale,
                noiseFactor = 0f,
            ),
        ) {
            inputScale = HazeInputScale.Fixed(0.33f)
            canDrawArea = { true }
        }
    }

/**
 * Liquid Glass surface for both TV and mobile: combines live [backdropBlur] (when available)
 * with a crisp top-left-to-bottom-right specular rim highlight.
 */
fun Modifier.liquidGlass(
    state: HazeState?,
    tint: Color,
    shape: Shape = RoundedCornerShape(16.dp),
    radius: Dp = 18.dp,
    intensity: LiquidGlassIntensity = SettingsStore.liquidGlassIntensity.value,
): Modifier = this
    .backdropBlur(state = state, tint = tint, radius = radius, intensity = intensity)
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = intensity.rimAlpha),
                Color.White.copy(alpha = intensity.rimAlpha * 0.25f),
                Color.White.copy(alpha = intensity.rimAlpha * 0.55f),
            ),
        ),
        shape = shape,
    )
