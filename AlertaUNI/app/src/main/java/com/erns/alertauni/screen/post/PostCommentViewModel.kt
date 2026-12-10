package com.erns.alertauni.screen.post

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentEntity
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.repository.CommentRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class PostCommentViewModel @Inject constructor(
    private val repository: CommentRepository,
    //private val sessionRepository: SessionRepository,
    private val savedStateHandle: SavedStateHandle,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {
    private val TAG = "CommentViewModel"

    sealed class CommentState {
        object Loading : CommentState()
        object Saved : CommentState()
        object UnSaved : CommentState()
    }

    val _postId: String =
        savedStateHandle["postId"] ?: throw IllegalArgumentException("Posts ID is required")

    private val _commentState = MutableStateFlow<CommentState>(CommentState.Loading)
    val commentState: StateFlow<CommentState> = _commentState
    private val _comments = MutableStateFlow<List<CommentEntity>>(emptyList())
    val comments: StateFlow<List<CommentEntity>> = _comments
    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

    private var realtimeJob: Job? = null

    init {
        loadUserInfo()
        getComments(_postId.toInt())
    }

    private fun loadUserInfo() {
        viewModelScope.launch {
            _username.value = dataStoreHelper.getFirstname() + " " + dataStoreHelper.getSurname()
        }
    }

    private fun getComments(postId: Int) {
        viewModelScope.launch {
            _commentState.value = CommentState.Loading
            val commentDto = CommentDto(post_id = postId)

            val result = withContext(Dispatchers.IO) {
                repository.getComments(commentDto)
            }
            result.onSuccess { comments ->
                _comments.value = comments
                _commentState.value = CommentState.Saved
            }.onFailure {
                Log.d("CommentViewModel", "Error loading comments: ${it.message}")
                _commentState.value = CommentState.UnSaved
            }
        }
    }

    fun sendComment(comment: String, isPrivate: Boolean = false) {
        val trimmedComment = comment.trim()
        if (trimmedComment.isEmpty()) return

        Log.d("CommentViewModel", "Sending comment: $trimmedComment for postId: ${_postId}")

        val commentRequest = CommentRequest(
            post_id = _postId,
            content = trimmedComment,
            is_private = isPrivate
        )

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.sendComment(commentRequest)
            }
            result.onSuccess { success ->
                if (success) {
                    _commentState.value = CommentState.Saved
                    val commentEntity = CommentEntity(
                        id = 0, // El ID se asignará en el backend
                        postId = _postId.toInt(),
                        authorName = "Tú",
                        content = trimmedComment,
                        email = "", // No es necesario para comentarios locales
                        isMine = true,
                        publishedDate = "Ahora"
                    )
                    _comments.update { currentList ->
                        currentList + commentEntity
                    }

                } else {
                    _commentState.value = CommentState.UnSaved
                }
            }.onFailure {
                Log.d(TAG, it.message.toString())
                _commentState.value = CommentState.UnSaved
            }
        }
    }

    /**
     * Inicia la observación en tiempo real de nuevos comentarios para el anuncio actual.
     * Incorpora únicamente los comentarios nuevos en la parte inferior sin recargar toda la lista.
     */
    fun startObservingComments() {
        if (realtimeJob?.isActive == true) return
        val postIdInt = _postId.toIntOrNull() ?: return

        realtimeJob = viewModelScope.launch {
            while (isActive) {
                delay(4000L)
                val result = withContext(Dispatchers.IO) {
                    repository.getComments(CommentDto(post_id = postIdInt))
                }
                result.onSuccess { remoteComments ->
                    _comments.update { currentList ->
                        val existingIds = currentList.mapNotNull { if (it.id > 0) it.id else null }.toSet()
                        val newComments = remoteComments.filter { remote ->
                            remote.id > 0 && remote.id !in existingIds
                        }
                        if (newComments.isEmpty()) currentList else currentList + newComments
                    }
                }
            }
        }
    }

    /**
     * Libera los recursos asociados a la suscripción de comentarios en tiempo real.
     */
    fun stopObservingComments() {
        realtimeJob?.cancel()
        realtimeJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopObservingComments()
    }
}