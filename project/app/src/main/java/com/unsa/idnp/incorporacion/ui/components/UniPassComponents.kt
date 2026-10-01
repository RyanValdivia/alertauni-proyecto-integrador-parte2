package com.unsa.idnp.incorporacion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unsa.idnp.incorporacion.ui.theme.UniPass

/** Fondo de pantalla UniPass con el padding lateral del diseño. */
@Composable
fun UniPassScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UniPass.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) { content() }
}

/** Marca provisional (el logo del diseño es una imagen raster de baja resolución). */
@Composable
fun LogoMark(size: Dp = 36.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 4))
            .background(UniPass.Chip),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.School, contentDescription = "UniPass", tint = UniPass.Primary, modifier = Modifier.size(size * 0.6f))
    }
}

@Composable
fun UniPassTopBar(title: String, onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = UniPass.Navy)
            }
        } else {
            Spacer(Modifier.size(16.dp))
        }
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = UniPass.Navy, modifier = Modifier.weight(1f))
        LogoMark(32.dp)
        Spacer(Modifier.size(12.dp))
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    color: Color = UniPass.Primary
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            disabledContainerColor = UniPass.Chip,
            disabledContentColor = Color.White
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = UniPass.Primary) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = color,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
}

@Composable
fun Pill(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier, dot: Boolean = false) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(foreground)
            )
            Spacer(Modifier.size(6.dp))
        }
        Text(text, color = foreground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Plantilla de las pantallas de resultado del diseño (validando, éxito, inválido, expirado,
 * ya registrado): círculo con ícono, título, subtítulo, contenido opcional y acciones abajo.
 */
@Composable
fun StatusScreen(
    icon: ImageVector?,
    iconTint: Color,
    circleColor: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    topPill: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
    primaryText: String? = null,
    onPrimary: () -> Unit = {},
    primaryIcon: ImageVector? = null,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
    indicator: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(circleColor.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(circleColor),
                contentAlignment = Alignment.Center
            ) {
                when {
                    indicator != null -> indicator()
                    icon != null -> Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(40.dp))
                }
            }
        }
        if (topPill != null) {
            Spacer(Modifier.height(16.dp))
            topPill()
        }
        Spacer(Modifier.height(28.dp))
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UniPass.Navy, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, fontSize = 16.sp, color = UniPass.Muted, textAlign = TextAlign.Center)
        if (content != null) {
            Spacer(Modifier.height(24.dp))
            content()
        }
        Spacer(Modifier.weight(1f))
        if (primaryText != null) {
            PrimaryButton(primaryText, onPrimary, icon = primaryIcon)
        }
        if (secondaryText != null) {
            Spacer(Modifier.height(4.dp))
            TextLink(secondaryText, onSecondary)
        }
    }
}

/** Tarjeta blanca con sombra suave, común a casi todas las pantallas. */
@Composable
fun UniPassCard(modifier: Modifier = Modifier, background: Color = UniPass.Surface, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}
