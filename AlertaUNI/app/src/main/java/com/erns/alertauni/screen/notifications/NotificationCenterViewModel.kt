package com.erns.alertauni.screen.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.data.repository.NotificationRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class NotificationFilter {
    ALL,
    UNREAD,
    READ
}

@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val notificationRepository: NotificationRepository,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {

    private val _filter = MutableStateFlow(NotificationFilter.ALL)
    val filter: StateFlow<NotificationFilter> = _filter

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

    // Flow combinado observable por Compose; WhileSubscribed libera el flujo tras 5s sin vista
    val notifications: StateFlow<List<NotificacionEntity>> = combine(
        notificationRepository.getNotifications(),
        _filter,
        _searchQuery
    ) { list, currentFilter, query ->
        list.filter { item ->
            val matchesFilter = when (currentFilter) {
                NotificationFilter.ALL -> true
                NotificationFilter.UNREAD -> !item.leida
                NotificationFilter.READ -> item.leida
            }
            val matchesQuery = if (query.isBlank()) {
                true
            } else {
                item.titulo.contains(query, ignoreCase = true) ||
                item.mensaje.contains(query, ignoreCase = true) ||
                item.cursoId.contains(query, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Contador reactivo de notificaciones pendientes de lectura
    val unreadCount: StateFlow<Int> = notificationRepository.getNotifications()
        .map { list -> list.count { !it.leida } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        loadUserName()
        refresh()
    }

    // Sincroniza notificaciones en Dispatchers.IO sin bloquear el hilo principal
    fun refresh() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notificationRepository.refresh() }
        }
    }

    // Carga el nombre del usuario desde DataStore en Dispatchers.IO
    private fun loadUserName() {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                val fn = dataStoreHelper.getFirstname()
                val sn = dataStoreHelper.getSurname()
                if (fn.isNotBlank() || sn.isNotBlank()) "$fn $sn".trim() else "Estudiante"
            }
            _username.value = name
        }
    }

    fun setFilter(filter: NotificationFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Alterna estado leído/no leído en Room y backend usando Dispatchers.IO
    fun toggleReadStatus(notification: NotificacionEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                notificationRepository.markAsRead(notification.id, !notification.leida)
            }
        }
    }

    // Marca una notificación como leída al abrir el anuncio asociado
    fun markAsReadIfNeeded(notification: NotificacionEntity) {
        if (!notification.leida) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    notificationRepository.markAsRead(notification.id, true)
                }
            }
        }
    }

    // Marca todas las alertas como leídas en Dispatchers.IO
    fun markAllAsRead() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notificationRepository.markAllAsRead() }
        }
    }

    // Elimina una notificación específica en Dispatchers.IO
    fun deleteNotification(id: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notificationRepository.deleteNotification(id) }
        }
    }

    // Limpia todo el historial en Dispatchers.IO
    fun clearAll() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notificationRepository.clearAll() }
        }
    }

    // Programa mediante WorkManager un push de prueba en segundo plano (funciona con la app cerrada)
    fun scheduleDemoPush(delaySeconds: Long = 4L) {
        BackgroundWork.scheduleDemoAnnouncementPush(appContext, delaySeconds)
    }
}
