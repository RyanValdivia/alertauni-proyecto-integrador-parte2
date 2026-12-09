package com.erns.alertauni.screen.login

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.BuildConfig
import com.erns.alertauni.data.model.FCMTokenMessage
import com.erns.alertauni.data.model.GoogleAccountRequest
import com.erns.alertauni.data.repository.AuthRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.work.BackgroundWork
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import com.google.firebase.messaging.FirebaseMessaging
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val application: Application,
    private val authRepository: AuthRepository,
    private val dataStoreHelper: DataStoreHelper
) : AndroidViewModel(application) {
    private val TAG = "LoginViewModel"

    sealed class AuthState {
        object Loading : AuthState()
        object Unauthenticated : AuthState()
        object IncompleteProfile : AuthState() // Necesita elegir Rol
        object CompleteProfile : AuthState() // Necesita elegir Rol
        object Authenticated : AuthState()     // Flujo completo
    }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState
    private val _googleAccountRequest = MutableStateFlow<GoogleAccountRequest?>(null)
    val googleAccountRequest: StateFlow<GoogleAccountRequest?> = _googleAccountRequest.asStateFlow()
    private val _rememberMe = MutableStateFlow(false)
    val rememberMe: StateFlow<Boolean> = _rememberMe.asStateFlow()
    // Correo de la cuenta activa mostrado en la barra de sesión para facilitar pruebas
    private val _activeEmail = MutableStateFlow("")
    val activeEmail: StateFlow<String> = _activeEmail.asStateFlow()

    val userTypeMenu = mapOf(
        "PROFESSOR" to "Docente",
        "STUDENT" to "Estudiante"
    )

    init {
        viewModelScope.launch {
            dataStoreHelper.clearUserType()
        }
    }

    // Inicia sesión demo con la cuenta obligatoria correspondiente al rol (Docente o Estudiante)
    fun startDemoSession(userType: String) {
        startDemoAccount(com.erns.alertauni.data.demo.TestAccountsCatalog.defaultForRole(userType))
    }

    // Inicia sesión demo con una cuenta específica guardando sus credenciales en Dispatchers.IO
    fun startDemoAccount(account: com.erns.alertauni.data.demo.DemoAccount) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                dataStoreHelper.saveEmail(account.email)
                dataStoreHelper.setFirstname(account.firstname)
                dataStoreHelper.setSurname(account.surname)
                dataStoreHelper.setUserType(account.userType)
            }
            _activeEmail.value = account.email
            updateFCMToken()
            _authState.value = AuthState.Authenticated
        }
    }

    // Cierra la sesión actual limpiando DataStore en Dispatchers.IO y reiniciando el estado de login
    fun logout() {
        _authState.value = AuthState.Unauthenticated
        _activeEmail.value = ""
        viewModelScope.launch(Dispatchers.IO) {
            dataStoreHelper.clearUserType()
            dataStoreHelper.clearEmail()
            dataStoreHelper.clearUserUid()
            dataStoreHelper.clearSessionToken()
        }
    }

    fun startSessionWithGoogle(context: Context) {
        Log.d(TAG, "Iniciando sesión con Google...")
        val credentialManager = CredentialManager.create(context)

        // 1. Configurar las opciones de Google ID
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false) // <-- ¡Cámbialo a FALSE para que no falle en el emulador!
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false) // Evita que parpadee seleccionando una cuenta automáticamente si hay varias
            .build()

        // 2. Crear la solicitud general
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        // 3. Ejecutar la solicitud dentro de una corrutina
        viewModelScope.launch {
            try {
                val result = credentialManager.getCredential(
                    context = context,
                    request = request
                )

                // 4. Extraer la credencial de Google
                val googleIdTokenCredential =
                    GoogleIdTokenCredential.createFrom(result.credential.data)

                val googleIdToken = googleIdTokenCredential.idToken
                val firstname = googleIdTokenCredential.givenName ?: ""
                val surname = googleIdTokenCredential.familyName ?: ""
                Log.d(TAG, googleIdToken)
                Log.d(TAG, googleIdTokenCredential.familyName.toString())
                Log.d(TAG, googleIdTokenCredential.givenName.toString())
                Log.d(TAG, googleIdTokenCredential.id)

                authRepository.signInSupaWithGoogle(googleIdToken).onSuccess {
                    val email = it.email ?: ""
                    dataStoreHelper.saveEmail(email)
                    _activeEmail.value = email
                    dataStoreHelper.setFirstname(firstname)
                    dataStoreHelper.setSurname(surname)
                    authRepository.checkProfile().onSuccess { profile ->
                        Log.d(TAG, "Success check profile user_email: ${profile.user_email}")
                        Log.d(TAG, "Success check profile user_type: ${profile.user_type}")

                        dataStoreHelper.setUserType(profile.user_type)
                        _authState.value = AuthState.Authenticated
                        updateFCMToken()

                    }.onFailure {
                        Log.e(TAG, "Fail check profile: ${it.message}")
                        _authState.value = AuthState.IncompleteProfile
                    }

                }.onFailure { e ->
                    Log.e(TAG, "Error signing in with Google $e")
                    _authState.value = AuthState.Unauthenticated
                }

            } catch (e: NoCredentialException) {
                Log.e(TAG, "No credential found", e)
                _authState.value = AuthState.Unauthenticated
            } catch (e: GetCredentialException) {
                e.printStackTrace()
            }
        }
    }

    fun getUserInfo() {
        viewModelScope.launch {
            val googleAccountRequest = GoogleAccountRequest(
                email = dataStoreHelper.getEmail(),
                firstname = dataStoreHelper.getFirstname(),
                surname = dataStoreHelper.getSurname(),
                user_type = dataStoreHelper.getUserType()
            )
            _googleAccountRequest.value = googleAccountRequest
        }

    }

    fun updateUserProfile(googleAccountRequest: GoogleAccountRequest) {
        viewModelScope.launch {
            authRepository.updateProfile(googleAccountRequest).onSuccess {
                Log.d(TAG, "Se actualizo correctamente ${it}")
                _authState.value = AuthState.CompleteProfile
            }.onFailure {
                Log.d(TAG, "Fallo actualizando el perfil ${it}")
                _authState.value = AuthState.IncompleteProfile
            }
        }
    }

    private fun checkSession2() {
        viewModelScope.launch {
            val remember = dataStoreHelper.getRememberMe()
            _rememberMe.value = remember
        }
    }

    fun setRememberMe(value: Boolean) {
        _rememberMe.value = value
        viewModelScope.launch(Dispatchers.IO) {
            dataStoreHelper.saveRememberMe(value)
        }
    }


    /** Registra el token FCM del dispositivo en el backend (perfil del usuario). */
    private fun updateFCMToken() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val fcmToken = FirebaseMessaging.getInstance().token.await()
                dataStoreHelper.saveFCMToken(fcmToken)
                // El registro en el backend lo hace WorkManager (reintento garantizado).
                BackgroundWork.registerFcmToken(application, fcmToken)
            } catch (e: Exception) {
                Log.e("FCMTokenUpdate", "Error obteniendo token FCM: ${e.message}")
                // Sin token aun: el Worker lo leera de DataStore cuando exista.
                BackgroundWork.registerFcmToken(application)
            }
        }
    }

}
