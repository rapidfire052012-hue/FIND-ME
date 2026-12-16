package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.GameZoneMath
import com.example.data.model.JoinedLobbyRef
import com.example.data.model.Lobby
import com.example.data.model.LobbyPlayer
import com.example.data.model.LobbyStatus
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class FindMeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isEmpty()) "Agent" else trimmed.take(40)
    }

    private fun generateLobbyCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun generateCatchCode(): String =
        Random.nextInt(1000, 10000).toString()

    fun observeJoinedLobbies(userId: String): Flow<List<JoinedLobbyRef>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/joinedLobbies"
        emitAll(
            db.collection("users").document(uid).collection("joinedLobbies")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        JoinedLobbyRef::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLobby(lobbyCode: String): Flow<Lobby?> = flow {
        val uid = requireUserId()
        val code = lobbyCode.trim().uppercase()
        val path = "lobbies/$code"
        emitAll(
            db.collection("lobbies").document(code)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(Lobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePlayers(lobbyCode: String): Flow<List<LobbyPlayer>> = flow {
        val uid = requireUserId()
        val code = lobbyCode.trim().uppercase()
        val path = "lobbies/$code/players"
        emitAll(
            db.collection("lobbies").document(code).collection("players")
                .whereEqualTo("lobbyId", code)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LobbyPlayer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<LobbyPlayer> { it.role }.thenBy { it.displayName.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createLobby(
        hostDisplayName: String,
        initialRadiusMeters: Int,
        maxHunters: Int,
        targetRunners: Int,
        centerLat: Double,
        centerLng: Double,
        hasLocation: Boolean
    ): Result<String> {
        var docPath = "lobbies"
        return try {
            val uid = requireUserId()
            val safeName = sanitizeName(hostDisplayName)
            val safeRadius = if (initialRadiusMeters in GameZoneMath.ALLOWED_RADII) initialRadiusMeters else 300
            val safeHunters = maxHunters.coerceIn(1, GameZoneMath.MAX_HUNTERS_LIMIT)
            val safeRunners = targetRunners.coerceIn(1, 50)
            val safeLat = centerLat.coerceIn(-90.0, 90.0)
            val safeLng = centerLng.coerceIn(-180.0, 180.0)

            var chosenCode = ""
            repeat(5) {
                val candidate = generateLobbyCode()
                val existing = db.collection("lobbies").document(candidate).get().await()
                if (!existing.exists()) {
                    chosenCode = candidate
                    return@repeat
                }
            }
            if (chosenCode.isEmpty()) {
                return Result.failure(IllegalStateException("Could not allocate a unique lobby code. Please retry."))
            }

            docPath = "lobbies/$chosenCode"
            val lobbyPayload = mapOf(
                "code" to chosenCode,
                "hostUid" to uid,
                "hostName" to safeName,
                "status" to LobbyStatus.WAITING.name,
                "initialRadiusMeters" to safeRadius.toLong(),
                "centerLat" to safeLat,
                "centerLng" to safeLng,
                "maxHunters" to safeHunters.toLong(),
                "targetRunners" to safeRunners.toLong(),
                "runnerPingIntervalSec" to GameZoneMath.RUNNER_PING_INTERVAL_SEC,
                "hunterPingIntervalSec" to GameZoneMath.HUNTER_PING_INTERVAL_SEC,
                "zoneShrinkIntervalSec" to GameZoneMath.ZONE_SHRINK_INTERVAL_SEC,
                "winnerTeam" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val playerPayload = mapOf(
                "uid" to uid,
                "lobbyId" to chosenCode,
                "displayName" to safeName,
                "role" to PlayerRole.HUNTER.name,
                "status" to PlayerGameStatus.ACTIVE.name,
                "catchCode" to generateCatchCode(),
                "caughtByUid" to "",
                "caughtByName" to "",
                "lat" to safeLat,
                "lng" to safeLng,
                "pingLat" to safeLat,
                "pingLng" to safeLng,
                "hasLocation" to hasLocation,
                "outsideZone" to false,
                "lastPingAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val refPayload = mapOf(
                "userId" to uid,
                "lobbyCode" to chosenCode,
                "hostName" to safeName,
                "role" to PlayerRole.HUNTER.name,
                "status" to LobbyStatus.WAITING.name,
                "initialRadiusMeters" to safeRadius.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.collection("lobbies").document(chosenCode).set(lobbyPayload).await()
            db.collection("lobbies").document(chosenCode)
                .collection("players").document(uid).set(playerPayload).await()
            db.collection("users").document(uid)
                .collection("joinedLobbies").document(chosenCode).set(refPayload).await()

            Result.success(chosenCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLobby(
        rawCode: String,
        displayName: String,
        lat: Double,
        lng: Double,
        hasLocation: Boolean
    ): Result<String> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length < 4 || code.length > 12) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character lobby code."))
        }
        var docPath = "lobbies/$code"
        return try {
            val uid = requireUserId()
            val safeName = sanitizeName(displayName)
            val safeLat = lat.coerceIn(-90.0, 90.0)
            val safeLng = lng.coerceIn(-180.0, 180.0)

            val lobbySnap = db.collection("lobbies").document(code).get().await()
            if (!lobbySnap.exists()) {
                return Result.failure(IllegalStateException("Lobby \"$code\" not found. Check the code and try again."))
            }
            val lobby = lobbySnap.toObject(Lobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read lobby data."))

            val playerRef = db.collection("lobbies").document(code).collection("players").document(uid)
            val existingPlayer = playerRef.get().await()

            if (!existingPlayer.exists()) {
                if (lobby.lobbyStatus != LobbyStatus.WAITING) {
                    return Result.failure(IllegalStateException("Match \"$code\" has already started or ended."))
                }

                docPath = playerRef.path
                val playerPayload = mapOf(
                    "uid" to uid,
                    "lobbyId" to code,
                    "displayName" to safeName,
                    "role" to PlayerRole.RUNNER.name,
                    "status" to PlayerGameStatus.ACTIVE.name,
                    "catchCode" to "",
                    "caughtByUid" to "",
                    "caughtByName" to "",
                    "lat" to safeLat,
                    "lng" to safeLng,
                    "pingLat" to safeLat,
                    "pingLng" to safeLng,
                    "hasLocation" to hasLocation,
                    "outsideZone" to false,
                    "lastPingAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                playerRef.set(playerPayload).await()
            }

            val joinedRefDoc = db.collection("users").document(uid).collection("joinedLobbies").document(code)
            val joinedSnap = joinedRefDoc.get().await()
            if (!joinedSnap.exists()) {
                joinedRefDoc.set(
                    mapOf(
                        "userId" to uid,
                        "lobbyCode" to code,
                        "hostName" to sanitizeName(lobby.hostName),
                        "role" to (existingPlayer.getString("role") ?: PlayerRole.RUNNER.name),
                        "status" to lobby.status,
                        "initialRadiusMeters" to lobby.initialRadiusMeters,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                joinedRefDoc.update(
                    mapOf(
                        "status" to lobby.status,
                        "initialRadiusMeters" to lobby.initialRadiusMeters,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLobbySettings(
        lobbyCode: String,
        initialRadiusMeters: Int,
        maxHunters: Int,
        targetRunners: Int,
        centerLat: Double,
        centerLng: Double
    ): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        val docPath = "lobbies/$code"
        return try {
            requireUserId()
            val safeRadius = if (initialRadiusMeters in GameZoneMath.ALLOWED_RADII) initialRadiusMeters else 300
            db.collection("lobbies").document(code).update(
                mapOf(
                    "initialRadiusMeters" to safeRadius.toLong(),
                    "maxHunters" to maxHunters.coerceIn(1, GameZoneMath.MAX_HUNTERS_LIMIT).toLong(),
                    "targetRunners" to targetRunners.coerceIn(1, 50).toLong(),
                    "centerLat" to centerLat.coerceIn(-90.0, 90.0),
                    "centerLng" to centerLng.coerceIn(-180.0, 180.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPlayerRole(
        lobbyCode: String,
        targetUid: String,
        role: PlayerRole
    ): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        val docPath = "lobbies/$code/players/$targetUid"
        return try {
            requireUserId()
            val catchCode = if (role == PlayerRole.HUNTER) generateCatchCode() else ""
            db.collection("lobbies").document(code)
                .collection("players").document(targetUid)
                .update(
                    mapOf(
                        "role" to role.name,
                        "catchCode" to catchCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startMatch(
        lobbyCode: String,
        players: List<LobbyPlayer>,
        maxHunters: Int,
        centerLat: Double,
        centerLng: Double
    ): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        val docPath = "lobbies/$code"
        return try {
            requireUserId()
            if (players.size < GameZoneMath.MIN_PLAYERS_TO_START) {
                return Result.failure(
                    IllegalStateException("At least ${GameZoneMath.MIN_PLAYERS_TO_START} friends are required to start Find Me.")
                )
            }

            // Ensure balanced roles: 1..min(maxHunters, players.size - 1) hunters, rest runners
            val desiredHunters = maxHunters.coerceIn(1, minOf(GameZoneMath.MAX_HUNTERS_LIMIT, players.size - 1))
            val currentHunters = players.filter { it.playerRole == PlayerRole.HUNTER }.toMutableList()
            val currentRunners = players.filter { it.playerRole == PlayerRole.RUNNER }.toMutableList()

            val finalHunterUids = mutableSetOf<String>()
            currentHunters.take(desiredHunters).forEach { finalHunterUids.add(it.uid) }
            if (finalHunterUids.size < desiredHunters) {
                currentRunners.shuffled()
                    .take(desiredHunters - finalHunterUids.size)
                    .forEach { finalHunterUids.add(it.uid) }
            }

            val batch = db.batch()
            players.forEach { player ->
                val targetRole = if (player.uid in finalHunterUids) PlayerRole.HUNTER else PlayerRole.RUNNER
                val targetCode = if (targetRole == PlayerRole.HUNTER) {
                    player.catchCode.ifBlank { generateCatchCode() }
                } else {
                    ""
                }
                if (player.playerRole != targetRole || player.catchCode != targetCode || player.gameStatus != PlayerGameStatus.ACTIVE) {
                    val pRef = db.collection("lobbies").document(code).collection("players").document(player.uid)
                    batch.update(
                        pRef,
                        mapOf(
                            "role" to targetRole.name,
                            "catchCode" to targetCode,
                            "status" to PlayerGameStatus.ACTIVE.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val lobbyRef = db.collection("lobbies").document(code)
            batch.update(
                lobbyRef,
                mapOf(
                    "status" to LobbyStatus.ACTIVE.name,
                    "centerLat" to centerLat.coerceIn(-90.0, 90.0),
                    "centerLng" to centerLng.coerceIn(-180.0, 180.0),
                    "winnerTeam" to "",
                    "matchStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishPlayerLocation(
        lobbyCode: String,
        lat: Double,
        lng: Double,
        hasLocation: Boolean,
        outsideZone: Boolean
    ): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        var docPath = "lobbies/$code/players"
        return try {
            val uid = requireUserId()
            val ref = db.collection("lobbies").document(code).collection("players").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "lat" to lat.coerceIn(-90.0, 90.0),
                    "lng" to lng.coerceIn(-180.0, 180.0),
                    "pingLat" to lat.coerceIn(-90.0, 90.0),
                    "pingLng" to lng.coerceIn(-180.0, 180.0),
                    "hasLocation" to hasLocation,
                    "outsideZone" to outsideZone,
                    "lastPingAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitCatchCode(
        lobbyCode: String,
        enteredCode: String,
        hunters: List<LobbyPlayer>
    ): Result<String> {
        val code = lobbyCode.trim().uppercase()
        val trimmed = enteredCode.trim()
        if (trimmed.length != 4 || !trimmed.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter the 4-digit catch code shown on the hunter's phone."))
        }
        val matchedHunter = hunters.firstOrNull {
            it.playerRole == PlayerRole.HUNTER && it.catchCode == trimmed
        } ?: return Result.failure(
            IllegalArgumentException("Code \"$trimmed\" doesn't match any hunter in this lobby.")
        )

        var docPath = "lobbies/$code/players"
        return try {
            val uid = requireUserId()
            val ref = db.collection("lobbies").document(code).collection("players").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to PlayerGameStatus.CAUGHT.name,
                    "caughtByUid" to matchedHunter.uid,
                    "caughtByName" to sanitizeName(matchedHunter.displayName),
                    "caughtAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(matchedHunter.displayName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun finishMatch(lobbyCode: String, winnerTeam: String): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        val docPath = "lobbies/$code"
        return try {
            val uid = requireUserId()
            val safeWinner = if (winnerTeam == "HUNTERS") "HUNTERS" else "RUNNERS"
            db.collection("lobbies").document(code).update(
                mapOf(
                    "status" to LobbyStatus.FINISHED.name,
                    "winnerTeam" to safeWinner,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            try {
                db.collection("users").document(uid).collection("joinedLobbies").document(code).update(
                    mapOf(
                        "status" to LobbyStatus.FINISHED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Best effort sync on user ref
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncJoinedLobbyRef(lobbyCode: String, lobby: Lobby, myRole: PlayerRole): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("joinedLobbies").document(code)
            docPath = ref.path
            ref.update(
                mapOf(
                    "hostName" to sanitizeName(lobby.hostName),
                    "role" to myRole.name,
                    "status" to lobby.status,
                    "initialRadiusMeters" to lobby.initialRadiusMeters,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveLobby(lobbyCode: String): Result<Unit> {
        val code = lobbyCode.trim().uppercase()
        var docPath = "lobbies/$code/players"
        return try {
            val uid = requireUserId()
            val ref = db.collection("lobbies").document(code).collection("players").document(uid)
            docPath = ref.path
            ref.delete().await()
            try {
                db.collection("users").document(uid).collection("joinedLobbies").document(code).delete().await()
            } catch (_: Exception) {
                // Best effort cleanup
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
