package com.example.tictactoexo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tictactoexo.game.Difficulty
import com.example.tictactoexo.game.GameStatus
import com.example.tictactoexo.game.GameUiState
import com.example.tictactoexo.game.Player
import com.example.tictactoexo.ui.theme.GameColors

@Composable
fun GameScreen(
    state: GameUiState,
    onCellClick: (Int) -> Unit,
    onNewRound: () -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectSymbol: (Player) -> Unit,
    modifier: Modifier = Modifier
) {
    val playerAccent = if (state.playerSymbol == Player.X) GameColors.XAccent else GameColors.OAccent
    val aiAccent = if (state.aiSymbol == Player.X) GameColors.XAccent else GameColors.OAccent

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Scoreboard Cards
        ScoreboardRow(
            playerSymbol = state.playerSymbol,
            opponentSymbol = state.aiSymbol,
            opponentLabel = "AI",
            playerWins = state.scoreboard.playerWins,
            draws = state.scoreboard.draws,
            opponentWins = state.scoreboard.aiWins,
            isPlayerActive = state.status is GameStatus.PlayerTurn,
            isOpponentActive = state.status is GameStatus.AiTurn,
            playerAccent = playerAccent,
            opponentAccent = aiAccent
        )

            Spacer(modifier = Modifier.height(18.dp))

            // Status Banner
            StatusPill(
                state = state,
                playerAccent = playerAccent,
                aiAccent = aiAccent
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 3x3 Animated Game Board
            GameBoard(
                board = state.board,
                status = state.status,
                interactive = state.status is GameStatus.PlayerTurn,
                lastMoveIndex = state.lastMoveIndex,
                onCellClick = onCellClick,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Difficulty & Symbol Controls
            DifficultySelector(
                selected = state.difficulty,
                onSelect = onSelectDifficulty
            )

            Spacer(modifier = Modifier.height(12.dp))

            SymbolSelector(
                selected = state.playerSymbol,
                onSelect = onSelectSymbol
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Primary Action Button
            Button(
                onClick = onNewRound,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isGameOver) playerAccent else GameColors.Ink,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.isGameOver) "Play Again" else "New Round",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                )
            }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
internal fun TopBar(
    soundEnabled: Boolean,
    showResetButton: Boolean,
    onToggleSound: () -> Unit,
    onResetScores: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = GameColors.XAccent, fontWeight = FontWeight.ExtraBold)) {
                    append("X")
                }
                withStyle(SpanStyle(color = GameColors.GridLine, fontWeight = FontWeight.Bold)) {
                    append(" · ")
                }
                withStyle(SpanStyle(color = GameColors.OAccent, fontWeight = FontWeight.ExtraBold)) {
                    append("O")
                }
                withStyle(SpanStyle(color = GameColors.Ink, fontWeight = FontWeight.Bold)) {
                    append("  Classic")
                }
            },
            fontSize = 24.sp,
            letterSpacing = (-0.5).sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(GameColors.Surface)
                    .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(
                    imageVector = if (soundEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = if (soundEnabled) "Mute sound effects" else "Enable sound effects",
                    tint = if (soundEnabled) GameColors.Ink else GameColors.InkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (showResetButton) {
                IconButton(
                    onClick = onResetScores,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(GameColors.Surface)
                        .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset scoreboard",
                        tint = GameColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ModeSelector(
    selected: com.example.tictactoexo.online.GameMode,
    onSelect: (com.example.tictactoexo.online.GameMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GameColors.SurfaceMuted)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        com.example.tictactoexo.online.GameMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) GameColors.Surface else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) GameColors.Ink else GameColors.InkMuted
                )
            }
        }
    }
}

@Composable
internal fun ScoreboardRow(
    playerSymbol: Player,
    opponentSymbol: Player,
    opponentLabel: String,
    playerWins: Int,
    draws: Int,
    opponentWins: Int,
    isPlayerActive: Boolean,
    isOpponentActive: Boolean,
    playerAccent: Color,
    opponentAccent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScoreCard(
            label = "YOU (${playerSymbol.label})",
            score = playerWins,
            accent = playerAccent,
            isActive = isPlayerActive,
            modifier = Modifier.weight(1f)
        )
        ScoreCard(
            label = "DRAW",
            score = draws,
            accent = GameColors.DrawSlate,
            isActive = false,
            modifier = Modifier.weight(1f)
        )
        ScoreCard(
            label = "$opponentLabel (${opponentSymbol.label})",
            score = opponentWins,
            accent = opponentAccent,
            isActive = isOpponentActive,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScoreCard(
    label: String,
    score: Int,
    accent: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isActive) accent else GameColors.GridLine.copy(alpha = 0.7f),
        animationSpec = tween(220),
        label = "score_border"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (isActive) accent else Color.Transparent,
        animationSpec = tween(220),
        label = "score_indicator"
    )

    Column(
        modifier = modifier
            .shadow(
                elevation = if (isActive) 4.dp else 1.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = GameColors.Ink.copy(alpha = 0.05f),
                spotColor = accent.copy(alpha = 0.14f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(GameColors.Surface)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(top = 10.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) accent else GameColors.InkMuted,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        AnimatedContent(
            targetState = score,
            transitionSpec = {
                (slideInVertically { height -> height } + fadeIn()) togetherWith
                    (slideOutVertically { height -> -height } + fadeOut())
            },
            label = "score_roll"
        ) { value ->
            Text(
                text = value.toString(),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = GameColors.Ink
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(indicatorColor)
        )
    }
}

@Composable
private fun StatusPill(
    state: GameUiState,
    playerAccent: Color,
    aiAccent: Color
) {
    val (label, dotColor, containerColor) = when (val status = state.status) {
        is GameStatus.PlayerTurn -> Triple(
            "Your turn (${state.playerSymbol.label})",
            playerAccent,
            if (state.playerSymbol == Player.X) GameColors.XTint else GameColors.OTint
        )
        is GameStatus.AiTurn -> Triple(
            "AI is thinking…",
            aiAccent,
            if (state.aiSymbol == Player.X) GameColors.XTint else GameColors.OTint
        )
        is GameStatus.Win -> {
            val playerWon = status.winLine.winner == state.playerSymbol
            Triple(
                if (playerWon) "You won this round!" else "AI won this round",
                if (playerWon) GameColors.WinGold else aiAccent,
                if (playerWon) GameColors.WinCellTint else GameColors.SurfaceMuted
            )
        }
        is GameStatus.Draw -> Triple(
            "It's a draw!",
            GameColors.DrawSlate,
            GameColors.SurfaceMuted
        )
    }

    val pulseAlpha = if (state.status is GameStatus.AiTurn) {
        val infiniteTransition = rememberInfiniteTransition(label = "thinking_dot")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(550),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
        anim
    } else {
        1f
    }

    val animatedBg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(250),
        label = "status_bg"
    )

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(animatedBg)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = GameColors.Ink
        )
    }
}

@Composable
private fun DifficultySelector(
    selected: Difficulty,
    onSelect: (Difficulty) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GameColors.SurfaceMuted)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Difficulty.entries.forEach { level ->
            val isSelected = level == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) GameColors.Surface else Color.Transparent)
                    .clickable { onSelect(level) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = level.label,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) GameColors.Ink else GameColors.InkMuted
                )
            }
        }
    }
}

@Composable
private fun SymbolSelector(
    selected: Player,
    onSelect: (Player) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Play as  ·  X goes first",
            style = MaterialTheme.typography.bodySmall,
            color = GameColors.InkMuted,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp
        )

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(GameColors.SurfaceMuted)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Player.entries.forEach { symbol ->
                val isSelected = symbol == selected
                val accent = if (symbol == Player.X) GameColors.XAccent else GameColors.OAccent
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) GameColors.Surface else Color.Transparent)
                        .clickable { onSelect(symbol) }
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = symbol.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) accent else GameColors.InkMuted
                    )
                }
            }
        }
    }
}
