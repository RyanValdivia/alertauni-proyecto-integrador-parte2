package com.erns.alertauni.screen.login

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erns.alertauni.R
import com.erns.alertauni.data.demo.DemoAccount
import com.erns.alertauni.data.demo.DemoConfig
import com.erns.alertauni.data.demo.TestAccountsCatalog
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.screen.login.LoginViewModel.AuthState
import com.erns.alertauni.screen.utils.AssetImageLoader
import com.erns.alertauni.ui.theme.MyBackgroundColor
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor


@Composable
fun LoginScreen(
    onIncompleteProfile: () -> Unit,
    onLoginSuccess: (String) -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val rememberMe by viewModel.rememberMe.collectAsStateWithLifecycle()


    val btnAutenticar: () -> Unit = {
        viewModel.startSessionWithGoogle(context)
    }

    LaunchedEffect(authState) {
        if (authState == AuthState.Authenticated) {
            val userType = DataStoreHelper(context).getUserType()
            if (userType.isNullOrEmpty()) {
                Toast.makeText(context, "No se encontro el tipo de usuario", Toast.LENGTH_SHORT)
                    .show()
            } else {
                onLoginSuccess(userType)
            }
        } else if (authState == AuthState.IncompleteProfile) {
            onIncompleteProfile()
        }
    }

    LoginLayout(
        rememberMe = rememberMe,
        onRememberMeChange = { viewModel.setRememberMe(it) },
        onSelectDemoAccount = { viewModel.startDemoAccount(it) },
        onPasswordLogin = { e, p -> viewModel.startPasswordSession(e, p) },
        btnAutenticar = btnAutenticar
    )

}

@Composable
fun LoginLayout(
    rememberMe: Boolean,
    onRememberMeChange: (Boolean) -> Unit,
    onSelectDemoAccount: (DemoAccount) -> Unit,
    onPasswordLogin: (String, String) -> Unit,
    btnAutenticar: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MyBackgroundColor)
            .statusBarsPadding()
    ) {
        // Si el contenido cabe, se centra verticalmente; si no, la columna permite scroll.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp)
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_alerta_uni),
                    contentDescription = "Logotipo de AlertaUNI",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(112.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = Color.Black.copy(alpha = 0.12f),
                            spotColor = Color.Black.copy(alpha = 0.16f)
                        )
                        .clip(RoundedCornerShape(26.dp))
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Bienvenido a AlertaUNI",
                    color = MyForegroundColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Anuncios, cursos y alertas de tu universidad.",
                    color = MyMutedForegroundColor,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                GoogleSignInButton(onClick = btnAutenticar)

                Spacer(modifier = Modifier.height(16.dp))

                RememberAccountCard(
                    checked = rememberMe,
                    onCheckedChange = onRememberMeChange
                )

                if (DemoConfig.ENABLED) {
                    Spacer(modifier = Modifier.height(32.dp))

                    SectionLabel(text = "CUENTAS DE PRUEBA")

                    Spacer(modifier = Modifier.height(10.dp))

                    DemoAccountsCard(
                        accounts = TestAccountsCatalog.mandatoryAccounts,
                        onSelect = onSelectDemoAccount
                    )
                }

                if (com.erns.alertauni.BuildConfig.DEBUG && com.erns.alertauni.BuildConfig.SUPABASE_URL.isNotBlank()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    DebugPasswordLogin(onPasswordLogin)
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "AlertaUNI · Universidad Nacional de San Agustín",
                    color = MyMutedForegroundColor.copy(alpha = 0.75f),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun GoogleSignInButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MyPrimaryColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(Color.White, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = AssetImageLoader(LocalContext.current).loadPainter("google_signin_bg.png"),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Continuar con Google",
                color = Color.White,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun RememberAccountCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = MySurfaceColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MyBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recordar cuenta",
                    color = MyForegroundColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Mantén tu sesión iniciada en este dispositivo",
                    color = MyMutedForegroundColor,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MyPrimaryColor,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = MyBorderColor,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MyMutedForegroundColor,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp)
    )
}

@Composable
private fun DemoAccountsCard(
    accounts: List<DemoAccount>,
    onSelect: (DemoAccount) -> Unit
) {
    Surface(
        color = MySurfaceColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MyBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            accounts.forEachIndexed { index, account ->
                DemoAccountRow(
                    account = account,
                    onClick = { onSelect(account) }
                )
                if (index != accounts.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp),
                        thickness = 1.dp,
                        color = MyBorderColor
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoAccountRow(
    account: DemoAccount,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MyPrimaryColor.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MyPrimaryColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${account.firstname} ${account.surname}",
                color = MyForegroundColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${roleLabel(account)} · ${account.email}",
                color = MyMutedForegroundColor,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MyMutedForegroundColor.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Las cuentas extra traen el nombre dentro del label ("Estudiante · Ryan Valdivia").
 * Aquí lo limpiamos para no repetir el nombre que ya se muestra como título.
 */
private fun roleLabel(account: DemoAccount): String =
    account.label
        .replace(account.firstname, "")
        .replace(account.surname, "")
        .trim()
        .trim('·', '-', ',', '.', ' ')
        .ifBlank { "Cuenta de prueba" }


/** Solo builds debug: acceso con correo y contraseña de Supabase Auth (no existe en release). */
@Composable
private fun DebugPasswordLogin(onLogin: (String, String) -> Unit) {
    var email by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var password by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(text = "ACCESO DE PRUEBAS (SOLO DEBUG)")
        androidx.compose.material3.OutlinedTextField(
            value = email, onValueChange = { email = it }, label = { Text("Correo") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("debug_email")
        )
        androidx.compose.material3.OutlinedTextField(
            value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("debug_password")
        )
        androidx.compose.material3.Button(
            onClick = { onLogin(email, password) }, enabled = email.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("debug_login")
        ) { Text("Entrar con correo") }
    }
}
