package com.example.tictactoexo.game

enum class Player(val label: String) {
    X("X"),
    O("O");

    fun opponent(): Player = if (this == X) O else X
}

enum class Difficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

data class WinLine(
    val indices: List<Int>,
    val winner: Player
)

sealed interface GameStatus {
    data object PlayerTurn : GameStatus
    data object AiTurn : GameStatus
    data class Win(val winLine: WinLine) : GameStatus
    data object Draw : GameStatus
}

data class Scoreboard(
    val playerWins: Int = 0,
    val draws: Int = 0,
    val aiWins: Int = 0
)

data class GameUiState(
    val board: List<Player?> = List(9) { null },
    val playerSymbol: Player = Player.X,
    val currentTurn: Player = Player.X,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val status: GameStatus = GameStatus.PlayerTurn,
    val scoreboard: Scoreboard = Scoreboard(),
    val soundEnabled: Boolean = true,
    val roundNumber: Int = 1,
    val lastMoveIndex: Int? = null
) {
    val aiSymbol: Player get() = playerSymbol.opponent()
    val isGameOver: Boolean get() = status is GameStatus.Win || status is GameStatus.Draw
    val winningIndices: Set<Int> get() = (status as? GameStatus.Win)?.winLine?.indices?.toSet() ?: emptySet()
}

sealed interface GameEvent {
    data object PlayerMove : GameEvent
    data object AiMove : GameEvent
    data object PlayerWon : GameEvent
    data object AiWon : GameEvent
    data object Draw : GameEvent
}
