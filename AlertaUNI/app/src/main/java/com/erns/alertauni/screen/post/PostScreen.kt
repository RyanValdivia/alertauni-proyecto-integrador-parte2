package com.erns.alertauni.screen.post

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erns.alertauni.R
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.screen.common.SearchBoxComponent
import com.erns.alertauni.screen.common.UserInitialCircle
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Lock
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScreen(
    modifier: Modifier = Modifier,
    onClickComment: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    onFabActionReady: (() -> Unit) -> Unit,
    postViewModel: PostViewModel = hiltViewModel(),
    initialCourseFilter: String? = null,
    onCourseFilterApplied: () -> Unit = {},
    targetPostId: Int? = null,
    onTargetPostOpened: () -> Unit = {},
    accountMenu: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val announcementState by postViewModel.announcements.collectAsStateWithLifecycle()
    val pendingPosts by postViewModel.pending.collectAsStateWithLifecycle()
    val isRefreshing by postViewModel.isRefreshing.collectAsStateWithLifecycle()
    val catalogCourseState by postViewModel.catalogCourses.collectAsStateWithLifecycle()
    val showAddDialog = remember { mutableStateOf(false) }
    val searchQuery = remember { mutableStateOf("") }
    val username by postViewModel.username.collectAsStateWithLifecycle()

    // Carga inicial solo si la lista está vacía (evita recargar todo el muro al volver a la pantalla).
        LaunchedEffect(postViewModel) {
            postViewModel.loadPostsIfEmpty()
        }

        // Suscripción incremental ligada al ciclo de vida de la pantalla del muro:
        // se activa al entrar y se libera limpiamente al salir.
        DisposableEffect(postViewModel) {
            postViewModel.startRealtimeUpdates()
            onDispose {
                postViewModel.stopRealtimeUpdates()
            }
        }

        // Aplica filtro de curso recibido desde Mis Cursos y limpia el estado temporal
        LaunchedEffect(initialCourseFilter) {
            if (!initialCourseFilter.isNullOrBlank()) {
                postViewModel.setCourse(initialCourseFilter)
                onCourseFilterApplied()
            }
        }

    // Feedback de éxito/error al publicar; la actualización de la lista ocurre
    // de forma incremental sin volver a descargar todos los anuncios.
    LaunchedEffect(postViewModel) {
        postViewModel.postState.collect { state ->
            when (state) {
                is PostViewModel.PostState.Queued -> {
                    // Op. 3: WorkManager lo publicara en cuanto haya red (aunque se cierre la app).
                    scope.launch {
                        snackbarHostState.showSnackbar("Anuncio en cola: se publicará cuando haya conexión")
                    }
                }
                is PostViewModel.PostState.Saved -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Anuncio publicado")
                    postViewModel.resetPostState()
                }
                is PostViewModel.PostState.ActionFailed -> {
                    snackbarHostState.showSnackbar("No se pudo actualizar el anuncio")
                    postViewModel.resetPostState()
                }
                is PostViewModel.PostState.UnSaved -> {
                    snackbarHostState.showSnackbar("No se pudo publicar el anuncio")
                    postViewModel.resetPostState()
                }
                else -> {}
            }
        }
    }

    val onClickNewPost: (String, String, String, String, String, String) -> Unit =
        { courseCatalogId, courseCode, courseName, titlePost, contentPost, priority ->
            showAddDialog.value = false
            postViewModel.sendPost(
                courseCatalogId,
                titlePost,
                contentPost,
                priority
            )
        }

    // --- Propuesta (Examen 2): formulario unico / FAB desplegable
    val contactVm: com.erns.alertauni.screen.contact.ContactViewModel = hiltViewModel()
    val students by contactVm.students.collectAsStateWithLifecycle()
    val variant = com.erns.alertauni.screen.proposal.ProposalConfig.variant
    val draftVm: DraftViewModel = hiltViewModel()
    val drafts by draftVm.drafts.collectAsStateWithLifecycle()
    val editingDraft = remember { mutableStateOf<com.erns.alertauni.data.model.DraftEntity?>(null) }
    val cForm = com.erns.alertauni.screen.proposal.ProposalConfig.cForm
    val publishToStudent: (com.erns.alertauni.data.model.CatalogCourseEntity, com.erns.alertauni.data.model.StudentEntity, String, String, String, Boolean) -> Unit =
        { c, s, pr, t, ct, ac ->
            showAddDialog.value = false
            com.erns.alertauni.screen.proposal.ProposalConfig.cForm = null
            editingDraft.value?.let { draftVm.delete(it.id) }; editingDraft.value = null
            // Privado: mismo buzon de salida que el publico (guardado local + envio con reintento)
            postViewModel.sendPrivatePost(c.id, s.student_id, "${s.firstname} ${s.surname}", t, ct, pr, ac)
        }
    val publishToCourse: (com.erns.alertauni.data.model.CatalogCourseEntity, String, String, String, Boolean) -> Unit =
        { c, pr, t, ct, ac ->
            showAddDialog.value = false
            com.erns.alertauni.screen.proposal.ProposalConfig.cForm = null
            editingDraft.value?.let { draftVm.delete(it.id) }; editingDraft.value = null
            postViewModel.sendPost(c.id, t, ct, pr, ac)
        }

    val onClickFloatingActionButton: () -> Unit = {
        if (catalogCourseState.isNotEmpty()) {
            showAddDialog.value = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = "Debes estar inscrito en al menos un curso para crear una notificación."
                )
            }
        }
    }

    onFabActionReady(onClickFloatingActionButton)

    if ((showAddDialog.value && variant == "B") || (cForm != null && variant == "C")) {
        com.erns.alertauni.screen.proposal.NewAnnouncementSheet(
            courses = catalogCourseState,
            loadStudents = { id -> contactVm.getStudentByCourse(com.erns.alertauni.data.model.CourseCatalogRequest(id)) },
            students = students,
            lockedAudience = if (variant == "C") cForm else null,
            draft = editingDraft.value,
            onSaveDraft = { draftVm.saveNow(it) },
            onFlushDraft = { draftVm.save(it) },
            onDeleteDraft = { draftVm.delete(it) },
            onDismiss = {
                editingDraft.value = null
                showAddDialog.value = false
                com.erns.alertauni.screen.proposal.ProposalConfig.cForm = null
            },
            onPublishCourse = publishToCourse,
            onPublishStudent = publishToStudent
        )
    } else if (showAddDialog.value && variant == "A" && catalogCourseState.isNotEmpty()) {
        AddPostDialog(
            onDismiss = { showAddDialog.value = false },
            onClickNewPost = onClickNewPost,
            catalogCourses = catalogCourseState
        )
    }

    if (com.erns.alertauni.screen.proposal.ProposalConfig.p2 != null) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = postViewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            com.erns.alertauni.screen.proposal.Problem2Board(
                variant = com.erns.alertauni.screen.proposal.ProposalConfig.p2!!,
                username = username,
                posts = announcementState,
                courses = catalogCourseState,
                vm = postViewModel,
                drafts = drafts,
                onOpenDraft = { editingDraft.value = it; showAddDialog.value = true },
                onDeleteDraft = { draftVm.delete(it.id) },
                onClickComment = onClickComment,
                pending = pendingPosts,
                onRetryPending = { postViewModel.retryPending(it) },
                onDiscardPending = { postViewModel.discardPending(it) },
                // Propaga el anuncio objetivo proveniente de la notificación push
                targetPostId = targetPostId,
                onTargetPostOpened = onTargetPostOpened,
                accountMenu = accountMenu
            )
        }
        return
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = postViewModel::refresh,
        modifier = Modifier.fillMaxSize()
    ) {
        BoardLayout(
            username,
            "Anuncios",
            searchQuery = searchQuery,
            notificacionesFiltradas = announcementState,
            onClickComment
        )
    }

}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun BoardLayout(
    username: String,
    title: String,
    searchQuery: MutableState<String>,
    notificacionesFiltradas: List<PostEntity>,
    onClickComment: (String) -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MySecondaryColor)
    ) {
        SearchBoxComponent(username, title)
        AnnounceList(notificacionesFiltradas, onClickComment)
    }

}


@Composable
fun AnnounceList(
    announcements: List<PostEntity>,
    onClickComment: (String) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(announcements.firstOrNull()?.id) {
        if (announcements.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
    ) {
        items(announcements, key = { it.id }) { announce ->
            MessageCard(announce, onClickComment)
        }
    }
}


@Composable
fun MessageCard(
    announce: PostEntity,
    onClickComment: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .padding(8.dp)
            .clickable(onClick = { onClickComment(announce.id.toString()) }),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
            )
            {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = announce.courseCode,
                        color = MyMutedForegroundColor,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .background(
                                color = MyMutedColor,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Icon(
                        imageVector = if (announce.isPrivate) Icons.Filled.Lock else Icons.Outlined.Person,
                        contentDescription = "",
                        tint = if (announce.isPrivate) Color(0xFF6A1B9A) else androidx.compose.material3.LocalContentColor.current,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Text(
                        text = if (announce.isPrivate) "Privado" else "Público",
                        color = if (announce.isPrivate) Color(0xFF6A1B9A) else MyMutedForegroundColor,
                        fontWeight = if (announce.isPrivate) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 16.sp,
                    )
                    Text(
                        text = com.erns.alertauni.screen.proposal.priorityLabel(announce.priority).uppercase(),
                        color = com.erns.alertauni.screen.proposal.priorityColor(announce.priority),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .background(
                                com.erns.alertauni.screen.proposal.priorityColor(announce.priority).copy(alpha = 0.15f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = announce.date,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                )
            }

            Text(
                text = announce.title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = announce.content,
                fontSize = 18.sp
            )
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MyBorderColor)
            )
//            Box(
//                modifier = Modifier
//                    .fillMaxWidth(),
//            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            )
            {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    UserInitialCircle(announce.authorName ?: "X")
                    Text(
                        text = announce.authorName ?: "Desconocido",
                        color = MyMutedForegroundColor,
                        fontSize = 16.sp,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Clip,
                        softWrap = true
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.outline_chat_bubble_outline_24),
                        contentDescription = "",
                    )
                    Text(
                        text = announce.countComments.toString(),
                        color = MyPrimaryColor,
                        fontSize = 16.sp,
                    )
                    Text(
                        text = "Comentarios",
                        color = MyPrimaryColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

            }

        }

    }
}
