package com.erns.alertauni.screen.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Compatibilidad con las pantallas que ya usaban este componente.
 * Ahora delega en [AppSectionHeader] para que todas las cabeceras compartan medidas.
 */
@Composable
fun SearchBoxComponent(
    userName: String,
    title: String,
    onSearchQueryChanged: (String) -> Unit = {},
    trailingAction: @Composable () -> Unit = {},
    /** Si se indica, la cabecera muestra una flecha de retroceso a la izquierda. */
    onBack: (() -> Unit)? = null
) {
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    AppSectionHeader(
        title = title,
        username = userName,
        navigationIcon = onBack?.let { back ->
            {
                HeaderAction(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Regresar",
                    onClick = back
                )
            }
        },
        searchOpen = showSearch,
        searchQuery = query,
        searchPlaceholder = "Buscar...",
        onSearchQueryChange = {
            query = it
            onSearchQueryChanged(it)
        },
        onCloseSearch = {
            showSearch = false
            query = ""
            onSearchQueryChanged("")
        },
        actions = {
            if (!showSearch) {
                HeaderAction(
                    icon = Icons.Default.Search,
                    contentDescription = "Buscar",
                    onClick = { showSearch = true }
                )
            }
            trailingAction()
        }
    )
}
