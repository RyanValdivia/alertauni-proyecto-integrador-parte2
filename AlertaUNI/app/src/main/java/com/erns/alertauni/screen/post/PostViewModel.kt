package com.erns.alertauni.screen.post

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PendingPostEntity
import com.erns.alertauni.data.repository.OutboxRepository
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class PostViewModel @Inject constructor(
    private val repository: PostRepository,
    private val dataStoreHelper: DataStoreHelper,
    private val outbox: OutboxRepository
) : ViewModel() {
    private val TAG = "PostViewModel"

    sealed class PostState {
        object Idle : PostState()
        object Loading : PostState()
        /** El anuncio esta en la cola de WorkManager y se publicara cuando haya red. */
        object Queued : PostState()
        object Saved : PostState()
        object UnSaved : PostState()
        /** No se pudo archivar o cambiar los comentarios de un anuncio. */
        object ActionFailed : PostState()
    }

    private val _postState = MutableStateFlow<PostState>(PostState.Idle)
    val postState: StateFlow<PostState> = _postState.asStateFlow()
    private val _announcements = MutableStateFlow<List<PostEntity>>(emptyList())
    val announcements: StateFlow<List<PostEntity>> = _announcements.asStateFlow()
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _catalogCourses = MutableStateFlow<List<CatalogCourseEntity>>(emptyList())
    val catalogCourses: StateFlow<List<CatalogCourseEntity>> = _catalogCourses.asStateFlow()

    private var realtimeJob: Job? = null

    // Criterios de busqueda y filtros (estado de la pantalla; sobreviven a la navegacion)
    private val _query = MutableStateFlow(com.erns.alertauni.screen.proposal.ProposalConfig.p2Query)
    val query: StateFlow<String> = _query
    private val _course = MutableStateFlow(com.erns.alertauni.screen.proposal.ProposalConfig.p2Course)
    val course: StateFlow<String> = _course
    private val _vis = MutableStateFlow(com.erns.alertauni.screen.proposal.ProposalConfig.p2Vis)
    val vis: StateFlow<String> = _vis
    private val _sort = MutableStateFlow(com.erns.alertauni.screen.proposal.ProposalConfig.p2Sort)
    val sort: StateFlow<String> = _sort
    fun setQuery(v: String) { _query.value = v }
    fun setCourse(v: String) { _course.value = v }
    fun setVis(v: String) { _vis.value = v }
    fun setSort(v: String) { _sort.value = v }
    fun clearFilters() { _query.value = ""; _course.value = ""; _vis.value = "all"; _sort.value = "recent" }

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username
    private val _isProfessor = MutableStateFlow(false)
    /** Solo el docente ve los controles de archivar y de activar/desactivar comentarios. */
    val isProfessor: StateFlow<Boolean> = _isProfessor

    // Anuncios que el docente ya envio pero el servidor aun no confirmo (distintos de los borradores).
    val pending: StateFlow<List<PendingPostEntity>> = outbox.observe()
        .map { list -> list.filter { it.status != PendingPostEntity.STATUS_SENT } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        loadUserInfo()
        getCourseCatalog()
        getPost()
        observeConfirmedPosts()
    }

    /**
     * Cuando el Worker (aunque corra en segundo plano) confirma un envio, la fila pasa a SENT:
     * se notifica a la UI sin volver a descargar todo el muro; el nuevo anuncio ingresa de forma
     * incremental mediante [startRealtimeUpdates].
     */
    private fun observeConfirmedPosts() {
        viewModelScope.launch {
            var known: Set<String>? = null
            outbox.observe()
                .flowOn(Dispatchers.IO)
                .collect { list ->
                    val sent = list.filter { it.status == PendingPostEntity.STATUS_SENT }.map { it.clientId }.toSet()
                    if (known != null && (sent - known!!).isNotEmpty()) {
                        withContext(Dispatchers.Main.immediate) {
                            _postState.value = PostState.Saved
                        }
                    }
                    known = sent
                }
        }
    }

    /**
     * Inicia la escucha incremental de nuevos anuncios mientras el muro está visible.
     * Cada nuevo anuncio se inserta en el estado actual sin recargar toda la lista.
     */
    fun startRealtimeUpdates() {
        if (realtimeJob?.isActive == true) return
        realtimeJob = viewModelScope.launch {
            repository.observeNewAnnouncements()
                .flowOn(Dispatchers.IO)
                .collect { newPost ->
                    withContext(Dispatchers.Main.immediate) {
                        _announcements.update { current ->
                            PostOrdering.mergeAnnouncement(current, newPost)
                        }
                    }
                }
        }
    }

    /** Detiene la suscripción incremental al salir de la pantalla del muro. */
    fun stopRealtimeUpdates() {
        realtimeJob?.cancel()
        realtimeJob = null
    }

    override fun onCleared() {
        stopRealtimeUpdates()
        super.onCleared()
    }

    fun retryPending(clientId: String) = viewModelScope.launch(Dispatchers.IO) { outbox.retry(clientId) }
    fun discardPending(clientId: String) = viewModelScope.launch(Dispatchers.IO) { outbox.discard(clientId) }

    private fun loadUserInfo() {
        viewModelScope.launch {
            val fullName = withContext(Dispatchers.IO) {
                dataStoreHelper.getFirstname() + " " + dataStoreHelper.getSurname()
            }
            _username.value = fullName
            _isProfessor.value = withContext(Dispatchers.IO) { dataStoreHelper.getUserType() } == "PROFESSOR"
        }
    }

    fun loadPostsIfEmpty() {
        if (_announcements.value.isEmpty()) {
            getPost()
        }
    }

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                fetchPostsFromRepository()
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun getPost() {
        viewModelScope.launch {
            val prefetched = withContext(Dispatchers.IO) { repository.consumePrefetchedPosts() }
            if (prefetched != null) {
                withContext(Dispatchers.Main.immediate) {
                    _announcements.value = PostOrdering.sortNewestFirst(prefetched)
                }
                return@launch
            }
            fetchPostsFromRepository()
        }
    }

    private suspend fun fetchPostsFromRepository() {
        val result = withContext(Dispatchers.IO) { repository.getPosts() }
        result.onSuccess { posts ->
            withContext(Dispatchers.Main.immediate) {
                _announcements.value = PostOrdering.sortNewestFirst(posts)
            }
        }.onFailure { exception ->
            if (exception is BackendException) {
                Log.d(
                    TAG,
                    "Error controlado: ${exception.errorData.code} -> ${exception.errorData.message}"
                )
            } else {
                Log.d(TAG, "Error común: ${exception.message}")
            }
        }
    }

    /** Anuncio publico: se guarda en el buzon de salida y WorkManager lo envia cuando haya red. */
    fun sendPost(
        courseCatalogId: String,
        titlePost: String,
        contentPost: String,
        priority: String = "medium",
        allowComments: Boolean = true
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                outbox.enqueuePublic(courseCatalogId, titlePost, contentPost, priority, allowComments)
            }
            _postState.value = PostState.Queued
        }
    }

    /** Anuncio privado (a un estudiante): mismo buzon de salida que el publico. */
    fun sendPrivatePost(
        courseCatalogId: String,
        receiverId: String,
        receiverName: String,
        titlePost: String,
        contentPost: String,
        priority: String = "medium",
        allowComments: Boolean = true
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                outbox.enqueuePrivate(courseCatalogId, receiverId, receiverName, titlePost, contentPost, priority, allowComments)
            }
            _postState.value = PostState.Queued
        }
    }

    fun setArchived(postId: Int, archived: Boolean) = updatePost(postId, archived, null)

    fun setAllowComments(postId: Int, allow: Boolean) = updatePost(postId, null, allow)

    /** Actualiza en memoria el contador de comentarios que se muestra en las tarjetas del muro. */
    fun updateCommentCount(postId: Int, count: Int) {
        _announcements.update { posts ->
            posts.map { post ->
                if (post.id == postId && post.countComments != count) {
                    post.copy(countComments = count)
                } else {
                    post
                }
            }
        }
    }

    private fun updatePost(postId: Int, archived: Boolean?, allowComments: Boolean?) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.updatePost(postId, archived, allowComments) }
            result.onSuccess { updated ->
                _announcements.update { list -> list.map { if (it.id == updated.id) updated else it } }
            }.onFailure {
                Log.d(TAG, "No se pudo actualizar el anuncio $postId: ${it.message}")
                _postState.value = PostState.ActionFailed
            }
        }
    }

    fun resetPostState() {
        _postState.value = PostState.Idle
    }

    private fun getCourseCatalog() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.getCourseCatalog() }
            result.onSuccess { courses ->
                _catalogCourses.value = courses
            }.onFailure {
                Log.d(TAG, "Error loading course catalog: ${it.message}")
            }
        }
    }


}
