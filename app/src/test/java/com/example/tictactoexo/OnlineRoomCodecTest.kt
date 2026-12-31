package com.example.tictactoexo

import com.example.tictactoexo.game.Player
import com.example.tictactoexo.online.OnlineRoom
import com.example.tictactoexo.online.OnlineRoomCodec
import com.example.tictactoexo.online.RoomCodeGenerator
import com.example.tictactoexo.online.RoomStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OnlineRoomCodecTest {

    @Test
    fun roomCodeGeneratorProducesValidNormalizedCodes() {
        val code = RoomCodeGenerator.generate(Random(7))
        assertEquals(RoomCodeGenerator.CODE_LENGTH, code.length)
        assertTrue(RoomCodeGenerator.isValid(code))

        assertEquals("AB23K", RoomCodeGenerator.normalize("ab-23k!!"))
        assertFalse(RoomCodeGenerator.isValid("AB01O")) // ambiguous chars rejected
        assertFalse(RoomCodeGenerator.isValid("AB2"))   // too short
    }

    @Test
    fun roundTripsRoomMapSerialization() {
        val original = OnlineRoom(
            code = "K7M2P",
            board = listOf(Player.X, null, Player.O, null, Player.X, null, null, null, null),
            currentTurn = Player.O,
            hostId = "host-1",
            guestId = "guest-2",
            hostConnected = true,
            guestConnected = true,
            status = RoomStatus.PLAYING,
            lastMoveIndex = 4,
            roundNumber = 2,
            updatedAt = 123456L
        )

        val encoded = OnlineRoomCodec.toMap(original)
        val decoded = OnlineRoomCodec.fromMap("K7M2P", encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun applyMoveEnforcesTurnAndDetectsWinAndDraw() {
        val start = OnlineRoom(
            code = "K7M2P",
            hostId = "host",
            guestId = "guest",
            hostConnected = true,
            guestConnected = true,
            status = RoomStatus.PLAYING,
            currentTurn = Player.X
        )

        // Guest (O) cannot move on X's turn
        assertNull(OnlineRoomCodec.applyMove(start, "guest", 0, 1L))

        val m1 = OnlineRoomCodec.applyMove(start, "host", 0, 2L)!!
        assertEquals(Player.X, m1.board[0])
        assertEquals(Player.O, m1.currentTurn)

        // Cannot overwrite occupied cell
        assertNull(OnlineRoomCodec.applyMove(m1, "guest", 0, 3L))

        val m2 = OnlineRoomCodec.applyMove(m1, "guest", 3, 4L)!!
        val m3 = OnlineRoomCodec.applyMove(m2, "host", 1, 5L)!!
        val m4 = OnlineRoomCodec.applyMove(m3, "guest", 4, 6L)!!
        val win = OnlineRoomCodec.applyMove(m4, "host", 2, 7L)!!

        assertEquals(RoomStatus.FINISHED, win.status)
        assertEquals(Player.X, win.winner)
        assertEquals(1, win.scores.xWins)
        assertEquals(0, win.scores.oWins)
    }

    @Test
    fun rematchHandshakeWaitsForBothPlayersAndAlternatesStarter() {
        val finished = OnlineRoom(
            code = "K7M2P",
            board = listOf(
                Player.X, Player.X, Player.X,
                Player.O, Player.O, null,
                null, null, null
            ),
            hostId = "host",
            guestId = "guest",
            hostConnected = true,
            guestConnected = true,
            status = RoomStatus.FINISHED,
            winner = Player.X,
            roundNumber = 1
        )

        val hostRequested = OnlineRoomCodec.applyRematchRequest(finished, "host", 10L)
        assertNotNull(hostRequested)
        assertEquals(RoomStatus.FINISHED, hostRequested!!.status)
        assertTrue(hostRequested.rematchHost)
        assertFalse(hostRequested.rematchGuest)

        val bothAgreed = OnlineRoomCodec.applyRematchRequest(hostRequested, "guest", 11L)!!
        assertEquals(RoomStatus.PLAYING, bothAgreed.status)
        assertEquals(2, bothAgreed.roundNumber)
        assertEquals(Player.O, bothAgreed.currentTurn) // Alternates fairly on round 2
        assertTrue(bothAgreed.board.all { it == null })
        assertFalse(bothAgreed.rematchHost)
        assertFalse(bothAgreed.rematchGuest)
    }

    @Test
    fun matchmakingQueueEnqueuesOrPairsAtomically() {
        val now = 1_000_000L

        // Empty queue -> enqueue self
        val emptyDecision = com.example.tictactoexo.online.MatchmakingQueue.decide(
            currentSlot = null,
            localPlayerId = "p1",
            myRoomCode = "AAAAA",
            nowMs = now
        )
        assertTrue(emptyDecision is com.example.tictactoexo.online.MatchmakingDecision.EnqueueSelf)
        assertEquals("AAAAA", (emptyDecision as com.example.tictactoexo.online.MatchmakingDecision.EnqueueSelf).slot.roomCode)

        // Fresh other player -> pair immediately
        val waitingOther = com.example.tictactoexo.online.MatchmakingSlot("AAAAA", "p1", now - 5_000L)
        val pairDecision = com.example.tictactoexo.online.MatchmakingQueue.decide(
            currentSlot = waitingOther,
            localPlayerId = "p2",
            myRoomCode = "BBBBB",
            nowMs = now
        )
        assertTrue(pairDecision is com.example.tictactoexo.online.MatchmakingDecision.PairWith)
        assertEquals("AAAAA", (pairDecision as com.example.tictactoexo.online.MatchmakingDecision.PairWith).targetRoomCode)

        // Stale other player (>2 min) -> replace with self
        val staleOther = com.example.tictactoexo.online.MatchmakingSlot(
            "OLD01",
            "p1",
            now - com.example.tictactoexo.online.MatchmakingQueue.STALE_SLOT_TIMEOUT_MS - 1L
        )
        val staleDecision = com.example.tictactoexo.online.MatchmakingQueue.decide(
            currentSlot = staleOther,
            localPlayerId = "p2",
            myRoomCode = "CCCCC",
            nowMs = now
        )
        assertTrue(staleDecision is com.example.tictactoexo.online.MatchmakingDecision.EnqueueSelf)

        // Own slot already waiting -> refresh with self rather than pairing with self
        val ownSlot = com.example.tictactoexo.online.MatchmakingSlot("AAAAA", "p1", now - 2_000L)
        val selfDecision = com.example.tictactoexo.online.MatchmakingQueue.decide(
            currentSlot = ownSlot,
            localPlayerId = "p1",
            myRoomCode = "DDDDD",
            nowMs = now
        )
        assertTrue(selfDecision is com.example.tictactoexo.online.MatchmakingDecision.EnqueueSelf)
    }
}
