package com.chesspilot.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.chesspilot.preferences.SettingsRepository
import com.chesspilot.ui.home.HomeScreen
import com.chesspilot.ui.calibration.CalibrationScreen
import com.chesspilot.ui.analysis.ChessAnalysisScreen
import com.chesspilot.ui.settings.SettingsScreen
import com.chesspilot.ui.theme.ChessPilotTheme

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val CALIBRATION = "calibration"
    const val ANALYSIS = "analysis"
}

@Composable
fun ChessPilotApp(appContext: Context) {
    val vm: AppViewModel = viewModel(factory = remember {
        viewModelFactory { initializer { AppViewModel(SettingsRepository(appContext)) } }
    })
    val settings by vm.settings.collectAsStateWithLifecycle()
    val nav = rememberNavController()

    ChessPilotTheme(settings.theme) {
        NavHost(nav, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                HomeScreen(
                    onStartSession = { nav.navigate(Routes.CALIBRATION) },
                    onSavedProfiles = { nav.navigate(Routes.CALIBRATION) },
                    onOpenAnalysis = {
                        nav.currentBackStackEntry?.savedStateHandle?.remove<String>("analysisPlacement")
                        nav.navigate(Routes.ANALYSIS)
                    },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onAbout = { nav.navigate(Routes.ABOUT) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(settings, vm::update, onBack = { nav.popBackStack() })
            }
            composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.CALIBRATION) {
                CalibrationScreen(
                    onBack = { nav.popBackStack() },
                    confidenceThreshold = settings.confidenceThreshold,
                    onAnalyzePosition = { placement ->
                        nav.currentBackStackEntry?.savedStateHandle?.set("analysisPlacement", placement)
                        nav.navigate(Routes.ANALYSIS)
                    },
                )
            }
            composable(Routes.ANALYSIS) {
                val placement = nav.previousBackStackEntry?.savedStateHandle?.get<String>("analysisPlacement")
                ChessAnalysisScreen(
                    initialPlacementFen = placement,
                    initialSearchDepth = settings.searchDepth.coerceIn(1, 40),
                    thinkTimeMs = settings.thinkTimeMs.coerceIn(100, 30_000),
                    engineSkill = settings.engineSkill.coerceIn(0, 20),
                    multiPv = settings.multiPv.coerceIn(1, 5),
                    showEvaluation = settings.showEvaluation,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
