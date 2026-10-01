package com.unsa.idnp.incorporacion.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.unsa.idnp.incorporacion.screen.role.RoleSelectionScreen
import com.unsa.idnp.incorporacion.screen.student.StudentCoursesScreen
import com.unsa.idnp.incorporacion.screen.teacher.TeacherCoursesScreen

object Routes {
    const val ROLE = "role"
    const val TEACHER = "teacher"
    const val STUDENT = "student"
}

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.ROLE) {
        composable(Routes.ROLE) {
            RoleSelectionScreen(
                onTeacher = { nav.navigate(Routes.TEACHER) },
                onStudent = { nav.navigate(Routes.STUDENT) }
            )
        }
        composable(Routes.TEACHER) { TeacherCoursesScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.STUDENT) { StudentCoursesScreen(onBack = { nav.popBackStack() }) }
    }
}
