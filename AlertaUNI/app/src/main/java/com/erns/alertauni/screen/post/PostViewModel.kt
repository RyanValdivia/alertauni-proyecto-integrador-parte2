package com.erns.alertauni.screen.post

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PendingPostEntity
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.repository.OutboxRepository
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    }

    private val _postState = MutableStateFlow<PostState>(PostState.Idle)
    val postState: StateFlow<PostState> = _postState
    private val _announcements = MutableStateFlow<List<PostEntity>>(emptyList())
    val announcements: StateFlow<List<PostEntity>> = _announcements

    private val _catalogCourses = MutableStateFlow<List<CatalogCourseEntity>>(emptyList())
    val catalogCourses: StateFlow<List<CatalogCourseEntity>> = _catalogCourses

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
     * se refresca el muro y se avisa. No hace falta descargar nada mientras no cambie el estado.
     */
    private fun observeConfirmedPosts() {
        viewModelScope.launch {
            var known: Set<String>? = null
            outbox.observe().collect { list ->
                val sent = list.filter { it.status == PendingPostEntity.STATUS_SENT }.map { it.clientId }.toSet()
                if (known != null && (sent - known!!).isNotEmpty()) {
                    _postState.value = PostState.Saved
                    getPost()
                }
                known = sent
            }
        }
    }

    fun retryPending(clientId: String) = viewModelScope.launch { outbox.retry(clientId) }
    fun discardPending(clientId: String) = viewModelScope.launch { outbox.discard(clientId) }

    private fun loadUserInfo() {
        viewModelScope.launch {
            _username.value = dataStoreHelper.getFirstname() + " " + dataStoreHelper.getSurname()
        }
    }

    fun refresh() = getPost()

    private fun getPost() {
        viewModelScope.launch {
            repository.getPosts().onSuccess { posts ->
                _announcements.value = posts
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

    }

    /** Anuncio publico: se guarda en el buzon de salida y WorkManager lo envia cuando haya red. */
    fun sendPost(
        courseCatalogId: String,
        titlePost: String,
        contentPost: String,
        priority: String = "medium"
    ) {
        viewModelScope.launch {
            outbox.enqueuePublic(courseCatalogId, titlePost, contentPost, priority)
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
        priority: String = "medium"
    ) {
        viewModelScope.launch {
            outbox.enqueuePrivate(courseCatalogId, receiverId, receiverName, titlePost, contentPost, priority)
            _postState.value = PostState.Queued
        }
    }

    fun resetPostState() {
        _postState.value = PostState.Idle
    }

    private fun getCourseCatalog() {
        viewModelScope.launch {
            repository.getCourseCatalog().onSuccess { courses ->
                _catalogCourses.value = courses
            }.onFailure {
                Log.d(TAG, "Error loading course catalog: ${it.message}")
            }
        }

    }


}