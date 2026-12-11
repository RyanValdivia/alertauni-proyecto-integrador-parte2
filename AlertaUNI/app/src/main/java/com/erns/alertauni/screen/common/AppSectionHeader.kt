package com.erns.alertauni.screen.common

import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

/** Altura única de todas las cabeceras de sección (Anuncios, Cursos, Contactos, Alertas). */
val SectionHeaderHeight = 92.dp

private val HeaderStartPadding = 20.dp
private val HeaderEndPadding = 6.dp

/**
 * Cabecera de sección unificada.
 *
 * Mantiene el mismo alto, padding, jerarquía tipográfica y tamaño de iconos en todas las
 * pantallas para que la app se sienta consistente. Admite un icono de navegación a la
 * izquierda (por ejemplo "atrás") y un slot de acciones a la derecha.
 *
 * Cuando [searchOpen] es true reemplaza el título por un campo de búsqueda del mismo alto.
 */
@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    username: String? = null,
    subtitle: String? = null,
    navigationIcon: @Composable (() -> Unit)? = null,
    searchOpen: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = "Buscar...",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    // En horizontal el alto disponible es poco: se compacta la cabecera.
    val compact = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 72.dp else SectionHeaderHeight)
            .background(MyPrimaryColor)
            .padding(
                start = if (navigationIcon != null) 4.dp else HeaderStartPadding,
                end = HeaderEndPadding
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navigationIcon?.invoke()

        if (searchOpen) {
            SearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = searchPlaceholder,
                onClose = onCloseSearch,
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (navigationIcon != null) 4.dp else 0.dp,
                        end = 4.dp
                    )
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (navigationIcon != null) 4.dp else 0.dp,
                        end = 8.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                if (!username.isNullOrBlank()) {
                    Text(
                        text = username,
                        color = MySecondaryColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = title,
                    color = MyPrimaryForegroundColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 20.sp else 26.sp,
                    lineHeight = if (compact) 24.sp else 31.sp,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = MyPrimaryForegroundColor.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                color = MyMutedForegroundColor,
                fontSize = 15.sp
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MySurfaceColor,
            unfocusedContainerColor = MySurfaceColor,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = MyForegroundColor,
            unfocusedTextColor = MyForegroundColor,
            cursorColor = MyPrimaryColor
        ),
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar búsqueda",
                    tint = MyMutedForegroundColor
                )
            }
        },
        modifier = modifier
    )
}

/**
 * Icono de acción de cabecera con medidas uniformes en todas las pantallas.
 * Mantiene el área táctil de 48dp que recomienda Material, pero el icono siempre mide 24dp.
 */
@Composable
fun HeaderAction(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MyPrimaryForegroundColor,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
        )
    }
}
