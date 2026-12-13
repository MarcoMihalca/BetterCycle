package ro.utcn.healthconnectapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ro.utcn.healthconnectapp.data.AiCoachUiState
import ro.utcn.healthconnectapp.data.HealthDashboardData
import ro.utcn.healthconnectapp.data.HealthUiState
import ro.utcn.healthconnectapp.data.TimeRange
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import ro.utcn.healthconnectapp.ml.CyclingMlInput
import ro.utcn.healthconnectapp.ui.components.DashboardSkeleton
import ro.utcn.healthconnectapp.ui.components.EmptyDataNotice
import ro.utcn.healthconnectapp.ui.components.ErrorState
import ro.utcn.healthconnectapp.ui.components.ExerciseRow
import ro.utcn.healthconnectapp.ui.components.MlEffortPreviewStrip
import ro.utcn.healthconnectapp.ui.components.PartialPermissionsBanner
import ro.utcn.healthconnectapp.ui.components.PermissionsOnboardingState
import ro.utcn.healthconnectapp.ui.components.PrimaryMetricsSection
import ro.utcn.healthconnectapp.ui.components.SecondaryMetricsRow
import ro.utcn.healthconnectapp.ui.components.UnavailableState

private data class CycleNavTab(
    val label: String,
    val icon: ImageVector
)

private val MainNavTabs = listOf(
    CycleNavTab("Ciclism", Icons.AutoMirrored.Rounded.DirectionsBike),
    CycleNavTab("Analiză ML", Icons.Rounded.Insights),
    CycleNavTab("Antrenor AI", Icons.Rounded.AutoAwesome)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: HealthUiState,
    realMlPrediction: CyclingEffortPrediction?,
    mlPrediction: CyclingEffortPrediction?,
    mlActiveInput: CyclingMlInput,
    isMlWhatIfMode: Boolean,
    aiState: AiCoachUiState,
    onSelectTimeRange: (TimeRange) -> Unit,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestAllPermissions: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onOpenPrivacyRationale: () -> Unit,
    onInsertSampleData: () -> Unit,
    onDismissStatusMessage: () -> Unit,
    onUpdateMlWhatIf: (CyclingMlInput) -> Unit,
    onResetMlToHealthConnect: () -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onClearGeminiApiKey: () -> Unit,
    onSendCoachQuestion: (String) -> Unit,
    onRetryLastCoachQuestion: () -> Unit,
    onDismissCoachError: () -> Unit,
    onClearCoachChat: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingAiPrompt by rememberSaveable { mutableStateOf<String?>(null) }

    val statusMessage = (uiState as? HealthUiState.Ready)?.statusMessage
    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            val needsWriteAction = "scriere" in statusMessage.lowercase()
            val result = snackbarHostState.showSnackbar(
                message = statusMessage,
                actionLabel = if (needsWriteAction) "Acordă" else null,
                duration = if (needsWriteAction) SnackbarDuration.Long else SnackbarDuration.Short
            )
            onDismissStatusMessage()
            if (result == SnackbarResult.ActionPerformed && needsWriteAction) {
                onRequestAllPermissions()
            }
        }
    }

    val isRefreshing = (uiState as? HealthUiState.Ready)?.isRefreshing == true
    val canRefresh = uiState is HealthUiState.Ready || uiState is HealthUiState.Error

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "CycleHealth",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    actions = {
                        IconButton(
                            onClick = onRefresh,
                            enabled = canRefresh && !isRefreshing
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Actualizează datele"
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Mai multe opțiuni"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (uiState is HealthUiState.Ready) {
                                    DropdownMenuItem(
                                        text = { Text("Date test ciclism (Emulator)") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Science,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onInsertSampleData()
                                        }
                                    )
                                }
                                if (uiState !is HealthUiState.Unavailable) {
                                    DropdownMenuItem(
                                        text = { Text("Setări Health Connect") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenHealthConnectSettings()
                                        }
                                    )
                                }
                                if (selectedTab == 2 && aiState.messages.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Șterge chat AI") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onClearCoachChat()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Confidențialitate") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenPrivacyRationale()
                                    }
                                )
                            }
                        }
                    }
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    MainNavTabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (selectedTab) {
                0 -> CyclingDashboardTab(
                    uiState = uiState,
                    mlPrediction = realMlPrediction,
                    onSelectTimeRange = onSelectTimeRange,
                    onRefresh = onRefresh,
                    onRequestPermissions = onRequestPermissions,
                    onOpenPlayStore = onOpenPlayStore,
                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                    onInsertSampleData = onInsertSampleData,
                    onOpenMlTab = { selectedTab = 1 }
                )

                1 -> MlEffortScreen(
                    prediction = mlPrediction,
                    activeInput = mlActiveInput,
                    isWhatIfMode = isMlWhatIfMode,
                    onUpdateWhatIf = onUpdateMlWhatIf,
                    onResetToHealthConnect = onResetMlToHealthConnect,
                    onAskAiAboutEffort = { prompt ->
                        pendingAiPrompt = prompt
                        selectedTab = 2
                    }
                )

                2 -> AiCoachScreen(
                    aiState = aiState,
                    pendingPrompt = pendingAiPrompt,
                    onConsumePendingPrompt = { pendingAiPrompt = null },
                    onSaveApiKey = onSaveGeminiApiKey,
                    onClearApiKey = onClearGeminiApiKey,
                    onSendQuestion = onSendCoachQuestion,
                    onRetryLastQuestion = onRetryLastCoachQuestion,
                    onDismissError = onDismissCoachError
                )
            }
        }
    }
}

@Composable
private fun CyclingDashboardTab(
    uiState: HealthUiState,
    mlPrediction: CyclingEffortPrediction?,
    onSelectTimeRange: (TimeRange) -> Unit,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInsertSampleData: () -> Unit,
    onOpenMlTab: () -> Unit
) {
    AnimatedContent(
        targetState = uiState,
        contentKey = { state -> state::class },
        transitionSpec = {
            fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                fadeOut(animationSpec = tween(durationMillis = 150))
        },
        modifier = Modifier.fillMaxSize(),
        label = "dashboardStateTransition"
    ) { state ->
        when (state) {
            is HealthUiState.Loading -> {
                DashboardSkeleton()
            }

            is HealthUiState.Unavailable -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    UnavailableState(
                        availability = state.availability,
                        onInstallOrUpdate = onOpenPlayStore
                    )
                }
            }

            is HealthUiState.NeedsPermissions -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    PermissionsOnboardingState(
                        grantedCount = state.grantedCount,
                        totalCount = state.totalCount,
                        onRequestPermissions = onRequestPermissions
                    )
                }
            }

            is HealthUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    ErrorState(
                        message = state.message,
                        onRetry = onRefresh
                    )
                }
            }

            is HealthUiState.Ready -> {
                ReadyDashboardContent(
                    data = state.data,
                    timeRange = state.timeRange,
                    isRefreshing = state.isRefreshing,
                    missingReadPermissionsCount = state.missingReadPermissionsCount,
                    mlPrediction = mlPrediction,
                    onSelectTimeRange = onSelectTimeRange,
                    onRequestPermissions = onRequestPermissions,
                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                    onInsertSampleData = onInsertSampleData,
                    onOpenMlTab = onOpenMlTab
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadyDashboardContent(
    data: HealthDashboardData,
    timeRange: TimeRange,
    isRefreshing: Boolean,
    missingReadPermissionsCount: Int,
    mlPrediction: CyclingEffortPrediction?,
    onSelectTimeRange: (TimeRange) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInsertSampleData: () -> Unit,
    onOpenMlTab: () -> Unit
) {
    val ranges = TimeRange.entries
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 0.6f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "refreshDimAlpha"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "time_range_selector") {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                ranges.forEachIndexed { index, range ->
                    SegmentedButton(
                        selected = range == timeRange,
                        onClick = { onSelectTimeRange(range) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ranges.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        label = {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    )
                }
            }
        }

        if (missingReadPermissionsCount > 0) {
            item(key = "partial_permissions_banner") {
                PartialPermissionsBanner(
                    missingCount = missingReadPermissionsCount,
                    onRequestPermissions = onRequestPermissions
                )
            }
        }

        if (data.isEmpty()) {
            item(key = "empty_notice") {
                EmptyDataNotice(
                    timeRange = timeRange,
                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                    onInsertSampleData = onInsertSampleData,
                    modifier = Modifier.alpha(contentAlpha)
                )
            }
        } else {
            item(key = "primary_metrics") {
                PrimaryMetricsSection(
                    distanceMeters = data.distanceMeters,
                    avgSpeedKmh = data.avgSpeedKmh,
                    totalCyclingMinutes = data.totalCyclingMinutes,
                    heartRate = data.heartRate,
                    heartRateZone = mlPrediction?.heartRateZone,
                    modifier = Modifier.alpha(contentAlpha)
                )
            }

            if (mlPrediction != null) {
                item(key = "ml_effort_preview") {
                    MlEffortPreviewStrip(
                        prediction = mlPrediction,
                        onOpenMlTab = onOpenMlTab,
                        modifier = Modifier.alpha(contentAlpha)
                    )
                }
            }

            item(key = "secondary_metrics") {
                SecondaryMetricsRow(
                    totalCaloriesKcal = data.totalCaloriesKcal,
                    steps = data.steps,
                    modifier = Modifier.alpha(contentAlpha)
                )
            }

            item(key = "exercises_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(contentAlpha)
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sesiuni de ciclism și exerciții",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (data.exercises.isNotEmpty()) {
                            Text(
                                text = "${data.exercises.size}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        if (data.exercises.isEmpty()) {
                            Text(
                                text = "Nicio sesiune înregistrată în acest interval.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                data.exercises.forEachIndexed { index, exercise ->
                                    ExerciseRow(item = exercise)
                                    if (index < data.exercises.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp, start = 2.dp, end = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Ultima actualizare: ${data.lastUpdatedLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Sursă: Google Health Connect (local pe dispozitiv)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
