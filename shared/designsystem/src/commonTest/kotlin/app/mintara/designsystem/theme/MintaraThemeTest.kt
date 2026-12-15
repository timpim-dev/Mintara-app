package app.mintara.designsystem.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MintaraThemeTest {

    @Test
    fun allAccentPalettesProduceDistinctLightAndDarkSchemes() {
        AccentPalette.entries.forEach { palette ->
            val light = mintaraColorScheme(palette, darkTheme = false)
            val dark = mintaraColorScheme(palette, darkTheme = true)
            assertNotEquals(light.surface, dark.surface, "Palette $palette must differ between light and dark")
            assertNotEquals(light.primary, light.onPrimary, "Primary and onPrimary must contrast for $palette")
            assertNotEquals(dark.primary, dark.onPrimary, "Dark primary and onPrimary must contrast for $palette")
        }
    }

    @Test
    fun defaultThemeSettingsFollowPrivacyAndSystemDefaults() {
        val defaults = MintaraThemeSettings()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(AccentPalette.MINT_SAGE, defaults.accentPalette)
        assertEquals(false, defaults.reducedMotion)
    }
}
