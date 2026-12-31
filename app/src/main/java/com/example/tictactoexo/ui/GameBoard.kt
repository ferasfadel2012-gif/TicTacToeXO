package com.example.tictactoexo.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tictactoexo.game.GameStatus
import com.example.tictactoexo.game.Player
import com.example.tictactoexo.game.WinLine
import com.example.tictactoexo.ui.theme.GameColors

@Composable
fun GameBoard(
    board: List<Player?>,
    status: GameStatus,
    interactive: Boolean,
    lastMoveIndex: Int?,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val winLine = (status as? GameStatus.Win)?.winLine
    val winningIndices = winLine?.indices?.toSet() ?: emptySet()
    val isGameOver = status is GameStatus.Win || status is GameStatus.Draw

    val boardShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(
                elevation = 10.dp,
                shape = boardShape,
                ambientColor = GameColors.Ink.copy(alpha = 0.08f),
                spotColor = GameColors.Ink.copy(alpha = 0.12f)
            )
            .clip(boardShape)
            .background(GameColors.Surface)
            .border(1.dp, GameColors.GridLine.copy(alpha = 0.65f), boardShape)
            .padding(14.dp)
    ) {
        // 3x3 interactive cell grid
        Column(modifier = Modifier.fillMaxSize()) {
            for (row in 0..2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        val mark = board[index]
                        val isWinningCell = index in winningIndices
                        val isLastMove = index == lastMoveIndex && !isGameOver
                        val isCellDimmed = isGameOver && mark != null && !isWinningCell

                        BoardCell(
                            index = index,
                            mark = mark,
                            isWinningCell = isWinningCell,
                            isLastMove = isLastMove,
                            isDimmed = isCellDimmed,
                            enabled = interactive && mark == null,
                            onClick = { onCellClick(index) },
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f)
                        )
                    }
                }
            }
        }

        // Crisp classic grid dividers drawn over cell edges
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val inset = 6.dp.toPx()
            val thirdW = size.width / 3f
            val thirdH = size.height / 3f

            // Vertical lines
            for (i in 1..2) {
                val x = thirdW * i
                drawLine(
                    color = GameColors.GridLine,
                    start = Offset(x, inset),
                    end = Offset(x, size.height - inset),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            // Horizontal lines
            for (i in 1..2) {
                val y = thirdH * i
                drawLine(
                    color = GameColors.GridLine,
                    start = Offset(inset, y),
                    end = Offset(size.width - inset, y),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }

        // Animated winning strike-through line
        if (winLine != null) {
            WinningLineOverlay(
                winLine = winLine,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun BoardCell(
    index: Int,
    mark: Player?,
    isWinningCell: Boolean,
    isLastMove: Boolean,
    isDimmed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isWinningCell -> GameColors.WinCellTint
            isLastMove -> GameColors.SurfaceMuted.copy(alpha = 0.48f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 280),
        label = "cell_bg"
    )

    val drawProgress = remember(index) { Animatable(0f) }
    val pulseScale = remember(index) { Animatable(1f) }

    LaunchedEffect(mark) {
        if (mark != null) {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (mark == Player.X) 260 else 280,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            drawProgress.snapTo(0f)
            pulseScale.snapTo(1f)
        }
    }

    LaunchedEffect(isWinningCell) {
        if (isWinningCell) {
            pulseScale.animateTo(1.1f, animationSpec = tween(170, easing = FastOutSlowInEasing))
            pulseScale.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        } else {
            pulseScale.snapTo(1f)
        }
    }

    val markAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "mark_alpha"
    )

    val rowLabel = index / 3 + 1
    val colLabel = index % 3 + 1
    val cellDescription = if (mark == null) {
        "Row $rowLabel, Column $colLabel, empty"
    } else {
        "Row $rowLabel, Column $colLabel, ${mark.label}"
    }

    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .semantics { contentDescription = cellDescription }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = GameColors.Ink.copy(alpha = 0.12f)),
                onClick = onClick
            )
    ) {
        if (mark != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pulseScale.value
                        scaleY = pulseScale.value
                        alpha = markAlpha
                    }
            ) {
                val pad = size.minDimension * 0.22f
                val strokeWidth = size.minDimension * 0.125f
                val progress = drawProgress.value

                when (mark) {
                    Player.X -> {
                        val firstStroke = (progress * 2f).coerceIn(0f, 1f)
                        val secondStroke = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)

                        if (firstStroke > 0f) {
                            val start = Offset(pad, pad)
                            val end = Offset(
                                x = pad + (size.width - 2 * pad) * firstStroke,
                                y = pad + (size.height - 2 * pad) * firstStroke
                            )
                            drawLine(
                                color = GameColors.XAccent,
                                start = start,
                                end = end,
                                strokeWidth = strokeWidth,
                                cap = StrokeCap.Round
                            )
                        }
                        if (secondStroke > 0f) {
                            val start = Offset(size.width - pad, pad)
                            val end = Offset(
                                x = (size.width - pad) - (size.width - 2 * pad) * secondStroke,
                                y = pad + (size.height - 2 * pad) * secondStroke
                            )
                            drawLine(
                                color = GameColors.XAccent,
                                start = start,
                                end = end,
                                strokeWidth = strokeWidth,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    Player.O -> {
                        val diameter = size.minDimension - pad * 2f
                        val topLeft = Offset(
                            x = (size.width - diameter) / 2f,
                            y = (size.height - diameter) / 2f
                        )
                        drawArc(
                            color = GameColors.OAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WinningLineOverlay(
    winLine: WinLine,
    modifier: Modifier = Modifier
) {
    val lineProgress = remember(winLine) { Animatable(0f) }

    LaunchedEffect(winLine) {
        lineProgress.snapTo(0f)
        lineProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
    }

    Canvas(modifier = modifier) {
        val startIndex = winLine.indices.first()
        val endIndex = winLine.indices.last()

        val startCenter = cellCenter(startIndex, size.width, size.height)
        val endCenter = cellCenter(endIndex, size.width, size.height)

        val dx = endCenter.x - startCenter.x
        val dy = endCenter.y - startCenter.y
        val length = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val overhang = size.minDimension * 0.08f
        val ux = dx / length
        val uy = dy / length

        val extendedStart = Offset(startCenter.x - ux * overhang, startCenter.y - uy * overhang)
        val extendedEnd = Offset(endCenter.x + ux * overhang, endCenter.y + uy * overhang)
        val currentEnd = Offset(
            x = extendedStart.x + (extendedEnd.x - extendedStart.x) * lineProgress.value,
            y = extendedStart.y + (extendedEnd.y - extendedStart.y) * lineProgress.value
        )

        val lineWidth = 10.dp.toPx()
        // Soft warm glow behind the strike-through line
        drawLine(
            color = GameColors.WinGold.copy(alpha = 0.28f),
            start = extendedStart,
            end = currentEnd,
            strokeWidth = lineWidth * 2.1f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = GameColors.WinGold,
            start = extendedStart,
            end = currentEnd,
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun cellCenter(index: Int, width: Float, height: Float): Offset {
    val row = index / 3
    val col = index % 3
    return Offset(
        x = (col + 0.5f) * (width / 3f),
        y = (row + 0.5f) * (height / 3f)
    )
}
