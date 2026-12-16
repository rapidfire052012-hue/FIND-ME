package com.example.data.model

import android.location.Location
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.max
import kotlin.math.roundToInt

enum class LobbyStatus {
    WAITING,
    ACTIVE,
    FINISHED;

    companion object {
        fun fromRaw(raw: String): LobbyStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class PlayerRole {
    HUNTER,
    RUNNER;

    companion object {
        fun fromRaw(raw: String): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: RUNNER
    }
}

enum class PlayerGameStatus {
    ACTIVE,
    CAUGHT;

    companion object {
        fun fromRaw(raw: String): PlayerGameStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class WinnerTeam {
    NONE,
    HUNTERS,
    RUNNERS;

    companion object {
        fun fromRaw(raw: String): WinnerTeam = when (raw) {
            "HUNTERS" -> HUNTERS
            "RUNNERS" -> RUNNERS
            else -> NONE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Lobby(
    @DocumentId val id: String = "",
    val code: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val status: String = LobbyStatus.WAITING.name,
    val initialRadiusMeters: Long = 300L,
    val centerLat: Double = 0.0,
    val centerLng: Double = 0.0,
    val maxHunters: Long = 2L,
    val targetRunners: Long = 6L,
    val runnerPingIntervalSec: Long = 30L,
    val hunterPingIntervalSec: Long = 80L,
    val zoneShrinkIntervalSec: Long = 180L,
    val winnerTeam: String = "",
    @ServerTimestamp val matchStartedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lobbyStatus: LobbyStatus get() = LobbyStatus.fromRaw(status)
    val winner: WinnerTeam get() = WinnerTeam.fromRaw(winnerTeam)
}

@Keep
@IgnoreExtraProperties
data class LobbyPlayer(
    @DocumentId val id: String = "",
    val uid: String = "",
    val lobbyId: String = "",
    val displayName: String = "",
    val role: String = PlayerRole.RUNNER.name,
    val status: String = PlayerGameStatus.ACTIVE.name,
    val catchCode: String = "",
    val caughtByUid: String = "",
    val caughtByName: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val pingLat: Double = 0.0,
    val pingLng: Double = 0.0,
    val hasLocation: Boolean = false,
    val outsideZone: Boolean = false,
    @ServerTimestamp val lastPingAt: Timestamp? = null,
    @ServerTimestamp val caughtAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val playerRole: PlayerRole get() = PlayerRole.fromRaw(role)
    val gameStatus: PlayerGameStatus get() = PlayerGameStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class JoinedLobbyRef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lobbyCode: String = "",
    val hostName: String = "",
    val role: String = PlayerRole.RUNNER.name,
    val status: String = LobbyStatus.WAITING.name,
    val initialRadiusMeters: Long = 300L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lobbyStatus: LobbyStatus get() = LobbyStatus.fromRaw(status)
    val playerRole: PlayerRole get() = PlayerRole.fromRaw(role)
}

data class ZoneShrinkState(
    val stage: Int,
    val currentRadiusMeters: Int,
    val nextRadiusMeters: Int,
    val secondsUntilNextShrink: Long,
    val elapsedSeconds: Long,
    val isFinalStage: Boolean
)

object GameZoneMath {
    val ALLOWED_RADII = listOf(200, 300, 400, 500)
    const val MIN_PLAYERS_TO_START = 3
    const val MAX_HUNTERS_LIMIT = 8
    const val RUNNER_PING_INTERVAL_SEC = 30L
    const val HUNTER_PING_INTERVAL_SEC = 80L // 1 min 20 sec
    const val ZONE_SHRINK_INTERVAL_SEC = 180L // 3 min

    fun distanceAndBearing(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): Pair<Float, Float> {
        val results = FloatArray(2)
        Location.distanceBetween(fromLat, fromLng, toLat, toLng, results)
        val bearing = ((results[1] % 360f) + 360f) % 360f
        return results[0] to bearing
    }

    fun compassDirection(bearingDeg: Float): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((bearingDeg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    fun radiusForStage(initialRadiusMeters: Int, stage: Int): Int {
        val factor = when {
            stage <= 0 -> 1.0
            stage == 1 -> 0.75
            stage == 2 -> 0.50
            stage == 3 -> 0.30
            else -> 0.15
        }
        return max(35, (initialRadiusMeters * factor).roundToInt())
    }

    fun computeShrinkState(
        initialRadiusMeters: Int,
        matchStartedAtMillis: Long?,
        nowMillis: Long,
        shrinkIntervalSec: Long = ZONE_SHRINK_INTERVAL_SEC
    ): ZoneShrinkState {
        if (matchStartedAtMillis == null || shrinkIntervalSec <= 0L) {
            return ZoneShrinkState(
                stage = 0,
                currentRadiusMeters = initialRadiusMeters,
                nextRadiusMeters = radiusForStage(initialRadiusMeters, 1),
                secondsUntilNextShrink = shrinkIntervalSec,
                elapsedSeconds = 0L,
                isFinalStage = false
            )
        }
        val elapsedSec = max(0L, (nowMillis - matchStartedAtMillis) / 1000L)
        val stage = (elapsedSec / shrinkIntervalSec).toInt().coerceAtMost(4)
        val currentRadius = radiusForStage(initialRadiusMeters, stage)
        val nextRadius = radiusForStage(initialRadiusMeters, (stage + 1).coerceAtMost(4))
        val isFinal = stage >= 4
        val secondsRemaining = if (isFinal) 0L else shrinkIntervalSec - (elapsedSec % shrinkIntervalSec)
        return ZoneShrinkState(
            stage = stage,
            currentRadiusMeters = currentRadius,
            nextRadiusMeters = nextRadius,
            secondsUntilNextShrink = secondsRemaining,
            elapsedSeconds = elapsedSec,
            isFinalStage = isFinal
        )
    }

    fun formatMmSs(totalSeconds: Long): String {
        val clamped = max(0L, totalSeconds)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return "%02d:%02d".format(mins, secs)
    }
}
