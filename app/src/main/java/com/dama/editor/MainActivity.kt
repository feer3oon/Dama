package com.dama.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.dama.editor.data.ProjectStore
import com.dama.editor.ui.DamaSplash
import com.dama.editor.ui.EditorScreen
import com.dama.editor.ui.HomeScreen
import com.dama.editor.ui.theme.VideoEditorTheme

sealed interface Route {
    data object Home : Route
    data class Editor(val projectId: String) : Route
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VideoEditorTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val store = remember { ProjectStore(context) }
    var route by remember { mutableStateOf<Route>(Route.Home) }
    var showSplash by remember { mutableStateOf(true) }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(480),
        label = "splash"
    ) { splash ->
        if (splash) {
            DamaSplash(onFinished = { showSplash = false })
        } else {
            when (val current = route) {
                is Route.Home -> HomeScreen(
                    store = store,
                    onOpenProject = { route = Route.Editor(it) }
                )

                is Route.Editor -> EditorScreen(
                    projectId = current.projectId,
                    store = store,
                    onBack = { route = Route.Home }
                )
            }
        }
    }
}
