package com.erns.alertauni.screen.notifications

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.demo.DemoConfig
import com.erns.alertauni.data.model.NotificacionEntity
import kotlinx.coroutines.launch
import com.erns.alertauni.ui.theme.MyBackgroundColor
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    onNavigateBack: () -> Unit,
    onOpenPost: (Int) -> Unit = {},
    accountMenu: @Composable () -> Unit = {},
    viewModel: NotificationCenterViewModel = hiltViewModel()
) {
    val notifications by viewModel.notifications.collectAsState()
    val unreadCount by viewModel.unreadCount.collectAsState()
    val currentFilter by viewModel.filter.collectAsState()
    var selectedNotification by remember { mutableStateOf<NotificacionEntity?>(null) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val localSnackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // DisposableEffect limpia diálogos temporales al abandonar la pantalla de notificaciones
    DisposableEffect(Unit) {
        onDispose {
            selectedNotification = null
            showClearConfirmDialog = false
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(localSnackbarHost) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Centro de Notificaciones",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MyPrimaryForegroundColor
                        )
                        if (unreadCount > 0) {
                            Text(
                                text = "$unreadCount sin leer",
                                fontSize = 12.sp,
                                color = MySecondaryColor
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar",
                            tint = MyPrimaryForegroundColor
                        )
                    }
                },
                actions = {
                    // Botón solo en modo demo para probar push en 4s aunque se cierre la app
                    if (DemoConfig.ENABLED) {
                        IconButton(onClick = {
                            viewModel.scheduleDemoPush(delaySeconds = 4L)
                            scope.launch {
                                localSnackbarHost.currentSnackbarData?.dismiss()
                                localSnackbarHost.showSnackbar("Push programado en 4s (puedes cerrar la app)")
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Simular push de anuncio",
                                tint = MyPrimaryForegroundColor
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.markAllAsRead() },
                        enabled = unreadCount > 0
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Marcar todas como leídas",
                            tint = if (unreadCount > 0) MyPrimaryForegroundColor else MyMutedForegroundColor
                        )
                    }
                    if (notifications.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirmDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Limpiar historial",
                                tint = MyPrimaryForegroundColor
                            )
                        }
                    }
                    // Menú discreto de cuenta/cerrar sesión integrado en la barra superior
                    accountMenu()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MyPrimaryColor
                )
            )
        },
        containerColor = MyBackgroundColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Chips de filtrado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = currentFilter == NotificationFilter.ALL,
                    onClick = { viewModel.setFilter(NotificationFilter.ALL) },
                    label = { Text("Todas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MyPrimaryColor,
                        selectedLabelColor = MyPrimaryForegroundColor
                    )
                )
                FilterChip(
                    selected = currentFilter == NotificationFilter.UNREAD,
                    onClick = { viewModel.setFilter(NotificationFilter.UNREAD) },
                    label = { Text("No leídas ($unreadCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MyPrimaryColor,
                        selectedLabelColor = MyPrimaryForegroundColor
                    )
                )
                FilterChip(
                    selected = currentFilter == NotificationFilter.READ,
                    onClick = { viewModel.setFilter(NotificationFilter.READ) },
                    label = { Text("Leídas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MyPrimaryColor,
                        selectedLabelColor = MyPrimaryForegroundColor
                    )
                )
            }

            if (notifications.isEmpty()) {
                EmptyNotificationState(currentFilter)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        NotificationItemCard(
                            notification = notif,
                            onClick = {
                                if (!notif.leida) {
                                    viewModel.toggleReadStatus(notif)
                                }
                                selectedNotification = notif
                            },
                            onToggleRead = { viewModel.toggleReadStatus(notif) },
                            onDelete = { viewModel.deleteNotification(notif.id) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    // Modal de Detalle de Alerta
    selectedNotification?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedNotification = null },
            title = {
                Text(
                    text = item.titulo.ifBlank { "Notificación del Sistema" },
                    fontWeight = FontWeight.Bold,
                    color = MyForegroundColor
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.cursoId.isNotBlank()) {
                        Text(
                            text = "Curso: ${item.cursoId}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MyPrimaryColor
                        )
                    }
                    Text(
                        text = "Fecha: ${item.fecha}",
                        fontSize = 12.sp,
                        color = MyMutedForegroundColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.mensaje,
                        fontSize = 15.sp,
                        color = MyForegroundColor
                    )
                }
            },
            confirmButton = {
                // Si la notificación está vinculada a un anuncio, permite abrirlo directamente
                val linkedPostId = item.postId
                if (linkedPostId != null && linkedPostId > 0) {
                    Button(onClick = {
                        viewModel.markAsReadIfNeeded(item)
                        selectedNotification = null
                        onOpenPost(linkedPostId)
                    }) {
                        Text("Ver anuncio")
                    }
                } else {
                    Button(onClick = { selectedNotification = null }) {
                        Text("Cerrar")
                    }
                }
            },
            dismissButton = {
                if (item.postId != null && item.postId > 0) {
                    TextButton(onClick = { selectedNotification = null }) {
                        Text("Cerrar")
                    }
                }
            }
        )
    }

    // Modal de Confirmación para Limpiar
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("¿Eliminar todas las notificaciones?") },
            text = { Text("Esta acción borrará todo el historial local recibido en este dispositivo.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.clearAll()
                    showClearConfirmDialog = false
                }) {
                    Text("Eliminar todas")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun NotificationItemCard(
    notification: NotificacionEntity,
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.leida) MySurfaceColor else MySecondaryColor.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (notification.leida) 1.dp else 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Indicador de no leído
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, end = 10.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (notification.leida) MyBorderColor else MyPrimaryColor)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.titulo.ifBlank { "AlertaUNI" },
                        fontWeight = if (notification.leida) FontWeight.Medium else FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MyForegroundColor,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = notification.fecha,
                        fontSize = 11.sp,
                        color = MyMutedForegroundColor
                    )
                }

                if (notification.cursoId.isNotBlank()) {
                    Text(
                        text = "Curso: ${notification.cursoId}",
                        fontSize = 12.sp,
                        color = MyPrimaryColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = notification.mensaje,
                    fontSize = 13.sp,
                    color = if (notification.leida) MyMutedForegroundColor else MyForegroundColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Acciones inferiores
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onToggleRead) {
                        Icon(
                            imageVector = if (notification.leida) Icons.Outlined.CheckCircle else Icons.Default.CheckCircle,
                            contentDescription = if (notification.leida) "Marcar no leída" else "Marcar leída",
                            modifier = Modifier.size(16.dp),
                            tint = MyPrimaryColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (notification.leida) "Marcar no leída" else "Marcar leída",
                            fontSize = 12.sp,
                            color = MyPrimaryColor
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar",
                            tint = MyMutedForegroundColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyNotificationState(currentFilter: NotificationFilter) {
    val message = when (currentFilter) {
        NotificationFilter.ALL -> "No tienes notificaciones en el historial."
        NotificationFilter.UNREAD -> "No tienes notificaciones pendientes de leer."
        NotificationFilter.READ -> "No hay notificaciones marcadas como leídas."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MyMutedForegroundColor.copy(alpha = 0.6f)
            )
            Text(
                text = "Bandeja vacía",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MyForegroundColor
            )
            Text(
                text = message,
                fontSize = 14.sp,
                color = MyMutedForegroundColor
            )
        }
    }
}
