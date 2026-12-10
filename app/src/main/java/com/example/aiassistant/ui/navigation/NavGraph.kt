package com.example.aiassistant.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aiassistant.AppContainer
import com.example.aiassistant.ui.clustering.ClustersScreen
import com.example.aiassistant.ui.clustering.ClustersViewModel
import com.example.aiassistant.ui.digest.DigestScreen
import com.example.aiassistant.ui.digest.DigestViewModel
import com.example.aiassistant.ui.home.HomeScreen
import com.example.aiassistant.ui.home.HomeViewModel
import com.example.aiassistant.ui.onboarding.OnboardingScreen
import com.example.aiassistant.ui.onboarding.OnboardingViewModel
import com.example.aiassistant.ui.reminders.RemindersScreen
import com.example.aiassistant.ui.reminders.RemindersViewModel
import com.example.aiassistant.ui.search.SearchScreen
import com.example.aiassistant.ui.search.SearchViewModel
import com.example.aiassistant.ui.settings.ApiKeySettingsScreen
import com.example.aiassistant.ui.simulation.SimulationScreen
import com.example.aiassistant.ui.simulation.SimulationViewModel
import com.example.aiassistant.ui.sms.SmsSettingsScreen
import com.example.aiassistant.ui.sources.SourcesSettingsScreen
import com.example.aiassistant.ui.telegram.TelegramSettingsScreen
import com.example.aiassistant.ui.telegram.TelegramSettingsViewModel
import com.example.aiassistant.ui.tokenusage.TokenUsageScreen
import com.example.aiassistant.ui.tokenusage.TokenUsageViewModel

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS_API_KEY = "settings/api_key"
    const val TOKEN_USAGE = "token_usage"
    const val SOURCES = "sources"
    const val DIGEST = "digest"
    const val TELEGRAM = "telegram"
    const val CLUSTERS = "clusters"
    const val SEARCH = "search"
    const val REMINDERS = "reminders"
    const val SMS = "sms"
    const val SIMULATION = "simulation"
}

@Composable
fun AppNavGraph(container: AppContainer) {
    val navController: NavHostController = rememberNavController()
    val context = LocalContext.current

    val startDestination = if (container.apiKeyManager.hasKey()) Routes.HOME else Routes.ONBOARDING

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            val viewModel = remember(container) {
                OnboardingViewModel(container.geminiRepository, container.apiKeyManager)
            }
            OnboardingScreen(
                viewModel = viewModel,
                onOnboardingComplete = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                onOpenGetKeyLink = {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://aistudio.google.com/apikey"),
                    )
                    context.startActivity(intent)
                },
            )
        }

        composable(Routes.HOME) {
            val viewModel = remember(container) {
                HomeViewModel(container.messageRepository)
            }
            HomeScreen(
                viewModel = viewModel,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_API_KEY) },
                onOpenTokenUsage = { navController.navigate(Routes.TOKEN_USAGE) },
                onOpenSources = { navController.navigate(Routes.SOURCES) },
                onOpenDigest = { navController.navigate(Routes.DIGEST) },
                onOpenTelegram = { navController.navigate(Routes.TELEGRAM) },
                onOpenClusters = { navController.navigate(Routes.CLUSTERS) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                onOpenSms = { navController.navigate(Routes.SMS) },
                onOpenSimulation = { navController.navigate(Routes.SIMULATION) },
            )
        }

        composable(Routes.SETTINGS_API_KEY) {
            ApiKeySettingsScreen(
                apiKeyManager = container.apiKeyManager,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.TOKEN_USAGE) {
            val viewModel = remember(container) {
                TokenUsageViewModel(container.tokenUsageRepository)
            }
            TokenUsageScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SOURCES) {
            SourcesSettingsScreen(
                gmailAuthManager = container.gmailAuthManager,
                gmailSourceAdapter = container.gmailSourceAdapter,
                messageRepository = container.messageRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.DIGEST) {
            val viewModel = remember(container) {
                DigestViewModel(
                    digestRepository = container.digestRepository,
                    digestPreferences = container.digestPreferences,
                    appContext = container.applicationContext,
                )
            }
            DigestScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CLUSTERS) {
            val viewModel = remember(container) {
                ClustersViewModel(container.clusteringRepository)
            }
            ClustersScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SEARCH) {
            val viewModel = remember(container) {
                SearchViewModel(container.semanticSearchRepository)
            }
            SearchScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.REMINDERS) {
            val viewModel = remember(container) {
                RemindersViewModel(container.reminderExtractionRepository)
            }
            RemindersScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SMS) {
            SmsSettingsScreen(
                smsSourceAdapter = container.smsSourceAdapter,
                messageRepository = container.messageRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SIMULATION) {
            val viewModel = remember(container) {
                SimulationViewModel(
                    simulationRepository = container.simulationRepository,
                    simulationPreferences = container.simulationPreferences,
                )
            }
            SimulationScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.TELEGRAM) {
            val viewModel = remember(container) {
                TelegramSettingsViewModel(
                    authManager = container.telegramAuthManager,
                    sourceAdapter = container.telegramSourceAdapter,
                    messageRepository = container.messageRepository,
                )
            }
            TelegramSettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
