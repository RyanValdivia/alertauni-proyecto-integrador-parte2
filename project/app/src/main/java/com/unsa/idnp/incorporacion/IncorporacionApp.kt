package com.unsa.idnp.incorporacion

import android.app.Application
import com.unsa.idnp.incorporacion.data.EnrollmentRepository
import com.unsa.idnp.incorporacion.data.RemoteEnrollmentRepository
import com.unsa.idnp.incorporacion.data.ServerSettings

/** Inyección manual de dependencias: ajustes del dispositivo y repositorio contra el servidor. */
class IncorporacionApp : Application() {
    val serverSettings: ServerSettings by lazy { ServerSettings(this) }
    val enrollmentRepository: EnrollmentRepository by lazy { RemoteEnrollmentRepository(serverSettings) }
}
