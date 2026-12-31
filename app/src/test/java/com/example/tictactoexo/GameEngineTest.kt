package com.example.tictactoexo

import com.example.tictactoexo.game.Difficulty
import com.example.tictactoexo.game.GameEngine
import com.example.tictactoexo.game.GameStatus
import com.example.tictactoexo.game.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun detectsRowColumnAndDiagonalWins() {
        val rowWin = listOf(
            Player.X, Player.X, Player.X,
            Player.O, Player.O, null,
            null, null, null
        )
        assertEquals(listOf(0, 1, 2), GameEngine.checkWinner(rowWin)?.indices)
        assertEquals(Player.X, GameEngine.checkWinner(rowWin)?.winner)

        val colWin = listOf(
            Player.O, Player.X, null,
            Player.O, Player.X, null,
            Player.O, null, Player.X
        )
        assertEquals(listOf(0, 3, 6), GameEngine.checkWinner(colWin)?.indices)
        assertEquals(Player.O, GameEngine.checkWinner(colWin)?.winner)

        val diagWin = listOf(
            Player.X, Player.O, null,
            Player.O, Player.X, null,
            null, null, Player.X
        )
        assertEquals(listOf(0, 4, 8), GameEngine.checkWinner(diagWin)?.indices)
        assertEquals(Player.X, GameEngine.checkWinner(diagWin)?.winner)
    }

    @Test
    fun detectsDrawCorrectly() {
        val drawBoard = listOf(
            Player.X, Player.O, Player.X,
            Player.X, Player.O, Player.O,
            Player.O, Player.X, Player.X
        )
        assertNull(GameEngine.checkWinner(drawBoard))
        assertTrue(GameEngine.isDraw(drawBoard))
        assertEquals(
            GameStatus.Draw,
            GameEngine.evaluateStatus(drawBoard, Player.O, Player.X)
        )
    }

    @Test
    fun hardAiTakesWinningMoveAndBlocksOpponent() {
        val winBoard = listOf(
            Player.O, Player.O, null,
            Player.X, Player.X, null,
            null, null, null
        )
        val winMove = GameEngine.chooseAiMove(winBoard, Player.O, Difficulty.HARD, Random(1))
        assertEquals(2, winMove)

        val blockBoard = listOf(
            Player.X, Player.X, null,
            null, Player.O, null,
            null, null, null
        )
        val blockMove = GameEngine.chooseAiMove(blockBoard, Player.O, Difficulty.HARD, Random(2))
        assertEquals(2, blockMove)
    }

    @Test
    fun hardAiNeverLosesAgainstExhaustiveHumanMoves() {
        fun verifyAllHumanLines(board: List<Player?>, turn: Player, aiSymbol: Player) {
            val status = GameEngine.evaluateStatus(board, turn, aiSymbol.opponent())
            if (status is GameStatus.Win) {
                assertEquals("Hard AI should never lose!", aiSymbol, status.winLine.winner)
                return
            }
            if (status is GameStatus.Draw) return

            if (turn == aiSymbol) {
                val aiMove = GameEngine.chooseAiMove(board, aiSymbol, Difficulty.HARD, Random(42))
                val nextBoard = board.toMutableList().apply { this[aiMove] = aiSymbol }
                verifyAllHumanLines(nextBoard, turn.opponent(), aiSymbol)
            } else {
                for (move in GameEngine.availableMoves(board)) {
                    val nextBoard = board.toMutableList().apply { this[move] = turn }
                    verifyAllHumanLines(nextBoard, turn.opponent(), aiSymbol)
                }
            }
        }

        // Verify when human plays X (first) and AI plays O
        verifyAllHumanLines(List(9) { null }, Player.X, Player.O)
        // Verify when AI plays X (first) and human plays O
        val firstAiBoard = List(9) { if (it == 4) Player.X else null }
        assertNotNull(GameEngine.availableMoves(firstAiBoard))
        verifyAllHumanLines(firstAiBoard, Player.O, Player.X)
    }
}
