package com.example.tictactoexo.online

import com.example.tictactoexo.game.Player

enum class GameMode(val label: String) {
    AI("vs. AI"),
    ONLINE("Online")
}

enum class RoomStatus {
    WAITING,
    PLAYING,
    FINISHED
}

data class OnlineScores(
    val xWins: Int = 0,
    val draws: Int = 0,
    val oWins: Int = 0
)

data class OnlineRoom(
    val code: String = "",
    val board: List<Player?> = List(9) { null },
    val currentTurn: Player = Player.X,
    val hostId: String = "",
    val guestId: String = "",
    val hostConnected: Boolean = true,
    val guestConnected: Boolean = false,
    val status: RoomStatus = RoomStatus.WAITING,
    val winner: Player? = null,
    val isDraw: Boolean = false,
    val scores: OnlineScores = OnlineScores(),
    val roundNumber: Int = 1,
    val lastMoveIndex: Int? = null,
    val rematchHost: Boolean = false,
    val rematchGuest: Boolean = false,
    val isQuickMatch: Boolean = false,
    val updatedAt: Long = 0L
) {
    fun symbolFor(playerId: String): Player? = when (playerId) {
        hostId -> Player.X
        guestId -> Player.O
        else -> null
    }

    fun isHost(playerId: String): Boolean = playerId.isNotEmpty() && playerId == hostId

    fun opponentConnected(localPlayerId: String): Boolean =
        if (isHost(localPlayerId)) guestConnected else hostConnected

    fun localRequestedRematch(localPlayerId: String): Boolean =
        if (isHost(localPlayerId)) rematchHost else rematchGuest

    fun opponentRequestedRematch(localPlayerId: String): Boolean =
        if (isHost(localPlayerId)) rematchGuest else rematchHost
}

sealed interface OnlinePhase {
    data object Lobby : OnlinePhase
    data object Connecting : OnlinePhase
    data class Searching(val roomCode: String) : OnlinePhase
    data class Waiting(val roomCode: String) : OnlinePhase
    data class Active(val room: OnlineRoom) : OnlinePhase
}

data class OnlineUiState(
    val phase: OnlinePhase = OnlinePhase.Lobby,
    val joinCodeInput: String = "",
    val localPlayerId: String = "",
    val isFirebaseConfigured: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
)
