package com.unsa.idnp.incorporacion.data.model

data class Course(
    val id: String,
    val code: String,
    val name: String,
    val type: String,
    val group: String,
    val teacher: String,
    val semester: String,
    val room: String
)
