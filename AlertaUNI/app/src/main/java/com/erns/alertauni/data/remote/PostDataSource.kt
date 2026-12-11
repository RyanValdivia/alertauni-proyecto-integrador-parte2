package com.erns.alertauni.data.remote

import com.erns.alertauni.common.safeInvoke
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.PostIdRequest
import com.erns.alertauni.data.model.PostUpdateRequest
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.model.SupabaseListResponse
import com.erns.alertauni.data.model.SupabaseSimpleResponse
import com.erns.alertauni.data.remote.api.ApiConstants
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.ktor.client.call.body
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

data class RealtimePostEvent(
    val post: PostEntity,
    val authorId: String? = null
)

class PostDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun callInsertEndpoint(postRequest: PostRequest): SupabaseSimpleResponse<PostAddResponse> {
        //val response = supabaseClient.functions.invoke(ApiConstants.ADD_POST_PUBLIC, postMessage)
        val response = supabaseClient.functions.safeInvoke(ApiConstants.ADD_POST_PUBLIC, postRequest)
        return response.body<SupabaseSimpleResponse<PostAddResponse>>()
        // Return true if status is 201 (Created) or 200 (OK)
        //return response.status.value in 200..299

    }

    suspend fun callPostsEndpoint(): SupabaseListResponse<PostEntity> {
        val response = supabaseClient.functions.safeInvoke(ApiConstants.GET_POSTS)
        return response.body<SupabaseListResponse<PostEntity>>()

    }

    suspend fun callCourseCatalogEndpoint(): SupabaseListResponse<CatalogCourseEntity> {
        val response = supabaseClient.functions.invoke(ApiConstants.GET_COURSE_CATALOG)
        if (response.status.value in 200..299) {
            return response.body<SupabaseListResponse<CatalogCourseEntity>>()
        } else {
            throw Exception("Failed to fetch: ${response.status}")
        }
    }

    suspend fun callPostUpdateEndpoint(request: PostUpdateRequest): SupabaseSimpleResponse<PostEntity> {
        val response = supabaseClient.functions.safeInvoke(ApiConstants.UPDATE_POST, request)
        return response.body<SupabaseSimpleResponse<PostEntity>>()
    }

    /** Un solo anuncio por id, ya filtrado por el servidor segun el usuario (sin descargar todo el muro). */
    suspend fun callPostByIdEndpoint(postId: Int): PostEntity? {
        val response = supabaseClient.functions.safeInvoke(ApiConstants.GET_POSTS, PostIdRequest(postId))
        return response.body<SupabaseListResponse<PostEntity>>().data.firstOrNull()
    }

    /**
     * Suscripcion en tiempo real a las inserciones de la tabla `post` (Supabase Realtime).
     * El evento solo trae el id: el anuncio completo (con curso y autor) se pide al servidor, que aplica las reglas de
     * visibilidad; ademas la politica RLS de `post` ya evita que Realtime entregue anuncios ajenos.
     */
    fun observeNewPostsRealtime(): Flow<RealtimePostEvent> = callbackFlow {
        val channel = supabaseClient.realtime.channel("posts-wall-realtime")
        val insertFlow = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "post"
        }

        val collectorJob = launch {
            insertFlow.collect { action ->
                val record = action.record
                val postId = (record["id"] ?: record["post_id"])?.jsonPrimitive?.intOrNull ?: return@collect
                val post = runCatching { callPostByIdEndpoint(postId) }.getOrNull() ?: return@collect
                trySend(RealtimePostEvent(post = post))
            }
        }

        launch {
            runCatching { channel.subscribe() }
                .onFailure { close(it) }
        }

        awaitClose {
            collectorJob.cancel()
            launch {
                runCatching {
                    channel.unsubscribe()
                    supabaseClient.realtime.removeChannel(channel)
                }
            }
        }
    }
}
