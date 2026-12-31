package com.example.tictactoexo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tictactoexo.feedback.SoundEffectsPlayer
import com.example.tictactoexo.game.GameEvent
import com.example.tictactoexo.game.GameViewModel
import com.example.tictactoexo.ui.GameScreen
import com.example.tictactoexo.ui.theme.GameColors
import com.example.tictactoexo.ui.theme.TicTacToeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = GameColors.Background.toArgb(),
                darkScrim = GameColors.Background.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = GameColors.Background.toArgb(),
                darkScrim = GameColors.Background.toArgb()
            )
        )

        setContent {
            TicTacToeTheme {
                val viewModel: GameViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()
                val haptics = LocalHapticFeedback.current
                val soundPlayer = remember { SoundEffectsPlayer() }

                DisposableEffect(Unit) {
                    onDispose { soundPlayer.release() }
                }

                LaunchedEffect(viewModel) {
                    viewModel.events.collect { event ->
                        val soundOn = viewModel.uiState.value.soundEnabled
                        when (event) {
                            GameEvent.PlayerMove -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (soundOn) soundPlayer.playPlayerTap()
                            }
                            GameEvent.AiMove -> {
                                if (soundOn) soundPlayer.playAiTap()
                            }
                            GameEvent.PlayerWon -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (soundOn) soundPlayer.playWin()
                            }
                            GameEvent.AiWon -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (soundOn) soundPlayer.playLose()
                            }
                            GameEvent.Draw -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (soundOn) soundPlayer.playDraw()
                            }
                        }
                    }
                }

                GameScreen(
                    state = uiState,
                    onCellClick = viewModel::onCellTap,
                    onNewRound = viewModel::startNewRound,
                    onSelectDifficulty = viewModel::selectDifficulty,
                    onSelectSymbol = viewModel::selectPlayerSymbol,
                    onToggleSound = viewModel::toggleSound,
                    onResetScores = viewModel::resetScores
                )
            }
        }
    }
}
