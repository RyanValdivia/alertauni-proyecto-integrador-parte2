package com.unsa.idnp.incorporacion.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.unsa.idnp.incorporacion.screen.student.JoinFlowScreen
import com.unsa.idnp.incorporacion.screen.student.StudentCoursesScreen
import com.unsa.idnp.incorporacion.screen.teacher.TeacherCoursesScreen
import com.unsa.idnp.incorporacion.screen.welcome.WelcomeScreen

object Routes {
    const val WELCOME = "welcome"
    const val JOIN = "join"
    const val COURSES = "courses"
    const val TEACHER = "teacher"
}

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.WELCOME) {
        composable(Routes.WELCOME) {
            WelcomeScreen(
                onContinue = { nav.navigate(Routes.JOIN) },
                onMyCourses = { nav.navigate(Routes.COURSES) },
                onTeacher = { nav.navigate(Routes.TEACHER) }
            )
        }
        composable(Routes.JOIN) {
            JoinFlowScreen(
                onExit = { nav.popBackStack() },
                onGoToCourses = { nav.goToCourses() }
            )
        }
        composable(Routes.COURSES) {
            StudentCoursesScreen(onBack = { nav.popBackStack() }, onJoin = { nav.navigate(Routes.JOIN) })
        }
        composable(Routes.TEACHER) { TeacherCoursesScreen(onBack = { nav.popBackStack() }) }
    }
}

/** Tras unirse: sale del flujo y deja la lista de cursos (recargada) sobre el inicio. */
private fun NavHostController.goToCourses() {
    navigate(Routes.COURSES) {
        popUpTo(Routes.WELCOME)
    }
}
