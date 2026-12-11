package com.erns.alertauni.data.repository

import com.erns.alertauni.common.AppEvent
import com.erns.alertauni.common.AppEventManager
import com.erns.alertauni.common.PostAuthorization
import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.common.UserSessionContext
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.model.PostUpdateRequest
import com.erns.alertauni.data.remote.PostDataSource
import com.erns.alertauni.domain.manager.DataStoreHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PostRepositoryImpl @Inject constructor(
    private val postDataSource: PostDataSource,
    private val dataStore: DataStoreHelper
) : PostRepository {

    @Volatile
    private var cachedSessionKey: String? = null
    @Volatile
    private var cachedPosts: List<PostEntity>? = null

    private suspend fun currentSession(): UserSessionContext {
        val userId = dataStore.getUserUid()
        val email = dataStore.getEmail()
        val fullName = "${dataStore.getFirstname()} ${dataStore.getSurname()}".trim()
        val userType = dataStore.getUserType().orEmpty()
        return UserSessionContext(
            userId = userId,
            email = email,
            fullName = fullName,
            userType = userType
        )
    }

    override suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse> {
        return try {
            val success = postDataSource.callInsertEndpoint(postRequest)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    override suspend fun getPosts(): Result<List<PostEntity>> {
        return try {
            val session = currentSession()
            val success = postDataSource.callPostsEndpoint()
            val authorized = PostOrdering.sortNewestFirst(
                PostAuthorization.filterAuthorizedPosts(success.data, session)
            )
            if (authorized.isNotEmpty()) {
                Result.success(authorized)
            } else {
                Result.failure(Exception("No posts found"))
            }
        } catch (e: BackendException) {
            if (e.errorData.code == "PROFILE_NOT_FOUND") {
                // Disparamos el evento global de navegación asíncronamente
                AppEventManager.emit(AppEvent.NavigateToCompleteProfile)
            }
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    override suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>> {
        return try {
            val success = postDataSource.callCourseCatalogEndpoint()
            if (success.data.isNotEmpty()) {
//                val catalogCourses = success.data.map { course ->
//                    CatalogCourseEntity(
//                        id = course.id,
//                        courseCode = course.courseCode,
//                        courseName = course.courseName
//                    )
//                }
//                Result.success(catalogCourses)
                Result.success(success.data)
            } else {
                Result.failure(Exception("The course catalog is empty"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getPost(postId: Int): Result<PostEntity> = try {
        postDataSource.callPostByIdEndpoint(postId)?.let { Result.success(it) }
            ?: Result.failure(Exception("Anuncio no encontrado"))
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updatePost(postId: Int, archived: Boolean?, allowComments: Boolean?): Result<PostEntity> = try {
        val updated = postDataSource.callPostUpdateEndpoint(PostUpdateRequest(postId, archived, allowComments)).data
        clearSessionCache()
        Result.success(updated)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeNewAnnouncements(): Flow<PostEntity> =
        postDataSource.observeNewPostsRealtime()
            .map { it.post }
            .catch { /* Si Realtime no está disponible, se mantiene el estado actual sin crash */ }
            .flowOn(Dispatchers.IO)

    override suspend fun prefetchPosts(): Result<List<PostEntity>> {
        clearSessionCache()
        val session = currentSession()
        if (!session.isAuthenticated) {
            return Result.failure(IllegalStateException("Usuario no autenticado"))
        }
        return getPosts().onSuccess { posts ->
            cachedSessionKey = session.sessionKey
            cachedPosts = posts
        }
    }

    override suspend fun consumePrefetchedPosts(): List<PostEntity>? {
        val session = currentSession()
        if (!session.isAuthenticated || cachedSessionKey != session.sessionKey) {
            clearSessionCache()
            return null
        }
        val posts = cachedPosts
        clearSessionCache()
        return posts
    }

    override fun clearSessionCache() {
        cachedSessionKey = null
        cachedPosts = null
    }
}