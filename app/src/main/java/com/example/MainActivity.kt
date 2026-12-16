package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.repository.FindMeRepository
import com.example.location.LocationTracker
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.lobby.LobbyScreen
import com.example.ui.lobby.LobbyViewModel
import com.example.ui.theme.FindMeTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_HOME = "home"
private const val ROUTE_LOBBY = "lobby/{lobbyCode}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FindMeTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty().ifBlank { "Agent" }
        key(uid) {
            AuthenticatedAppNav(
                currentUserId = uid,
                initialDisplayName = displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedAppNav(
    currentUserId: String,
    initialDisplayName: String
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                key = "home_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        HomeViewModel(
                            repository = FindMeRepository(db),
                            locationTracker = LocationTracker(app),
                            currentUserId = currentUserId,
                            initialDisplayName = initialDisplayName
                        )
                    }
                }
            )
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToLobby = { code ->
                    navController.navigate("lobby/$code") {
                        launchSingleTop = true
                    }
                },
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }

        composable(
            route = ROUTE_LOBBY,
            arguments = listOf(navArgument("lobbyCode") { type = NavType.StringType })
        ) { backStackEntry ->
            val lobbyCode = backStackEntry.arguments?.getString("lobbyCode").orEmpty()
            val lobbyViewModel: LobbyViewModel = viewModel(
                key = "lobby_${currentUserId}_$lobbyCode",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        LobbyViewModel(
                            repository = FindMeRepository(db),
                            locationTracker = LocationTracker(app),
                            lobbyCode = lobbyCode,
                            currentUserId = currentUserId
                        )
                    }
                }
            )
            LobbyScreen(
                viewModel = lobbyViewModel,
                onBackToHome = {
                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                }
            )
        }
    }
}
