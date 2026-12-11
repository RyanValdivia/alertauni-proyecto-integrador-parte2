package com.erns.alertauni.screen.proposal

import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Unarchive
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erns.alertauni.common.PostOrdering
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erns.alertauni.R
import com.erns.alertauni.common.buildHighlightedText
import com.erns.alertauni.common.extractContextualSnippet
import com.erns.alertauni.common.findMatchSpans
import com.erns.alertauni.common.hasHiddenMatch
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.DraftEntity
import com.erns.alertauni.data.model.PendingPostEntity
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.screen.common.AppSectionHeader
import com.erns.alertauni.screen.common.HeaderAction
import com.erns.alertauni.screen.common.UserInitialCircle
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySelectedColor
import com.erns.alertauni.ui.theme.MySurfaceColor

private val PRIVATE_COLOR = Color(0xFF6A1B9A)
private val PUBLIC_COLOR = Color(0xFF15803D)
private val BOARD_BG_COLOR = Color(0xFFF4F6FA)
private val ACCENT_BLUE = Color(0xFF1D4ED8)
private val SOFT_BLUE_BG = Color(0xFFE3ECFF)
private val SOFT_BORDER_COLOR = Color(0xFFD5DCE6)
private val SEARCH_HIGHLIGHT_STYLE = SpanStyle(
    background = Color(0xFFFFEDD5),
    color = Color(0xFF0F172A),
    fontWeight = FontWeight.Bold
)
private val SORTS = listOf("recent" to "Más recientes", "oldest" to "Más antiguos")
private val VISIBILITY = listOf("all" to "Todos", "public" to "Públicos", "private" to "Privados", "archived" to "Archivados")

private fun dateKey(s: String): Long = PostOrdering.parseTimestampMillis(s)

private fun norm(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase()

internal fun applyCriteria(
    posts: List<PostEntity>, query: String, course: String, vis: String, sort: String, from: String, to: String
): List<PostEntity> {
    val q = norm(query.trim())
    val f = dateKey(from)
    val t = dateKey(to)
    return posts.filter {
        (q.isEmpty() || norm(it.title).contains(q) || norm(it.content).contains(q) ||
                norm(it.courseCode).contains(q) || norm(it.courseName ?: "").contains(q)) &&
                (course.isEmpty() || it.courseCode == course) &&
                // "Archivados" muestra solo los archivados; el resto de filtros los oculta del muro normal.
                (if (vis == "archived") it.archived else (!it.archived && (vis == "all" || (vis == "private") == it.isPrivate))) &&
                (f == 0L || dateKey(it.date) >= f) && (t == 0L || dateKey(it.date) <= t)
    }.let { l ->
        when (sort) {
            "oldest" -> PostOrdering.sortOldestFirst(l)
            else -> PostOrdering.sortNewestFirst(l)
        }
    }
}

/**
 * Prototipo del Problema 2 (Examen 2). Las tres alternativas comparten criterios de filtrado;
 * cambian la presentacion y la interaccion. Datos: los de la API/demo (sin hora de publicacion).
 */
@Composable
fun Problem2Board(
    variant: String,
    username: String,
    posts: List<PostEntity>,
    courses: List<CatalogCourseEntity>,
    vm: com.erns.alertauni.screen.post.PostViewModel,
    drafts: List<DraftEntity>,
    onOpenDraft: (DraftEntity) -> Unit,
    onDeleteDraft: (DraftEntity) -> Unit,
    onClickComment: (String) -> Unit,
    pending: List<PendingPostEntity> = emptyList(),
    onRetryPending: (String) -> Unit = {},
    onDiscardPending: (String) -> Unit = {},
    targetPostId: Int? = null,
    onTargetPostOpened: () -> Unit = {},
    accountMenu: @Composable () -> Unit = {}
) {
    val cfg = ProposalConfig
    // Criterios de busqueda/filtro en el ViewModel (MVVM): sobreviven a la navegacion a Comentarios
    val query by vm.query.collectAsStateWithLifecycle()
    val course by vm.course.collectAsStateWithLifecycle()
    val vis by vm.vis.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val isProfessor by vm.isProfessor.collectAsStateWithLifecycle()
    var showDrafts by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var detailId by remember { mutableStateOf(cfg.p2Detail) }
    var adv by remember { mutableStateOf(cfg.p2Adv) }
    var searchOpen by remember { mutableStateOf(cfg.p2Search || cfg.p2Query.isNotEmpty()) }
    // Evita refrescar en bucle si el anuncio de la notificación aún no aparece o no está autorizado
    var refreshedForTarget by remember(targetPostId) { mutableStateOf(false) }

    // LaunchedEffect abre el detalle del anuncio indicado por la notificación (descargando si falta)
    LaunchedEffect(targetPostId, posts) {
        if (targetPostId != null) {
            val found = posts.any { it.id == targetPostId }
            if (found) {
                showDrafts = false
                adv = 0
                detailId = targetPostId
                onTargetPostOpened()
            } else if (!refreshedForTarget) {
                refreshedForTarget = true
                vm.refresh()
            }
        }
    }

    val filtered = remember(posts, query, course, vis, sort, from, to) {
        applyCriteria(posts, query, course, vis, sort, from, to)
    }
    val setQuery: (String) -> Unit = vm::setQuery
    val setCourse: (String) -> Unit = vm::setCourse
    val setVis: (String) -> Unit = vm::setVis
    val setSort: (String) -> Unit = vm::setSort
    val clearAll: () -> Unit = vm::clearFilters
    val courseOptions = remember(posts) { posts.map { it.courseCode to (it.courseName ?: it.courseCode) }.distinct() }
    val courseLabel: (String) -> String = { code -> courseOptions.firstOrNull { it.first == code }?.second ?: "Todos" }

    LaunchedEffect(detailId, adv, showDrafts) { cfg.hideFab = detailId != 0 || adv != 0 || showDrafts }
    DisposableEffect(Unit) { onDispose { cfg.hideFab = false } }
    BackHandler(enabled = detailId != 0 || adv != 0 || showDrafts) {
        if (showDrafts) showDrafts = false else if (detailId != 0) detailId = 0 else adv = if (adv == 2) 1 else 0
    }

    if (showDrafts) {
        DraftsScreen(drafts, courseLabel = { id -> courses.firstOrNull { it.id == id }?.let { "${it.courseCode} · ${it.courseName}" } ?: "" },
            onBack = { showDrafts = false }, onOpen = { showDrafts = false; onOpenDraft(it) }, onDelete = onDeleteDraft)
        return
    }
    val detail = posts.firstOrNull { it.id == detailId }
    if (detail != null) {
        DetailScreen(
            detail, isProfessor, onBack = { detailId = 0 }, onComments = { onClickComment(detail.id.toString()) },
            onToggleArchive = { vm.setArchived(detail.id, !detail.archived) },
            onToggleComments = { vm.setAllowComments(detail.id, it) }
        )
        return
    }

    when (variant) {
        "A" -> AltA(username, filtered, query, searchOpen, setQuery, { searchOpen = it }, onClickComment)
        "B" -> AltB(
            username, filtered, posts.size, query, course, vis, sort, courseOptions, courseLabel,
            onQuery = setQuery, onCourse = setCourse, onVis = setVis, onSort = setSort,
            onClear = clearAll, draftCount = drafts.size, onDrafts = { showDrafts = true },
            onDetail = { detailId = it.id }, onComments = { onClickComment(it.id.toString()) },
            pending = pending,
            courseOf = { id -> courses.firstOrNull { it.id == id }?.let { "${it.courseCode} · ${it.courseName}" } ?: "" },
            onRetryPending = onRetryPending, onDiscardPending = onDiscardPending,
            accountMenu = accountMenu
        )
        else -> if (adv == 1) {
            AdvancedForm(
                query, course, vis, sort, from, to, courseOptions, courseLabel,
                setQuery, setCourse, setVis, setSort, { from = it }, { to = it },
                onBack = { adv = 0 }, onApply = { adv = 2 },
                onReset = { clearAll(); from = ""; to = "" }
            )
        } else if (adv == 2) {
            AdvancedResults(filtered, query, course, vis, sort, from, to, courseLabel,
                onModify = { adv = 1 }, onBack = { adv = 0 }, onClickComment = onClickComment)
        } else {
            Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
                PrimaryHeader(username, "Anuncios") {
                    TextButton(onClick = { adv = 1 }) {
                        Icon(Icons.Default.Search, null, tint = Color.White)
                        Text("Búsqueda avanzada", color = Color.White, modifier = Modifier.padding(start = 4.dp))
                    }
                }
                CardList(filtered, query, onClickComment)
            }
        }
    }
}

// ---------------------------------------------------------------- Alternativa A
@Composable
private fun AltA(
    username: String, list: List<PostEntity>, query: String, open: Boolean,
    onQuery: (String) -> Unit, onOpen: (Boolean) -> Unit, onClickComment: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        AppSectionHeader(
            title = "Anuncios",
            username = username,
            searchOpen = open,
            searchQuery = query,
            searchPlaceholder = "Buscar...",
            onSearchQueryChange = onQuery,
            onCloseSearch = {
                onQuery("")
                onOpen(false)
            },
            actions = {
                HeaderAction(
                    icon = Icons.Default.Search,
                    contentDescription = "Buscar",
                    onClick = { onOpen(true) }
                )
            }
        )
        if (query.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${list.size} resultado(s) para “$query”", color = MyPrimaryColor, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onQuery("") }) { Text("Borrar búsqueda") }
            }
        }
        if (list.isEmpty()) {
            Text("Sin resultados", modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MyMutedForegroundColor)
        } else CardList(list, query, onClickComment)
    }
}

// ---------------------------------------------------------------- Alternativa B (elegida)
@Composable
private fun AltB(
    username: String, list: List<PostEntity>, total: Int,
    query: String, course: String, vis: String, sort: String,
    courseOptions: List<Pair<String, String>>, courseLabel: (String) -> String,
    onQuery: (String) -> Unit, onCourse: (String) -> Unit, onVis: (String) -> Unit, onSort: (String) -> Unit,
    onClear: () -> Unit, draftCount: Int, onDrafts: () -> Unit,
    onDetail: (PostEntity) -> Unit, onComments: (PostEntity) -> Unit,
    pending: List<PendingPostEntity> = emptyList(), courseOf: (String) -> String = { "" },
    onRetryPending: (String) -> Unit = {}, onDiscardPending: (String) -> Unit = {},
    accountMenu: @Composable () -> Unit = {}
) {
    var courseMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var showFilterControls by remember { mutableStateOf(true) }
    val filtersActive = query.isNotBlank() || course.isNotEmpty() || vis != "all"

    Column(Modifier.fillMaxSize().background(BOARD_BG_COLOR)) {
        // Cabecera unificada con el resto de secciones
        AppSectionHeader(
            title = "Anuncios",
            username = username,
            actions = {
                // Menú discreto de cuenta/cerrar sesión integrado en la cabecera
                accountMenu()
            }
        )

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Barra de búsqueda estilo tarjeta blanca redondeada
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, SOFT_BORDER_COLOR),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                "Buscar anuncios...",
                                color = Color(0xFF94A3B8),
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQuery,
                            singleLine = true,
                            textStyle = TextStyle(color = Color(0xFF0F172A), fontSize = 15.sp),
                            cursorBrush = SolidColor(ACCENT_BLUE),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Borrar búsqueda",
                            tint = Color(0xFF64748B),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onQuery("") }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Mostrar u ocultar filtros",
                        tint = if (filtersActive) ACCENT_BLUE else Color(0xFF64748B),
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { showFilterControls = !showFilterControls }
                    )
                }
            }

            if (showFilterControls) {
                // Fila de selectores: Curso y Orden
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(Modifier.weight(1f)) {
                        Surface(
                            onClick = { courseMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (course.isNotEmpty()) SOFT_BLUE_BG else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (course.isNotEmpty()) ACCENT_BLUE.copy(alpha = 0.4f) else SOFT_BORDER_COLOR
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (course.isEmpty()) "Curso: Todos" else courseLabel(course),
                                    color = if (course.isNotEmpty()) ACCENT_BLUE else Color(0xFF1E293B),
                                    fontSize = 14.sp,
                                    fontWeight = if (course.isNotEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (course.isNotEmpty()) ACCENT_BLUE else Color(0xFF475569),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                            DropdownMenuItem(text = { Text("Todos los cursos") }, onClick = { onCourse(""); courseMenu = false })
                            courseOptions.forEach { (code, name) ->
                                DropdownMenuItem(text = { Text("$code · $name") }, onClick = { onCourse(code); courseMenu = false })
                            }
                        }
                    }

                    Box {
                        Surface(
                            onClick = { sortMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sort != "recent") SOFT_BLUE_BG else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (sort != "recent") ACCENT_BLUE.copy(alpha = 0.4f) else SOFT_BORDER_COLOR
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    SORTS.first { it.first == sort }.second,
                                    color = if (sort != "recent") ACCENT_BLUE else Color(0xFF1E293B),
                                    fontSize = 14.sp,
                                    fontWeight = if (sort != "recent") FontWeight.SemiBold else FontWeight.Medium
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (sort != "recent") ACCENT_BLUE else Color(0xFF475569),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SORTS.forEach { (k, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { onSort(k); sortMenu = false }) }
                        }
                    }
                }

                // Selector segmentado tipo cápsula (Todos | Públicos | Privados)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, SOFT_BORDER_COLOR),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp)
                    ) {
                        VISIBILITY.forEach { (k, l) ->
                            val selected = vis == k
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (selected) SOFT_BLUE_BG else Color.Transparent)
                                    .clickable { onVis(k) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = ACCENT_BLUE,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    l,
                                    color = if (selected) ACCENT_BLUE else Color(0xFF1E293B),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fila de conteo de anuncios y botón píldora de Borradores
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (filtersActive) "${list.size} de $total anuncios" else "$total anuncios",
                color = Color(0xFF475569),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (filtersActive) {
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Limpiar filtros", fontSize = 13.sp, color = ACCENT_BLUE)
                }
            }
            Surface(
                onClick = onDrafts,
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = ACCENT_BLUE,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Borradores ($draftCount)",
                        color = ACCENT_BLUE,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        PendingSection(pending, courseOf, onRetryPending, onDiscardPending)
        if (list.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Search, null, tint = MyMutedForegroundColor, modifier = Modifier.size(56.dp))
                Text("No se encontraron anuncios", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Prueba con otras palabras o quita algún filtro.",
                    color = MyMutedForegroundColor, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                )
                Button(onClick = onClear) { Text("Limpiar filtros") }
            }
        } else {
            // Al cambiar el primer anuncio (publicar uno nuevo o cambiar filtros) la lista vuelve al inicio
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(list.firstOrNull()?.id) { listState.scrollToItem(0) }
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp)) {
                items(list, key = { it.id }) { CompactCard(it, query, onDetail, onComments) }
            }
        }
    }
}

@Composable
private fun CompactCard(
    post: PostEntity,
    query: String = "",
    onDetail: (PostEntity) -> Unit,
    onComments: (PostEntity) -> Unit
) {
    val trimmedQuery = remember(query) { query.trim() }
    val titleAnnotated = remember(post.title, trimmedQuery) {
        buildHighlightedText(post.title, trimmedQuery, SEARCH_HIGHLIGHT_STYLE)
    }
    val receiverText = if (post.isPrivate && !post.receiverPrivate.isNullOrBlank()) {
        "Para: ${post.receiverPrivate}"
    } else null
    val receiverAnnotated = remember(receiverText, trimmedQuery) {
        receiverText?.let { buildHighlightedText(it, trimmedQuery, SEARCH_HIGHLIGHT_STYLE) }
    }
    val contentSpans = remember(post.content, trimmedQuery) {
        findMatchSpans(post.content, trimmedQuery)
    }
    val contentAnnotated = remember(post.content, contentSpans) {
        buildHighlightedText(post.content, contentSpans, SEARCH_HIGHLIGHT_STYLE)
    }
    var contentVisibleEnd by remember(post.id, post.content) { mutableStateOf<Int?>(null) }
    var contentOverflow by remember(post.id, post.content) { mutableStateOf(false) }
    val showSnippet = remember(trimmedQuery, contentSpans, contentVisibleEnd, contentOverflow) {
        trimmedQuery.isNotEmpty() && hasHiddenMatch(contentSpans, contentVisibleEnd, contentOverflow)
    }
    val snippetAnnotated = remember(post.content, trimmedQuery, showSnippet) {
        if (!showSnippet) null
        else extractContextualSnippet(post.content, trimmedQuery)?.let { snippet ->
            buildHighlightedText(snippet, trimmedQuery, SEARCH_HIGHLIGHT_STYLE)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clickable { onDetail(post) },
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(0.8.dp, MyBorderColor),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeChip(post.courseCode, trimmedQuery)
                VisibilityBadge(post.isPrivate)
                PriorityPill(post.priority)
                if (post.archived) ArchivedPill()
                Spacer(Modifier.weight(1f))
                Text(post.date, color = MyMutedForegroundColor, fontSize = 13.sp)
            }
            Text(
                titleAnnotated,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (receiverAnnotated != null) {
                Text(
                    receiverAnnotated,
                    color = PRIVATE_COLOR,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
            Text(
                contentAnnotated,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = Color(0xFF334155),
                onTextLayout = { layoutResult ->
                    contentOverflow = layoutResult.hasVisualOverflow
                    contentVisibleEnd = if (layoutResult.lineCount > 0) {
                        layoutResult.getLineEnd(layoutResult.lineCount - 1, visibleEnd = true)
                    } else {
                        null
                    }
                }
            )
            if (snippetAnnotated != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, MyBorderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = snippetAnnotated,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDetail(post) }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Ver detalle",
                        color = ACCENT_BLUE,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = ACCENT_BLUE,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (post.allowComments) {
                    Surface(
                        onClick = { onComments(post) },
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.outline_chat_bubble_outline_24),
                                contentDescription = null,
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "${post.countComments} Comentarios",
                                color = Color(0xFF1E293B),
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    Text(
                        "Comentarios desactivados",
                        color = MyMutedForegroundColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(
    post: PostEntity, isProfessor: Boolean, onBack: () -> Unit, onComments: () -> Unit,
    onToggleArchive: () -> Unit, onToggleComments: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxSize().background(MySurfaceColor)) {
        Row(Modifier.fillMaxWidth().background(MyPrimaryColor).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) }
            Text("Detalle del anuncio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeChip(post.courseCode)
                VisibilityBadge(post.isPrivate)
                PriorityPill(post.priority)
                if (post.archived) ArchivedPill()
            }
            Text(post.courseName ?: "", color = MyMutedForegroundColor, fontSize = 15.sp)
            Text(post.title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UserInitialCircle(post.authorName ?: "X")
                Column {
                    Text(post.authorName ?: "Desconocido", fontWeight = FontWeight.SemiBold)
                    Text("Publicado el ${post.date}", color = MyMutedForegroundColor, fontSize = 14.sp)
                }
            }
            if (post.isPrivate && !post.receiverPrivate.isNullOrBlank()) {
                Row(
                    Modifier.fillMaxWidth().background(MySecondaryColor, RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, null, tint = PRIVATE_COLOR, modifier = Modifier.padding(end = 6.dp))
                    Text("Mensaje privado para ${post.receiverPrivate}", color = PRIVATE_COLOR, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(MyBorderColor))
            Text(post.content, fontSize = 18.sp, lineHeight = 26.sp)
            if (isProfessor) {
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(MyBorderColor))
                // Controles del docente: activar/desactivar comentarios y archivar el anuncio.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Permitir comentarios", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (post.allowComments) "Los estudiantes pueden comentar" else "Comentarios desactivados",
                            color = MyMutedForegroundColor, fontSize = 13.sp
                        )
                    }
                    androidx.compose.material3.Switch(checked = post.allowComments, onCheckedChange = onToggleComments)
                }
                androidx.compose.material3.OutlinedButton(onClick = onToggleArchive, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        if (post.archived) Icons.Default.Unarchive else Icons.Default.Archive,
                        null, modifier = Modifier.size(20.dp)
                    )
                    Text(if (post.archived) "Desarchivar anuncio" else "Archivar anuncio", modifier = Modifier.padding(start = 8.dp))
                }
            } else if (!post.allowComments) {
                Text("Los comentarios de este anuncio están desactivados", color = MyMutedForegroundColor, fontSize = 14.sp)
            }
        }
        if (post.allowComments) {
            Column(Modifier.padding(16.dp)) {
                Button(onClick = onComments, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.outline_chat_bubble_outline_24), null, modifier = Modifier.size(20.dp))
                    Text("Comentarios (${post.countComments})", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Alternativa C
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedForm(
    query: String, course: String, vis: String, sort: String, from: String, to: String,
    courseOptions: List<Pair<String, String>>, courseLabel: (String) -> String,
    onQuery: (String) -> Unit, onCourse: (String) -> Unit, onVis: (String) -> Unit, onSort: (String) -> Unit,
    onFrom: (String) -> Unit, onTo: (String) -> Unit,
    onBack: () -> Unit, onApply: () -> Unit, onReset: () -> Unit
) {
    var courseMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MySurfaceColor)) {
        Row(Modifier.fillMaxWidth().background(MyPrimaryColor).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) }
            Text("Búsqueda avanzada", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(query, onQuery, label = { Text("Texto a buscar") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) }, modifier = Modifier.fillMaxWidth())
            Box {
                OutlinedTextField(
                    value = if (course.isEmpty()) "Todos los cursos" else courseLabel(course), onValueChange = {}, readOnly = true,
                    label = { Text("Curso") }, singleLine = true, trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                    modifier = Modifier.fillMaxWidth()
                )
                Box(Modifier.matchParentSize().clickable { courseMenu = true })
                DropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                    DropdownMenuItem(text = { Text("Todos los cursos") }, onClick = { onCourse(""); courseMenu = false })
                    courseOptions.forEach { (code, name) ->
                        DropdownMenuItem(text = { Text("$code · $name") }, onClick = { onCourse(code); courseMenu = false })
                    }
                }
            }
            Text("Visibilidad", fontWeight = FontWeight.SemiBold, color = MyMutedForegroundColor)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                VISIBILITY.forEachIndexed { i, (k, l) ->
                    SegmentedButton(selected = vis == k, onClick = { onVis(k) }, shape = SegmentedButtonDefaults.itemShape(i, VISIBILITY.size),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = MySelectedColor, activeContentColor = MyPrimaryColor)) { Text(l) }
                }
            }
            Text("Rango de fechas", fontWeight = FontWeight.SemiBold, color = MyMutedForegroundColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(from, onFrom, label = { Text("Desde") }, placeholder = { Text("dd/mm/aaaa") }, singleLine = true,
                    trailingIcon = { Icon(Icons.Default.DateRange, null) }, modifier = Modifier.weight(1f))
                OutlinedTextField(to, onTo, label = { Text("Hasta") }, placeholder = { Text("dd/mm/aaaa") }, singleLine = true,
                    trailingIcon = { Icon(Icons.Default.DateRange, null) }, modifier = Modifier.weight(1f))
            }
            Text("Ordenar por", fontWeight = FontWeight.SemiBold, color = MyMutedForegroundColor)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SORTS.forEach { (k, l) ->
                    FilterChip(selected = sort == k, onClick = { onSort(k) }, label = { Text(l) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MySelectedColor, selectedLabelColor = MyPrimaryColor))
                }
            }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) { Text("Limpiar") }
            Button(onClick = onApply, modifier = Modifier.weight(2f)) { Text("Ver resultados") }
        }
    }
}

@Composable
private fun AdvancedResults(
    list: List<PostEntity>, query: String, course: String, vis: String, sort: String, from: String, to: String,
    courseLabel: (String) -> String, onModify: () -> Unit, onBack: () -> Unit, onClickComment: (String) -> Unit
) {
    val criteria = buildList {
        if (query.isNotBlank()) add("Texto: “$query”")
        if (course.isNotEmpty()) add("Curso: ${courseLabel(course)}")
        if (vis != "all") add(VISIBILITY.first { it.first == vis }.second)
        if (from.isNotBlank()) add("Desde $from")
        if (to.isNotBlank()) add("Hasta $to")
        add(SORTS.first { it.first == sort }.second)
    }
    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        Row(Modifier.fillMaxWidth().background(MyPrimaryColor).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) }
            Text("Resultados (${list.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Column(Modifier.background(MySurfaceColor).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                criteria.forEach {
                    Text(it, color = MyPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.background(MySelectedColor, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
            OutlinedButton(onClick = onModify) { Text("Modificar criterios") }
        }
        if (list.isEmpty()) {
            Text("No se encontraron anuncios", modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MyMutedForegroundColor)
        } else CardList(list, query, onClickComment)
    }
}

// ---------------------------------------------------------------- Componentes comunes
@Composable
private fun PrimaryHeader(username: String, title: String, action: @Composable () -> Unit) {
    AppSectionHeader(
        title = title,
        username = username,
        actions = { action() }
    )
}

@Composable
private fun CardList(list: List<PostEntity>, query: String = "", onClickComment: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp)) {
        items(list, key = { it.id }) { AdaptiveCard(it, query, onClickComment) }
    }
}

/** Tarjeta del muro original, pero sin altura fija: el contenido completo siempre es legible. */
@Composable
private fun AdaptiveCard(post: PostEntity, query: String = "", onClickComment: (String) -> Unit) {
    val trimmedQuery = remember(query) { query.trim() }
    val titleAnnotated = remember(post.title, trimmedQuery) {
        buildHighlightedText(post.title, trimmedQuery, SEARCH_HIGHLIGHT_STYLE)
    }
    val contentAnnotated = remember(post.content, trimmedQuery) {
        buildHighlightedText(post.content, trimmedQuery, SEARCH_HIGHLIGHT_STYLE)
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(8.dp).clickable(enabled = post.allowComments) { onClickComment(post.id.toString()) },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CodeChip(post.courseCode, trimmedQuery)
                Spacer(Modifier.size(8.dp))
                VisibilityBadge(post.isPrivate)
                Spacer(Modifier.size(8.dp))
                PriorityPill(post.priority)
                Spacer(Modifier.weight(1f))
                Text(post.date, fontSize = 14.sp)
            }
            Text(titleAnnotated, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(contentAnnotated, fontSize = 17.sp)
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(MyBorderColor))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                UserInitialCircle(post.authorName ?: "X")
                Text(post.authorName ?: "Desconocido", color = MyMutedForegroundColor, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
                if (post.allowComments) {
                    Icon(painterResource(R.drawable.outline_chat_bubble_outline_24), null, modifier = Modifier.size(20.dp))
                    Text("${post.countComments} Comentarios", color = MyPrimaryColor, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 4.dp))
                } else {
                    Text("Comentarios desactivados", color = MyMutedForegroundColor, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun CodeChip(code: String, query: String = "") {
    val annotatedCode = remember(code, query) {
        buildHighlightedText(code, query, SEARCH_HIGHLIGHT_STYLE)
    }
    Text(
        annotatedCode,
        color = Color(0xFF475569),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
private fun VisibilityBadge(isPrivate: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (isPrivate) Icons.Default.Lock else Icons.Outlined.Public,
            contentDescription = null,
            tint = if (isPrivate) PRIVATE_COLOR else PUBLIC_COLOR,
            modifier = Modifier.size(15.dp)
        )
        Text(
            if (isPrivate) "Privado" else "Público",
            fontSize = 13.sp,
            color = if (isPrivate) PRIVATE_COLOR else PUBLIC_COLOR,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun ArchivedPill() {
    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFE2E8F0)) {
        Text(
            "ARCHIVADO", color = Color(0xFF475569), fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PriorityPill(priority: String) {
    val (fg, bg) = when (priority) {
        "high" -> Color(0xFFB91C1C) to Color(0xFFFEE2E2)
        "low" -> Color(0xFF15803D) to Color(0xFFDCFCE7)
        else -> Color(0xFFB45309) to Color(0xFFFEF3C7)
    }
    Text(
        priorityLabel(priority).uppercase(),
        color = fg,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = Modifier
            .background(bg, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

private val PENDING_COLOR = Color(0xFF1D4ED8)
private val FAILED_COLOR = Color(0xFFB91C1C)

/**
 * Anuncios que el docente ya envio pero el servidor aun no confirmo. Se distinguen de los borradores
 * (texto sin enviar): aqui el envio sigue en curso o esperando red, y se reintenta solo.
 */
@Composable
private fun PendingSection(
    pending: List<PendingPostEntity>, courseOf: (String) -> String,
    onRetry: (String) -> Unit, onDiscard: (String) -> Unit
) {
    if (pending.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Pendientes de envío (${pending.size})", fontWeight = FontWeight.Bold, color = PENDING_COLOR, fontSize = 14.sp)
        pending.take(3).forEach { p ->
            val failed = p.status == PendingPostEntity.STATUS_FAILED
            val color = if (failed) FAILED_COLOR else PENDING_COLOR
            Card(
                colors = CardDefaults.cardColors(containerColor = MySurfaceColor),
                border = androidx.compose.foundation.BorderStroke(1.dp, color),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val label = when (p.status) {
                            PendingPostEntity.STATUS_SENDING -> "ENVIANDO…"
                            PendingPostEntity.STATUS_FAILED -> "ERROR AL ENVIAR"
                            else -> "PENDIENTE DE ENVÍO"
                        }
                        Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                            modifier = Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                        Text(p.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            courseOf(p.courseId) + if (p.isPrivate) " · Privado para: ${p.receiverName}" else " · Público",
                            color = MyMutedForegroundColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                failed -> "No se pudo enviar tras ${p.attempts} intentos. Revisa la conexión y reintenta."
                                p.attempts > 0 -> "Se reintentará automáticamente (intento ${p.attempts})"
                                else -> "Se enviará automáticamente cuando haya conexión"
                            },
                            color = MyMutedForegroundColor, fontSize = 12.sp
                        )
                    }
                    if (failed) TextButton(onClick = { onRetry(p.clientId) }) { Text("Reintentar") }
                    IconButton(onClick = { onDiscard(p.clientId) }) { Icon(Icons.Default.Close, "Descartar envío pendiente") }
                }
            }
        }
        if (pending.size > 3) Text("y ${pending.size - 3} más…", color = MyMutedForegroundColor, fontSize = 12.sp)
    }
}

@Composable
private fun DraftsScreen(
    drafts: List<DraftEntity>, courseLabel: (String) -> String,
    onBack: () -> Unit, onOpen: (DraftEntity) -> Unit, onDelete: (DraftEntity) -> Unit
) {
    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        Row(Modifier.fillMaxWidth().background(MyPrimaryColor).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) }
            Text("Borradores (${drafts.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Text("Los borradores se guardan solo en este dispositivo y no son visibles para los estudiantes.",
            color = MyMutedForegroundColor, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
        if (drafts.isEmpty()) {
            Text("No tienes borradores guardados", modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MyMutedForegroundColor)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(drafts, key = { it.id }) { d ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp).clickable { onOpen(d) },
                    colors = CardDefaults.cardColors(containerColor = MySurfaceColor),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB45309))
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("BORRADOR", color = Color(0xFFB45309), fontWeight = FontWeight.Bold, fontSize = 11.sp,
                                    modifier = Modifier.background(Color(0xFFFEF3C7), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                                PriorityPill(d.priority)
                            }
                            Text(d.title.ifBlank { "(sin título)" }, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(d.content.ifBlank { "(sin contenido)" }, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color(0xFF334155))
                            Text(courseLabel(d.courseId) + if (d.audience == "STUDENT") " · Para: ${d.studentFirstname} ${d.studentSurname}" else " · Todo el curso",
                                color = MyMutedForegroundColor, fontSize = 13.sp)
                        }
                        IconButton(onClick = { onDelete(d) }) { Icon(Icons.Default.Close, "Eliminar borrador") }
                    }
                }
            }
        }
    }
}
