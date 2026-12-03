package com.anilili.data.settings

/**
 * The parts of the phone interface that draw live frosted glass, each switchable on its own.
 *
 * Per part because the costs differ: the navigation bar blurs every frame of every tab, while
 * Details only blurs once its header is back over the page. Someone on a phone that stutters can
 * drop the expensive part and keep the rest. Appearance also carries a master switch over all of
 * them ([SettingsStore.setAllGlass]) for someone who wants none of it.
 *
 * The persisted key is derived from [name], so renaming a constant resets that switch for everyone.
 */
enum class GlassSection(val label: String, val description: String) {
    NAVIGATION("Navigation bar", "Blur the page behind the bottom menu"),
    HOME("Home", "Genre pills, spotlight tags, card buttons and the header"),
    DETAILS("Details", "The header once you scroll down a title"),
    BROWSE("Browse", "The search header over the results"),
    POPUPS("Popups", "Blur the screen behind popups and sheets"),
    REFRESH("Refresh spinner", "The circle you pull down to reload a page"),
}

/**
 * How strong the Liquid Glass blur and specular rim appear across both TV and mobile.
 */
enum class LiquidGlassIntensity(
    val storedValue: String,
    val label: String,
    val blurScale: Float,
    val rimAlpha: Float,
) {
    SUBTLE("subtle", "Subtle", 0.65f, 0.14f),
    BALANCED("balanced", "Balanced", 1.0f, 0.24f),
    VIVID("vivid", "Vivid", 1.45f, 0.36f);

    fun next(): LiquidGlassIntensity = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromStored(value: String?): LiquidGlassIntensity =
            entries.firstOrNull { it.storedValue == value } ?: BALANCED
    }
}
