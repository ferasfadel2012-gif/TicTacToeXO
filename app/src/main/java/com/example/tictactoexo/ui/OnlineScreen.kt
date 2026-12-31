package com.example.tictactoexo.ui

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tictactoexo.game.GameEngine
import com.example.tictactoexo.game.GameStatus
import com.example.tictactoexo.game.Player
import com.example.tictactoexo.online.OnlinePhase
import com.example.tictactoexo.online.OnlineRoom
import com.example.tictactoexo.online.OnlineUiState
import com.example.tictactoexo.online.RoomCodeGenerator
import com.example.tictactoexo.online.RoomStatus
import com.example.tictactoexo.ui.theme.GameColors

@Composable
fun OnlineScreen(
    state: OnlineUiState,
    onJoinCodeChanged: (String) -> Unit,
    onFindRandomMatch: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onCellClick: (Int) -> Unit,
    onRequestRematch: () -> Unit,
    onLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (val phase = state.phase) {
            is OnlinePhase.Lobby -> OnlineLobbyView(
                state = state,
                onJoinCodeChanged = onJoinCodeChanged,
                onFindRandomMatch = onFindRandomMatch,
                onCreateRoom = onCreateRoom,
                onJoinRoom = onJoinRoom
            )
            is OnlinePhase.Connecting -> OnlineConnectingView()
            is OnlinePhase.Searching -> OnlineSearchingView(onCancel = onLeaveRoom)
            is OnlinePhase.Waiting -> OnlineWaitingView(
                roomCode = phase.roomCode,
                onCancel = onLeaveRoom
            )
            is OnlinePhase.Active -> OnlineActiveView(
                room = phase.room,
                localPlayerId = state.localPlayerId,
                errorMessage = state.errorMessage,
                onCellClick = onCellClick,
                onRequestRematch = onRequestRematch,
                onFindNewOpponent = onFindRandomMatch,
                onLeaveRoom = onLeaveRoom
            )
        }
    }
}

@Composable
private fun OnlineLobbyView(
    state: OnlineUiState,
    onJoinCodeChanged: (String) -> Unit,
    onFindRandomMatch: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    val cardShape = RoundedCornerShape(24.dp)

    if (!state.isFirebaseConfigured) {
        SetupNoticeCard()
        Spacer(modifier = Modifier.height(14.dp))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = GameColors.Ink.copy(alpha = 0.06f),
                spotColor = GameColors.Ink.copy(alpha = 0.1f)
            )
            .clip(cardShape)
            .background(GameColors.Surface)
            .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), cardShape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Play Online",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GameColors.Ink
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Match with a random player instantly, or create a private room code for a friend.",
            fontSize = 13.sp,
            color = GameColors.InkMuted,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onFindRandomMatch,
            enabled = !state.isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GameColors.Ink,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Find Random Player",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = GameColors.GridLine.copy(alpha = 0.7f))
            Text(
                text = "PRIVATE ROOM",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = GameColors.InkMuted,
                letterSpacing = 1.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = GameColors.GridLine.copy(alpha = 0.7f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onCreateRoom,
            enabled = !state.isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GameColors.XAccent,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Create Private Room",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = GameColors.GridLine.copy(alpha = 0.7f))
            Text(
                text = "OR",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = GameColors.InkMuted,
                letterSpacing = 1.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = GameColors.GridLine.copy(alpha = 0.7f))
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = state.joinCodeInput,
                onValueChange = onJoinCodeChanged,
                placeholder = { Text("K7M2P", color = GameColors.InkMuted.copy(alpha = 0.6f)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GameColors.OAccent,
                    unfocusedBorderColor = GameColors.GridLine,
                    focusedTextColor = GameColors.Ink,
                    unfocusedTextColor = GameColors.Ink,
                    cursorColor = GameColors.OAccent
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { onJoinRoom() }),
                modifier = Modifier.weight(1f)
            )

            Button(
                onClick = onJoinRoom,
                enabled = !state.isBusy && state.joinCodeInput.length == RoomCodeGenerator.CODE_LENGTH,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GameColors.OAccent,
                    contentColor = Color.White,
                    disabledContainerColor = GameColors.SurfaceMuted,
                    disabledContentColor = GameColors.InkMuted
                ),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Login,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Join",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(14.dp))
            ErrorBanner(message = state.errorMessage)
        }
    }
}

@Composable
private fun SetupNoticeCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GameColors.WinCellTint)
            .border(1.dp, GameColors.WinGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = GameColors.WinGold,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Text(
            text = "Online setup required: add your Firebase project's google-services.json into app/ (enable Realtime Database + Anonymous Auth) and rebuild. See README.md for steps.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = GameColors.Ink
        )
    }
}

@Composable
private fun OnlineConnectingView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator(
            color = GameColors.Ink,
            strokeWidth = 3.dp,
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = "Connecting to room…",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = GameColors.InkMuted
        )
    }
}

@Composable
private fun OnlineSearchingView(onCancel: () -> Unit) {
    val cardShape = RoundedCornerShape(24.dp)
    val infiniteTransition = rememberInfiniteTransition(label = "searching_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "search_dot_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = GameColors.Ink.copy(alpha = 0.06f),
                spotColor = GameColors.Ink.copy(alpha = 0.1f)
            )
            .clip(cardShape)
            .background(GameColors.Surface)
            .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), cardShape)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = GameColors.Ink,
            strokeWidth = 3.5.dp,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Finding a Random Player…",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GameColors.Ink,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(GameColors.OTint)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(GameColors.OAccent)
            )
            Text(
                text = "You'll start as soon as someone joins",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = GameColors.Ink
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            Text(
                text = "Cancel Search",
                color = GameColors.InkMuted,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OnlineWaitingView(
    roomCode: String,
    onCancel: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(24.dp)

    val infiniteTransition = rememberInfiniteTransition(label = "waiting_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = cardShape,
                ambientColor = GameColors.Ink.copy(alpha = 0.06f),
                spotColor = GameColors.Ink.copy(alpha = 0.1f)
            )
            .clip(cardShape)
            .background(GameColors.Surface)
            .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), cardShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "ROOM CODE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = GameColors.InkMuted,
            letterSpacing = 1.5.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = roomCode.toCharArray().joinToString(" "),
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GameColors.Ink,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(GameColors.XTint)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(GameColors.XAccent)
            )
            Text(
                text = "Waiting for opponent to join…",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = GameColors.Ink
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(roomCode))
                    copied = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (copied) "Copied!" else "Copy",
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Let's play X · O Classic! Join my room with code: $roomCode"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share room code"))
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GameColors.Ink,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Share",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            Text(
                text = "Cancel Room",
                color = GameColors.InkMuted,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OnlineActiveView(
    room: OnlineRoom,
    localPlayerId: String,
    errorMessage: String?,
    onCellClick: (Int) -> Unit,
    onRequestRematch: () -> Unit,
    onFindNewOpponent: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val localSymbol = room.symbolFor(localPlayerId) ?: Player.X
    val opponentSymbol = localSymbol.opponent()
    val playerAccent = if (localSymbol == Player.X) GameColors.XAccent else GameColors.OAccent
    val opponentAccent = if (opponentSymbol == Player.X) GameColors.XAccent else GameColors.OAccent
    val opponentConnected = room.opponentConnected(localPlayerId)

    val playerWins = if (localSymbol == Player.X) room.scores.xWins else room.scores.oWins
    val opponentWins = if (localSymbol == Player.X) room.scores.oWins else room.scores.xWins

    val boardStatus: GameStatus = remember(room, localSymbol) {
        when (room.status) {
            RoomStatus.FINISHED -> {
                val winLine = GameEngine.checkWinner(room.board)
                if (winLine != null) GameStatus.Win(winLine) else GameStatus.Draw
            }
            else -> if (room.currentTurn == localSymbol) GameStatus.PlayerTurn else GameStatus.AiTurn
        }
    }

    // Room / Match badge bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(GameColors.Surface)
                .border(1.dp, GameColors.GridLine.copy(alpha = 0.7f), CircleShape)
                .padding(
                    start = 14.dp,
                    end = if (room.isQuickMatch) 14.dp else 4.dp,
                    top = if (room.isQuickMatch) 8.dp else 2.dp,
                    bottom = if (room.isQuickMatch) 8.dp else 2.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (room.isQuickMatch) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = GameColors.OAccent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Random Match",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = GameColors.Ink
                )
            } else {
                Text(
                    text = "Room ${room.code}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = GameColors.Ink
                )
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(room.code)) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy room code",
                        tint = GameColors.InkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onLeaveRoom,
            shape = CircleShape,
            modifier = Modifier.height(34.dp),
            contentPadding = ButtonDefaults.ContentPadding
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                contentDescription = null,
                tint = GameColors.InkMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Leave",
                fontSize = 12.sp,
                color = GameColors.InkMuted,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    ScoreboardRow(
        playerSymbol = localSymbol,
        opponentSymbol = opponentSymbol,
        opponentLabel = "OPP",
        playerWins = playerWins,
        draws = room.scores.draws,
        opponentWins = opponentWins,
        isPlayerActive = room.status == RoomStatus.PLAYING && room.currentTurn == localSymbol,
        isOpponentActive = room.status == RoomStatus.PLAYING && room.currentTurn == opponentSymbol,
        playerAccent = playerAccent,
        opponentAccent = opponentAccent
    )

    Spacer(modifier = Modifier.height(16.dp))

    OnlineStatusPill(
        room = room,
        localSymbol = localSymbol,
        opponentConnected = opponentConnected,
        playerAccent = playerAccent,
        opponentAccent = opponentAccent
    )

    Spacer(modifier = Modifier.height(16.dp))

    GameBoard(
        board = room.board,
        status = boardStatus,
        interactive = room.status == RoomStatus.PLAYING && room.currentTurn == localSymbol && opponentConnected,
        lastMoveIndex = room.lastMoveIndex,
        onCellClick = onCellClick,
        modifier = Modifier.fillMaxWidth()
    )

    if (errorMessage != null) {
        Spacer(modifier = Modifier.height(12.dp))
        ErrorBanner(message = errorMessage)
    }

    Spacer(modifier = Modifier.height(18.dp))

    if (room.status == RoomStatus.FINISHED || (room.isQuickMatch && !opponentConnected)) {
        val localRequested = room.localRequestedRematch(localPlayerId)
        val opponentRequested = room.opponentRequestedRematch(localPlayerId)
        val buttonLabel = when {
            !opponentConnected -> "Opponent Left"
            localRequested -> "Waiting for Rematch…"
            opponentRequested -> "Accept Rematch"
            else -> "Rematch"
        }

        if (opponentConnected && room.status == RoomStatus.FINISHED) {
            Button(
                onClick = onRequestRematch,
                enabled = !localRequested,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (opponentRequested) GameColors.WinGold else playerAccent,
                    contentColor = Color.White,
                    disabledContainerColor = GameColors.SurfaceMuted,
                    disabledContentColor = GameColors.InkMuted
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
                    text = buttonLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (!room.isQuickMatch) {
            Button(
                onClick = onRequestRematch,
                enabled = false,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = GameColors.SurfaceMuted,
                    disabledContentColor = GameColors.InkMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = buttonLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (room.isQuickMatch) {
            if (opponentConnected && room.status == RoomStatus.FINISHED) {
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (opponentConnected && room.status == RoomStatus.FINISHED) {
                OutlinedButton(
                    onClick = onFindNewOpponent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = GameColors.Ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "New Opponent",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GameColors.Ink
                    )
                }
            } else {
                Button(
                    onClick = onFindNewOpponent,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GameColors.Ink,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Find New Opponent",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    } else {
        Text(
            text = "Round ${room.roundNumber} · Turn alternates on rematch",
            fontSize = 12.sp,
            color = GameColors.InkMuted,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun OnlineStatusPill(
    room: OnlineRoom,
    localSymbol: Player,
    opponentConnected: Boolean,
    playerAccent: Color,
    opponentAccent: Color
) {
    val (label, dotColor, containerColor) = when {
        !opponentConnected -> Triple(
            "Opponent disconnected",
            GameColors.DrawSlate,
            GameColors.SurfaceMuted
        )
        room.status == RoomStatus.FINISHED -> {
            when {
                room.isDraw -> Triple("It's a draw!", GameColors.DrawSlate, GameColors.SurfaceMuted)
                room.winner == localSymbol -> Triple(
                    "You won this round!",
                    GameColors.WinGold,
                    GameColors.WinCellTint
                )
                else -> Triple("Opponent won", opponentAccent, GameColors.SurfaceMuted)
            }
        }
        room.currentTurn == localSymbol -> Triple(
            "Your turn (${localSymbol.label})",
            playerAccent,
            if (localSymbol == Player.X) GameColors.XTint else GameColors.OTint
        )
        else -> Triple(
            "Opponent's turn…",
            opponentAccent,
            if (localSymbol == Player.X) GameColors.OTint else GameColors.XTint
        )
    }

    val animatedBg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(250),
        label = "online_status_bg"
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
private fun ErrorBanner(message: String) {
    Text(
        text = message,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = GameColors.XAccent,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GameColors.XTint)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}
