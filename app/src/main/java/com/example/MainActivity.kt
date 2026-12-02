package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreen
import com.example.ui.QureoViewModel
import com.example.ui.screens.AdminCommandCenterScreen
import com.example.ui.screens.UserDashboardScreen
import com.example.ui.theme.QureoEgTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val viewModel: QureoViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            QureoEgTheme(accentHex = uiState.appConfig.themeColor) {
                Crossfade(
                    targetState = uiState.currentScreen,
                    animationSpec = tween(durationMillis = 260),
                    label = "root_screen_transition",
                ) { screen ->
                    when (screen) {
                        AppScreen.USER -> UserDashboardScreen(
                            uiState = uiState,
                            onCodeInputChanged = viewModel::onCodeInputChanged,
                            onActivateCode = { viewModel.activateCode() },
                            onLogoutSession = viewModel::logoutSession,
                            onSelectCourse = viewModel::selectCourseTarget,
                            onStartSolver = viewModel::startSolver,
                            onStopSolver = viewModel::stopSolver,
                            onClearLogs = viewModel::clearSolverLogs,
                            onOpenAdmin = viewModel::openAdminPanel,
                        )

                        AppScreen.ADMIN -> AdminCommandCenterScreen(
                            uiState = uiState,
                            onBack = viewModel::closeAdminPanel,
                            onGenerateCode = viewModel::generateRandomCode,
                            onRefreshCodes = { viewModel.refreshAdminCodes() },
                            onCreateCode = viewModel::createAccessCode,
                            onUpdateStudent = viewModel::updateAccessCodeStudent,
                            onResetDevice = viewModel::resetDeviceForCode,
                            onDeleteCode = viewModel::deleteAccessCode,
                            onToggleMaintenanceInstant = viewModel::toggleMaintenanceInstant,
                            onSaveConfig = viewModel::saveRemoteAppConfig,
                            onClearFeedback = viewModel::clearAdminFeedback,
                        )
                    }
                }
            }
        }
    }
}
