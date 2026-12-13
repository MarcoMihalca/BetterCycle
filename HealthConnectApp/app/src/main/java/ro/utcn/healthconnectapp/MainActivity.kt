package ro.utcn.healthconnectapp

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.utcn.healthconnectapp.ui.HealthViewModel
import ro.utcn.healthconnectapp.ui.screens.DashboardScreen
import ro.utcn.healthconnectapp.ui.screens.PrivacyRationaleActivity
import ro.utcn.healthconnectapp.ui.theme.HealthConnectTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HealthViewModel by viewModels()
    private var skipNextResumeRefresh = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            HealthConnectTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val realMlPrediction by viewModel.realMlPrediction.collectAsStateWithLifecycle()
                val mlPrediction by viewModel.mlPrediction.collectAsStateWithLifecycle()
                val mlActiveInput by viewModel.mlActiveInput.collectAsStateWithLifecycle()
                val isMlWhatIfMode by viewModel.isMlWhatIfMode.collectAsStateWithLifecycle()
                val aiState by viewModel.aiState.collectAsStateWithLifecycle()

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = PermissionController.createRequestPermissionResultContract()
                ) { grantedPermissions ->
                    viewModel.onPermissionsResult(grantedPermissions)
                }

                DashboardScreen(
                    uiState = uiState,
                    realMlPrediction = realMlPrediction,
                    mlPrediction = mlPrediction,
                    mlActiveInput = mlActiveInput,
                    isMlWhatIfMode = isMlWhatIfMode,
                    aiState = aiState,
                    onSelectTimeRange = viewModel::selectTimeRange,
                    onRefresh = viewModel::refresh,
                    onRequestPermissions = {
                        skipNextResumeRefresh = true
                        permissionLauncher.launch(viewModel.requiredPermissions)
                    },
                    onRequestAllPermissions = {
                        skipNextResumeRefresh = true
                        permissionLauncher.launch(viewModel.allPermissions)
                    },
                    onOpenPlayStore = ::openPlayStoreForHealthConnect,
                    onOpenHealthConnectSettings = ::openHealthConnectSettings,
                    onOpenPrivacyRationale = {
                        startActivity(Intent(this, PrivacyRationaleActivity::class.java))
                    },
                    onInsertSampleData = viewModel::insertEmulatorSampleData,
                    onDismissStatusMessage = viewModel::clearStatusMessage,
                    onUpdateMlWhatIf = viewModel::updateMlWhatIf,
                    onResetMlToHealthConnect = viewModel::resetMlToHealthConnect,
                    onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                    onClearGeminiApiKey = viewModel::clearGeminiApiKey,
                    onSendCoachQuestion = viewModel::sendCoachQuestion,
                    onRetryLastCoachQuestion = viewModel::retryLastCoachQuestion,
                    onDismissCoachError = viewModel::dismissCoachError,
                    onClearCoachChat = viewModel::clearCoachChat
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (skipNextResumeRefresh) {
            skipNextResumeRefresh = false
        } else {
            viewModel.checkAndLoad()
        }
    }

    private fun openPlayStoreForHealthConnect() {
        val packageName = "com.google.android.apps.healthdata"
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
        try {
            startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            )
            try {
                startActivity(webIntent)
            } catch (_: ActivityNotFoundException) {
                // No Play Store or browser installed on this device.
            }
        }
    }

    private fun openHealthConnectSettings() {
        val settingsIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
        try {
            startActivity(settingsIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"))
            } catch (_: ActivityNotFoundException) {
                openPlayStoreForHealthConnect()
            }
        }
    }
}
