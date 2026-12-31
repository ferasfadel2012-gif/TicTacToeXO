package com.example.tictactoexo.online

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tictactoexo.game.GameEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnlineGameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: OnlineGameRepository = FirebaseOnlineGameRepository(application)

    private val _uiState = MutableStateFlow(
        OnlineUiState(isFirebaseConfigured = repository.isConfigured)
    )
    val uiState: StateFlow<OnlineUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private var observeJob: Job? = null
    private var activeRoomCode: String? = null
    private var lastObservedRoom: OnlineRoom? = null

    fun onJoinCodeChanged(raw: String) {
        val normalized = RoomCodeGenerator.normalize(raw)
        _uiState.update { it.copy(joinCodeInput = normalized, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun createRoom() {
        if (_uiState.value.isBusy) return
        if (!repository.isConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = "Add app/google-services.json from Firebase Console and rebuild to enable online rooms."
                )
            }
            return
        }

        _uiState.update { it.copy(isBusy = true, errorMessage = null, phase = OnlinePhase.Connecting) }
        viewModelScope.launch {
            runCatching {
                val playerId = repository.ensureSignedIn()
                val room = repository.createRoom(playerId)
                playerId to room
            }.onSuccess { (playerId, room) ->
                activeRoomCode = room.code
                lastObservedRoom = room
                _uiState.update {
                    it.copy(
                        localPlayerId = playerId,
                        phase = OnlinePhase.Waiting(room.code),
                        isBusy = false
                    )
                }
                startObservingRoom(room.code, playerId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        phase = OnlinePhase.Lobby,
                        isBusy = false,
                        errorMessage = err.message ?: "Failed to create room."
                    )
                }
            }
        }
    }

    fun joinRoom() {
        if (_uiState.value.isBusy) return
        val code = RoomCodeGenerator.normalize(_uiState.value.joinCodeInput)
        if (!RoomCodeGenerator.isValid(code)) {
            _uiState.update { it.copy(errorMessage = "Enter a valid 5-character room code.") }
            return
        }
        if (!repository.isConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = "Add app/google-services.json from Firebase Console and rebuild to enable online rooms."
                )
            }
            return
        }

        _uiState.update { it.copy(isBusy = true, errorMessage = null, phase = OnlinePhase.Connecting) }
        viewModelScope.launch {
            runCatching {
                val playerId = repository.ensureSignedIn()
                val room = repository.joinRoom(code, playerId)
                playerId to room
            }.onSuccess { (playerId, room) ->
                activeRoomCode = room.code
                lastObservedRoom = room
                val nextPhase = if (room.status == RoomStatus.WAITING) {
                    OnlinePhase.Waiting(room.code)
                } else {
                    OnlinePhase.Active(room)
                }
                _uiState.update {
                    it.copy(
                        localPlayerId = playerId,
                        phase = nextPhase,
                        isBusy = false
                    )
                }
                startObservingRoom(room.code, playerId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        phase = OnlinePhase.Lobby,
                        isBusy = false,
                        errorMessage = err.message ?: "Failed to join room."
                    )
                }
            }
        }
    }

    fun onCellTap(index: Int) {
        val state = _uiState.value
        val active = state.phase as? OnlinePhase.Active ?: return
        val room = active.room
        val playerId = state.localPlayerId
        val localSymbol = room.symbolFor(playerId) ?: return

        if (room.status != RoomStatus.PLAYING) return
        if (room.currentTurn != localSymbol) return
        if (index !in 0..8 || room.board[index] != null) return

        viewModelScope.launch {
            runCatching {
                repository.makeMove(room.code, playerId, index)
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Could not submit move.") }
            }
        }
    }

    fun requestRematch() {
        val state = _uiState.value
        val active = state.phase as? OnlinePhase.Active ?: return
        val room = active.room
        val playerId = state.localPlayerId
        if (room.status != RoomStatus.FINISHED) return

        viewModelScope.launch {
            runCatching {
                repository.requestRematch(room.code, playerId)
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Could not request rematch.") }
            }
        }
    }

    fun findRandomMatch() {
        if (_uiState.value.isBusy) return
        if (!repository.isConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = "Add app/google-services.json from Firebase Console and rebuild to enable online play."
                )
            }
            return
        }

        val existingCode = activeRoomCode
        val existingPlayerId = _uiState.value.localPlayerId
        val wasSearching = _uiState.value.phase is OnlinePhase.Searching
        val wasHost = lastObservedRoom?.isHost(existingPlayerId) ?: true
        observeJob?.cancel()
        observeJob = null
        activeRoomCode = null
        lastObservedRoom = null

        _uiState.update { it.copy(isBusy = true, errorMessage = null, phase = OnlinePhase.Connecting) }
        viewModelScope.launch {
            if (existingCode != null && existingPlayerId.isNotEmpty()) {
                if (wasSearching) {
                    repository.cancelMatchmaking(existingCode, existingPlayerId)
                } else {
                    repository.leaveRoom(existingCode, existingPlayerId, wasHost)
                }
            }
            runCatching {
                val playerId = repository.ensureSignedIn()
                val room = repository.findRandomMatch(playerId)
                playerId to room
            }.onSuccess { (playerId, room) ->
                activeRoomCode = room.code
                lastObservedRoom = room
                val nextPhase = phaseForRoom(room)
                _uiState.update {
                    it.copy(
                        localPlayerId = playerId,
                        phase = nextPhase,
                        isBusy = false
                    )
                }
                startObservingRoom(room.code, playerId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        phase = OnlinePhase.Lobby,
                        isBusy = false,
                        errorMessage = err.message ?: "Failed to find a random match."
                    )
                }
            }
        }
    }

    fun leaveRoom() {
        val code = activeRoomCode
        val playerId = _uiState.value.localPlayerId
        val wasSearching = _uiState.value.phase is OnlinePhase.Searching
        val isHost = lastObservedRoom?.isHost(playerId) ?: true

        observeJob?.cancel()
        observeJob = null
        activeRoomCode = null
        lastObservedRoom = null

        _uiState.update {
            it.copy(
                phase = OnlinePhase.Lobby,
                isBusy = false,
                errorMessage = null
            )
        }

        if (code != null && playerId.isNotEmpty()) {
            viewModelScope.launch {
                if (wasSearching) {
                    repository.cancelMatchmaking(code, playerId)
                } else {
                    repository.leaveRoom(code, playerId, isHost)
                }
            }
        }
    }

    private fun phaseForRoom(room: OnlineRoom): OnlinePhase = when {
        room.status == RoomStatus.WAITING && room.isQuickMatch -> OnlinePhase.Searching(room.code)
        room.status == RoomStatus.WAITING -> OnlinePhase.Waiting(room.code)
        else -> OnlinePhase.Active(room)
    }

    private fun startObservingRoom(code: String, playerId: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeRoom(code)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            phase = OnlinePhase.Lobby,
                            isBusy = false,
                            errorMessage = err.message ?: "Connection lost."
                        )
                    }
                }
                .collect { room ->
                    if (room == null) {
                        activeRoomCode = null
                        lastObservedRoom = null
                        _uiState.update {
                            it.copy(
                                phase = OnlinePhase.Lobby,
                                errorMessage = "Room was closed by the host."
                            )
                        }
                        return@collect
                    }

                    val previous = lastObservedRoom
                    lastObservedRoom = room
                    emitFeedbackEvents(previous, room, playerId)

                    _uiState.update { it.copy(phase = phaseForRoom(room)) }
                }
        }
    }

    private fun emitFeedbackEvents(
        previous: OnlineRoom?,
        current: OnlineRoom,
        playerId: String
    ) {
        if (previous == null) return
        val localSymbol = current.symbolFor(playerId) ?: return

        val previousFilled = previous.board.count { it != null }
        val currentFilled = current.board.count { it != null }

        if (current.status == RoomStatus.FINISHED && previous.status == RoomStatus.PLAYING) {
            when {
                current.isDraw -> _events.tryEmit(GameEvent.Draw)
                current.winner == localSymbol -> _events.tryEmit(GameEvent.PlayerWon)
                current.winner != null -> _events.tryEmit(GameEvent.AiWon)
            }
            return
        }

        if (current.roundNumber == previous.roundNumber && currentFilled == previousFilled + 1) {
            val movedIndex = current.lastMoveIndex
            val movedMark = movedIndex?.let { current.board.getOrNull(it) }
            if (movedMark == localSymbol) {
                _events.tryEmit(GameEvent.PlayerMove)
            } else if (movedMark != null) {
                _events.tryEmit(GameEvent.AiMove)
            }
        }
    }

    override fun onCleared() {
        observeJob?.cancel()
        super.onCleared()
    }
}
