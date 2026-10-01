package com.unsa.idnp.incorporacion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.unsa.idnp.incorporacion.navigation.AppNavigation
import com.unsa.idnp.incorporacion.ui.theme.IncorporacionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IncorporacionTheme { AppNavigation() } }
    }
}
