package com.erns.alertauni.common

import com.erns.alertauni.data.model.CommentEntity

/** Fusion de comentarios locales y remotos para la actualizacion automatica de la pantalla de comentarios. */
object CommentMerge {

    /**
     * Incorpora solo los comentarios remotos que aun no estan en pantalla (por id) y, ademas, sustituye la copia local
     * provisional (id = 0, creada al enviar) por la version confirmada del servidor, para no mostrar el comentario
     * propio duplicado.
     */
    fun mergeRemote(current: List<CommentEntity>, remote: List<CommentEntity>): List<CommentEntity> {
        val knownIds = current.filter { it.id > 0 }.map { it.id }.toSet()
        val incoming = remote.filter { it.id > 0 && it.id !in knownIds }
        if (incoming.isEmpty()) return current

        // Cada comentario propio confirmado reemplaza, como maximo, una copia local con el mismo texto.
        val confirmedMine = incoming.filter { it.isMine }.map { it.content }.toMutableList()
        val kept = current.filter { local ->
            if (local.id == 0 && local.isMine) {
                val i = confirmedMine.indexOf(local.content)
                if (i >= 0) { confirmedMine.removeAt(i); false } else true
            } else true
        }
        return kept + incoming
    }
}
