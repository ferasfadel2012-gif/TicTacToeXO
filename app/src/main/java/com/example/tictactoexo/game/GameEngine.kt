package com.example.tictactoexo.game

import kotlin.random.Random

object GameEngine {

    private val winningTriples = listOf(
        listOf(0, 1, 2), // Top row
        listOf(3, 4, 5), // Middle row
        listOf(6, 7, 8), // Bottom row
        listOf(0, 3, 6), // Left column
        listOf(1, 4, 7), // Center column
        listOf(2, 5, 8), // Right column
        listOf(0, 4, 8), // Main diagonal
        listOf(2, 4, 6)  // Anti diagonal
    )

    fun checkWinner(board: List<Player?>): WinLine? {
        for (triple in winningTriples) {
            val first = board[triple[0]] ?: continue
            if (board[triple[1]] == first && board[triple[2]] == first) {
                return WinLine(indices = triple, winner = first)
            }
        }
        return null
    }

    fun isDraw(board: List<Player?>): Boolean =
        board.none { it == null } && checkWinner(board) == null

    fun availableMoves(board: List<Player?>): List<Int> =
        board.indices.filter { board[it] == null }

    fun evaluateStatus(
        board: List<Player?>,
        currentTurn: Player,
        playerSymbol: Player
    ): GameStatus {
        val winLine = checkWinner(board)
        if (winLine != null) return GameStatus.Win(winLine)
        if (board.none { it == null }) return GameStatus.Draw
        return if (currentTurn == playerSymbol) GameStatus.PlayerTurn else GameStatus.AiTurn
    }

    fun chooseAiMove(
        board: List<Player?>,
        aiSymbol: Player,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): Int {
        val moves = availableMoves(board)
        require(moves.isNotEmpty()) { "No available moves on board" }

        return when (difficulty) {
            Difficulty.EASY -> {
                // Mostly random so beginners can win, with an occasional lucky block
                if (random.nextFloat() < 0.2f) {
                    findImmediateWin(board, aiSymbol) ?: moves.random(random)
                } else {
                    moves.random(random)
                }
            }

            Difficulty.MEDIUM -> {
                // Always take immediate wins or block immediate losses; otherwise mix smart & casual moves
                findImmediateWin(board, aiSymbol)?.let { return it }
                findImmediateWin(board, aiSymbol.opponent())?.let { return it }
                if (random.nextFloat() < 0.65f) {
                    bestMoveMinimax(board, aiSymbol, random)
                } else {
                    moves.random(random)
                }
            }

            Difficulty.HARD -> {
                bestMoveMinimax(board, aiSymbol, random)
            }
        }
    }

    private fun findImmediateWin(board: List<Player?>, player: Player): Int? {
        for (triple in winningTriples) {
            val marks = triple.map { board[it] }
            if (marks.count { it == player } == 2 && marks.count { it == null } == 1) {
                return triple[marks.indexOf(null)]
            }
        }
        return null
    }

    private fun bestMoveMinimax(
        board: List<Player?>,
        aiSymbol: Player,
        random: Random
    ): Int {
        val mutable = board.toMutableList()
        val moves = availableMoves(board)

        // Small speed optimization for an empty board: pick a corner or center randomly
        if (moves.size == 9) {
            return listOf(0, 2, 4, 6, 8).random(random)
        }

        var bestScore = Int.MIN_VALUE
        val bestMoves = mutableListOf<Int>()

        for (index in moves) {
            mutable[index] = aiSymbol
            val score = minimax(
                board = mutable,
                depth = 0,
                isMaximizing = false,
                aiSymbol = aiSymbol,
                alpha = Int.MIN_VALUE,
                beta = Int.MAX_VALUE
            )
            mutable[index] = null

            when {
                score > bestScore -> {
                    bestScore = score
                    bestMoves.clear()
                    bestMoves.add(index)
                }
                score == bestScore -> bestMoves.add(index)
            }
        }

        return bestMoves.random(random)
    }

    private fun minimax(
        board: MutableList<Player?>,
        depth: Int,
        isMaximizing: Boolean,
        aiSymbol: Player,
        alpha: Int,
        beta: Int
    ): Int {
        val winner = checkWinner(board)?.winner
        if (winner != null) {
            return if (winner == aiSymbol) 10 - depth else depth - 10
        }
        if (board.none { it == null }) return 0

        var a = alpha
        var b = beta

        if (isMaximizing) {
            var maxEval = Int.MIN_VALUE
            for (index in board.indices) {
                if (board[index] != null) continue
                board[index] = aiSymbol
                val eval = minimax(board, depth + 1, false, aiSymbol, a, b)
                board[index] = null
                maxEval = maxOf(maxEval, eval)
                a = maxOf(a, eval)
                if (b <= a) break
            }
            return maxEval
        } else {
            var minEval = Int.MAX_VALUE
            val humanSymbol = aiSymbol.opponent()
            for (index in board.indices) {
                if (board[index] != null) continue
                board[index] = humanSymbol
                val eval = minimax(board, depth + 1, true, aiSymbol, a, b)
                board[index] = null
                minEval = minOf(minEval, eval)
                b = minOf(b, eval)
                if (b <= a) break
            }
            return minEval
        }
    }
}
