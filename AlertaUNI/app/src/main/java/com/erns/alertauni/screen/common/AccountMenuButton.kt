package com.erns.alertauni.screen.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor

// Botón discreto de cuenta en la cabecera morada con menú desplegable para ver sesión y cerrar sesión
@Composable
fun AccountMenuButton(
    userType: String,
    activeEmail: String,
    onRequestLogout: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val roleLabel = if (userType == "PROFESSOR") "Docente" else "Estudiante"

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.AccountCircle,
                contentDescription = "Cuenta y cerrar sesión",
                tint = MyPrimaryForegroundColor,
                modifier = Modifier.size(26.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = roleLabel,
                    color = MyPrimaryColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                if (activeEmail.isNotBlank()) {
                    Text(
                        text = activeEmail,
                        color = MyMutedForegroundColor,
                        fontSize = 13.sp
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Cerrar sesión",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    expanded = false
                    onRequestLogout()
                }
            )
        }
    }
}
