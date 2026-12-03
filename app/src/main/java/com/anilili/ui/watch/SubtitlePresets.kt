package com.anilili.ui.watch

import com.anilili.data.settings.CaptionBackgroundColor
import com.anilili.data.settings.CaptionEdgeStyle
import com.anilili.data.settings.CaptionFont
import com.anilili.data.settings.CaptionPosition
import com.anilili.data.settings.CaptionStyle
import com.anilili.data.settings.CaptionTextColor

/**
 * One-tap caption style presets for Nix.
 *
 * Each preset produces a complete [CaptionStyle] so switching presets updates colour, edge,
 * background, font, and scale atomically without leaving stale values from a previous look.
 */
enum class SubtitlePreset(val label: String) {
    DEFAULT("Default"),
    CINEMA("Cinema"),
    ANIME_CLASSIC("Anime Classic"),
    HIGH_CONTRAST("High Contrast"),
    MINIMAL("Minimal");

    fun toStyle(): CaptionStyle = when (this) {
        DEFAULT -> CaptionStyle()
        CINEMA -> CaptionStyle(
            backgroundOpacityPercent = 35,
            backgroundColor = CaptionBackgroundColor.BLACK,
            textScalePercent = 105,
            textOpacityPercent = 95,
            boldText = false,
            font = CaptionFont.SERIF,
            edgeMarginPercent = 8,
            position = CaptionPosition.BOTTOM,
            textColor = CaptionTextColor.WHITE,
            edgeStyle = CaptionEdgeStyle.DROP_SHADOW,
        )
        ANIME_CLASSIC -> CaptionStyle(
            backgroundOpacityPercent = 0,
            backgroundColor = CaptionBackgroundColor.BLACK,
            textScalePercent = 115,
            textOpacityPercent = 100,
            boldText = true,
            font = CaptionFont.SANS,
            edgeMarginPercent = 6,
            position = CaptionPosition.BOTTOM,
            textColor = CaptionTextColor.YELLOW,
            edgeStyle = CaptionEdgeStyle.OUTLINE,
        )
        HIGH_CONTRAST -> CaptionStyle(
            backgroundOpacityPercent = 85,
            backgroundColor = CaptionBackgroundColor.BLACK,
            textScalePercent = 125,
            textOpacityPercent = 100,
            boldText = true,
            font = CaptionFont.SANS,
            edgeMarginPercent = 6,
            position = CaptionPosition.BOTTOM,
            textColor = CaptionTextColor.WHITE,
            edgeStyle = CaptionEdgeStyle.NONE,
        )
        MINIMAL -> CaptionStyle(
            backgroundOpacityPercent = 0,
            backgroundColor = CaptionBackgroundColor.BLACK,
            textScalePercent = 90,
            textOpacityPercent = 90,
            boldText = false,
            font = CaptionFont.CONDENSED,
            edgeMarginPercent = 5,
            position = CaptionPosition.BOTTOM,
            textColor = CaptionTextColor.WHITE,
            edgeStyle = CaptionEdgeStyle.DROP_SHADOW,
        )
    }

    companion object {
        fun matching(style: CaptionStyle): SubtitlePreset? =
            entries.firstOrNull { it.toStyle() == style }
    }
}
