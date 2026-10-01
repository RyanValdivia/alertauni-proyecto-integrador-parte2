package com.erns.alertauni.screen.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.data.repository.NotificationRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class NotificationFilter {
    ALL,
    UNREAD,
    READ
}

@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {

    private val _filter = MutableStateFlow(NotificationFilter.ALL)
    val filter: StateFlow<NotificationFilter> = _filter

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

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

    val unreadCount: StateFlow<Int> = notificationRepository.getNotifications()
        .combine(MutableStateFlow(Unit)) { list, _ ->
            list.count { !it.leida }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        loadUserName()
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { notificationRepository.refresh() }
    }

    private fun loadUserName() {
        viewModelScope.launch {
            val fn = dataStoreHelper.getFirstname()
            val sn = dataStoreHelper.getSurname()
            _username.value = if (fn.isNotBlank() || sn.isNotBlank()) "$fn $sn".trim() else "Estudiante"
        }
    }

    fun setFilter(filter: NotificationFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleReadStatus(notification: NotificacionEntity) {
        viewModelScope.launch {
            notificationRepository.markAsRead(notification.id, !notification.leida)
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            notificationRepository.markAllAsRead()
        }
    }

    fun deleteNotification(id: Int) {
        viewModelScope.launch {
            notificationRepository.deleteNotification(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            notificationRepository.clearAll()
        }
    }
}
