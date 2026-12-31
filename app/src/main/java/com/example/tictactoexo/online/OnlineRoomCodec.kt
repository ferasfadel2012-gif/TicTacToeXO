package com.example.tictactoexo.online

import com.example.tictactoexo.game.GameEngine
import com.example.tictactoexo.game.GameStatus
import com.example.tictactoexo.game.Player
import kotlin.random.Random

object RoomCodeGenerator {
    // Excludes visually ambiguous characters (0, O, 1, I)
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 5

    fun generate(random: Random = Random.Default): String =
        buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }

    fun normalize(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(CODE_LENGTH)

    fun isValid(code: String): Boolean =
        code.length == CODE_LENGTH && code.all { it in ALPHABET }
}

object OnlineRoomCodec {

    fun encodeBoard(board: List<Player?>): List<String> =
        board.map { it?.name ?: "" }

    fun decodeBoard(raw: List<*>?): List<Player?> {
        if (raw == null) return List(9) { null }
        return List(9) { index ->
            when (raw.getOrNull(index) as? String) {
                "X" -> Player.X
                "O" -> Player.O
                else -> null
            }
        }
    }

    fun toMap(room: OnlineRoom): Map<String, Any?> = mapOf(
        "code" to room.code,
        "board" to encodeBoard(room.board),
        "currentTurn" to room.currentTurn.name,
        "hostId" to room.hostId,
        "guestId" to room.guestId,
        "hostConnected" to room.hostConnected,
        "guestConnected" to room.guestConnected,
        "status" to room.status.name,
        "winner" to (room.winner?.name ?: ""),
        "isDraw" to room.isDraw,
        "scores" to mapOf(
            "xWins" to room.scores.xWins,
            "draws" to room.scores.draws,
            "oWins" to room.scores.oWins
        ),
        "roundNumber" to room.roundNumber,
        "lastMoveIndex" to (room.lastMoveIndex ?: -1),
        "rematchHost" to room.rematchHost,
        "rematchGuest" to room.rematchGuest,
        "isQuickMatch" to room.isQuickMatch,
        "updatedAt" to room.updatedAt
    )

    fun fromMap(code: String, raw: Map<*, *>): OnlineRoom {
        val boardList = raw["board"] as? List<*>
        val scoresMap = raw["scores"] as? Map<*, *>
        val currentTurn = (raw["currentTurn"] as? String)
            ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
            ?: Player.X
        val status = (raw["status"] as? String)
            ?.let { runCatching { RoomStatus.valueOf(it) }.getOrNull() }
            ?: RoomStatus.WAITING
        val winner = (raw["winner"] as? String)
            ?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
        val lastMoveRaw = (raw["lastMoveIndex"] as? Number)?.toInt() ?: -1

        return OnlineRoom(
            code = (raw["code"] as? String).orEmpty().ifEmpty { code },
            board = decodeBoard(boardList),
            currentTurn = currentTurn,
            hostId = (raw["hostId"] as? String).orEmpty(),
            guestId = (raw["guestId"] as? String).orEmpty(),
            hostConnected = (raw["hostConnected"] as? Boolean) ?: false,
            guestConnected = (raw["guestConnected"] as? Boolean) ?: false,
            status = status,
            winner = winner,
            isDraw = (raw["isDraw"] as? Boolean) ?: false,
            scores = OnlineScores(
                xWins = (scoresMap?.get("xWins") as? Number)?.toInt() ?: 0,
                draws = (scoresMap?.get("draws") as? Number)?.toInt() ?: 0,
                oWins = (scoresMap?.get("oWins") as? Number)?.toInt() ?: 0
            ),
            roundNumber = (raw["roundNumber"] as? Number)?.toInt() ?: 1,
            lastMoveIndex = if (lastMoveRaw in 0..8) lastMoveRaw else null,
            rematchHost = (raw["rematchHost"] as? Boolean) ?: false,
            rematchGuest = (raw["rematchGuest"] as? Boolean) ?: false,
            isQuickMatch = (raw["isQuickMatch"] as? Boolean) ?: false,
            updatedAt = (raw["updatedAt"] as? Number)?.toLong() ?: 0L
        )
    }

    /**
     * Pure state transition for applying a move by [playerId] at [index].
     * Returns null if the move is illegal (wrong turn, occupied cell, or room not playing).
     */
    fun applyMove(
        room: OnlineRoom,
        playerId: String,
        index: Int,
        nowMs: Long
    ): OnlineRoom? {
        if (room.status != RoomStatus.PLAYING) return null
        if (index !in 0..8) return null
        val playerSymbol = room.symbolFor(playerId) ?: return null
        if (room.currentTurn != playerSymbol) return null
        if (room.board[index] != null) return null

        val nextBoard = room.board.toMutableList().apply { this[index] = playerSymbol }
        val nextTurn = playerSymbol.opponent()
        val evaluated = GameEngine.evaluateStatus(nextBoard, nextTurn, playerSymbol)

        return when (evaluated) {
            is GameStatus.Win -> {
                val winner = evaluated.winLine.winner
                val nextScores = if (winner == Player.X) {
                    room.scores.copy(xWins = room.scores.xWins + 1)
                } else {
                    room.scores.copy(oWins = room.scores.oWins + 1)
                }
                room.copy(
                    board = nextBoard,
                    currentTurn = nextTurn,
                    status = RoomStatus.FINISHED,
                    winner = winner,
                    isDraw = false,
                    scores = nextScores,
                    lastMoveIndex = index,
                    rematchHost = false,
                    rematchGuest = false,
                    updatedAt = nowMs
                )
            }
            is GameStatus.Draw -> room.copy(
                board = nextBoard,
                currentTurn = nextTurn,
                status = RoomStatus.FINISHED,
                winner = null,
                isDraw = true,
                scores = room.scores.copy(draws = room.scores.draws + 1),
                lastMoveIndex = index,
                rematchHost = false,
                rematchGuest = false,
                updatedAt = nowMs
            )
            else -> room.copy(
                board = nextBoard,
                currentTurn = nextTurn,
                lastMoveIndex = index,
                updatedAt = nowMs
            )
        }
    }

    /**
     * Pure state transition for rematch handshake.
     * Starts a fresh round (alternating who plays first) once both players agree.
     */
    fun applyRematchRequest(
        room: OnlineRoom,
        playerId: String,
        nowMs: Long
    ): OnlineRoom? {
        if (room.status != RoomStatus.FINISHED) return null
        if (room.symbolFor(playerId) == null) return null

        val nextHostFlag = room.rematchHost || room.isHost(playerId)
        val nextGuestFlag = room.rematchGuest || !room.isHost(playerId)

        return if (nextHostFlag && nextGuestFlag) {
            val nextRound = room.roundNumber + 1
            // Alternate starting turn fairly across rematches
            val starter = if (nextRound % 2 == 1) Player.X else Player.O
            room.copy(
                board = List(9) { null },
                currentTurn = starter,
                status = RoomStatus.PLAYING,
                winner = null,
                isDraw = false,
                roundNumber = nextRound,
                lastMoveIndex = null,
                rematchHost = false,
                rematchGuest = false,
                updatedAt = nowMs
            )
        } else {
            room.copy(
                rematchHost = nextHostFlag,
                rematchGuest = nextGuestFlag,
                updatedAt = nowMs
            )
        }
    }
}

data class MatchmakingSlot(
    val roomCode: String,
    val hostId: String,
    val createdAt: Long
) {
    fun toMap(): Map<String, Any> = mapOf(
        "roomCode" to roomCode,
        "hostId" to hostId,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(raw: Map<*, *>?): MatchmakingSlot? {
            if (raw == null) return null
            val roomCode = (raw["roomCode"] as? String).orEmpty()
            val hostId = (raw["hostId"] as? String).orEmpty()
            val createdAt = (raw["createdAt"] as? Number)?.toLong() ?: 0L
            if (roomCode.isEmpty() || hostId.isEmpty()) return null
            return MatchmakingSlot(roomCode = roomCode, hostId = hostId, createdAt = createdAt)
        }
    }
}

sealed interface MatchmakingDecision {
    /** Caller takes the waiting slot and waits for a random opponent to join [myRoomCode]. */
    data class EnqueueSelf(val slot: MatchmakingSlot) : MatchmakingDecision

    /** Caller clears the waiting slot and joins [targetRoomCode] immediately. */
    data class PairWith(val targetRoomCode: String) : MatchmakingDecision
}

object MatchmakingQueue {
    const val STALE_SLOT_TIMEOUT_MS = 2 * 60 * 1000L

    fun decide(
        currentSlot: MatchmakingSlot?,
        localPlayerId: String,
        myRoomCode: String,
        nowMs: Long
    ): MatchmakingDecision {
        val isStale = currentSlot == null || (nowMs - currentSlot.createdAt) > STALE_SLOT_TIMEOUT_MS
        val isSelf = currentSlot?.hostId == localPlayerId
        return if (isStale || isSelf) {
            MatchmakingDecision.EnqueueSelf(
                MatchmakingSlot(
                    roomCode = myRoomCode,
                    hostId = localPlayerId,
                    createdAt = nowMs
                )
            )
        } else {
            MatchmakingDecision.PairWith(targetRoomCode = currentSlot!!.roomCode)
        }
    }
}

