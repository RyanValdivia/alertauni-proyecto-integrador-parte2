package com.erns.alertauni.screen.login

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erns.alertauni.data.demo.DemoAccount
import com.erns.alertauni.data.demo.DemoConfig
import com.erns.alertauni.data.demo.TestAccountsCatalog
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.screen.login.LoginViewModel.AuthState
import com.erns.alertauni.screen.utils.AssetImageLoader
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor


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
        btnAutenticar = btnAutenticar
    )

}

@Composable
fun LoginLayout(
    rememberMe: Boolean,
    onRememberMeChange: (Boolean) -> Unit,
    onSelectDemoAccount: (DemoAccount) -> Unit,
    btnAutenticar: () -> Unit
) {
    // Controla si se muestran las cuentas adicionales aparte de las dos obligatorias
    var showExtraAccounts by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Row(
            modifier = Modifier
                .height(56.dp)
                .padding(horizontal = 26.dp)
                .border(width = 1.dp, color = Color(0xFF5E86EC), shape = RoundedCornerShape(0.dp))
                .clickable(onClick = { btnAutenticar() }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = AssetImageLoader(LocalContext.current).loadPainter("google_signin_bg.png"),
                contentDescription = "",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(56.dp)
                    .padding(8.dp),
                alignment = Alignment.CenterStart
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF5E86EC)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Autenticación con Google",
                    fontSize = 20.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(start = 8.dp)
                )
            }

        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = rememberMe,
                onCheckedChange = onRememberMeChange
            )
            Text("Recordar cuenta", modifier = Modifier.padding(start = 2.dp))
        }

        // Accesos rápidos con cuentas de prueba obligatorias y adicionales en modo demo
        if (DemoConfig.ENABLED) {
            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Cuentas de prueba obligatorias",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MyPrimaryColor
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestAccountsCatalog.mandatoryAccounts.forEach { account ->
                    Button(
                        onClick = { onSelectDemoAccount(account) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${account.label} (${account.firstname} ${account.surname})",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = account.email,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { showExtraAccounts = !showExtraAccounts }) {
                Text(
                    text = if (showExtraAccounts) "Ocultar otras cuentas de prueba" else "Ver otras cuentas de prueba (${TestAccountsCatalog.additionalAccounts.size})",
                    color = MyMutedForegroundColor,
                    fontSize = 13.sp
                )
            }

            if (showExtraAccounts) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TestAccountsCatalog.additionalAccounts.forEach { account ->
                        OutlinedButton(
                            onClick = { onSelectDemoAccount(account) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${account.label} · ${account.email}",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

    }
}
