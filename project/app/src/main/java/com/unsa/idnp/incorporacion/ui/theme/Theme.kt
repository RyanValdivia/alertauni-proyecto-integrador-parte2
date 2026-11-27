package com.unsa.idnp.incorporacion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Paleta tomada del diseño UniPass. */
object UniPass {
    val Background = Color(0xFFF8F9FF)
    val Surface = Color(0xFFFFFFFF)
    val Primary = Color(0xFF0066FF)
    val PrimaryDark = Color(0xFF0050CB)
    val Soft = Color(0xFFEFF4FF)
    val Chip = Color(0xFFDAE2FD)
    val Navy = Color(0xFF0A1F38)
    val Muted = Color(0xFF5B6478)
    val Green = Color(0xFF006645)
    val GreenBright = Color(0xFF10B981)
    val GreenSoft = Color(0xFFD4FBE9)
    val Red = Color(0xFFBA1A1A)
    val RedSoft = Color(0xFFFFDAD6)
}

private val Colors = lightColorScheme(
    primary = UniPass.Primary,
    onPrimary = Color.White,
    background = UniPass.Background,
    onBackground = UniPass.Navy,
    surface = UniPass.Surface,
    onSurface = UniPass.Navy,
    error = UniPass.Red
)

@Composable
fun UniPassTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
