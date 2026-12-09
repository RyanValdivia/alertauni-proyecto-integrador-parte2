package com.erns.alertauni.data.remote

import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.common.safeInvoke
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostEntity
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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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

    /**
     * Suscripción en tiempo real a inserciones en la tabla `post` mediante Supabase Realtime.
     * Emite únicamente el registro nuevo sin volver a descargar todo el muro.
     */
    fun observeNewPostsRealtime(): Flow<RealtimePostEvent> = callbackFlow {
        val channel = supabaseClient.realtime.channel("posts-wall-realtime")
        val insertFlow = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "post"
        }

        val collectorJob = launch {
            insertFlow.collect { action ->
                val record = action.record
                val postId = record["post_id"]?.jsonPrimitive?.intOrNull ?: return@collect
                val authorId = record["author_id"]?.jsonPrimitive?.contentOrNull
                val createdAtRaw = record["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val formattedDate = runCatching {
                    val millis = PostOrdering.parseTimestampMillis(createdAtRaw)
                    if (millis > 0L) {
                        DateTimeFormatter.ofPattern("dd/MM/yyyy")
                            .withZone(ZoneId.systemDefault())
                            .format(Instant.ofEpochMilli(millis))
                    } else {
                        createdAtRaw
                    }
                }.getOrDefault(createdAtRaw)

                val post = PostEntity(
                    id = postId,
                    authorName = record["author_name"]?.jsonPrimitive?.contentOrNull ?: "Docente",
                    authorType = record["author_type"]?.jsonPrimitive?.intOrNull ?: 1,
                    courseCode = record["course_code"]?.jsonPrimitive?.contentOrNull
                        ?: record["course_catalog_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    courseName = record["course_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    title = record["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    content = record["content"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    allowComments = record["allow_comments"]?.jsonPrimitive?.booleanOrNull ?: true,
                    countComments = 0,
                    isPrivate = record["is_private"]?.jsonPrimitive?.booleanOrNull ?: false,
                    date = formattedDate,
                    receiverPrivate = record["receiver_private"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    priority = record["priority"]?.jsonPrimitive?.contentOrNull ?: "medium"
                )
                trySend(RealtimePostEvent(post = post, authorId = authorId))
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