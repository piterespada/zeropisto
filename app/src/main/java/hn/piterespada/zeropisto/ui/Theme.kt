package hn.piterespada.zeropisto.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import hn.piterespada.zeropisto.R

enum class ThemeMode { SYSTEM, DARK, LIGHT }

private val dark = darkColorScheme(primary=Color(0xFFC5A5FF), onPrimary=Color(0xFF29174C),
    background=Color(0xFF191B1F), surface=Color(0xFF22252B), surfaceVariant=Color(0xFF30333A),
    onBackground=Color(0xFFF5F5F7), onSurface=Color(0xFFF5F5F7))
private val light = lightColorScheme(primary=Color(0xFF6944A8), background=Color(0xFFF4F5F7),
    surface=Color.White, surfaceVariant=Color(0xFFE7E7ED), onBackground=Color(0xFF191B1F), onSurface=Color(0xFF191B1F))

@Composable fun ZeroTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val useDark = when(mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    val family = FontFamily(Font(R.font.nunito, FontWeight.Normal), Font(R.font.nunito, FontWeight.Bold))
    val t = Typography()
    val typography = t.copy(
        displayLarge=t.displayLarge.copy(fontFamily=family), headlineLarge=t.headlineLarge.copy(fontFamily=family),
        headlineMedium=t.headlineMedium.copy(fontFamily=family), headlineSmall=t.headlineSmall.copy(fontFamily=family),
        titleLarge=t.titleLarge.copy(fontFamily=family), titleMedium=t.titleMedium.copy(fontFamily=family), titleSmall=t.titleSmall.copy(fontFamily=family),
        bodyLarge=t.bodyLarge.copy(fontFamily=family), bodyMedium=t.bodyMedium.copy(fontFamily=family), bodySmall=t.bodySmall.copy(fontFamily=family),
        labelLarge=t.labelLarge.copy(fontFamily=family), labelMedium=t.labelMedium.copy(fontFamily=family), labelSmall=t.labelSmall.copy(fontFamily=family))
    MaterialTheme(colorScheme=if(useDark) dark else light, typography=typography, content=content)
}
