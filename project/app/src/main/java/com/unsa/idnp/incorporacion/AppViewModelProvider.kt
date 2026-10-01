package com.unsa.idnp.incorporacion

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.unsa.idnp.incorporacion.screen.student.JoinCourseViewModel
import com.unsa.idnp.incorporacion.screen.student.StudentCoursesViewModel
import com.unsa.idnp.incorporacion.screen.teacher.EnrollmentSessionViewModel
import com.unsa.idnp.incorporacion.screen.teacher.TeacherCoursesViewModel
import com.unsa.idnp.incorporacion.screen.welcome.ConnectionViewModel

/** Fábrica única de ViewModels: les entrega el repositorio compartido de [IncorporacionApp]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { TeacherCoursesViewModel(app().enrollmentRepository) }
        initializer { EnrollmentSessionViewModel(app().enrollmentRepository) }
        initializer { StudentCoursesViewModel(app().enrollmentRepository) }
        initializer { JoinCourseViewModel(app().enrollmentRepository) }
        initializer { ConnectionViewModel(app().serverSettings, app().enrollmentRepository) }
    }
}

private fun CreationExtras.app() = this[APPLICATION_KEY] as IncorporacionApp
