package com.erns.alertauni.data.remote

import com.erns.alertauni.common.safeInvoke
import com.erns.alertauni.data.model.NotificationActionRequest
import com.erns.alertauni.data.model.NotificationItem
import com.erns.alertauni.data.model.SupabaseListResponse
import com.erns.alertauni.data.remote.api.ApiConstants
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import javax.inject.Inject

class NotificationDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun callNotificationsEndpoint(): SupabaseListResponse<NotificationItem> {
        val response = supabaseClient.functions.safeInvoke(ApiConstants.GET_NOTIFICATIONS)
        if (response.status.value !in 200..299) throw Exception("Failed to fetch: ${response.status}")
        return response.body<SupabaseListResponse<NotificationItem>>()
    }

    /** id == null => todas. */
    suspend fun callReadEndpoint(id: Long?, read: Boolean = true) {
        val response = supabaseClient.functions.safeInvoke(
            ApiConstants.NOTIFICATION_READ, NotificationActionRequest(id = id, read = read)
        )
        if (response.status.value !in 200..299) throw Exception("Failed to update: ${response.status}")
    }

    /** id == null => todas. */
    suspend fun callDeleteEndpoint(id: Long?) {
        val response = supabaseClient.functions.safeInvoke(
            ApiConstants.NOTIFICATION_DELETE, NotificationActionRequest(id = id)
        )
        if (response.status.value !in 200..299) throw Exception("Failed to delete: ${response.status}")
    }
}
