package com.example.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.GameZoneMath
import com.example.data.model.JoinedLobbyRef
import com.example.data.model.LobbyStatus
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.ui.components.LiveGpsCard
import com.example.ui.radar.TacticalRadarCanvas
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonHunt
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.RadarElevatedSurface
import com.example.ui.theme.RadarNavySurface
import com.example.ui.theme.TacticalBorder
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToLobby: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val joinedState by viewModel.joinedLobbies.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionChanged(fine || coarse)
    }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onLocationPermissionChanged(fine || coarse)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NeonEmerald.copy(alpha = 0.16f))
                            .border(1.dp, NeonEmerald.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = "Find Me radar emblem",
                            tint = NeonEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "FIND ME!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        GpsStatusPill(
                            hasPermission = uiState.gpsPermissionGranted,
                            accuracyMeters = uiState.currentFix?.accuracyMeters,
                            onRequestPermission = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        )
                    }
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Always-visible Live GPS Card (permission request + live street/society coordinates & movement)
                item {
                    LiveGpsCard(
                        hasPermission = uiState.gpsPermissionGranted,
                        currentFix = uiState.currentFix,
                        placeName = uiState.placeName,
                        compassHeadingDeg = uiState.compassHeadingDeg,
                        activeZoneRadiusMeters = if (uiState.currentFix != null) uiState.selectedRadiusMeters else null,
                        zoneDistanceMeters = if (uiState.currentFix != null) 0f else null,
                        zoneBearingDeg = 0f,
                        onRequestPermission = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    )
                }

                // Live Interactive GPS Position Radar (tracks where you stand & walk in real time)
                if (uiState.gpsPermissionGranted && uiState.currentFix != null) {
                    item {
                        val fix = uiState.currentFix!!
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RadarNavySurface),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MyLocation,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "LIVE GPS SCANNER",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ElectricCyan
                                            )
                                            Text(
                                                text = if (uiState.streetZoomMode) "Street Zoom (100m)" else "Play Zone (${uiState.selectedRadiusMeters}m)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = viewModel::toggleStreetZoomMode,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("home_street_zoom_toggle")
                                        ) {
                                            Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (uiState.streetZoomMode) "100m" else "${uiState.selectedRadiusMeters}m",
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = viewModel::toggleHomeRadarPreview,
                                            modifier = Modifier.testTag("toggle_home_radar_button")
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.showHomeRadarPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (uiState.showHomeRadarPreview) "Hide live radar" else "Show live radar",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (uiState.showHomeRadarPreview) {
                                    TacticalRadarCanvas(
                                        centerLat = fix.latitude,
                                        centerLng = fix.longitude,
                                        initialRadiusMeters = uiState.selectedRadiusMeters,
                                        currentRadiusMeters = uiState.selectedRadiusMeters,
                                        nextRadiusMeters = uiState.selectedRadiusMeters,
                                        isFinalStage = true,
                                        myUid = "self_preview",
                                        myRole = PlayerRole.RUNNER,
                                        myGameStatus = PlayerGameStatus.ACTIVE,
                                        myFix = fix,
                                        players = emptyList(),
                                        compassHeadingDeg = uiState.compassHeadingDeg,
                                        compassOriented = false,
                                        streetZoomMode = uiState.streetZoomMode,
                                        trailPoints = uiState.trailPoints,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.15f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.actionError != null) {
                    item {
                        Surface(
                            color = CrimsonHunt.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CrimsonHunt.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.actionError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Join Lobby by Code Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "JOIN WITH LOBBY CODE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = uiState.joinCodeInput,
                                    onValueChange = viewModel::onJoinCodeChanged,
                                    placeholder = { Text("e.g. FM7K2Q") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = { viewModel.joinLobby(onJoined = onNavigateToLobby) }
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ElectricCyan,
                                        unfocusedBorderColor = TacticalBorder
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("join_code_input")
                                )
                                Button(
                                    onClick = { viewModel.joinLobby(onJoined = onNavigateToLobby) },
                                    enabled = !uiState.isJoining && uiState.joinCodeInput.length >= 4,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricCyan,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("join_lobby_button")
                                ) {
                                    if (uiState.isJoining) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("JOIN", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Host New Match Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RadarNavySurface),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, TacticalBorder)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_hero_radar),
                                    contentDescription = "Host arena banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    RadarNavySurface.copy(alpha = 0.95f)
                                                )
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "HOST NEW MATCH",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonEmerald
                                    )
                                    Text(
                                        text = "Configure Zone & Squads",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 18.dp)
                                    .padding(bottom = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = uiState.displayName,
                                    onValueChange = viewModel::onDisplayNameChanged,
                                    label = { Text("Your Agent Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("agent_name_input")
                                )

                                // Circle Radius Selector (200m, 300m, 400m, 500m)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "PLAY ZONE CIRCLE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GameZoneMath.ALLOWED_RADII.forEach { radius ->
                                            val selected = uiState.selectedRadiusMeters == radius
                                            Surface(
                                                onClick = { viewModel.onRadiusSelected(radius) },
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (selected) NeonEmerald.copy(alpha = 0.18f) else RadarElevatedSurface,
                                                border = BorderStroke(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) NeonEmerald else TacticalBorder
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("radius_chip_$radius")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${radius}m",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (selected) NeonEmerald else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Customizable Hunters (out of 8) & Runners
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SquadStepperCard(
                                        title = "HUNTERS (MAX 8)",
                                        valueLabel = "${uiState.maxHunters} / 8",
                                        accentColor = CrimsonHunt,
                                        canDecrement = uiState.maxHunters > 1,
                                        canIncrement = uiState.maxHunters < GameZoneMath.MAX_HUNTERS_LIMIT,
                                        onDecrement = { viewModel.onMaxHuntersChanged(uiState.maxHunters - 1) },
                                        onIncrement = { viewModel.onMaxHuntersChanged(uiState.maxHunters + 1) },
                                        testTagPrefix = "hunters",
                                        modifier = Modifier.weight(1f)
                                    )
                                    SquadStepperCard(
                                        title = "TARGET RUNNERS",
                                        valueLabel = "${uiState.targetRunners}",
                                        accentColor = NeonEmerald,
                                        canDecrement = uiState.targetRunners > 2,
                                        canIncrement = uiState.targetRunners < 50,
                                        onDecrement = { viewModel.onTargetRunnersChanged(uiState.targetRunners - 1) },
                                        onIncrement = { viewModel.onTargetRunnersChanged(uiState.targetRunners + 1) },
                                        testTagPrefix = "runners",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Rules cadence summary pill
                                Surface(
                                    color = RadarElevatedSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TacticalBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "3+ friends min • Runners ping 30s • Hunters ping 1m 20s • Zone shrinks every 3m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }

                                Button(
                                    onClick = { viewModel.createLobby(onCreated = onNavigateToLobby) },
                                    enabled = !uiState.isCreating,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonEmerald,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("create_lobby_button")
                                ) {
                                    if (uiState.isCreating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Creating Lobby...")
                                    } else {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "CREATE LOBBY (${uiState.selectedRadiusMeters}m)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Active / Recent Lobbies Section
                item {
                    Text(
                        text = "YOUR ACTIVE & RECENT LOBBIES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                when (val state = joinedState) {
                    is JoinedLobbiesState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = NeonEmerald, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    is JoinedLobbiesState.Error -> {
                        item {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    is JoinedLobbiesState.Success -> {
                        if (state.lobbies.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = RadarNavySurface),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, TacticalBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Group,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "No matches yet. Create a lobby or enter a friend's code above!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.lobbies, key = { it.lobbyCode }) { lobbyRef ->
                                RecentLobbyCard(
                                    lobbyRef = lobbyRef,
                                    onClick = { onNavigateToLobby(lobbyRef.lobbyCode) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun GpsStatusPill(
    hasPermission: Boolean,
    accuracyMeters: Float?,
    onRequestPermission: () -> Unit
) {
    val label = when {
        !hasPermission -> "GPS OFF • TAP TO ENABLE"
        accuracyMeters == null -> "ACQUIRING GPS..."
        else -> "GPS LOCKED ±${accuracyMeters.roundToInt()}m"
    }
    val tint = when {
        !hasPermission -> CrimsonHunt
        accuracyMeters == null -> AmberAlert
        else -> NeonEmerald
    }
    Surface(
        onClick = { if (!hasPermission) onRequestPermission() },
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (hasPermission) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

@Composable
private fun SquadStepperCard(
    title: String,
    valueLabel: String,
    accentColor: Color,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = RadarElevatedSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    enabled = canDecrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RadarNavySurface
                    ),
                    modifier = Modifier.testTag("${testTagPrefix}_dec_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease $title")
                }
                FilledTonalIconButton(
                    onClick = onIncrement,
                    enabled = canIncrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RadarNavySurface
                    ),
                    modifier = Modifier.testTag("${testTagPrefix}_inc_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase $title")
                }
            }
        }
    }
}

@Composable
private fun RecentLobbyCard(
    lobbyRef: JoinedLobbyRef,
    onClick: () -> Unit
) {
    val statusColor = when (lobbyRef.lobbyStatus) {
        LobbyStatus.ACTIVE -> NeonEmerald
        LobbyStatus.WAITING -> ElectricCyan
        LobbyStatus.FINISHED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_lobby_${lobbyRef.lobbyCode}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = lobbyRef.lobbyCode,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = lobbyRef.lobbyStatus.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "Host: ${lobbyRef.hostName} • ${lobbyRef.initialRadiusMeters}m Zone • Role: ${lobbyRef.role}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open lobby",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
