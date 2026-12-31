package com.example.tictactoexo.online

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface OnlineGameRepository {
    val isConfigured: Boolean
    suspend fun ensureSignedIn(): String
    suspend fun createRoom(hostId: String, isQuickMatch: Boolean = false): OnlineRoom
    suspend fun joinRoom(code: String, guestId: String): OnlineRoom
    suspend fun findRandomMatch(playerId: String): OnlineRoom
    suspend fun cancelMatchmaking(roomCode: String, playerId: String)
    fun observeRoom(code: String): Flow<OnlineRoom?>
    suspend fun makeMove(code: String, playerId: String, index: Int)
    suspend fun requestRematch(code: String, playerId: String)
    suspend fun leaveRoom(code: String, playerId: String, isHost: Boolean)
}

class FirebaseOnlineGameRepository(private val context: Context) : OnlineGameRepository {

    override val isConfigured: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val roomsRef
        get() = FirebaseDatabase.getInstance().getReference(ROOMS_NODE)

    private val waitingRef
        get() = FirebaseDatabase.getInstance().getReference(MATCHMAKING_NODE).child(WAITING_NODE)

    override suspend fun ensureSignedIn(): String {
        check(isConfigured) {
            "Firebase is not configured yet. Add google-services.json to enable online play."
        }
        val currentUser = auth.currentUser
        if (currentUser != null) return currentUser.uid

        val result = auth.signInAnonymously().await()
        return result.user?.uid ?: error("Anonymous sign-in succeeded without a user ID.")
    }

    override suspend fun createRoom(hostId: String, isQuickMatch: Boolean): OnlineRoom {
        check(isConfigured) {
            "Firebase is not configured yet. Add google-services.json to enable online play."
        }

        // Retry up to 5 times in the rare event of a room code collision
        repeat(5) {
            val code = RoomCodeGenerator.generate()
            val candidate = OnlineRoom(
                code = code,
                hostId = hostId,
                hostConnected = true,
                guestConnected = false,
                status = RoomStatus.WAITING,
                isQuickMatch = isQuickMatch,
                updatedAt = System.currentTimeMillis()
            )

            val created = runRoomTransaction(code) { currentData ->
                if (currentData.value != null) {
                    Transaction.abort()
                } else {
                    currentData.value = OnlineRoomCodec.toMap(candidate)
                    Transaction.success(currentData)
                }
            }

            if (created != null) {
                roomsRef.child(code).child("hostConnected").onDisconnect().setValue(false)
                return created
            }
        }
        error("Could not create a unique room code. Please try again.")
    }

    override suspend fun joinRoom(code: String, guestId: String): OnlineRoom {
        check(isConfigured) {
            "Firebase is not configured yet. Add google-services.json to enable online play."
        }

        val normalized = RoomCodeGenerator.normalize(code)
        require(RoomCodeGenerator.isValid(normalized)) {
            "Enter a valid 5-character room code."
        }

        var failureReason: String? = null
        val joined = runRoomTransaction(normalized) { currentData ->
            val raw = currentData.value as? Map<*, *>
            if (raw == null) {
                failureReason = "Room $normalized not found."
                return@runRoomTransaction Transaction.abort()
            }
            val room = OnlineRoomCodec.fromMap(normalized, raw)
            val now = System.currentTimeMillis()

            val updated = when {
                // Allow rejoining if this player is already host or guest
                room.hostId == guestId -> room.copy(hostConnected = true, updatedAt = now)
                room.guestId == guestId -> room.copy(guestConnected = true, updatedAt = now)
                room.status == RoomStatus.WAITING && room.guestId.isEmpty() -> room.copy(
                    guestId = guestId,
                    guestConnected = true,
                    status = RoomStatus.PLAYING,
                    updatedAt = now
                )
                else -> {
                    failureReason = "Room $normalized is already full."
                    return@runRoomTransaction Transaction.abort()
                }
            }
            currentData.value = OnlineRoomCodec.toMap(updated)
            Transaction.success(currentData)
        }

        if (joined == null) {
            error(failureReason ?: "Could not join room $normalized.")
        }

        val presenceField = if (joined.isHost(guestId)) "hostConnected" else "guestConnected"
        roomsRef.child(normalized).child(presenceField).onDisconnect().setValue(false)
        return joined
    }

    override suspend fun findRandomMatch(playerId: String): OnlineRoom {
        check(isConfigured) {
            "Firebase is not configured yet. Add google-services.json to enable online play."
        }

        // Retry up to 3 times if a paired host cancelled milliseconds earlier
        repeat(3) {
            val myRoom = createRoom(hostId = playerId, isQuickMatch = true)
            val decision = runMatchmakingTransaction(playerId, myRoom.code)

            when (decision) {
                is MatchmakingDecision.EnqueueSelf -> {
                    waitingRef.onDisconnect().removeValue()
                    return myRoom
                }
                is MatchmakingDecision.PairWith -> {
                    // Clean up the unused temporary room we pre-created before pairing
                    runCatching {
                        roomsRef.child(myRoom.code).child("hostConnected").onDisconnect().cancel().await()
                        roomsRef.child(myRoom.code).removeValue().await()
                    }
                    val joined = runCatching { joinRoom(decision.targetRoomCode, playerId) }.getOrNull()
                    if (joined != null) {
                        return joined
                    }
                }
            }
        }
        error("Could not find an opponent right now. Please try again.")
    }

    override suspend fun cancelMatchmaking(roomCode: String, playerId: String) {
        if (!isConfigured) return
        runCatching {
            waitingRef.onDisconnect().cancel().await()
            clearWaitingSlotIfOwnedBy(playerId)
        }
        leaveRoom(roomCode, playerId, isHost = true)
    }

    private suspend fun runMatchmakingTransaction(
        playerId: String,
        myRoomCode: String
    ): MatchmakingDecision = suspendCancellableCoroutine { continuation ->
        var decided: MatchmakingDecision? = null
        waitingRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                // Reset on every retry attempt to avoid stale decisions
                decided = null
                val raw = currentData.value as? Map<*, *>
                val slot = MatchmakingSlot.fromMap(raw)
                val decision = MatchmakingQueue.decide(
                    currentSlot = slot,
                    localPlayerId = playerId,
                    myRoomCode = myRoomCode,
                    nowMs = System.currentTimeMillis()
                )
                decided = decision
                currentData.value = when (decision) {
                    is MatchmakingDecision.EnqueueSelf -> decision.slot.toMap()
                    is MatchmakingDecision.PairWith -> null
                }
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (!continuation.isActive) return
                when {
                    error != null -> {
                        val message = if (error.code == DatabaseError.PERMISSION_DENIED) {
                            "Update Firebase Realtime Database rules to add matchmaking/waiting (see README.md)."
                        } else {
                            error.message
                        }
                        continuation.resumeWithException(IllegalStateException(message, error.toException()))
                    }
                    !committed || decided == null -> continuation.resumeWithException(
                        IllegalStateException("Matchmaking queue busy. Please try again.")
                    )
                    else -> continuation.resume(decided!!)
                }
            }
        })
    }

    private suspend fun clearWaitingSlotIfOwnedBy(playerId: String) =
        suspendCancellableCoroutine { continuation ->
            waitingRef.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val slot = MatchmakingSlot.fromMap(currentData.value as? Map<*, *>)
                    if (slot?.hostId == playerId) {
                        currentData.value = null
                    }
                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) {
                    if (continuation.isActive) continuation.resume(Unit)
                }
            })
        }

    override fun observeRoom(code: String): Flow<OnlineRoom?> = callbackFlow {
        val ref = roomsRef.child(code)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val raw = snapshot.value as? Map<*, *>
                if (raw == null) {
                    trySend(null)
                } else {
                    trySend(OnlineRoomCodec.fromMap(code, raw))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun makeMove(code: String, playerId: String, index: Int) {
        val now = System.currentTimeMillis()
        runRoomTransaction(code) { currentData ->
            val raw = currentData.value as? Map<*, *> ?: return@runRoomTransaction Transaction.abort()
            val room = OnlineRoomCodec.fromMap(code, raw)
            val updated = OnlineRoomCodec.applyMove(room, playerId, index, now)
                ?: return@runRoomTransaction Transaction.abort()
            currentData.value = OnlineRoomCodec.toMap(updated)
            Transaction.success(currentData)
        }
    }

    override suspend fun requestRematch(code: String, playerId: String) {
        val now = System.currentTimeMillis()
        runRoomTransaction(code) { currentData ->
            val raw = currentData.value as? Map<*, *> ?: return@runRoomTransaction Transaction.abort()
            val room = OnlineRoomCodec.fromMap(code, raw)
            val updated = OnlineRoomCodec.applyRematchRequest(room, playerId, now)
                ?: return@runRoomTransaction Transaction.abort()
            currentData.value = OnlineRoomCodec.toMap(updated)
            Transaction.success(currentData)
        }
    }

    override suspend fun leaveRoom(code: String, playerId: String, isHost: Boolean) {
        if (!isConfigured) return
        val roomRef = roomsRef.child(code)
        val presenceField = if (isHost) "hostConnected" else "guestConnected"
        runCatching {
            roomRef.child(presenceField).onDisconnect().cancel().await()
            val snapshot = roomRef.get().await()
            val raw = snapshot.value as? Map<*, *> ?: return
            val room = OnlineRoomCodec.fromMap(code, raw)
            val otherConnected = room.opponentConnected(playerId)
            if (room.status == RoomStatus.WAITING || !otherConnected) {
                // Clean up abandoned room immediately
                roomRef.removeValue().await()
            } else {
                roomRef.child(presenceField).setValue(false).await()
            }
        }
    }

    private suspend fun runRoomTransaction(
        code: String,
        handler: (MutableData) -> Transaction.Result
    ): OnlineRoom? = suspendCancellableCoroutine { continuation ->
        roomsRef.child(code).runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result =
                handler(currentData)

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (!continuation.isActive) return
                when {
                    error != null -> continuation.resumeWithException(error.toException())
                    !committed -> continuation.resume(null)
                    else -> {
                        val raw = currentData?.value as? Map<*, *>
                        continuation.resume(raw?.let { OnlineRoomCodec.fromMap(code, it) })
                    }
                }
            }
        })
    }

    companion object {
        private const val ROOMS_NODE = "rooms"
        private const val MATCHMAKING_NODE = "matchmaking"
        private const val WAITING_NODE = "waiting"
    }
}
