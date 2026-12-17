package com.example.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.GameZoneMath
import com.example.data.model.JoinedLobbyRef
import com.example.data.repository.FindMeRepository
import com.example.location.GpsFix
import com.example.location.LocationTracker
import com.example.location.TrailPoint
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface JoinedLobbiesState {
    data object Loading : JoinedLobbiesState
    data class Success(val lobbies: List<JoinedLobbyRef>) : JoinedLobbiesState
    data class Error(val message: String) : JoinedLobbiesState
}

data class HomeUiState(
    val displayName: String = "",
    val selectedRadiusMeters: Int = 300,
    val maxHunters: Int = 2,
    val targetRunners: Int = 6,
    val joinCodeInput: String = "",
    val isCreating: Boolean = false,
    val isJoining: Boolean = false,
    val actionError: String? = null,
    val gpsPermissionGranted: Boolean = false,
    val currentFix: GpsFix? = null,
    val placeName: String? = null,
    val compassHeadingDeg: Float? = null,
    val trailPoints: List<TrailPoint> = emptyList(),
    val showHomeRadarPreview: Boolean = true,
    val streetZoomMode: Boolean = true
)

class HomeViewModel(
    private val repository: FindMeRepository,
    private val locationTracker: LocationTracker,
    private val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(displayName = initialDisplayName.ifBlank { "Agent" })
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val permissionFlow = MutableStateFlow(false)
    private var lastGeocodeLat: Double = 0.0
    private var lastGeocodeLng: Double = 0.0
    private var lastGeocodeAtMillis: Long = 0L

    val joinedLobbies: StateFlow<JoinedLobbiesState> = repository.observeJoinedLobbies(currentUserId)
        .map<List<JoinedLobbyRef>, JoinedLobbiesState> { JoinedLobbiesState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w("HomeVM", "Error observing joined lobbies", rootError)
            emit(JoinedLobbiesState.Error(rootError.message ?: "Failed to load lobbies"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = JoinedLobbiesState.Loading
        )

    init {
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            permissionFlow
                .flatMapLatest { granted ->
                    if (granted) locationTracker.observeLocation() else flowOf(null)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w("HomeVM", "GPS stream warning: ${error.message}")
                }
                .collect { fix ->
                    if (fix != null) {
                        handleNewGpsFix(fix)
                    }
                }
        }

        viewModelScope.launch {
            locationTracker.observeCompassHeading()
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { deg ->
                    _uiState.update { it.copy(compassHeadingDeg = deg) }
                }
        }
    }

    private fun handleNewGpsFix(fix: GpsFix) {
        _uiState.update { state ->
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
                    _uiState.update { it.copy(placeName = resolved) }
                }
            }
        }
    }

    fun toggleHomeRadarPreview() {
        _uiState.update { it.copy(showHomeRadarPreview = !it.showHomeRadarPreview) }
    }

    fun toggleStreetZoomMode() {
        _uiState.update { it.copy(streetZoomMode = !it.streetZoomMode) }
    }

    fun onLocationPermissionChanged(granted: Boolean) {
        permissionFlow.value = granted
        _uiState.update { it.copy(gpsPermissionGranted = granted) }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update { it.copy(displayName = value.take(30), actionError = null) }
    }

    fun onRadiusSelected(radius: Int) {
        if (radius in GameZoneMath.ALLOWED_RADII) {
            _uiState.update { it.copy(selectedRadiusMeters = radius, actionError = null) }
        }
    }

    fun onMaxHuntersChanged(count: Int) {
        _uiState.update { it.copy(maxHunters = count.coerceIn(1, GameZoneMath.MAX_HUNTERS_LIMIT)) }
    }

    fun onTargetRunnersChanged(count: Int) {
        _uiState.update { it.copy(targetRunners = count.coerceIn(2, 50)) }
    }

    fun onJoinCodeChanged(value: String) {
        val cleaned = value.uppercase().filter { it.isLetterOrDigit() }.take(8)
        _uiState.update { it.copy(joinCodeInput = cleaned, actionError = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(actionError = null) }
    }

    fun createLobby(onCreated: (String) -> Unit) {
        val state = _uiState.value
        if (!state.gpsPermissionGranted || state.currentFix == null) {
            _uiState.update {
                it.copy(actionError = "Enable GPS location first so your current spot sets the game circle center.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreating = true, actionError = null) }
            val result = repository.createLobby(
                hostDisplayName = state.displayName,
                initialRadiusMeters = state.selectedRadiusMeters,
                maxHunters = state.maxHunters,
                targetRunners = state.targetRunners,
                centerLat = state.currentFix.latitude,
                centerLng = state.currentFix.longitude,
                hasLocation = true
            )
            _uiState.update { it.copy(isCreating = false) }
            result.onSuccess { code ->
                onCreated(code)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(actionError = err.message ?: "Unable to create lobby.")
                }
            }
        }
    }

    fun joinLobby(codeOverride: String? = null, onJoined: (String) -> Unit) {
        val state = _uiState.value
        val code = (codeOverride ?: state.joinCodeInput).trim().uppercase()
        if (code.length < 4) {
            _uiState.update { it.copy(actionError = "Enter the 6-character lobby code from your friend.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isJoining = true, actionError = null) }
            val fix = state.currentFix
            val result = repository.joinLobby(
                rawCode = code,
                displayName = state.displayName,
                lat = fix?.latitude ?: 0.0,
                lng = fix?.longitude ?: 0.0,
                hasLocation = fix != null
            )
            _uiState.update { it.copy(isJoining = false) }
            result.onSuccess { joinedCode ->
                onJoined(joinedCode)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(actionError = err.message ?: "Unable to join lobby.")
                }
            }
        }
    }
}
