package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.StudioRepository
import com.example.engine.WorkflowDagEngine
import com.example.gateway.AiProviderGateway
import com.example.local.StudioRoomDatabase
import com.example.security.EncryptedCredentialVault
import com.example.ui.screens.AgentsDirectoryScreen
import com.example.ui.screens.CommsDebateScreen
import com.example.ui.screens.ControlRoomScreen
import com.example.ui.screens.GatewayGovernanceScreen
import com.example.ui.screens.SharedMemoryScreen
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioOutline
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_CONTROL_ROOM = "control_room"
const val ROUTE_COMMS = "comms"
const val ROUTE_MEMORY = "memory"
const val ROUTE_AGENTS = "agents"
const val ROUTE_GATEWAY = "gateway"

private data class StudioTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val studioTabs = listOf(
    StudioTab(ROUTE_CONTROL_ROOM, "Control", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    StudioTab(ROUTE_COMMS, "Comms", Icons.Filled.Forum, Icons.Outlined.Forum),
    StudioTab(ROUTE_MEMORY, "Memory", Icons.Filled.Psychology, Icons.Outlined.Psychology),
    StudioTab(ROUTE_AGENTS, "Agents", Icons.Filled.Groups, Icons.Outlined.Groups),
    StudioTab(ROUTE_GATEWAY, "Gateway", Icons.Filled.Tune, Icons.Outlined.Tune)
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedStudioShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val roomDb = StudioRoomDatabase.getInstance(app)
                val vault = EncryptedCredentialVault(app)
                val gateway = AiProviderGateway(vault)
                val repository = StudioRepository(db, roomDb.checkpointDao())
                val engine = WorkflowDagEngine(repository, gateway)
                StudioViewModel(repository, engine, gateway, vault, currentUserId)
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val tasksState by viewModel.activeTasksState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val memoryState by viewModel.activeMemoryState.collectAsStateWithLifecycle()
    val agentsState by viewModel.agentsState.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val keyPresence by viewModel.keyPresence.collectAsStateWithLifecycle()
    val providerTestStatus by viewModel.providerTestStatus.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CONTROL_ROOM

    val onNavigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        studioTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StudioCrimson,
                                    selectedTextColor = StudioCrimson,
                                    indicatorColor = StudioCrimson.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        studioTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onNavigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StudioCrimson,
                                    selectedTextColor = StudioCrimson,
                                    indicatorColor = StudioCrimson.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedVisibility(visible = bannerMessage != null) {
                        Surface(
                            color = StudioCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.5f)),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bannerMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::dismissBanner) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss banner", tint = StudioCyan)
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_CONTROL_ROOM
                        ) {
                            composable(ROUTE_CONTROL_ROOM) {
                                ControlRoomScreen(
                                    projectsState = projectsState,
                                    selectedProjectId = activeProject?.id,
                                    tasksState = tasksState,
                                    agentsState = agentsState,
                                    onSelectProject = viewModel::selectProject,
                                    onCreateProject = viewModel::createAndLaunchProject,
                                    onStartOrResumeProject = viewModel::startOrResumeProject,
                                    onPauseProject = viewModel::pauseProject,
                                    onCancelProject = viewModel::cancelProject,
                                    onDeleteProject = viewModel::deleteProject,
                                    onStopTask = viewModel::stopTask,
                                    onRestartTask = viewModel::restartTask,
                                    onApproveGate = viewModel::approveHumanGate,
                                    onRequestRevision = viewModel::requestGateRevision,
                                    onToggleAgentPause = viewModel::toggleAgentPause,
                                    onUpdateAgentRouting = viewModel::updateAgentRouting
                                )
                            }
                            composable(ROUTE_COMMS) {
                                CommsDebateScreen(
                                    messagesState = messagesState,
                                    activeProjectTitle = activeProject?.title
                                )
                            }
                            composable(ROUTE_MEMORY) {
                                SharedMemoryScreen(
                                    memoryState = memoryState,
                                    activeProjectId = activeProject?.id,
                                    activeProjectTitle = activeProject?.title,
                                    onApproveLesson = viewModel::approveMemoryLesson,
                                    onSubmitAnalytics = viewModel::submitPostPublishAnalytics
                                )
                            }
                            composable(ROUTE_AGENTS) {
                                AgentsDirectoryScreen(
                                    agentsState = agentsState,
                                    onToggleAgentPause = viewModel::toggleAgentPause,
                                    onUpdateAgentRouting = viewModel::updateAgentRouting
                                )
                            }
                            composable(ROUTE_GATEWAY) {
                                GatewayGovernanceScreen(
                                    providersState = providersState,
                                    keyPresence = keyPresence,
                                    providerTestStatus = providerTestStatus,
                                    activeProject = activeProject,
                                    userEmail = userEmail,
                                    onSaveProvider = viewModel::saveProviderConfig,
                                    onClearProviderKey = viewModel::clearProviderKey,
                                    onTestProvider = viewModel::testProviderConnection,
                                    onUpdateGovernance = viewModel::updateProjectGovernance,
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
