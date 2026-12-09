package com.erns.alertauni.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.erns.alertauni.screen.proposal.Audience
import com.erns.alertauni.screen.proposal.ProposalConfig
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.erns.alertauni.screen.contact.StudentContactScreen
import com.erns.alertauni.screen.contact.TeacherContactScreen
import com.erns.alertauni.screen.course.StudentCourseScreen
import com.erns.alertauni.screen.login.LoginScreen
import com.erns.alertauni.screen.login.ProfileScreen
import com.erns.alertauni.screen.post.PostCommentScreen
import com.erns.alertauni.screen.post.PostScreen


@Composable
fun MainAppNavigation(
    navController: NavHostController = rememberNavController(),
    pendingPostId: Int? = null,
    onPendingPostConsumed: () -> Unit = {}
) {
    val userTypeSelected = remember { mutableStateOf("") }
    NavHost(
        navController = navController,
        startDestination = RouteScreen.Login.route
    ) {
        composable(RouteScreen.Login.route) {
            LoginScreen(
                onIncompleteProfile = {
                    navController.navigate(RouteScreen.Profile.route) {
                        popUpTo(RouteScreen.Login.route) {
                            inclusive = false
                        }
                    }
                },
                onLoginSuccess = {userType ->
                    userTypeSelected.value = userType
                }
            )
        }

        composable(RouteScreen.Profile.route) {
            ProfileScreen(
                onCompleteProfile = { userType ->
                    userTypeSelected.value = userType
                }
            )
        }

    }

    if(userTypeSelected.value.isNotEmpty()){
        // Pasa el postId pendiente al menú principal una vez que el usuario autenticó su sesión
        MainMenuScreen(
            userType = userTypeSelected.value,
            pendingPostId = pendingPostId,
            onPendingPostConsumed = onPendingPostConsumed
        )
    }
}

@Composable
fun MainMenuScreen(
    userType: String,
    pendingPostId: Int? = null,
    onPendingPostConsumed: () -> Unit = {}
) {
    val items = mutableListOf<RouteMainMenu>()
    val fabAction = remember { mutableStateOf<() -> Unit>({}) }
    // Filtro de curso pendiente al navegar desde Mis Cursos hacia el muro de anuncios
    val pendingCourseFilter = remember { mutableStateOf<String?>(null) }
    // Id del anuncio a abrir automáticamente al pulsar una notificación push o del centro de alertas
    var targetPostId by remember { mutableStateOf<Int?>(null) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentBackStackEntry = navController.currentBackStackEntryAsState()
    val currentDestination = currentBackStackEntry.value?.destination?.route

    // LaunchedEffect redirige al muro de anuncios cuando llega un postId desde una notificación
    LaunchedEffect(pendingPostId) {
        if (pendingPostId != null) {
            targetPostId = pendingPostId
            onPendingPostConsumed()
            navController.navigate(RouteMainMenu.Posts.route) {
                popUpTo(navController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    if (userType == "PROFESSOR") {
        items.addAll(
            listOf(
                RouteMainMenu.Posts,
                RouteMainMenu.TeacherContacts,
                RouteMainMenu.Courses,
                RouteMainMenu.Notifications
            )
        )
    } else if (userType == "STUDENT") {
        items.addAll(
            listOf(
                RouteMainMenu.Posts,
                RouteMainMenu.StudentContacts,
                RouteMainMenu.Courses,
                RouteMainMenu.Notifications
            )
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (ProposalConfig.variant == "C" && currentDestination == RouteScreen.Posts.route) {
                // Alternativa C: FAB que se despliega en dos acciones
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (ProposalConfig.cMenuOpen) {
                        ExtendedFloatingActionButton(
                            onClick = { ProposalConfig.cMenuOpen = false; ProposalConfig.cForm = Audience.COURSE },
                            icon = { Icon(Icons.Default.Email, null) },
                            text = { Text("Anuncio al curso") }
                        )
                        ExtendedFloatingActionButton(
                            onClick = { ProposalConfig.cMenuOpen = false; ProposalConfig.cForm = Audience.STUDENT },
                            icon = { Icon(Icons.Default.Lock, null) },
                            text = { Text("Mensaje a un estudiante") }
                        )
                    }
                    FloatingActionButton(
                        shape = CircleShape,
                        onClick = { ProposalConfig.cMenuOpen = !ProposalConfig.cMenuOpen }
                    ) {
                        Icon(
                            imageVector = if (ProposalConfig.cMenuOpen) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "Add"
                        )
                    }
                }
            } else if (!ProposalConfig.hideFab && (currentDestination == RouteScreen.Posts.route ||
                // Solo el estudiante puede abrir la matrícula de cursos desde el FAB
                (currentDestination == RouteMainMenu.Courses.route && userType == "STUDENT"))
            ) {
                FloatingActionButton(
                    shape = CircleShape,
                    onClick = fabAction.value
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add",
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                val currentDestination =
                    navController.currentBackStackEntryAsState().value?.destination
                items.forEach { screen ->
                    NavigationBarItem(
                        selected = currentDestination?.route == screen.route,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RouteMainMenu.Posts.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(RouteMainMenu.Posts.route) {
                PostScreen(
                    onClickComment = { postId ->
                        navController.navigate(RouteScreen.Comment.route + "/$postId")
                    },
                    snackbarHostState = snackbarHostState,
                    onFabActionReady = { fabAction.value = it },
                    // Aplica el curso seleccionado desde la lista de cursos si existe
                    initialCourseFilter = pendingCourseFilter.value,
                    onCourseFilterApplied = { pendingCourseFilter.value = null },
                    // Abre automáticamente el detalle del anuncio al llegar desde una notificación
                    targetPostId = targetPostId,
                    onTargetPostOpened = { targetPostId = null }
                )
            }
            composable(
                route = RouteScreen.Comment.route + "/{postId}",
                arguments = listOf(
                    navArgument("postId") {
                        type = NavType.StringType
                    }
                )
            ) {
                PostCommentScreen()
            }

            composable(RouteMainMenu.Courses.route) {
                StudentCourseScreen(
                    snackbarHostState = snackbarHostState,
                    onFabActionReady = { fabAction.value = it },
                    // Navega al muro prefiltrando los anuncios del curso elegido
                    onViewCourseAnnouncements = { courseCode ->
                        pendingCourseFilter.value = courseCode
                        navController.navigate(RouteMainMenu.Posts.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(RouteMainMenu.TeacherContacts.route) {
                TeacherContactScreen()
            }
            composable(RouteMainMenu.StudentContacts.route) {
                StudentContactScreen()
            }
            composable(RouteMainMenu.Notifications.route) {
                com.erns.alertauni.screen.notifications.NotificationCenterScreen(
                    onNavigateBack = {
                        navController.navigate(RouteMainMenu.Posts.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    // Permite abrir el anuncio correspondiente también desde el Centro de Notificaciones
                    onOpenPost = { postId ->
                        targetPostId = postId
                        navController.navigate(RouteMainMenu.Posts.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    }
}

