package com.example.tictactoexo.game

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private var aiJob: Job? = null

    init {
        if (_uiState.value.currentTurn != _uiState.value.playerSymbol) {
            scheduleAiMove()
        }
    }

    fun onCellTap(index: Int) {
        val state = _uiState.value
        if (index !in 0..8) return
        if (state.status !is GameStatus.PlayerTurn) return
        if (state.board[index] != null) return

        val nextBoard = state.board.toMutableList().apply {
            this[index] = state.playerSymbol
        }
        val nextTurn = state.playerSymbol.opponent()
        val nextStatus = GameEngine.evaluateStatus(nextBoard, nextTurn, state.playerSymbol)
        val updatedScore = updateScoreForStatus(state.scoreboard, nextStatus, state.playerSymbol)

        _uiState.value = state.copy(
            board = nextBoard,
            currentTurn = nextTurn,
            status = nextStatus,
            scoreboard = updatedScore,
            lastMoveIndex = index
        )

        if (updatedScore != state.scoreboard) {
            persistScoreboard(updatedScore)
        }

        when (nextStatus) {
            is GameStatus.Win -> _events.tryEmit(GameEvent.PlayerWon)
            is GameStatus.Draw -> _events.tryEmit(GameEvent.Draw)
            is GameStatus.AiTurn -> {
                _events.tryEmit(GameEvent.PlayerMove)
                scheduleAiMove()
            }
            is GameStatus.PlayerTurn -> _events.tryEmit(GameEvent.PlayerMove)
        }
    }

    fun startNewRound() {
        aiJob?.cancel()
        val state = _uiState.value
        val firstTurn = Player.X
        val status = GameEngine.evaluateStatus(
            board = List(9) { null },
            currentTurn = firstTurn,
            playerSymbol = state.playerSymbol
        )
        _uiState.value = state.copy(
            board = List(9) { null },
            currentTurn = firstTurn,
            status = status,
            roundNumber = state.roundNumber + 1,
            lastMoveIndex = null
        )
        if (status is GameStatus.AiTurn) {
            scheduleAiMove()
        }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        if (_uiState.value.difficulty == difficulty) return
        prefs.edit().putString(KEY_DIFFICULTY, difficulty.name).apply()
        _uiState.update { it.copy(difficulty = difficulty) }
        startNewRound()
    }

    fun selectPlayerSymbol(symbol: Player) {
        if (_uiState.value.playerSymbol == symbol) return
        prefs.edit().putString(KEY_PLAYER_SYMBOL, symbol.name).apply()
        _uiState.update { it.copy(playerSymbol = symbol) }
        startNewRound()
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, next).apply()
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun resetScores() {
        val empty = Scoreboard()
        persistScoreboard(empty)
        _uiState.update { it.copy(scoreboard = empty) }
        startNewRound()
    }

    private fun scheduleAiMove() {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            delay(AI_THINK_DELAY_MS)
            val state = _uiState.value
            if (state.status !is GameStatus.AiTurn) return@launch

            val moveIndex = GameEngine.chooseAiMove(
                board = state.board,
                aiSymbol = state.aiSymbol,
                difficulty = state.difficulty
            )
            val nextBoard = state.board.toMutableList().apply {
                this[moveIndex] = state.aiSymbol
            }
            val nextTurn = state.playerSymbol
            val nextStatus = GameEngine.evaluateStatus(nextBoard, nextTurn, state.playerSymbol)
            val updatedScore = updateScoreForStatus(state.scoreboard, nextStatus, state.playerSymbol)

            _uiState.value = state.copy(
                board = nextBoard,
                currentTurn = nextTurn,
                status = nextStatus,
                scoreboard = updatedScore,
                lastMoveIndex = moveIndex
            )

            if (updatedScore != state.scoreboard) {
                persistScoreboard(updatedScore)
            }

            when (nextStatus) {
                is GameStatus.Win -> _events.tryEmit(GameEvent.AiWon)
                is GameStatus.Draw -> _events.tryEmit(GameEvent.Draw)
                else -> _events.tryEmit(GameEvent.AiMove)
            }
        }
    }

    private fun updateScoreForStatus(
        scoreboard: Scoreboard,
        status: GameStatus,
        playerSymbol: Player
    ): Scoreboard = when (status) {
        is GameStatus.Win -> {
            if (status.winLine.winner == playerSymbol) {
                scoreboard.copy(playerWins = scoreboard.playerWins + 1)
            } else {
                scoreboard.copy(aiWins = scoreboard.aiWins + 1)
            }
        }
        is GameStatus.Draw -> scoreboard.copy(draws = scoreboard.draws + 1)
        else -> scoreboard
    }

    private fun loadInitialState(): GameUiState {
        val playerSymbol = prefs.getString(KEY_PLAYER_SYMBOL, Player.X.name)
            ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
            ?: Player.X
        val difficulty = prefs.getString(KEY_DIFFICULTY, Difficulty.MEDIUM.name)
            ?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
            ?: Difficulty.MEDIUM
        val soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        val scoreboard = Scoreboard(
            playerWins = prefs.getInt(KEY_PLAYER_WINS, 0),
            draws = prefs.getInt(KEY_DRAWS, 0),
            aiWins = prefs.getInt(KEY_AI_WINS, 0)
        )
        val firstTurn = Player.X
        val status = GameEngine.evaluateStatus(
            board = List(9) { null },
            currentTurn = firstTurn,
            playerSymbol = playerSymbol
        )
        return GameUiState(
            playerSymbol = playerSymbol,
            currentTurn = firstTurn,
            difficulty = difficulty,
            status = status,
            scoreboard = scoreboard,
            soundEnabled = soundEnabled
        )
    }

    private fun persistScoreboard(scoreboard: Scoreboard) {
        prefs.edit()
            .putInt(KEY_PLAYER_WINS, scoreboard.playerWins)
            .putInt(KEY_DRAWS, scoreboard.draws)
            .putInt(KEY_AI_WINS, scoreboard.aiWins)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "tic_tac_toe_xo_prefs"
        private const val KEY_PLAYER_SYMBOL = "player_symbol"
        private const val KEY_DIFFICULTY = "difficulty"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_PLAYER_WINS = "player_wins"
        private const val KEY_DRAWS = "draws"
        private const val KEY_AI_WINS = "ai_wins"
        private const val AI_THINK_DELAY_MS = 420L
    }
}
