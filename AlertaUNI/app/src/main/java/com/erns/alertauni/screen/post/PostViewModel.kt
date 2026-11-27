package com.erns.alertauni.screen.post

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PostViewModel @Inject constructor(
    private val repository: PostRepository,
    private val dataStoreHelper: DataStoreHelper,
    @ApplicationContext private val appContext: Context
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

    init {
        loadUserInfo()
        getCourseCatalog()
        getPost()
    }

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

    fun sendPost(
        courseCatalogId: String,
        titlePost: String,
        contentPost: String,
        priority: String = "medium"
    ) {
        // Op. 3: la publicacion la hace WorkManager (cola persistente con reintento y red).
        val workId = BackgroundWork.publishPost(
            appContext, courseCatalogId, titlePost, contentPost, priority
        )
        _postState.value = PostState.Queued
        viewModelScope.launch {
            val info = WorkManager.getInstance(appContext).getWorkInfoByIdFlow(workId)
                .first { it != null && it.state.isFinished }
            if (info?.state == WorkInfo.State.SUCCEEDED) {
                _postState.value = PostState.Saved
                getPost()
            } else {
                _postState.value = PostState.UnSaved
            }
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