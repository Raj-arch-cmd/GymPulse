package com.example.gympulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.gympulse.navigation.Routes
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.ui.theme.screens.ActiveMembersScreen
import com.example.gympulse.ui.theme.screens.LeaderboardScreen
import com.example.gympulse.ui.theme.screens.LoginScreen
import com.example.gympulse.ui.theme.screens.MemberHomeScreen
import com.example.gympulse.ui.theme.screens.OwnerHomeScreen
import com.example.gympulse.ui.theme.screens.ProfileSettingsScreen
import com.example.gympulse.ui.theme.screens.RegisterScreen
import com.example.gympulse.ui.theme.screens.SelectGymScreen
import com.example.gympulse.ui.theme.screens.SessionHistoryScreen
import com.example.gympulse.ui.theme.screens.SplashScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymPulseTheme {
                GymPulseApp()
            }
        }
    }
}

@Composable
fun GymPulseApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onNavigateToLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToOwnerHome = {
                    navController.navigate(Routes.OWNER_HOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToSelectGym = {
                    navController.navigate(Routes.SELECT_GYM) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToMemberHome = { gymId ->
                    navController.navigate(Routes.memberHome(gymId)) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                onNavigateToRegister = {
                    navController.navigate(Routes.REGISTER)
                },
                onMemberSuccess = {
                    navController.navigate(Routes.SELECT_GYM) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onOwnerSuccess = {
                    navController.navigate(Routes.OWNER_HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onMemberSuccess = {
                    navController.navigate(Routes.SELECT_GYM) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onOwnerSuccess = {
                    navController.navigate(Routes.OWNER_HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.SELECT_GYM) {
            SelectGymScreen(
                onGymSelected = { gym ->
                    navController.navigate(Routes.memberHome(gym.gymId)) {
                        popUpTo(Routes.SELECT_GYM) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.MEMBER_HOME) { backStackEntry ->
            val gymId = backStackEntry.arguments?.getString("gymId") ?: ""
            MemberHomeScreen(
                gymId = gymId,
                onChangeGym = {
                    navController.navigate(Routes.SELECT_GYM)
                },
                onNavigateToHistory = { gId, gName ->
                    navController.navigate(Routes.sessionHistory(gId, gName))
                },
                onNavigateToProfile = {
                    navController.navigate(Routes.profileSettings(gymId))
                },
                onNavigateToLeaderboard = { gId, gName ->
                    navController.navigate(Routes.leaderboard(gId, gName))
                },
                onNavigateToActiveMembers = { gId, gName ->
                    navController.navigate(Routes.activeMembers(gId, gName))
                }
            )
        }
        composable(Routes.LEADERBOARD) { backStackEntry ->
            val gymId = backStackEntry.arguments?.getString("gymId") ?: ""
            val gymName = backStackEntry.arguments?.getString("gymName") ?: ""
            LeaderboardScreen(
                gymId = gymId,
                gymName = gymName,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.ACTIVE_MEMBERS) { backStackEntry ->
            val gymId = backStackEntry.arguments?.getString("gymId") ?: ""
            val gymName = backStackEntry.arguments?.getString("gymName") ?: ""
            ActiveMembersScreen(
                gymId = gymId,
                gymName = gymName,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.PROFILE_SETTINGS) { backStackEntry ->
            val gymId = backStackEntry.arguments?.getString("gymId") ?: ""
            ProfileSettingsScreen(
                gymId = gymId,
                onBack = {
                    navController.popBackStack()
                },
                onLogout = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onChangeGym = {
                    navController.navigate(Routes.SELECT_GYM)
                },
                onNavigateToHistory = { gId, gName ->
                    navController.navigate(Routes.sessionHistory(gId, gName))
                }
            )
        }
        composable(Routes.SESSION_HISTORY) { backStackEntry ->
            val gymId = backStackEntry.arguments?.getString("gymId") ?: ""
            val gymName = backStackEntry.arguments?.getString("gymName") ?: ""
            SessionHistoryScreen(
                gymId = gymId,
                gymName = gymName,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.OWNER_HOME) {
            OwnerHomeScreen(
                onLogout = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}