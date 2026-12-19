package com.example.radioplayer.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.radioplayer.ui.screens.LoadingScreen
import com.example.radioplayer.ui.screens.MainMenuScreen
import com.example.radioplayer.ui.screens.PlayerScreen
import com.example.radioplayer.ui.theme.RadioPlayerTheme
import com.example.radioplayer.viewmodel.RadioViewModel

private enum class AppScreen { LOADING, MENU, PLAYER }

class MainActivity : ComponentActivity() {

    private val viewModel: RadioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel.initController(this)

        setContent {
            RadioPlayerTheme(darkTheme = true, dynamicColor = false) {
                val isAppLoading by viewModel.isAppLoading.collectAsState()
                val showMainMenu by viewModel.showMainMenu.collectAsState()

                val targetScreen = when {
                    isAppLoading -> AppScreen.LOADING
                    showMainMenu -> AppScreen.MENU
                    else -> AppScreen.PLAYER
                }

                AnimatedContent(
                    targetState = targetScreen,
                    transitionSpec = {
                        fadeIn(tween(300)) togetherWith fadeOut(tween(220))
                    },
                    label = "ScreenTransition"
                ) { screen ->
                    when (screen) {
                        AppScreen.LOADING -> LoadingScreen()
                        AppScreen.MENU -> MainMenuScreen(viewModel)
                        AppScreen.PLAYER -> PlayerScreen(viewModel)
                    }
                }
            }
        }
    }
}
