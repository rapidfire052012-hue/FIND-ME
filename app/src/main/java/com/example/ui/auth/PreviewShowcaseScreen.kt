package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GameZoneMath
import com.example.data.model.LobbyPlayer
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.location.GpsFix
import com.example.ui.radar.TacticalRadarCanvas
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonHunt
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.RadarElevatedSurface
import com.example.ui.theme.RadarNavySurface
import com.example.ui.theme.TacticalBorder
import kotlinx.coroutines.delay

@Composable
fun PreviewShowcaseScreen(
    onBackToSignIn: () -> Unit,
    onSignInClick: () -> Unit
) {
    BackHandler(onBack = onBackToSignIn)

    var selectedTab by remember { mutableIntStateOf(2) } // Start on Live Radar so user sees the core experience immediately
    var previewRadius by remember { mutableIntStateOf(300) }
    var previewHunters by remember { mutableIntStateOf(2) }
    var previewRunners by remember { mutableIntStateOf(5) }
    var viewAsHunter by remember { mutableStateOf(true) }
    var isCaughtInPreview by remember { mutableStateOf(false) }
    var showCatchDialog by remember { mutableStateOf(false) }
    var catchCodeInput by remember { mutableStateOf("") }
    var catchError by remember { mutableStateOf<String?>(null) }

    var tickSec by remember { mutableLongStateOf(42L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            tickSec++
        }
    }

    val centerLat = 37.7749
    val centerLng = -122.4194
    val samplePlayers = remember(isCaughtInPreview) {
        listOf(
            LobbyPlayer(
                uid = "p_hunter_1",
                lobbyId = "FM7K2Q",
                displayName = "Alex (Hunter)",
                role = PlayerRole.HUNTER.name,
                status = PlayerGameStatus.ACTIVE.name,
                catchCode = "4829",
                lat = centerLat + 0.0005,
                lng = centerLng - 0.0006,
                pingLat = centerLat + 0.0005,
                pingLng = centerLng - 0.0006,
                hasLocation = true
            ),
            LobbyPlayer(
                uid = "p_hunter_2",
                lobbyId = "FM7K2Q",
                displayName = "Sam",
                role = PlayerRole.HUNTER.name,
                status = PlayerGameStatus.ACTIVE.name,
                catchCode = "9150",
                lat = centerLat - 0.0009,
                lng = centerLng + 0.0007,
                pingLat = centerLat - 0.0009,
                pingLng = centerLng + 0.0007,
                hasLocation = true
            ),
            LobbyPlayer(
                uid = "p_runner_1",
                lobbyId = "FM7K2Q",
                displayName = "Maya",
                role = PlayerRole.RUNNER.name,
                status = if (isCaughtInPreview) PlayerGameStatus.CAUGHT.name else PlayerGameStatus.ACTIVE.name,
                caughtByName = if (isCaughtInPreview) "Alex" else "",
                lat = centerLat + 0.0012,
                lng = centerLng + 0.0009,
                pingLat = centerLat + 0.0012,
                pingLng = centerLng + 0.0009,
                hasLocation = true
            ),
            LobbyPlayer(
                uid = "p_runner_2",
                lobbyId = "FM7K2Q",
                displayName = "Leo",
                role = PlayerRole.RUNNER.name,
                status = PlayerGameStatus.ACTIVE.name,
                lat = centerLat - 0.0007,
                lng = centerLng - 0.0013,
                pingLat = centerLat - 0.0007,
                pingLng = centerLng - 0.0013,
                hasLocation = true
            ),
            LobbyPlayer(
                uid = "p_runner_3",
                lobbyId = "FM7K2Q",
                displayName = "Nina",
                role = PlayerRole.RUNNER.name,
                status = PlayerGameStatus.CAUGHT.name,
                caughtByName = "Sam",
                lat = centerLat + 0.0002,
                lng = centerLng - 0.0014,
                pingLat = centerLat + 0.0002,
                pingLng = centerLng - 0.0014,
                hasLocation = true
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(RadarNavySurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        IconButton(
                            onClick = onBackToSignIn,
                            modifier = Modifier.testTag("preview_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to sign in"
                            )
                        }
                        Column {
                            Text(
                                text = "FIND ME! • PREVIEW",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Interactive UI Tour (Sample Arena)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAlert,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = onSignInClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonEmerald,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preview_sign_in_cta")
                    ) {
                        Text("Sign In", fontWeight = FontWeight.Bold)
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = RadarNavySurface,
                    contentColor = NeonEmerald
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("1. Setup") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("2. Lobby") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("3. Live Radar") }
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, TacticalBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = "ZONE CIRCLE SIZE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonEmerald
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GameZoneMath.ALLOWED_RADII.forEach { radius ->
                                            val selected = previewRadius == radius
                                            Surface(
                                                onClick = { previewRadius = radius },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) NeonEmerald.copy(alpha = 0.18f) else RadarNavySurface,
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

                                    Text(
                                        text = "CUSTOMIZE HUNTERS (OUT OF 8) & RUNNERS",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            color = RadarNavySurface,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("HUNTERS", style = MaterialTheme.typography.labelSmall, color = CrimsonHunt)
                                                Text("$previewHunters / 8", style = MaterialTheme.typography.headlineMedium)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    FilledTonalIconButton(
                                                        onClick = { if (previewHunters > 1) previewHunters-- },
                                                        enabled = previewHunters > 1
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "Decrease hunters")
                                                    }
                                                    FilledTonalIconButton(
                                                        onClick = { if (previewHunters < 8) previewHunters++ },
                                                        enabled = previewHunters < 8
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = "Increase hunters")
                                                    }
                                                }
                                            }
                                        }
                                        Surface(
                                            color = RadarNavySurface,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("RUNNERS", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                                Text("$previewRunners", style = MaterialTheme.typography.headlineMedium)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    FilledTonalIconButton(
                                                        onClick = { if (previewRunners > 2) previewRunners-- },
                                                        enabled = previewRunners > 2
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "Decrease runners")
                                                    }
                                                    FilledTonalIconButton(
                                                        onClick = { previewRunners++ }
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = "Increase runners")
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "3+ friends minimum • Runners ping every 30s • Hunters ping every 1m 20s • Zone shrinks every 3m.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = RadarElevatedSurface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("LOBBY JOIN CODE", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    Text("FM7K2Q", style = MaterialTheme.typography.displayLarge)
                                    Text(
                                        text = "${previewRadius}m Circle • ${previewHunters}/8 Hunters • $previewRunners Runners",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                samplePlayers.forEach { p ->
                                    val isHunter = p.playerRole == PlayerRole.HUNTER
                                    val roleColor = if (isHunter) CrimsonHunt else NeonEmerald
                                    Surface(
                                        color = RadarElevatedSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, roleColor.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = p.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                color = roleColor.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = p.role,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = roleColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { viewAsHunter = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (viewAsHunter) CrimsonHunt.copy(alpha = 0.2f) else RadarElevatedSurface,
                                    border = BorderStroke(1.dp, if (viewAsHunter) CrimsonHunt else TacticalBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Preview: Hunter View",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (viewAsHunter) CrimsonHunt else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { viewAsHunter = false },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (!viewAsHunter) NeonEmerald.copy(alpha = 0.2f) else RadarElevatedSurface,
                                    border = BorderStroke(1.dp, if (!viewAsHunter) NeonEmerald else TacticalBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Preview: Runner View",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (!viewAsHunter) NeonEmerald else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            val shrinkSec = 180L - (tickSec % 180L)
                            val enemyPingSec = if (viewAsHunter) 30L - (tickSec % 30L) else 80L - (tickSec % 80L)
                            val currentRadius = GameZoneMath.radiusForStage(previewRadius, 1)
                            val nextRadius = GameZoneMath.radiusForStage(previewRadius, 2)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = RadarElevatedSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Icon(Icons.Default.Timer, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp))
                                            Text("ZONE CIRCLE", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                        }
                                        Text("${currentRadius}m", style = MaterialTheme.typography.headlineMedium)
                                        Text(
                                            text = "→ ${nextRadius}m in ${GameZoneMath.formatMmSs(shrinkSec)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    color = RadarElevatedSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, (if (viewAsHunter) CrimsonHunt else ElectricCyan).copy(alpha = 0.45f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = if (viewAsHunter) CrimsonHunt else ElectricCyan, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = if (viewAsHunter) "RUNNER PING (30s)" else "HUNTER PING (1m20s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (viewAsHunter) CrimsonHunt else ElectricCyan
                                            )
                                        }
                                        Text(GameZoneMath.formatMmSs(enemyPingSec), style = MaterialTheme.typography.headlineMedium)
                                        Text("Next radar pulse", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        item {
                            if (viewAsHunter) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CrimsonHunt.copy(alpha = 0.14f)),
                                    shape = RoundedCornerShape(18.dp),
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
                                            Text("YOUR CATCH CODE", style = MaterialTheme.typography.labelMedium, color = CrimsonHunt)
                                            Text("Show this code on your phone when you catch a runner", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Surface(
                                            color = RadarNavySurface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.5.dp, CrimsonHunt)
                                        ) {
                                            Text(
                                                text = "4829",
                                                style = MaterialTheme.typography.headlineLarge,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                if (isCaughtInPreview) {
                                    Surface(
                                        color = AmberAlert.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, AmberAlert),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AmberAlert)
                                                Text(
                                                    text = "CAUGHT BY ALEX (VERIFIED)",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = AmberAlert,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = { isCaughtInPreview = false },
                                                modifier = Modifier.height(48.dp)
                                            ) { Text("Reset") }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { showCatchDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonHunt),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                    ) {
                                        Icon(Icons.Default.Security, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("TRY CATCH CODE DIALOG (CODE: 4829)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        item {
                            val myPreviewUid = if (viewAsHunter) "p_hunter_1" else "p_runner_1"
                            val myPreviewFix = if (viewAsHunter) {
                                GpsFix(centerLat + 0.0005, centerLng - 0.0006, 4f, System.currentTimeMillis())
                            } else {
                                GpsFix(centerLat + 0.0012, centerLng + 0.0009, 4f, System.currentTimeMillis())
                            }
                            TacticalRadarCanvas(
                                centerLat = centerLat,
                                centerLng = centerLng,
                                initialRadiusMeters = previewRadius,
                                currentRadiusMeters = GameZoneMath.radiusForStage(previewRadius, 1),
                                nextRadiusMeters = GameZoneMath.radiusForStage(previewRadius, 2),
                                isFinalStage = false,
                                myUid = myPreviewUid,
                                myRole = if (viewAsHunter) PlayerRole.HUNTER else PlayerRole.RUNNER,
                                myGameStatus = if (!viewAsHunter && isCaughtInPreview) PlayerGameStatus.CAUGHT else PlayerGameStatus.ACTIVE,
                                myFix = myPreviewFix,
                                players = samplePlayers,
                                compassHeadingDeg = null,
                                compassOriented = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCatchDialog) {
        AlertDialog(
            onDismissRequest = { showCatchDialog = false },
            containerColor = RadarNavySurface,
            title = { Text("Enter Hunter Catch Code", color = CrimsonHunt) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "In this preview, Hunter Alex's code is 4829. Enter it below to test catch verification.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = catchCodeInput,
                        onValueChange = { catchCodeInput = it.filter { c -> c.isDigit() }.take(4); catchError = null },
                        label = { Text("4-Digit Catch Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (catchError != null) {
                        Text(catchError!!, color = CrimsonHunt, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (catchCodeInput == "4829") {
                            isCaughtInPreview = true
                            catchCodeInput = ""
                            showCatchDialog = false
                        } else {
                            catchError = "Try 4829 in this interactive preview."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonHunt)
                ) {
                    Text("VERIFY")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCatchDialog = false }) { Text("Cancel") }
            }
        )
    }
}
