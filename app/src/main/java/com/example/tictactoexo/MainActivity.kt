package com.example.tictactoexo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tictactoexo.feedback.SoundEffectsPlayer
import com.example.tictactoexo.game.GameEvent
import com.example.tictactoexo.game.GameViewModel
import com.example.tictactoexo.online.GameMode
import com.example.tictactoexo.online.OnlineGameViewModel
import com.example.tictactoexo.ui.GameScreen
import com.example.tictactoexo.ui.ModeSelector
import com.example.tictactoexo.ui.OnlineScreen
import com.example.tictactoexo.ui.TopBar
import com.example.tictactoexo.ui.theme.GameColors
import com.example.tictactoexo.ui.theme.TicTacToeTheme
import kotlinx.coroutines.flow.merge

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
                val aiViewModel: GameViewModel = viewModel()
                val onlineViewModel: OnlineGameViewModel = viewModel()
                val aiState by aiViewModel.uiState.collectAsState()
                val onlineState by onlineViewModel.uiState.collectAsState()
                var selectedMode by rememberSaveable { mutableStateOf(GameMode.AI) }

                val haptics = LocalHapticFeedback.current
                val soundPlayer = remember { SoundEffectsPlayer() }

                DisposableEffect(Unit) {
                    onDispose { soundPlayer.release() }
                }

                LaunchedEffect(aiViewModel, onlineViewModel) {
                    merge(aiViewModel.events, onlineViewModel.events).collect { event ->
                        val soundOn = aiViewModel.uiState.value.soundEnabled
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GameColors.Background)
                        .safeDrawingPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 460.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TopBar(
                            soundEnabled = aiState.soundEnabled,
                            showResetButton = selectedMode == GameMode.AI,
                            onToggleSound = aiViewModel::toggleSound,
                            onResetScores = aiViewModel::resetScores
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        ModeSelector(
                            selected = selectedMode,
                            onSelect = { selectedMode = it }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        when (selectedMode) {
                            GameMode.AI -> GameScreen(
                                state = aiState,
                                onCellClick = aiViewModel::onCellTap,
                                onNewRound = aiViewModel::startNewRound,
                                onSelectDifficulty = aiViewModel::selectDifficulty,
                                onSelectSymbol = aiViewModel::selectPlayerSymbol
                            )
                            GameMode.ONLINE -> OnlineScreen(
                                state = onlineState,
                                onJoinCodeChanged = onlineViewModel::onJoinCodeChanged,
                                onFindRandomMatch = onlineViewModel::findRandomMatch,
                                onCreateRoom = onlineViewModel::createRoom,
                                onJoinRoom = onlineViewModel::joinRoom,
                                onCellClick = onlineViewModel::onCellTap,
                                onRequestRematch = onlineViewModel::requestRematch,
                                onLeaveRoom = onlineViewModel::leaveRoom
                            )
                        }
                    }
                }
            }
        }
    }
}
