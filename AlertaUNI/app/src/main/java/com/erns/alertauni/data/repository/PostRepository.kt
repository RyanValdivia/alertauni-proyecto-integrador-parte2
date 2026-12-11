package com.erns.alertauni.data.repository

import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostRequest
import kotlinx.coroutines.flow.Flow

interface PostRepository {
    suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse>
    suspend fun getPosts(): Result<List<PostEntity>>
    suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>>

    /** Un solo anuncio (con su estado actual: comentarios activados, archivado...). */
    suspend fun getPost(postId: Int): Result<PostEntity>

    /** Solo docente: archiva/desarchiva y/o activa/desactiva comentarios. null = sin cambio. Devuelve el anuncio actualizado. */
    suspend fun updatePost(postId: Int, archived: Boolean? = null, allowComments: Boolean? = null): Result<PostEntity>

    /**
     * Flujo incremental de nuevos anuncios publicados en tiempo real.
     * Emite únicamente cada nuevo anuncio sin volver a descargar toda la lista.
     */
    fun observeNewAnnouncements(): Flow<PostEntity>

    /**
     * Descarga y almacena en caché de sesión los anuncios autorizados para el usuario
     * recién autenticado (sin descargar comentarios ni datos de otras vistas).
     */
    suspend fun prefetchPosts(): Result<List<PostEntity>>

    /**
     * Obtiene y limpia la caché de anuncios precargados tras el login si pertenece
     * a la sesión activa, evitando una segunda descarga redundante al abrir el muro.
     */
    suspend fun consumePrefetchedPosts(): List<PostEntity>?

    /** Limpia la caché de sesión al cerrar sesión o cambiar de usuario. */
    fun clearSessionCache()
}