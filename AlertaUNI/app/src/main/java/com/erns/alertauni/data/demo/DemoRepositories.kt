package com.erns.alertauni.data.demo

import com.erns.alertauni.common.PostAuthorization
import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.common.UserSessionContext
import com.erns.alertauni.data.model.BackendError
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentEntity
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.model.CourseCatalogEntity
import com.erns.alertauni.data.model.CourseCatalogRequest
import com.erns.alertauni.data.model.CourseEnrollRequest
import com.erns.alertauni.data.model.CourseEnrollResponse
import com.erns.alertauni.data.model.GoogleAccountRequest
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostPrivateResponse
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.model.UserProfile
import com.erns.alertauni.data.model.UserProfileResponse
import com.erns.alertauni.data.repository.AccountRepository
import com.erns.alertauni.data.repository.AnnounceRepository
import com.erns.alertauni.data.repository.AuthRepository
import com.erns.alertauni.data.repository.CommentRepository
import com.erns.alertauni.data.repository.ContactRepository
import com.erns.alertauni.data.repository.CourseRepository
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import io.github.jan.supabase.gotrue.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MODO DEMO (solo rama demo/local-run).
 * Reemplaza el backend Supabase por datos en memoria para poder ejecutar la app
 * sin credenciales reales. Ver docs/EJECUCION_Y_FUNCIONALIDADES.md.
 */
object DemoConfig {
    const val ENABLED = true
    // Correo de respaldo si aún no hay sesión iniciada en DataStore
    const val EMAIL = "esuarezlo@gmail.com"
    const val CODE_TO_FIND = "ABC123"

    /**
     * Solo demo: el siguiente envio de anuncio se guarda en el "servidor" pero la app recibe un error,
     * como cuando se pierde la respuesta. Sirve para comprobar que el reintento no duplica el anuncio.
     * Se activa al abrir la app:  --ez drop_response true
     */
    @Volatile var dropNextResponse = false
}

// Modelo de cuenta de prueba para acceso rápido en modo demo (obligatorias y adicionales)
data class DemoAccount(
    val email: String,
    val firstname: String,
    val surname: String,
    val userType: String,
    val label: String,
    val isMandatory: Boolean = false
)

// Catálogo centralizado con las cuentas obligatorias del enunciado y cuentas extra de prueba
object TestAccountsCatalog {
    val mandatoryProfessor = DemoAccount(
        email = "esuarezlo@unsa.edu.pe",
        firstname = "Ernesto",
        surname = "Suárez López",
        userType = "PROFESSOR",
        label = "Docente obligatorio",
        isMandatory = true
    )

    val mandatoryStudent = DemoAccount(
        email = "esuarezlo@gmail.com",
        firstname = "Ernesto",
        surname = "Suárez",
        userType = "STUDENT",
        label = "Estudiante obligatorio",
        isMandatory = true
    )

    val mandatoryAccounts: List<DemoAccount> = listOf(
        mandatoryProfessor,
        mandatoryStudent
    )

    val additionalAccounts: List<DemoAccount> = listOf(
        DemoAccount("rvaldiviase@unsa.edu.pe", "Ryan", "Valdivia", "STUDENT", "Estudiante · Ryan Valdivia"),
        DemoAccount("jajra@unsa.edu.pe", "Anthony", "Ajra", "STUDENT", "Estudiante · Anthony Ajra"),
        DemoAccount("dhuacanij@unsa.edu.pe", "Denise", "Huacani", "STUDENT", "Estudiante · Denise Huacani"),
        DemoAccount("shanccom@unsa.edu.pe", "Sergio", "Hancco", "STUDENT", "Estudiante · Sergio Hancco")
    )

    val allAccounts: List<DemoAccount> = mandatoryAccounts + additionalAccounts

    // Devuelve la cuenta obligatoria correspondiente al rol cuando se usa startDemoSession(role)
    fun defaultForRole(userType: String): DemoAccount =
        if (userType == "PROFESSOR") mandatoryProfessor else mandatoryStudent
}

/** Almacen unico compartido por todos los repositorios falsos. */
@Singleton
class DemoStore @Inject constructor() {
    val courses = listOf(
        CatalogCourseEntity("cat-1", "1703133", "Introducción al Desarrollo de Nuevas Plataformas"),
        CatalogCourseEntity("cat-2", "1703121", "Ingeniería de Software"),
        CatalogCourseEntity("cat-3", "1703140", "Base de Datos II")
    )

    val posts = mutableListOf(
        // Anuncio privado de ejemplo dirigido a la cuenta obligatoria de estudiante (esuarezlo@gmail.com)
        PostEntity(
            id = 900, authorName = "Ernesto Suárez López", authorType = 1, courseCode = "1703133",
            courseName = "Introducción al Desarrollo de Nuevas Plataformas",
            title = "Observación personalizada (Privado)",
            content = "Hola Ernesto, revisa el avance de notificaciones FCM y confirma tu inscripción en el curso.",
            allowComments = true, countComments = 0, isPrivate = true,
            date = "01/10/2026", receiverPrivate = "Ernesto Suárez", priority = "high"
        ),
        PostEntity(
            id = 7, authorName = "Ernesto Suárez López", authorType = 1, courseCode = "1703121",
            courseName = "Ingeniería de Software",
            title = "Observaciones del avance", content = "Revisé tu avance del proyecto. Falta incluir el diagrama de clases y las pruebas de la API. Corrige esos puntos y súbelo nuevamente antes de la próxima semana.",
            allowComments = true, countComments = 1, isPrivate = true,
            date = "30/09/2026", receiverPrivate = "Ryan Valdivia", priority = "high"
        ),
        PostEntity(
            id = 6, authorName = "Dr. Luis Mamani", authorType = 1, courseCode = "1703140",
            courseName = "Base de Datos II",
            title = "Práctica calificada 2", content = "La práctica calificada de normalización y consultas SQL será el jueves a las 10:00 en el laboratorio 3. Traer carné universitario.",
            allowComments = true, countComments = 4, isPrivate = false,
            date = "29/09/2026", receiverPrivate = "", priority = "medium"
        ),
        PostEntity(
            id = 5, authorName = "Dra. Rosa Quispe", authorType = 1, courseCode = "1703121",
            courseName = "Ingeniería de Software",
            title = "Cambio de aula para la exposición final",
            content = "Por mantenimiento del auditorio, la exposición final del proyecto se realizará en el aula B-204 del pabellón de Ingeniería. Cada grupo dispondrá de 15 minutos de exposición y 5 minutos de preguntas. Deben presentar el prototipo funcional, el informe en PDF y el repositorio actualizado. Llegar 10 minutos antes para probar los equipos y confirmar el orden de participación.",
            allowComments = true, countComments = 5, isPrivate = false,
            date = "28/09/2026", receiverPrivate = "", priority = "high"
        ),
        PostEntity(
            id = 3, authorName = "Dra. Rosa Quispe", authorType = 1, courseCode = "1703133",
            courseName = "Introducción al Desarrollo de Nuevas Plataformas",
            title = "Examen 1 - 2026B", content = "Recuerden revisar el enunciado y formar grupos de 4 personas.",
            allowComments = true, countComments = 2, isPrivate = false,
            date = "27/09/2026", receiverPrivate = "", priority = "high"
        ),
        PostEntity(
            id = 4, authorName = "Ernesto Suárez López", authorType = 1, courseCode = "1703133",
            courseName = "Introducción al Desarrollo de Nuevas Plataformas",
            title = "Reunión de asesoría", content = "Te espero el lunes a las 15:00 en mi oficina para revisar tu parte del examen.",
            allowComments = true, countComments = 0, isPrivate = true,
            date = "26/09/2026", receiverPrivate = "Denise Huacani", priority = "medium"
        ),
        PostEntity(
            id = 2, authorName = "Dra. Rosa Quispe", authorType = 1, courseCode = "1703121",
            courseName = "Ingeniería de Software",
            title = "Entrega de avance", content = "El avance del proyecto se sube al aula virtual hasta el viernes.",
            allowComments = true, countComments = 1, isPrivate = false,
            date = "25/09/2026", receiverPrivate = "", priority = "medium"
        ),
        PostEntity(
            id = 1, authorName = "Dr. Luis Mamani", authorType = 1, courseCode = "1703140",
            courseName = "Base de Datos II",
            title = "Clase de repaso", content = "El sábado habrá clase de repaso en el laboratorio 3.",
            allowComments = true, countComments = 0, isPrivate = true,
            date = "20/09/2026", receiverPrivate = "Sergio Hancco", priority = "low"
        )
    )

    init {
        // posts.addAll(generatedPosts())
    }

    val comments = mutableMapOf(
        3 to mutableListOf(
            CommentEntity(1, 3, "Sergio Hancco", "¿El informe es en PDF?", "shanccom@unsa.edu.pe", false, "27/09/2026 10:02"),
            CommentEntity(2, 3, "Ernesto Suárez López", "Sí, en PDF y con capturas.", "esuarezlo@unsa.edu.pe", false, "27/09/2026 10:15")
        ),
        2 to mutableListOf(
            CommentEntity(3, 2, "Anthony Ajra", "¿Se entrega por grupo?", "jajra@unsa.edu.pe", false, "25/09/2026 18:40")
        )
    )

    val enrollments = mutableListOf(
        // Cursos precargados con el docente obligatorio en 1703133 y Rosa Quispe en 1703121
        enrollment("cat-1", "1703133", "Introducción al Desarrollo de Nuevas Plataformas", "A", "Ernesto", "Suárez López", "esuarezlo@unsa.edu.pe"),
        enrollment("cat-2", "1703121", "Ingeniería de Software", "B", "Rosa", "Quispe", "rquispe@unsa.edu.pe")
    )

    // Lista de estudiantes precargados incluyendo a esuarezlo@gmail.com y los 4 integrantes del equipo
    val students = listOf(
        StudentEntity("cat-1", "s0", "20200001", "Ernesto", "Suárez", "esuarezlo@gmail.com"),
        StudentEntity("cat-1", "s1", "20230001", "Ryan", "Valdivia", "rvaldiviase@unsa.edu.pe"),
        StudentEntity("cat-1", "s2", "20230002", "Anthony", "Ajra", "jajra@unsa.edu.pe"),
        StudentEntity("cat-1", "s3", "20230003", "Denise", "Huacani", "dhuacanij@unsa.edu.pe"),
        StudentEntity("cat-1", "s4", "20230004", "Sergio", "Hancco", "shanccom@unsa.edu.pe")
    )

    var nextPostId = 1000
    var nextCommentId = 4

    private val _newPosts = MutableSharedFlow<PostEntity>(extraBufferCapacity = 32)
    val newPosts: SharedFlow<PostEntity> = _newPosts.asSharedFlow()

    fun emitNewPost(post: PostEntity) {
        _newPosts.tryEmit(post)
    }

    // Datos de prueba: cada anuncio con contador de comentarios tiene comentarios reales,
    // asi la pantalla de Comentarios coincide con el numero de la tarjeta.
    init {
        val authors = listOf("Ana Torres" to "ana@unsa.edu.pe", "Carlos Ríos" to "carlos@unsa.edu.pe", "Lucía Flores" to "lucia@unsa.edu.pe")
        val texts = listOf(
            "¿Hasta qué hora se puede entregar?", "Gracias por el aviso, profesor.",
            "¿El material estará en el aula virtual?", "Entendido, lo reviso hoy.",
            "¿Se puede consultar en el horario de atención?", "Gracias, quedó claro."
        )
        posts.forEachIndexed { idx, p ->
            val existing = comments[p.id]
            if (existing == null && p.countComments > 0) {
                comments[p.id] = MutableList(p.countComments) { k ->
                    val a = authors[(p.id + k) % authors.size]
                    CommentEntity(
                        nextCommentId++, p.id, a.first, texts[(p.id + k) % texts.size], a.second, false,
                        p.date + " %02d:%02d".format(9 + k, (p.id * 7 + k * 13) % 60)
                    )
                }
            } else if (existing != null && existing.size != p.countComments) {
                posts[idx] = p.copy(countComments = existing.size)
            }
        }
    }

    fun enrollment(
        catalogId: String,
        code: String,
        name: String,
        group: String,
        teacherFirstName: String = "Rosa",
        teacherSurname: String = "Quispe",
        teacherEmail: String = "rquispe@unsa.edu.pe"
    ) = StudentEnrollment(
        course_catalog_id = catalogId, courseId = "c-$catalogId", courseCode = code, courseName = name,
        semester = "2026-B", courseType = "Teoría", groupType = group,
        firstname = teacherFirstName, surname = teacherSurname, email = teacherEmail
    )
}

class FakeAuthRepository @Inject constructor(
    private val dataStore: DataStoreHelper
) : AuthRepository {
    override suspend fun signInSupaWithGoogle(googleIdToken: String): Result<UserInfo> =
        Result.failure(UnsupportedOperationException("Login real deshabilitado en modo demo"))

    override suspend fun signInWithPassword(email: String, password: String): Result<UserInfo> =
        Result.failure(UnsupportedOperationException("Login real deshabilitado en modo demo"))

    // Usa el correo activo guardado en DataStore para identificar correctamente cada cuenta de prueba
    override suspend fun checkProfile(): Result<UserProfile> {
        val email = dataStore.getEmail().ifBlank { DemoConfig.EMAIL }
        return Result.success(UserProfile(email, dataStore.getUserType() ?: "STUDENT"))
    }

    override suspend fun updateProfile(googleAccountRequest: GoogleAccountRequest): Result<UserProfileResponse> {
        val email = dataStore.getEmail().ifBlank { googleAccountRequest.email.ifBlank { DemoConfig.EMAIL } }
        return Result.success(UserProfileResponse(email, 1, "2026-09-27"))
    }

    override suspend fun updateFcmToken(fcmToken: String): Result<Unit> = Result.success(Unit)
}

class FakeAccountRepository @Inject constructor() : AccountRepository {
    override suspend fun createAccountWithGoogle(googleAccountRequest: GoogleAccountRequest) = Result.success(Unit)
    override suspend fun checkProfile() = Result.success(true)
}

class FakePostRepository @Inject constructor(
    private val store: DemoStore,
    private val dataStore: DataStoreHelper
) : PostRepository {

    @Volatile
    private var cachedSessionKey: String? = null
    @Volatile
    private var cachedPosts: List<PostEntity>? = null

    private suspend fun currentSession(): UserSessionContext {
        val userId = dataStore.getUserUid()
        val email = dataStore.getEmail()
        val fullName = "${dataStore.getFirstname()} ${dataStore.getSurname()}".trim()
        val userType = dataStore.getUserType().orEmpty()
        return UserSessionContext(
            userId = userId,
            email = email,
            fullName = fullName,
            userType = userType
        )
    }

    override suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse> {
        val course = store.courses.first { it.id == postRequest.course_catalog_id }
        val id = store.nextPostId++
        val newPost = PostEntity(
            id = id, authorName = dataStore.getFirstname() + " " + dataStore.getSurname(),
            authorType = 1, courseCode = course.courseCode, courseName = course.courseName,
            title = postRequest.title, content = postRequest.content,
            allowComments = postRequest.allow_comments, countComments = 0,
            isPrivate = postRequest.is_private, date = todayDate(), receiverPrivate = "", priority = postRequest.priority
        )
        store.posts.add(0, newPost)
        store.emitNewPost(newPost)
        if (DemoConfig.dropNextResponse) {
            DemoConfig.dropNextResponse = false
            return Result.failure(java.io.IOException("Respuesta perdida (simulado): el servidor si guardo el anuncio"))
        }
        return Result.success(PostAddResponse(id, "2026-09-28"))
    }

    override suspend fun getPost(postId: Int): Result<PostEntity> =
        store.posts.firstOrNull { it.id == postId }?.let { Result.success(it) }
            ?: Result.failure(Exception("Anuncio no encontrado"))

    override suspend fun updatePost(postId: Int, archived: Boolean?, allowComments: Boolean?): Result<PostEntity> {
        val i = store.posts.indexOfFirst { it.id == postId }
        if (i < 0) return Result.failure(Exception("Anuncio no encontrado"))
        val updated = store.posts[i].let {
            it.copy(archived = archived ?: it.archived, allowComments = allowComments ?: it.allowComments)
        }
        store.posts[i] = updated
        cachedPosts = null
        return Result.success(updated)
    }

    // Igual que PostRepositoryImpl: lista vacia => Failure("No posts found")
    override suspend fun getPosts(): Result<List<PostEntity>> {
        // Los privados solo los ven el docente autorizado y el estudiante destinatario (Punto 5).
        val session = currentSession()
        val visible = PostOrdering.sortNewestFirst(
            PostAuthorization.filterAuthorizedPosts(store.posts, session)
        )
        return if (visible.isNotEmpty()) Result.success(visible)
        else Result.failure(Exception("No posts found"))
    }

    override suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>> =
        Result.success(store.courses)

    override fun observeNewAnnouncements(): Flow<PostEntity> =
        store.newPosts.filter { post ->
            PostAuthorization.canViewPost(post, currentSession())
        }

    override suspend fun prefetchPosts(): Result<List<PostEntity>> {
        clearSessionCache()
        val session = currentSession()
        if (!session.isAuthenticated) {
            return Result.failure(IllegalStateException("Usuario no autenticado"))
        }
        return getPosts().onSuccess { posts ->
            cachedSessionKey = session.sessionKey
            cachedPosts = posts
        }
    }

    override suspend fun consumePrefetchedPosts(): List<PostEntity>? {
        val session = currentSession()
        if (!session.isAuthenticated || cachedSessionKey != session.sessionKey) {
            clearSessionCache()
            return null
        }
        val posts = cachedPosts
        clearSessionCache()
        return posts
    }

    override fun clearSessionCache() {
        cachedSessionKey = null
        cachedPosts = null
    }
}

class FakeCommentRepository @Inject constructor(
    private val store: DemoStore,
    private val dataStore: DataStoreHelper
) : CommentRepository {
    override suspend fun sendComment(commentRequest: CommentRequest): Result<Boolean> {
        val postId = commentRequest.post_id.toInt()
        val post = store.posts.firstOrNull { it.id == postId }
        if (post != null && !post.allowComments) {
            return Result.failure(Exception("Este anuncio no admite comentarios"))
        }
        val list = store.comments.getOrPut(postId) { mutableListOf() }
        // Registra el correo real de la cuenta activa para distinguir comentarios propios (isMine)
        val authorEmail = dataStore.getEmail().ifBlank { DemoConfig.EMAIL }
        list.add(
            CommentEntity(
                store.nextCommentId++, postId, dataStore.getFirstname() + " " + dataStore.getSurname(),
                commentRequest.content, authorEmail, true, "28/09/2026"
            )
        )
        val i = store.posts.indexOfFirst { it.id == postId }
        if (i >= 0) store.posts[i] = store.posts[i].copy(countComments = list.size)
        return Result.success(true)
    }

    // Igual que CommentRepositoryImpl: sin comentarios => Failure("No comments found")
    override suspend fun getComments(commentDto: CommentDto): Result<List<CommentEntity>> {
        val list = store.comments[commentDto.post_id].orEmpty()
        if (list.isEmpty()) return Result.failure(Exception("No comments found"))
        val me = dataStore.getEmail()
        return Result.success(list.map { it.copy(isMine = it.email == me) })
    }
}

class FakeCourseRepository @Inject constructor(
    private val store: DemoStore
) : CourseRepository {
    override suspend fun getCourseCatalogList() =
        Result.success(store.courses.map { CourseCatalogEntity(it.id, it.courseCode, it.courseName) })
}

class FakeStudentRepository @Inject constructor(
    private val store: DemoStore
) : StudentRepository {
    override suspend fun getStudentEnrollment() = Result.success(store.enrollments.toList())

    override suspend fun findCourse(classCode: ClassCodeRequest): Result<StudentEnrollment> {
        // DEMO: latencia de red simulada para poder ver la carga y la cancelacion.
        kotlinx.coroutines.delay(800)
        return if (classCode.classCode.equals(DemoConfig.CODE_TO_FIND, ignoreCase = true))
            Result.success(store.enrollment("cat-3", "1703140", "Base de Datos II", "A"))
        else Result.failure(Exception("Curso no encontrado"))
    }

    override suspend fun courseEnroll(courseEnrollRequest: CourseEnrollRequest): Result<CourseEnrollResponse> {
        if (store.enrollments.none { it.course_catalog_id == courseEnrollRequest.courseCatalogId }) {
            store.enrollments.add(store.enrollment("cat-3", "1703140", "Base de Datos II", "A"))
        }
        return Result.success(CourseEnrollResponse("2026-09-28"))
    }

    override suspend fun courseStudent(courseCatalogRequest: CourseCatalogRequest) =
        Result.success(store.students)
}

class FakeContactRepository @Inject constructor(
    private val store: DemoStore
) : ContactRepository {
    override suspend fun getStudentsByCourse(courseCatalogRequest: CourseCatalogRequest) =
        Result.success(store.students)
}

class FakeAnnounceRepository @Inject constructor(
    private val store: DemoStore,
    private val dataStore: DataStoreHelper
) : AnnounceRepository {
    override suspend fun addPostPrivate(postPrivateRequest: PostPrivateRequest): Result<PostPrivateResponse> {
        val course = store.courses.first { it.id == postPrivateRequest.courseCatalogId }
        val receiverName = store.students.firstOrNull { it.student_id == postPrivateRequest.receiverPrivate }
            ?.let { "${it.firstname} ${it.surname}" }
            ?: postPrivateRequest.receiverPrivate
        val newPost = PostEntity(
            id = store.nextPostId++, authorName = dataStore.getFirstname() + " " + dataStore.getSurname(),
            authorType = 1, courseCode = course.courseCode, courseName = course.courseName,
            title = postPrivateRequest.title, content = postPrivateRequest.content,
            allowComments = postPrivateRequest.allowComments, countComments = 0,
            isPrivate = true, date = todayDate(), receiverPrivate = receiverName, priority = postPrivateRequest.priority
        )
        store.posts.add(0, newPost)
        store.emitNewPost(newPost)
        if (DemoConfig.dropNextResponse) {
            DemoConfig.dropNextResponse = false
            return Result.failure(java.io.IOException("Respuesta perdida (simulado): el servidor si guardo el anuncio"))
        }
        return Result.success(PostPrivateResponse("2026-09-28"))
    }

    override suspend fun addPostPublic(postRequest: PostRequest): Result<PostPrivateResponse> =
        Result.success(PostPrivateResponse("2026-09-28"))
}


/**
 * DATOS DE PRUEBA (Proyecto Integrador, Parte 2): 36 anuncios generados + 7 base = 43.
 * Varian curso, visibilidad, prioridad, fecha, titulo y extension del contenido.
 */
private fun generatedPosts(): List<PostEntity> {
    val courses = listOf(
        Triple("1703133", "Introducción al Desarrollo de Nuevas Plataformas", "Dra. Rosa Quispe"),
        Triple("1703121", "Ingeniería de Software", "Dra. Rosa Quispe"),
        Triple("1703140", "Base de Datos II", "Dr. Luis Mamani")
    )
    val titles = listOf(
        "Aviso de laboratorio", "Material de la semana", "Cambio de horario", "Resultados de la práctica",
        "Recordatorio de entrega", "Charla invitada", "Revisión de notas", "Consulta de dudas",
        "Feriado y recuperación de clase", "Formación de grupos", "Rúbrica de evaluación", "Demostración del prototipo"
    )
    val short = listOf(
        "Revisen el aula virtual antes de la próxima sesión.",
        "La entrega se realiza hasta las 23:59 del día indicado.",
        "Traer laptop con el entorno de desarrollo instalado."
    )
    val medium = listOf(
        "Publiqué en el aula virtual el material de apoyo y los ejercicios de la semana. Revisen las diapositivas antes de la clase y traigan sus dudas por escrito.",
        "Las notas de la última práctica ya están disponibles. Quien desee revisar su calificación puede acercarse en el horario de atención con su carné universitario."
    )
    val long = listOf(
        "Se informa que la próxima sesión se desarrollará en modalidad mixta. Los grupos deberán presentar el avance del proyecto con el repositorio actualizado, el informe parcial en PDF y una demostración breve de las funcionalidades implementadas. Cada grupo dispondrá de diez minutos y se evaluará la claridad de la exposición, la calidad del código y el cumplimiento de la rúbrica publicada. Cualquier inconveniente debe comunicarse con anticipación.",
        "Recuerden que la evaluación considerará tanto la implementación como la comprensión individual de cada integrante. Prepárense para responder preguntas sobre las decisiones de diseño, la arquitectura MVVM, el uso de Room para el almacenamiento local y las pruebas realizadas con usuarios ajenos al equipo. Lleven evidencias en capturas de pantalla."
    )
    val students = listOf("Ryan Valdivia", "Anthony Ajra", "Denise Huacani", "Sergio Hancco", "Ernesto Suárez")
    val priorities = listOf("high", "medium", "low")
    return (0 until 36).map { i ->
        val c = courses[i % 3]
        val body = when (i % 4) { 0 -> short[i % 3]; 1 -> medium[i % 2]; 2 -> long[i % 2]; else -> short[(i + 1) % 3] }
        val priv = i % 3 == 1
        val day = 1 + (i * 2) % 28
        val month = 8 + (i / 14)           // agosto - octubre
        PostEntity(
            id = 8 + i, authorName = c.third, authorType = 1, courseCode = c.first, courseName = c.second,
            title = titles[i % titles.size] + if (i >= titles.size) " (${i / titles.size + 1})" else "",
            content = body, allowComments = true, countComments = (i * 3) % 7, isPrivate = priv,
            date = "%02d/%02d/2026".format(day, month),
            receiverPrivate = if (priv) students[i % students.size] else "", priority = priorities[(i / 2) % 3]
        )
    }
}


/** Fecha actual (dd/MM/yyyy) para los anuncios creados en modo demo. */
private fun todayDate(): String =
    java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date())
