package com.example.ui.lobby

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.GameZoneMath
import com.example.data.model.Lobby
import com.example.data.model.LobbyPlayer
import com.example.data.model.LobbyStatus
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.data.model.ZoneShrinkState
import com.example.data.repository.FindMeRepository
import com.example.location.GpsFix
import com.example.location.LocationTracker
import com.example.location.TrailPoint
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface MatchStreamState {
    data object Loading : MatchStreamState
    data class Ready(val lobby: Lobby, val players: List<LobbyPlayer>) : MatchStreamState
    data object NotFound : MatchStreamState
    data class Error(val message: String) : MatchStreamState
}

data class GameLiveState(
    val currentFix: GpsFix? = null,
    val placeName: String? = null,
    val trailPoints: List<TrailPoint> = emptyList(),
    val compassHeadingDeg: Float? = null,
    val gpsPermissionGranted: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    val secondsUntilNextOwnPing: Long = 30L,
    val secondsUntilEnemyRadarRefresh: Long = 30L,
    val lastPingSentMillis: Long = 0L,
    val isSubmittingCatch: Boolean = false,
    val isActionInProgress: Boolean = false,
    val catchCodeInput: String = "",
    val catchSuccessMessage: String? = null,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val compassOrientedRadar: Boolean = false,
    val streetZoomMode: Boolean = false
)

class LobbyViewModel(
    private val repository: FindMeRepository,
    private val locationTracker: LocationTracker,
    private val lobbyCode: String,
    val currentUserId: String
) : ViewModel() {

    private val _liveState = MutableStateFlow(GameLiveState())
    val liveState: StateFlow<GameLiveState> = _liveState.asStateFlow()

    private val permissionFlow = MutableStateFlow(false)

    val matchState: StateFlow<MatchStreamState> = combine(
        repository.observeLobby(lobbyCode),
        repository.observePlayers(lobbyCode)
    ) { lobby, players ->
        if (lobby == null) MatchStreamState.NotFound
        else MatchStreamState.Ready(lobby, players)
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("LobbyVM", "Match stream error", rootError)
        emit(MatchStreamState.Error(rootError.message ?: "Failed to sync match"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MatchStreamState.Loading
    )

    private var lastPublishedPingEpochSec: Long = -1L
    private var lastSyncedLobbyStatus: String? = null
    private var initialWaitingFixPublished = false
    private var autoFinishedTriggered = false
    private var lastGeocodeLat: Double = 0.0
    private var lastGeocodeLng: Double = 0.0
    private var lastGeocodeAtMillis: Long = 0L

    init {
        // Real-time GPS stream
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            permissionFlow
                .flatMapLatest { granted ->
                    if (granted) locationTracker.observeLocation() else flowOf(null)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("LobbyVM", "GPS error: ${error.message}")
                }
                .collect { fix ->
                    if (fix != null) {
                        handleNewGpsFix(fix)
                    }
                }
        }

        // Device compass azimuth stream
        viewModelScope.launch {
            locationTracker.observeCompassHeading()
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { deg ->
                    _liveState.update { it.copy(compassHeadingDeg = deg) }
                }
        }

        // 1-second game clock for zone shrink countdown, radar sweep timers, and ping cadence
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val currentMatch = matchState.value
                if (currentMatch is MatchStreamState.Ready) {
                    handleGameTick(currentMatch.lobby, currentMatch.players, now)
                } else {
                    _liveState.update { it.copy(nowMillis = now) }
                }
                delay(1000L)
            }
        }
    }

    private fun handleNewGpsFix(fix: GpsFix) {
        _liveState.update { state ->
            val updatedTrail = if (fix.accuracyMeters <= 35f) {
                val last = state.trailPoints.lastOrNull()
                val movedEnough = if (last == null) {
                    true
                } else {
                    GameZoneMath.distanceAndBearing(
                        last.latitude, last.longitude, fix.latitude, fix.longitude
                    ).first >= 3f
                }
                if (movedEnough) {
                    (state.trailPoints + TrailPoint(fix.latitude, fix.longitude, fix.timestampMillis)).takeLast(80)
                } else {
                    state.trailPoints
                }
            } else {
                state.trailPoints
            }
            state.copy(currentFix = fix, trailPoints = updatedTrail)
        }

        val now = System.currentTimeMillis()
        val movedFromGeocode = if (lastGeocodeAtMillis == 0L) {
            Float.MAX_VALUE
        } else {
            GameZoneMath.distanceAndBearing(lastGeocodeLat, lastGeocodeLng, fix.latitude, fix.longitude).first
        }
        if (lastGeocodeAtMillis == 0L || movedFromGeocode >= 40f || (now - lastGeocodeAtMillis) >= 25_000L) {
            lastGeocodeLat = fix.latitude
            lastGeocodeLng = fix.longitude
            lastGeocodeAtMillis = now
            viewModelScope.launch {
                val resolved = locationTracker.resolvePlaceName(fix.latitude, fix.longitude)
                if (!resolved.isNullOrBlank()) {
                    _liveState.update { it.copy(placeName = resolved) }
                }
            }
        }
    }

    private fun handleGameTick(lobby: Lobby, players: List<LobbyPlayer>, nowMillis: Long) {
        val me = players.firstOrNull { it.uid == currentUserId }
        val fix = _liveState.value.currentFix

        // Sync user's joinedLobbies status ref when lobby transitions
        if (me != null && lastSyncedLobbyStatus != lobby.status) {
            lastSyncedLobbyStatus = lobby.status
            viewModelScope.launch {
                repository.syncJoinedLobbyRef(lobbyCode, lobby, me.playerRole)
            }
        }

        // Publish initial GPS fix while waiting in lobby
        if (lobby.lobbyStatus == LobbyStatus.WAITING && fix != null && !initialWaitingFixPublished && me != null) {
            initialWaitingFixPublished = true
            viewModelScope.launch {
                repository.publishPlayerLocation(
                    lobbyCode = lobbyCode,
                    lat = fix.latitude,
                    lng = fix.longitude,
                    hasLocation = true,
                    outsideZone = false
                )
            }
        }

        val startMillis = lobby.matchStartedAt?.toDate()?.time
        val shrinkState = GameZoneMath.computeShrinkState(
            initialRadiusMeters = lobby.initialRadiusMeters.toInt(),
            matchStartedAtMillis = startMillis,
            nowMillis = nowMillis,
            shrinkIntervalSec = lobby.zoneShrinkIntervalSec
        )

        var ownIntervalSec = GameZoneMath.RUNNER_PING_INTERVAL_SEC
        var enemyIntervalSec = GameZoneMath.HUNTER_PING_INTERVAL_SEC
        if (me?.playerRole == PlayerRole.HUNTER) {
            ownIntervalSec = lobby.hunterPingIntervalSec.coerceAtLeast(10L)
            enemyIntervalSec = lobby.runnerPingIntervalSec.coerceAtLeast(10L)
        } else {
            ownIntervalSec = lobby.runnerPingIntervalSec.coerceAtLeast(10L)
            enemyIntervalSec = lobby.hunterPingIntervalSec.coerceAtLeast(10L)
        }

        val elapsedSec = shrinkState.elapsedSeconds
        val ownNext = if (lobby.lobbyStatus == LobbyStatus.ACTIVE && startMillis != null) {
            ownIntervalSec - (elapsedSec % ownIntervalSec)
        } else ownIntervalSec

        val enemyNext = if (lobby.lobbyStatus == LobbyStatus.ACTIVE && startMillis != null) {
            enemyIntervalSec - (elapsedSec % enemyIntervalSec)
        } else enemyIntervalSec

        _liveState.update {
            it.copy(
                nowMillis = nowMillis,
                secondsUntilNextOwnPing = ownNext,
                secondsUntilEnemyRadarRefresh = enemyNext
            )
        }

        // Publish player's GPS ping strictly on the game interval (30s for Runners, 80s for Hunters)
        if (lobby.lobbyStatus == LobbyStatus.ACTIVE && startMillis != null && me != null && fix != null && me.gameStatus == PlayerGameStatus.ACTIVE) {
            val currentWindow = elapsedSec / ownIntervalSec
            if (currentWindow != lastPublishedPingEpochSec) {
                lastPublishedPingEpochSec = currentWindow
                val (distFromCenter, _) = GameZoneMath.distanceAndBearing(
                    lobby.centerLat, lobby.centerLng, fix.latitude, fix.longitude
                )
                val isOutside = distFromCenter > shrinkState.currentRadiusMeters
                viewModelScope.launch {
                    repository.publishPlayerLocation(
                        lobbyCode = lobbyCode,
                        lat = fix.latitude,
                        lng = fix.longitude,
                        hasLocation = true,
                        outsideZone = isOutside
                    ).onSuccess {
                        _liveState.update { it.copy(lastPingSentMillis = System.currentTimeMillis()) }
                    }
                }
            }
        }

        // Auto-finish match if all runners are caught
        if (lobby.lobbyStatus == LobbyStatus.ACTIVE && !autoFinishedTriggered) {
            val runners = players.filter { it.playerRole == PlayerRole.RUNNER }
            if (runners.isNotEmpty() && runners.all { it.gameStatus == PlayerGameStatus.CAUGHT }) {
                autoFinishedTriggered = true
                viewModelScope.launch {
                    repository.finishMatch(lobbyCode, "HUNTERS")
                }
            }
        }
    }

    fun onLocationPermissionChanged(granted: Boolean) {
        permissionFlow.value = granted
        _liveState.update { it.copy(gpsPermissionGranted = granted) }
    }

    fun toggleRadarOrientation() {
        _liveState.update { it.copy(compassOrientedRadar = !it.compassOrientedRadar) }
    }

    fun toggleStreetZoom() {
        _liveState.update { it.copy(streetZoomMode = !it.streetZoomMode) }
    }

    fun updateZoneSettings(radiusMeters: Int, maxHunters: Int, targetRunners: Int, useCurrentGpsCenter: Boolean) {
        val currentMatch = matchState.value as? MatchStreamState.Ready ?: return
        val fix = _liveState.value.currentFix
        val lat = if (useCurrentGpsCenter && fix != null) fix.latitude else currentMatch.lobby.centerLat
        val lng = if (useCurrentGpsCenter && fix != null) fix.longitude else currentMatch.lobby.centerLng

        viewModelScope.launch {
            _liveState.update { it.copy(isActionInProgress = true, errorMessage = null) }
            repository.updateLobbySettings(
                lobbyCode = lobbyCode,
                initialRadiusMeters = radiusMeters,
                maxHunters = maxHunters,
                targetRunners = targetRunners,
                centerLat = lat,
                centerLng = lng
            ).onSuccess {
                if (useCurrentGpsCenter && fix != null) {
                    _liveState.update { it.copy(bannerMessage = "Zone center pinned to your current GPS!") }
                }
            }.onFailure { err ->
                _liveState.update { it.copy(errorMessage = err.message ?: "Failed to update settings") }
            }
            _liveState.update { it.copy(isActionInProgress = false) }
        }
    }

    fun togglePlayerRole(player: LobbyPlayer) {
        val nextRole = if (player.playerRole == PlayerRole.HUNTER) PlayerRole.RUNNER else PlayerRole.HUNTER
        viewModelScope.launch {
            repository.setPlayerRole(lobbyCode, player.uid, nextRole)
                .onFailure { err ->
                    _liveState.update { it.copy(errorMessage = err.message ?: "Unable to switch role") }
                }
        }
    }

    fun startMatch() {
        val currentMatch = matchState.value as? MatchStreamState.Ready ?: return
        val fix = _liveState.value.currentFix
        val centerLat = if (currentMatch.lobby.centerLat != 0.0 || currentMatch.lobby.centerLng != 0.0) {
            currentMatch.lobby.centerLat
        } else {
            fix?.latitude ?: 0.0
        }
        val centerLng = if (currentMatch.lobby.centerLat != 0.0 || currentMatch.lobby.centerLng != 0.0) {
            currentMatch.lobby.centerLng
        } else {
            fix?.longitude ?: 0.0
        }

        viewModelScope.launch {
            _liveState.update { it.copy(isActionInProgress = true, errorMessage = null) }
            repository.startMatch(
                lobbyCode = lobbyCode,
                players = currentMatch.players,
                maxHunters = currentMatch.lobby.maxHunters.toInt(),
                centerLat = centerLat,
                centerLng = centerLng
            ).onFailure { err ->
                _liveState.update { it.copy(errorMessage = err.message ?: "Unable to start match") }
            }
            _liveState.update { it.copy(isActionInProgress = false) }
        }
    }

    fun forcePublishPingNow() {
        val currentMatch = matchState.value as? MatchStreamState.Ready ?: return
        val fix = _liveState.value.currentFix ?: return
        val shrinkState = computeShrinkState(currentMatch.lobby)
        val (dist, _) = GameZoneMath.distanceAndBearing(
            currentMatch.lobby.centerLat, currentMatch.lobby.centerLng,
            fix.latitude, fix.longitude
        )
        viewModelScope.launch {
            repository.publishPlayerLocation(
                lobbyCode = lobbyCode,
                lat = fix.latitude,
                lng = fix.longitude,
                hasLocation = true,
                outsideZone = dist > shrinkState.currentRadiusMeters
            ).onSuccess {
                _liveState.update {
                    it.copy(
                        lastPingSentMillis = System.currentTimeMillis(),
                        bannerMessage = "GPS ping broadcasted to lobby"
                    )
                }
            }
        }
    }

    fun onCatchCodeInputChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _liveState.update { it.copy(catchCodeInput = digits, errorMessage = null) }
    }

    fun submitCatchCode() {
        val currentMatch = matchState.value as? MatchStreamState.Ready ?: return
        val code = _liveState.value.catchCodeInput
        val hunters = currentMatch.players.filter { it.playerRole == PlayerRole.HUNTER }
        viewModelScope.launch {
            _liveState.update { it.copy(isSubmittingCatch = true, errorMessage = null) }
            repository.submitCatchCode(lobbyCode, code, hunters)
                .onSuccess { hunterName ->
                    _liveState.update {
                        it.copy(
                            isSubmittingCatch = false,
                            catchCodeInput = "",
                            catchSuccessMessage = "Caught by $hunterName! Honesty verified."
                        )
                    }
                }
                .onFailure { err ->
                    _liveState.update {
                        it.copy(
                            isSubmittingCatch = false,
                            errorMessage = err.message ?: "Invalid catch code"
                        )
                    }
                }
        }
    }

    fun endMatchRunnersWin() {
        viewModelScope.launch {
            _liveState.update { it.copy(isActionInProgress = true, errorMessage = null) }
            repository.finishMatch(lobbyCode, "RUNNERS")
                .onFailure { err ->
                    _liveState.update { it.copy(errorMessage = err.message ?: "Failed to finish match") }
                }
            _liveState.update { it.copy(isActionInProgress = false) }
        }
    }

    fun leaveLobby(onLeft: () -> Unit) {
        viewModelScope.launch {
            _liveState.update { it.copy(isActionInProgress = true) }
            repository.leaveLobby(lobbyCode)
                .onSuccess { onLeft() }
                .onFailure { err ->
                    _liveState.update { it.copy(errorMessage = err.message ?: "Failed to leave lobby") }
                }
            _liveState.update { it.copy(isActionInProgress = false) }
        }
    }

    fun clearBanner() {
        _liveState.update { it.copy(bannerMessage = null, errorMessage = null, catchSuccessMessage = null) }
    }

    fun computeShrinkState(lobby: Lobby): ZoneShrinkState {
        return GameZoneMath.computeShrinkState(
            initialRadiusMeters = lobby.initialRadiusMeters.toInt(),
            matchStartedAtMillis = lobby.matchStartedAt?.toDate()?.time,
            nowMillis = _liveState.value.nowMillis,
            shrinkIntervalSec = lobby.zoneShrinkIntervalSec
        )
    }
}
