package com.example.ui.lobby

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.GameZoneMath
import com.example.data.model.Lobby
import com.example.data.model.LobbyPlayer
import com.example.data.model.LobbyStatus
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.data.model.WinnerTeam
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
fun LobbyScreen(
    viewModel: LobbyViewModel,
    onBackToHome: () -> Unit
) {
    val context = LocalContext.current
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    var showCatchDialog by remember { mutableStateOf(false) }
    var showEndMatchConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBackToHome)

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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBackToHome,
                        modifier = Modifier.testTag("lobby_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to home"
                        )
                    }
                    val titleCode = (matchState as? MatchStreamState.Ready)?.lobby?.code ?: "LOBBY"
                    Column {
                        Text(
                            text = "FIND ME • $titleCode",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val statusLabel = when (val m = matchState) {
                            is MatchStreamState.Ready -> when (m.lobby.lobbyStatus) {
                                LobbyStatus.WAITING -> "STAGING LOBBY"
                                LobbyStatus.ACTIVE -> "LIVE CHASE ACTIVE"
                                LobbyStatus.FINISHED -> "MATCH FINISHED"
                            }
                            else -> "SYNCING..."
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonEmerald
                        )
                    }
                }
                if (!liveState.gpsPermissionGranted) {
                    TextButton(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    ) {
                        Text("ENABLE GPS", color = AmberAlert)
                    }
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
            when (val state = matchState) {
                is MatchStreamState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonEmerald)
                    }
                }
                is MatchStreamState.NotFound -> {
                    Column(
                        modifier = Modifier
                            .padding(28.dp)
                            .fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Lobby Not Found",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "This lobby may have been closed by the host.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(onClick = onBackToHome) { Text("Back to Home") }
                    }
                }
                is MatchStreamState.Error -> {
                    Column(
                        modifier = Modifier
                            .padding(28.dp)
                            .fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Connection Issue",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrimsonHunt
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(onClick = onBackToHome) { Text("Back to Home") }
                    }
                }
                is MatchStreamState.Ready -> {
                    val lobby = state.lobby
                    val players = state.players
                    val me = players.firstOrNull { it.uid == viewModel.currentUserId }
                    val isHost = lobby.hostUid == viewModel.currentUserId

                    when (lobby.lobbyStatus) {
                        LobbyStatus.WAITING -> WaitingLobbyContent(
                            lobby = lobby,
                            players = players,
                            me = me,
                            isHost = isHost,
                            liveState = liveState,
                            onRequestPermission = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onCopyCode = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Lobby Code", lobby.code))
                            },
                            onShareCode = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my FIND ME! GPS Hide & Seek lobby with code: ${lobby.code} (${lobby.initialRadiusMeters}m zone)"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Invite Friends"))
                            },
                            onUpdateSettings = viewModel::updateZoneSettings,
                            onToggleRole = viewModel::togglePlayerRole,
                            onStartMatch = viewModel::startMatch,
                            onLeaveLobby = { viewModel.leaveLobby(onBackToHome) }
                        )

                        LobbyStatus.ACTIVE -> ActiveChaseContent(
                            lobby = lobby,
                            players = players,
                            me = me,
                            isHost = isHost,
                            liveState = liveState,
                            viewModel = viewModel,
                            onRequestPermission = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onOpenCatchDialog = { showCatchDialog = true },
                            onEndMatchClick = { showEndMatchConfirm = true }
                        )

                        LobbyStatus.FINISHED -> FinishedSummaryContent(
                            lobby = lobby,
                            players = players,
                            onBackToHome = onBackToHome
                        )
                    }
                }
            }
        }
    }

    if (showCatchDialog) {
        AlertDialog(
            onDismissRequest = { showCatchDialog = false },
            containerColor = RadarNavySurface,
            title = {
                Text(
                    text = "Verify Caught Status",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrimsonHunt
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Play with honesty! Ask the hunter who tagged you for the 4-digit catch code shown on their phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = liveState.catchCodeInput,
                        onValueChange = viewModel::onCatchCodeInputChanged,
                        label = { Text("4-Digit Hunter Catch Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catch_code_input")
                    )
                    if (liveState.errorMessage != null) {
                        Text(
                            text = liveState.errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonHunt
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.submitCatchCode() },
                    enabled = liveState.catchCodeInput.length == 4 && !liveState.isSubmittingCatch,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonHunt),
                    modifier = Modifier.testTag("confirm_catch_code_button")
                ) {
                    if (liveState.isSubmittingCatch) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("CONFIRM CAUGHT")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.clearBanner()
                    showCatchDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (liveState.catchSuccessMessage != null && showCatchDialog) {
        showCatchDialog = false
    }

    if (showEndMatchConfirm) {
        AlertDialog(
            onDismissRequest = { showEndMatchConfirm = false },
            containerColor = RadarNavySurface,
            title = { Text("End Match Now?") },
            text = {
                Text(
                    "If runners are still hidden and you're ready to wrap up, ending now awards the win to the surviving Runners.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndMatchConfirm = false
                        viewModel.endMatchRunnersWin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
                ) {
                    Text("End (Runners Win)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndMatchConfirm = false }) { Text("Keep Playing") }
            }
        )
    }
}

@Composable
private fun WaitingLobbyContent(
    lobby: Lobby,
    players: List<LobbyPlayer>,
    me: LobbyPlayer?,
    isHost: Boolean,
    liveState: GameLiveState,
    onRequestPermission: () -> Unit,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onUpdateSettings: (Int, Int, Int, Boolean) -> Unit,
    onToggleRole: (LobbyPlayer) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveLobby: () -> Unit
) {
    val hunters = players.filter { it.playerRole == PlayerRole.HUNTER }
    val runners = players.filter { it.playerRole == PlayerRole.RUNNER }
    val readyToStart = players.size >= GameZoneMath.MIN_PLAYERS_TO_START
    val centerDistBearing = liveState.currentFix?.let { fix ->
        if (lobby.centerLat != 0.0 || lobby.centerLng != 0.0) {
            GameZoneMath.distanceAndBearing(lobby.centerLat, lobby.centerLng, fix.latitude, fix.longitude)
        } else null
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Shareable Code Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SHARE LOBBY CODE WITH FRIENDS",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = lobby.code,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyCode,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", maxLines = 1)
                        }
                        Button(
                            onClick = onShareCode,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Invite Friends", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live GPS Position & Accuracy Card
        item {
            LiveGpsCard(
                hasPermission = liveState.gpsPermissionGranted,
                currentFix = liveState.currentFix,
                placeName = liveState.placeName,
                compassHeadingDeg = liveState.compassHeadingDeg,
                zoneDistanceMeters = centerDistBearing?.first,
                zoneBearingDeg = centerDistBearing?.second,
                activeZoneRadiusMeters = lobby.initialRadiusMeters.toInt(),
                onRequestPermission = onRequestPermission
            )
        }

        if (liveState.errorMessage != null || liveState.bannerMessage != null) {
            item {
                val isErr = liveState.errorMessage != null
                Surface(
                    color = (if (isErr) CrimsonHunt else NeonEmerald).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, (if (isErr) CrimsonHunt else NeonEmerald).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = liveState.errorMessage ?: liveState.bannerMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Zone & Squad Settings (Host can tweak live!)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RadarNavySurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, TacticalBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARENA SETTINGS",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        if (isHost) {
                            TextButton(
                                onClick = {
                                    onUpdateSettings(
                                        lobby.initialRadiusMeters.toInt(),
                                        lobby.maxHunters.toInt(),
                                        lobby.targetRunners.toInt(),
                                        true
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pin GPS Center", maxLines = 1)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GameZoneMath.ALLOWED_RADII.forEach { radius ->
                            val selected = lobby.initialRadiusMeters.toInt() == radius
                            Surface(
                                onClick = {
                                    if (isHost) {
                                        onUpdateSettings(
                                            radius,
                                            lobby.maxHunters.toInt(),
                                            lobby.targetRunners.toInt(),
                                            false
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) NeonEmerald.copy(alpha = 0.18f) else RadarElevatedSurface,
                                border = BorderStroke(1.dp, if (selected) NeonEmerald else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LobbyRoleStepperCard(
                            title = "HUNTERS (MAX 8)",
                            valueLabel = "${hunters.size} / ${lobby.maxHunters}",
                            accentColor = CrimsonHunt,
                            isHost = isHost,
                            canDecrement = lobby.maxHunters > 1,
                            canIncrement = lobby.maxHunters < 8,
                            onDecrement = {
                                onUpdateSettings(
                                    lobby.initialRadiusMeters.toInt(),
                                    lobby.maxHunters.toInt() - 1,
                                    lobby.targetRunners.toInt(),
                                    false
                                )
                            },
                            onIncrement = {
                                onUpdateSettings(
                                    lobby.initialRadiusMeters.toInt(),
                                    lobby.maxHunters.toInt() + 1,
                                    lobby.targetRunners.toInt(),
                                    false
                                )
                            },
                            testTagPrefix = "lobby_hunters",
                            modifier = Modifier.weight(1f)
                        )
                        LobbyRoleStepperCard(
                            title = "TARGET RUNNERS",
                            valueLabel = "${runners.size} / ${lobby.targetRunners}",
                            accentColor = NeonEmerald,
                            isHost = isHost,
                            canDecrement = lobby.targetRunners > 2,
                            canIncrement = lobby.targetRunners < 50,
                            onDecrement = {
                                onUpdateSettings(
                                    lobby.initialRadiusMeters.toInt(),
                                    lobby.maxHunters.toInt(),
                                    lobby.targetRunners.toInt() - 1,
                                    false
                                )
                            },
                            onIncrement = {
                                onUpdateSettings(
                                    lobby.initialRadiusMeters.toInt(),
                                    lobby.maxHunters.toInt(),
                                    lobby.targetRunners.toInt() + 1,
                                    false
                                )
                            },
                            testTagPrefix = "lobby_runners",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Zone shrinks every 3m • Hunters get Runner GPS every 30s • Runners get Hunter GPS every 1m 20s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Players Count & Start Requirement Banner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FRIENDS IN LOBBY (${players.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (readyToStart) "READY TO START" else "NEED ${GameZoneMath.MIN_PLAYERS_TO_START - players.size} MORE (MIN 3)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (readyToStart) NeonEmerald else AmberAlert
                )
            }
        }

        items(players, key = { it.uid }) { player ->
            val canToggle = isHost || player.uid == me?.uid
            val isHunter = player.playerRole == PlayerRole.HUNTER
            val roleColor = if (isHunter) CrimsonHunt else NeonEmerald
            Card(
                colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, roleColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = player.displayName + if (player.uid == lobby.hostUid) " (Host)" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = roleColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = player.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = roleColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = if (player.hasLocation) "GPS Locked & Ready" else "Waiting for GPS fix...",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (player.hasLocation) ElectricCyan else AmberAlert,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canToggle) {
                        OutlinedButton(
                            onClick = { onToggleRole(player) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("toggle_role_${player.uid}")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Switch role", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHunter) "To Runner" else "To Hunter",
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Start / Leave Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isHost) {
                    Button(
                        onClick = onStartMatch,
                        enabled = readyToStart && !liveState.isActionInProgress,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonEmerald,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("start_match_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (readyToStart) "START FIND ME! MATCH" else "WAITING FOR 3+ FRIENDS...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Surface(
                        color = RadarElevatedSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TacticalBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Waiting for ${lobby.hostName} to start the match...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onLeaveLobby,
                    enabled = !liveState.isActionInProgress,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("leave_lobby_button")
                ) {
                    Text("Leave Lobby", color = CrimsonHunt)
                }
            }
        }
    }
}

@Composable
private fun ActiveChaseContent(
    lobby: Lobby,
    players: List<LobbyPlayer>,
    me: LobbyPlayer?,
    isHost: Boolean,
    liveState: GameLiveState,
    viewModel: LobbyViewModel,
    onRequestPermission: () -> Unit,
    onOpenCatchDialog: () -> Unit,
    onEndMatchClick: () -> Unit
) {
    val shrinkState = viewModel.computeShrinkState(lobby)
    val myRole = me?.playerRole ?: PlayerRole.RUNNER
    val myStatus = me?.gameStatus ?: PlayerGameStatus.ACTIVE
    val isHunter = myRole == PlayerRole.HUNTER

    val myDistanceAndBearing = liveState.currentFix?.let { fix ->
        GameZoneMath.distanceAndBearing(lobby.centerLat, lobby.centerLng, fix.latitude, fix.longitude)
    }
    val myDistanceFromCenter = myDistanceAndBearing?.first
    val isOutsideZone = myDistanceFromCenter != null && myDistanceFromCenter > shrinkState.currentRadiusMeters

    val activeRunners = players.filter { it.playerRole == PlayerRole.RUNNER && it.gameStatus == PlayerGameStatus.ACTIVE }
    val caughtRunners = players.filter { it.playerRole == PlayerRole.RUNNER && it.gameStatus == PlayerGameStatus.CAUGHT }
    val hunters = players.filter { it.playerRole == PlayerRole.HUNTER }

    val visibleContacts = remember(players, myRole, myStatus, liveState.currentFix) {
        players.filter { it.uid != viewModel.currentUserId && it.hasLocation }
            .filter { target ->
                when {
                    myStatus == PlayerGameStatus.CAUGHT -> true
                    myRole == PlayerRole.HUNTER -> target.playerRole == PlayerRole.RUNNER
                    else -> target.playerRole == PlayerRole.HUNTER
                }
            }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Out of Zone Critical Warning
        if (isOutsideZone && myStatus == PlayerGameStatus.ACTIVE) {
            item {
                Surface(
                    color = CrimsonHunt.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, CrimsonHunt),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonHunt)
                        val distText = (myDistanceFromCenter ?: 0f).roundToInt()
                        Text(
                            text = "OUTSIDE PLAY ZONE (${distText}m / ${shrinkState.currentRadiusMeters}m)! Head back toward center!",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Top Telemetry HUD: Role + Zone Shrink + Ping Timers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Zone Shrink Card
                Surface(
                    color = RadarElevatedSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp))
                            Text("ZONE CIRCLE", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                        }
                        Text(
                            text = "${shrinkState.currentRadiusMeters}m",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (shrinkState.isFinalStage) {
                                "FINAL ZONE"
                            } else {
                                "→ ${shrinkState.nextRadiusMeters}m in ${GameZoneMath.formatMmSs(shrinkState.secondsUntilNextShrink)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!shrinkState.isFinalStage && shrinkState.secondsUntilNextShrink <= 25) AmberAlert else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Radar Ping Cadence Card (30s for Runners -> Hunters, 1m 20s for Hunters -> Runners)
                val pingTitle = if (isHunter) "RUNNER PING (30s)" else "HUNTER PING (1m20s)"
                val pingColor = if (isHunter) CrimsonHunt else ElectricCyan
                Surface(
                    color = RadarElevatedSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, pingColor.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = pingColor, modifier = Modifier.size(14.dp))
                            Text(pingTitle, style = MaterialTheme.typography.labelSmall, color = pingColor)
                        }
                        Text(
                            text = GameZoneMath.formatMmSs(liveState.secondsUntilEnemyRadarRefresh),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Your ping in ${GameZoneMath.formatMmSs(liveState.secondsUntilNextOwnPing)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Role Action Card: Hunter Catch Code OR Runner "I Got Caught" Button
        item {
            if (isHunter) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrimsonHunt.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, CrimsonHunt.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOU ARE A HUNTER",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonHunt
                            )
                            Text(
                                text = "Show this code when you catch a runner",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${activeRunners.size} runners left • ${caughtRunners.size} caught",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = RadarNavySurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, CrimsonHunt)
                        ) {
                            Text(
                                text = me?.catchCode?.ifBlank { "----" } ?: "----",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("hunter_catch_code_display")
                            )
                        }
                    }
                }
            } else if (myStatus == PlayerGameStatus.ACTIVE) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NeonEmerald.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "YOU ARE A RUNNER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonEmerald
                                )
                                Text(
                                    text = "${activeRunners.size} active runners • ${hunters.size} hunters",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onOpenCatchDialog,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonHunt),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_catch_dialog_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("I GOT CAUGHT — ENTER HUNTER CODE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    color = AmberAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AmberAlert)
                        Column {
                            Text(
                                text = "CAUGHT BY ${me?.caughtByName?.uppercase() ?: "HUNTER"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberAlert
                            )
                            Text(
                                text = "Spectating live radar until all runners are caught.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Live GPS Street/Society Position & Movement Card
        item {
            LiveGpsCard(
                hasPermission = liveState.gpsPermissionGranted,
                currentFix = liveState.currentFix,
                placeName = liveState.placeName,
                compassHeadingDeg = liveState.compassHeadingDeg,
                zoneDistanceMeters = myDistanceAndBearing?.first,
                zoneBearingDeg = myDistanceAndBearing?.second,
                activeZoneRadiusMeters = shrinkState.currentRadiusMeters,
                onRequestPermission = onRequestPermission
            )
        }

        // Tactical GPS Radar Canvas
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TacticalRadarCanvas(
                    centerLat = lobby.centerLat,
                    centerLng = lobby.centerLng,
                    initialRadiusMeters = lobby.initialRadiusMeters.toInt(),
                    currentRadiusMeters = shrinkState.currentRadiusMeters,
                    nextRadiusMeters = shrinkState.nextRadiusMeters,
                    isFinalStage = shrinkState.isFinalStage,
                    myUid = viewModel.currentUserId,
                    myRole = myRole,
                    myGameStatus = myStatus,
                    myFix = liveState.currentFix,
                    players = players,
                    compassHeadingDeg = liveState.compassHeadingDeg,
                    compassOriented = liveState.compassOrientedRadar,
                    streetZoomMode = liveState.streetZoomMode,
                    trailPoints = liveState.trailPoints,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::toggleStreetZoom,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("street_zoom_button")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (liveState.streetZoomMode) "Full Zone" else "Street 100m",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::toggleRadarOrientation,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("radar_orientation_button")
                    ) {
                        Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (liveState.compassOrientedRadar) "Compass" else "North-Up",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::forcePublishPingNow,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("sync_gps_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync GPS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Radar Contacts List (Distance + Bearing + Ping Age)
        item {
            Text(
                text = if (isHunter) "RUNNER RADAR CONTACTS" else "HUNTER RADAR CONTACTS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (visibleContacts.isEmpty()) {
            item {
                Surface(
                    color = RadarElevatedSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Waiting for GPS pings from other players...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(visibleContacts, key = { it.uid }) { target ->
                val tLat = if (target.pingLat != 0.0 || target.pingLng != 0.0) target.pingLat else target.lat
                val tLng = if (target.pingLat != 0.0 || target.pingLng != 0.0) target.pingLng else target.lng
                val myFix = liveState.currentFix
                val distLabel = if (myFix != null) {
                    val (dist, bearing) = GameZoneMath.distanceAndBearing(
                        myFix.latitude, myFix.longitude, tLat, tLng
                    )
                    "${dist.roundToInt()}m ${GameZoneMath.compassDirection(bearing)}"
                } else {
                    "GPS Locked"
                }
                val pingAgeSec = target.lastPingAt?.toDate()?.time?.let {
                    ((liveState.nowMillis - it) / 1000L).coerceAtLeast(0L)
                }
                val isCaught = target.gameStatus == PlayerGameStatus.CAUGHT
                val dotColor = when {
                    isCaught -> MaterialTheme.colorScheme.onSurfaceVariant
                    target.playerRole == PlayerRole.HUNTER -> CrimsonHunt
                    else -> NeonEmerald
                }

                Surface(
                    color = RadarElevatedSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Column {
                                Text(
                                    text = target.displayName + if (isCaught) " (CAUGHT)" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isCaught) "Tagged by ${target.caughtByName}"
                                    else if (pingAgeSec != null) "Last ping ${pingAgeSec}s ago"
                                    else "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = distLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = dotColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (isHost) {
            item {
                OutlinedButton(
                    onClick = onEndMatchClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("end_match_button")
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("End Match Early (Runners Survive)")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun FinishedSummaryContent(
    lobby: Lobby,
    players: List<LobbyPlayer>,
    onBackToHome: () -> Unit
) {
    val huntersWin = lobby.winner == WinnerTeam.HUNTERS
    val winnerColor = if (huntersWin) CrimsonHunt else NeonEmerald
    val caughtList = players.filter { it.gameStatus == PlayerGameStatus.CAUGHT }
    val hunters = players.filter { it.playerRole == PlayerRole.HUNTER }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = winnerColor.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, winnerColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = winnerColor,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (huntersWin) "HUNTERS WIN!" else "RUNNERS WIN!",
                        style = MaterialTheme.typography.displayLarge,
                        color = winnerColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (huntersWin) "All runners were tracked down and verified."
                        else "Surviving runners outlasted the hunt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item {
            Text(
                text = "HUNTER SCOREBOARD",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(hunters, key = { it.uid }) { hunter ->
            val catches = caughtList.count { it.caughtByUid == hunter.uid }
            Surface(
                color = RadarElevatedSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = hunter.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$catches catches",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrimsonHunt
                    )
                }
            }
        }

        if (caughtList.isNotEmpty()) {
            item {
                Text(
                    text = "VERIFIED CATCH LOG",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(caughtList, key = { it.uid }) { runner ->
                Surface(
                    color = RadarNavySurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${runner.displayName} caught by ${runner.caughtByName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        item {
            Button(
                onClick = onBackToHome,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonEmerald,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("finished_home_button")
            ) {
                Text("RETURN TO HOME", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LobbyRoleStepperCard(
    title: String,
    valueLabel: String,
    accentColor: Color,
    isHost: Boolean,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = RadarElevatedSurface,
        shape = RoundedCornerShape(14.dp),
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
            if (isHost) {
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
}
