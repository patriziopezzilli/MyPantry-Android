package com.patriziopezzilli.mypantry

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.patriziopezzilli.mypantry.ui.screens.MainAppScreen
import com.patriziopezzilli.mypantry.ui.theme.MyPantryTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app by lazy { application as MyPantryApplication }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        app.dependencies.router.handleIntent(intent)

        setContent {
            MyPantryTheme {
                MainAppScreen(
                    dependencies = app.dependencies,
                    findActivity = { this }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        app.dependencies.router.handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            app.dependencies.onForeground()
        }
    }
}
