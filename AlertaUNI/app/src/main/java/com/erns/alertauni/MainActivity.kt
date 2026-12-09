package com.erns.alertauni

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.navigation.MainAppNavigation
import com.erns.alertauni.services.AnnouncementNotificationHelper
import com.erns.alertauni.ui.theme.AlertaUNITheme
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.flow.MutableStateFlow


@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Estado observable con el postId recibido al tocar una notificación push (app abierta o cerrada)
    private val pendingNotificationPostId = MutableStateFlow<Int?>(null)

    // Android 13+: sin este permiso las notificaciones no se muestran.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Crea el canal de notificaciones de anuncios al iniciar la app
        AnnouncementNotificationHelper.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Lee el postId si la app se abrió desde una notificación con la app cerrada
        handleNotificationIntent(intent)

        enableEdgeToEdge()
        com.erns.alertauni.data.demo.DemoConfig.dropNextResponse = intent.getBooleanExtra("drop_response", false)
        com.erns.alertauni.screen.proposal.ProposalConfig.variant = intent.getStringExtra("alt") ?: "B"
        com.erns.alertauni.screen.proposal.ProposalConfig.apply {
            p2 = intent.getStringExtra("p2") ?: "B"
            p2Query = intent.getStringExtra("q") ?: ""
            p2Course = intent.getStringExtra("course") ?: ""
            p2Vis = intent.getStringExtra("vis") ?: "all"
            p2Detail = intent.getIntExtra("detail", 0)
            p2Adv = intent.getIntExtra("adv", 0)
            p2Sort = intent.getStringExtra("sort") ?: "recent"
            p2Search = intent.getBooleanExtra("search", false)
        }

        setContent {
            val pendingPostId by pendingNotificationPostId.collectAsState()
            AlertaUNITheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(top = 24.dp)
                ) { _ ->
                    // Única instancia de MainAppNavigation conectada al deep link de notificaciones
                    MainAppNavigation(
                        pendingPostId = pendingPostId,
                        onPendingPostConsumed = { pendingNotificationPostId.value = null }
                    )
                }
            }
        }
    }

    // Se ejecuta cuando el usuario toca una notificación estando MainActivity ya abierta (singleTop)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    // Extrae el postId tanto del PendingIntent propio como de extras directos de FCM en segundo plano
    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val fromOwnExtra = intent.getIntExtra(AnnouncementNotificationHelper.EXTRA_POST_ID, -1)
            .takeIf { it > 0 }
        val fromFcmData = (intent.getStringExtra("postId") ?: intent.getStringExtra("post_id"))
            ?.toIntOrNull()?.takeIf { it > 0 }
        val postId = fromOwnExtra ?: fromFcmData ?: return
        pendingNotificationPostId.value = postId
        // Limpia los extras del Intent para evitar reabrir el anuncio tras rotar pantalla
        intent.removeExtra(AnnouncementNotificationHelper.EXTRA_POST_ID)
        intent.removeExtra("postId")
        intent.removeExtra("post_id")
    }

    private suspend fun test() {
        // 1. Inicializar el cliente
        var supabaseKey = "supabase_key"
        var supabaseUrl = "https://myurl.supabase.co"
        val supabase = createSupabaseClient(supabaseUrl, supabaseKey) {
            httpEngine = io.ktor.client.engine.okhttp.OkHttp.create()
            install(Postgrest)
            install(Realtime)
            install(Auth)
        }

        val channel = supabase.realtime.channel("chat-channel")

        val updates = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "course"
        }
        channel.subscribe()
        updates.collect { update ->
            val mess = update.decodeRecord<PostRequest>()
            Log.d("Supabase", "Registro actualizado: $mess")

        }
    }

}