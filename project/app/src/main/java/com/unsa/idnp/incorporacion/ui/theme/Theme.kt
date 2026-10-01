package com.unsa.idnp.incorporacion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MyBackgroundColor = Color(0xFFF8FAFC)
val MySurfaceColor = Color(0xFFFFFFFF)
val MyPrimaryColor = Color(0xFF1E3A8A)
val MyPrimaryForegroundColor = Color(0xFFFFFFFF)
val MySecondaryColor = Color(0xFFE0E7FF)
val MyMutedForegroundColor = Color(0xFF64748B)

private val Colors = lightColorScheme(
    primary = MyPrimaryColor,
    onPrimary = MyPrimaryForegroundColor,
    background = MyBackgroundColor,
    surface = MySurfaceColor
)

@Composable
fun IncorporacionTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
