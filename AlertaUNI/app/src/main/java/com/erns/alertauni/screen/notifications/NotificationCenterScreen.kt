package com.erns.alertauni.screen.notifications

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.demo.DemoConfig
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.screen.common.AppSectionHeader
import com.erns.alertauni.screen.common.HeaderAction
import kotlinx.coroutines.launch
import com.erns.alertauni.ui.theme.MyBackgroundColor
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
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
    val searchQuery by viewModel.searchQuery.collectAsState()
    var isSearching by remember { mutableStateOf(false) }

    var selectedNotification by remember { mutableStateOf<NotificacionEntity?>(null) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val localSnackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose {
            selectedNotification = null
            showClearConfirmDialog = false
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(localSnackbarHost) },
        topBar = {
            AppSectionHeader(
                title = "Alertas",
                subtitle = if (unreadCount > 0) "$unreadCount pendientes" else "Todo al día",
                navigationIcon = {
                    HeaderAction(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Regresar",
                        onClick = onNavigateBack
                    )
                },
                searchOpen = isSearching,
                searchQuery = searchQuery,
                searchPlaceholder = "Buscar...",
                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                onCloseSearch = {
                    viewModel.setSearchQuery("")
                    isSearching = false
                },
                actions = {
                    HeaderAction(
                        icon = Icons.Default.Search,
                        contentDescription = "Buscar",
                        onClick = { isSearching = true },
                        modifier = Modifier.size(40.dp)
                    )
                    if (DemoConfig.ENABLED) {
                        HeaderAction(
                            icon = Icons.Default.NotificationsActive,
                            contentDescription = "Simular push",
                            onClick = {
                                viewModel.scheduleDemoPush(delaySeconds = 4L)
                                scope.launch {
                                    localSnackbarHost.currentSnackbarData?.dismiss()
                                    localSnackbarHost.showSnackbar("Push programado en 4s")
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    HeaderAction(
                        icon = Icons.Default.DoneAll,
                        contentDescription = "Marcar leídas",
                        onClick = { viewModel.markAllAsRead() },
                        enabled = unreadCount > 0,
                        modifier = Modifier.size(40.dp)
                    )
                    if (notifications.isNotEmpty()) {
                        HeaderAction(
                            icon = Icons.Default.Delete,
                            contentDescription = "Limpiar",
                            onClick = { showClearConfirmDialog = true },
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    accountMenu()
                }
            )
        },
        containerColor = MyBackgroundColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filtros limpios sin sombreados grises pesados
            Surface(
                color = MySurfaceColor,
                tonalElevation = 0.dp,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filtros",
                        tint = MyMutedForegroundColor,
                        modifier = Modifier.size(20.dp)
                    )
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
            }

            if (notifications.isEmpty()) {
                EmptyNotificationState(currentFilter)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    // Modal de Detalle de Alerta con Diseño de "Ver Anuncio" Altamente Pulido
    selectedNotification?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedNotification = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MySurfaceColor,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MyPrimaryColor.copy(alpha = 0.12f),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = null,
                                tint = MyPrimaryColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.titulo.ifBlank { "Notificación del Sistema" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MyForegroundColor
                        )
                        Text(
                            text = item.fecha,
                            fontSize = 12.sp,
                            color = MyMutedForegroundColor
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (item.cursoId.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MyPrimaryColor.copy(alpha = 0.08f)
                        ) {
                            Text(
                                text = "Curso: ${item.cursoId}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MyPrimaryColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = item.mensaje,
                        fontSize = 15.sp,
                        color = MyForegroundColor,
                        lineHeight = 22.sp
                    )
                }
            },
            confirmButton = {
                val linkedPostId = item.postId
                if (linkedPostId != null && linkedPostId > 0) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.markAsReadIfNeeded(item)
                                selectedNotification = null
                                onOpenPost(linkedPostId)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = null,
                                tint = MyPrimaryForegroundColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ver Anuncio Completo",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MyPrimaryForegroundColor
                            )
                        }
                        TextButton(
                            onClick = { selectedNotification = null },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cerrar", color = MyMutedForegroundColor, fontSize = 14.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = { selectedNotification = null },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cerrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {}
        )
    }

    // Modal de Confirmación para Limpiar
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MySurfaceColor,
            title = { Text("¿Eliminar todas las notificaciones?", fontWeight = FontWeight.Bold, color = MyForegroundColor) },
            text = { Text("Esta acción borrará todo el historial local recibido en este dispositivo de forma permanente.", color = MyMutedForegroundColor) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAll()
                        showClearConfirmDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor)
                ) {
                    Text("Eliminar todas")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearConfirmDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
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
    // Tarjeta limpia con fondo blanco/surface puro, sin recuadros ni sombreados plomos
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MySurfaceColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            width = if (notification.leida) 1.dp else 1.5.dp,
            color = if (notification.leida) MyBorderColor else MyPrimaryColor.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icono de notificación y punto indicador sutil si no está leída
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (notification.leida) MyMutedForegroundColor.copy(alpha = 0.12f) else MyPrimaryColor.copy(alpha = 0.15f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = if (notification.leida) MyMutedForegroundColor else MyPrimaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (!notification.leida) {
                    Surface(
                        shape = CircleShape,
                        color = MyPrimaryColor,
                        modifier = Modifier
                            .width(8.dp)
                            .height(8.dp)
                    ) {}
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.titulo.ifBlank { "AlertaUNI" },
                        fontWeight = if (notification.leida) FontWeight.SemiBold else FontWeight.Bold,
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
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MyPrimaryColor.copy(alpha = 0.08f)
                    ) {
                        Text(
                            text = notification.cursoId,
                            fontSize = 11.sp,
                            color = MyPrimaryColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = notification.mensaje,
                    fontSize = 13.sp,
                    color = if (notification.leida) MyMutedForegroundColor else MyForegroundColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )

                // Acciones inferiores limpias
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onToggleRead,
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MyPrimaryColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (notification.leida) "Marcar no leída" else "Marcar leída",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MyPrimaryColor
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MyPrimaryColor.copy(alpha = 0.08f),
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MyPrimaryColor
                    )
                }
            }
            Text(
                text = "Bandeja al día",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MyForegroundColor
            )
            Text(
                text = message,
                fontSize = 14.sp,
                color = MyMutedForegroundColor,
                textAlign = TextAlign.Center
            )
        }
    }
}
