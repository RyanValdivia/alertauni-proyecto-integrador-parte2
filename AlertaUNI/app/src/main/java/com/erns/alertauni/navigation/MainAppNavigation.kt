package com.erns.alertauni.navigation

import android.content.res.Configuration
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.erns.alertauni.screen.common.AccountMenuButton
import com.erns.alertauni.screen.contact.StudentContactScreen
import com.erns.alertauni.screen.contact.TeacherContactScreen
import com.erns.alertauni.screen.course.StudentCourseScreen
import com.erns.alertauni.screen.login.LoginScreen
import com.erns.alertauni.screen.login.LoginViewModel
import com.erns.alertauni.screen.login.ProfileScreen
import com.erns.alertauni.screen.post.PostCommentScreen
import com.erns.alertauni.screen.post.PostScreen
import com.erns.alertauni.screen.post.PostViewModel
import com.erns.alertauni.screen.proposal.Audience
import com.erns.alertauni.screen.proposal.ProposalConfig
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySurfaceColor

private const val COMMENT_COUNT_RESULT_KEY = "comment_count_result"

@Composable
fun MainAppNavigation(
    navController: NavHostController = rememberNavController(),
    pendingPostId: Int? = null,
    onPendingPostConsumed: () -> Unit = {}
) {
    // ViewModel compartido para mantener sincronizado el inicio y cierre de sesión
    val loginViewModel: LoginViewModel = hiltViewModel()
    val activeEmail by loginViewModel.activeEmail.collectAsState()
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
                },
                viewModel = loginViewModel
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
        // Pasa el postId pendiente y callback de cierre de sesión al menú principal
        MainMenuScreen(
            userType = userTypeSelected.value,
            activeEmail = activeEmail,
            pendingPostId = pendingPostId,
            onPendingPostConsumed = onPendingPostConsumed,
            onLogout = {
                loginViewModel.logout()
                userTypeSelected.value = ""
            }
        )
    }
}

@Composable
fun MainMenuScreen(
    userType: String,
    activeEmail: String = "",
    pendingPostId: Int? = null,
    onPendingPostConsumed: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val items = mutableListOf<RouteMainMenu>()
    val fabAction = remember { mutableStateOf<() -> Unit>({}) }
    // Filtro de curso pendiente al navegar desde Mis Cursos hacia el muro de anuncios
    val pendingCourseFilter = remember { mutableStateOf<String?>(null) }
    // Id del anuncio a abrir automáticamente al pulsar una notificación push o del centro de alertas
    var targetPostId by remember { mutableStateOf<Int?>(null) }
    // Controla el diálogo de confirmación antes de cerrar sesión
    var showLogoutDialog by remember { mutableStateOf(false) }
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

    // Slot reutilizable de cuenta/cerrar sesión para incrustar en la cabecera nativa de cada vista
    val accountMenu: @Composable () -> Unit = {
        AccountMenuButton(
            userType = userType,
            activeEmail = activeEmail,
            onRequestLogout = { showLogoutDialog = true }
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
                    containerColor = Color(0xFF1D6CE0),
                    contentColor = Color.White,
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
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val inConversation = currentDestination?.startsWith(RouteScreen.Comment.route) == true
            // En horizontal, dentro del chat de comentarios, se libera el espacio de la barra inferior.
            if (!(isLandscape && inConversation)) NavigationBar(containerColor = Color.White) {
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
                        label = { Text(screen.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF1D4ED8),
                            selectedTextColor = Color(0xFF1D4ED8),
                            indicatorColor = Color(0xFFE3ECFF),
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RouteMainMenu.Posts.route,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(RouteMainMenu.Posts.route) {
                val postViewModel: PostViewModel = hiltViewModel()
                val postsBackStackEntry = remember {
                    navController.getBackStackEntry(RouteMainMenu.Posts.route)
                }
                val returnedCommentCount by postsBackStackEntry.savedStateHandle
                    .getStateFlow<String?>(COMMENT_COUNT_RESULT_KEY, null)
                    .collectAsState(initial = null)

                LaunchedEffect(returnedCommentCount) {
                    returnedCommentCount?.split(':')?.let { values ->
                        val postId = values.getOrNull(0)?.toIntOrNull()
                        val count = values.getOrNull(1)?.toIntOrNull()
                        if (postId != null && count != null) {
                            postViewModel.updateCommentCount(postId, count)
                            postsBackStackEntry.savedStateHandle.set(
                                COMMENT_COUNT_RESULT_KEY,
                                null
                            )
                        }
                    }
                }

                PostScreen(
                    postViewModel = postViewModel,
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
                    onTargetPostOpened = { targetPostId = null },
                    accountMenu = accountMenu
                )
            }
            composable(
                route = RouteScreen.Comment.route + "/{postId}",
                arguments = listOf(
                    navArgument("postId") {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val postId = backStackEntry.arguments?.getString("postId")?.toIntOrNull()
                PostCommentScreen(
                    onBack = { navController.popBackStack() },
                    onCommentCountChanged = { count ->
                        if (postId != null) {
                            navController.previousBackStackEntry?.savedStateHandle?.set(
                                COMMENT_COUNT_RESULT_KEY,
                                "$postId:$count"
                            )
                        }
                    }
                )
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
                    },
                    accountMenu = accountMenu
                )
            }

            composable(RouteMainMenu.TeacherContacts.route) {
                TeacherContactScreen(accountMenu = accountMenu)
            }
            composable(RouteMainMenu.StudentContacts.route) {
                StudentContactScreen(accountMenu = accountMenu)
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
                    },
                    accountMenu = accountMenu
                )
            }
        }
    }

    // Diálogo de confirmación para salir de la cuenta actual y cambiar de usuario
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = MySurfaceColor,
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    if (activeEmail.isNotBlank()) "Saldrás de la cuenta $activeEmail."
                    else "Saldrás de la sesión actual para ingresar con otra cuenta."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor)
                ) {
                    Text("Cerrar sesión", color = MyPrimaryForegroundColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar", color = MyMutedForegroundColor)
                }
            }
        )
    }
}

