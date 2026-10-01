package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

@Serializable
data class FCMTokenMessage(
    val fcmToken: String,
)
