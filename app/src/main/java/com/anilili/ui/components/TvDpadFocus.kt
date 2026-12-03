package com.anilili.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.anilili.data.settings.SettingsStore
import com.anilili.ui.adaptive.LocalAppDeviceProfile

/**
 * Draws a crisp D-pad focus ring on TV when [focused] is true and `tvFocusGlow` is enabled.
 */
@Composable
fun Modifier.tvDpadFocusRing(
    focused: Boolean,
    shape: Shape = RoundedCornerShape(12.dp),
): Modifier {
    val isTv = LocalAppDeviceProfile.current.isTv
    val glowEnabled by SettingsStore.tvFocusGlow.collectAsState()
    if (!isTv || !glowEnabled) return this
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tvDpadFocusRing",
    )
    return this.border(width = if (focused) 2.5.dp else 0.dp, color = borderColor, shape = shape)
}
