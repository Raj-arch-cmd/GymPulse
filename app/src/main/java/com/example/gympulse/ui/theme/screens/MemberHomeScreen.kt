package com.example.gympulse.ui.theme.screens

import android.Manifest
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gympulse.geofence.GeofenceManager
import com.example.gympulse.ui.theme.components.BestTimeCard
import com.example.gympulse.ui.theme.components.GamificationStatCard
import com.example.gympulse.ui.theme.components.GymAnnouncementBanner
import com.example.gympulse.util.LocationHelper
import com.example.gympulse.util.ProximityResult
import com.example.gympulse.viewmodel.AnalyticsState
import com.example.gympulse.viewmodel.AnalyticsViewModel
import com.example.gympulse.viewmodel.GymViewModel
import com.example.gympulse.viewmodel.SessionState
import com.example.gympulse.viewmodel.SessionViewModel
import com.google.firebase.auth.FirebaseAuth

@Composable
fun MemberHomeScreen(
    gymId: String,
    onChangeGym: () -> Unit,
    onNavigateToHistory: (String, String) -> Unit = { _, _ -> },
    onNavigateToProfile: () -> Unit = {},
    onNavigateToLeaderboard: (String, String) -> Unit = { _, _ -> },
    onNavigateToActiveMembers: (String, String) -> Unit = { _, _ -> },
    gymViewModel: GymViewModel = viewModel(),
    sessionViewModel: SessionViewModel = viewModel(),
    analyticsViewModel: AnalyticsViewModel = viewModel()
) {
    val selectedGym by gymViewModel.selectedGym.collectAsStateWithLifecycle()
    val liveCount by gymViewModel.liveCount.collectAsStateWithLifecycle()
    val crowdLevel by gymViewModel.crowdLevel.collectAsStateWithLifecycle()
    val showOverCapacityWarning by gymViewModel.showOverCapacityWarning.collectAsStateWithLifecycle()
    val isCheckedIn by sessionViewModel.isCheckedIn.collectAsStateWithLifecycle()
    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val visitCount by sessionViewModel.visitCount.collectAsStateWithLifecycle()
    val aiState by analyticsViewModel.analyticsState.collectAsStateWithLifecycle()
    val hourlyStats by analyticsViewModel.hourlyStats.collectAsStateWithLifecycle()
    val bestTimeRecommendation by analyticsViewModel.bestTimeRecommendation.collectAsStateWithLifecycle()
    val rewardMessage by sessionViewModel.rewardMessage.collectAsStateWithLifecycle()

    val userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    Log.d("GymPulseDebug", "MemberHomeScreen: userId = $userId")
    
    val context = LocalContext.current
    val geofenceManager = remember { GeofenceManager(context) }
    val userPrefsRepository = remember { com.example.gympulse.repository.UserPreferencesRepository(context) }

    var userProfileName by remember { mutableStateOf<String?>(userPrefsRepository.cachedUserName.takeIf { it.isNotBlank() }) }
    var isLoadingProfile by remember { mutableStateOf(userProfileName == null) }
    var userPoints by remember { mutableStateOf(0) }
    var userStreak by remember { mutableStateOf(0) }

    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            com.example.gympulse.repository.AuthRepository().listenToUser(userId)
                .collect { user ->
                    if (user != null) {
                        userPoints = user.points
                        userStreak = user.streakCount
                        if (user.name.isNotBlank()) {
                            userProfileName = user.name
                            userPrefsRepository.cachedUserName = user.name
                        }
                    } else if (userProfileName.isNullOrBlank()) {
                        userProfileName = FirebaseAuth.getInstance().currentUser?.displayName
                            ?: FirebaseAuth.getInstance().currentUser?.email?.substringBefore("@")
                            ?: "Member"
                    }
                    isLoadingProfile = false
                }
        } else {
            userPoints = 0
            userStreak = 0
            isLoadingProfile = false
        }
    }

    var snackMessage by remember { mutableStateOf("") }
    var isCheckingLocation by remember { mutableStateOf(false) }
    var locationErrorDialogMessage by remember { mutableStateOf<String?>(null) }
    var locationErrorDialogTitle by remember { mutableStateOf("Outside Check-In Range") }
    val coroutineScope = rememberCoroutineScope()

    // Permissions logic
    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) snackMessage = "Auto check-out enabled!"
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
    }

    // Load Data
    LaunchedEffect(gymId) {
        Log.d("GymPulseDebug", "MemberHomeScreen: gymId received = $gymId")
        if (gymId.isNotEmpty()) gymViewModel.loadGymById(gymId)
    }

    LaunchedEffect(selectedGym?.gymId, userId, userPrefsRepository.quietGymAlerts, userPrefsRepository.aiWorkoutInsights) {
        selectedGym?.let { gym ->
            analyticsViewModel.getAIInsights(gym.gymId, gym.name, userPrefsRepository.aiWorkoutInsights)
            sessionViewModel.listenToActiveSession(userId, gym.gymId)
            sessionViewModel.loadVisitCount(userId)
            geofenceManager.addGeofence(gym.gymId, gym.latitude, gym.longitude)

            // Sync FCM Quiet Gym Alerts topic subscription
            com.example.gympulse.fcm.FcmTopicManager.syncQuietGymSubscription(
                context = context,
                isEnabled = userPrefsRepository.quietGymAlerts,
                currentGymId = gym.gymId
            )
        }
    }

    LaunchedEffect(Unit) {
        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    LaunchedEffect(isCheckedIn) {
        Log.d("GymPulseDebug", "MemberHomeScreen: UI State changed. isCheckedIn = $isCheckedIn")
    }

    val networkMonitor = remember { com.example.gympulse.util.NetworkMonitor(context) }
    val isOffline by networkMonitor.isOffline.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            networkMonitor.unregister()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D))) {
        if (locationErrorDialogMessage != null) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { locationErrorDialogMessage = null }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF22252A),
                    border = BorderStroke(1.dp, Color(0xFF3A3F47)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = locationErrorDialogTitle,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = locationErrorDialogMessage ?: "",
                            fontSize = 14.sp,
                            color = Color(0xFFD0D4DA),
                            lineHeight = 19.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = "OK",
                                color = Color(0xFF00E5A0),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { locationErrorDialogMessage = null }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(36.dp))

            // Offline Banner
            com.example.gympulse.ui.theme.components.OfflineBanner(isOffline = isOffline)

            // Reward Feedback Banner
            val rewardText = rewardMessage
            if (!rewardText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clickable { sessionViewModel.clearRewardMessage() },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF161616),
                    border = BorderStroke(1.dp, Color(0xFF00E5A0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = rewardText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5A0),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { sessionViewModel.clearRewardMessage() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Text("✕", color = Color(0xFF888888), fontSize = 14.sp)
                        }
                    }
                }
            }

            // Gym Announcement Banner
            if (selectedGym?.announcement?.isNotBlank() == true) {
                GymAnnouncementBanner(
                    announcement = selectedGym?.announcement ?: "",
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToProfile() }
                ) {
                    Text("Welcome back", fontSize = 14.sp, color = Color(0xFF888888))
                    Spacer(modifier = Modifier.height(2.dp))
                    if (isLoadingProfile) {
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1E2229))
                        )
                    } else {
                        Text(
                            text = userProfileName?.ifBlank { "Member" } ?: "Member",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                IconButton(
                    onClick = onNavigateToProfile,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5A0).copy(alpha = 0.16f))
                        .border(
                            width = 1.dp,
                            color = Color(0xFF00E5A0).copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Profile & Settings",
                        tint = Color(0xFF00E5A0),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Gym Banner
            selectedGym?.let { gym ->
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gym.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(gym.address, fontSize = 12.sp, color = Color(0xFF888888))
                        }
                        TextButton(onClick = { geofenceManager.removeAllGeofences(); onChangeGym() }) {
                            Text("Change", color = Color(0xFF00E5A0), fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Occupancy Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        selectedGym?.let { gym ->
                            onNavigateToActiveMembers(gym.gymId, gym.name)
                        } ?: onNavigateToActiveMembers(gymId, "Gym")
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(crowdLevel, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (selectedGym != null) "$liveCount Members" else "-- Members",
                            fontSize = 15.sp,
                            color = Color(0xFF888888)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• Who's Here >",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5A0)
                        )
                    }

                    if (showOverCapacityWarning) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "⚠️ Above recommended capacity",
                            fontSize = 13.sp,
                            color = Color(0xFFFF5252),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Gym Leaderboard Shortcut Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        selectedGym?.let { gym ->
                            onNavigateToLeaderboard(gym.gymId, gym.name)
                        } ?: onNavigateToLeaderboard(gymId, "Gym")
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF181818)),
                border = BorderStroke(1.dp, Color(0xFF00E5A0).copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🏆", fontSize = 22.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Gym Leaderboard",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "See top members, points & streaks",
                                fontSize = 12.sp,
                                color = Color(0xFF888888)
                            )
                        }
                    }
                    Text("View >", color = Color(0xFF00E5A0), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Best Time to Visit Card
            BestTimeCard(recommendation = bestTimeRecommendation)

            Spacer(modifier = Modifier.height(16.dp))

            // --- AI INSIGHTS CARD PLACEMENT ---
            GeminiInsightCard(
                state = aiState,
                hourlyStats = hourlyStats,
                onRetry = { selectedGym?.let { analyticsViewModel.getAIInsights(it.gymId, it.name, userPrefsRepository.aiWorkoutInsights) } }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Action Button
            Button(
                onClick = {
                    val gym = selectedGym ?: return@Button
                    val gId = gym.gymId
                    if (isCheckedIn) {
                        sessionViewModel.checkOut(context, userId, gId)
                    } else {
                        if (userPrefsRepository.geofenceAutoCheckIn) {
                            isCheckingLocation = true
                            coroutineScope.launch {
                                when (val result = LocationHelper.checkProximity(context, gym.latitude, gym.longitude)) {
                                    is ProximityResult.WithinRange -> {
                                        isCheckingLocation = false
                                        sessionViewModel.checkIn(userId, gId)
                                    }
                                    is ProximityResult.TooFar -> {
                                        isCheckingLocation = false
                                        val roundedDist = result.distanceMeters.toInt()
                                        locationErrorDialogTitle = "Outside Check-In Range"
                                        locationErrorDialogMessage = "You appear to be ~$roundedDist meters away from ${gym.name}. Move closer (within 100m) to check in."
                                    }
                                    is ProximityResult.LocationUnavailable -> {
                                        isCheckingLocation = false
                                        locationErrorDialogTitle = "Location Unavailable"
                                        locationErrorDialogMessage = result.reason
                                    }
                                }
                            }
                        } else {
                            // Geofence Auto Check-In is OFF: bypass location check and allow manual check-in from anywhere immediately
                            sessionViewModel.checkIn(userId, gId)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isCheckedIn) Color(0xFFFF5252) else Color(0xFF00E5A0)),
                enabled = selectedGym != null && sessionState !is SessionState.Loading && !isCheckingLocation
            ) {
                if (isCheckingLocation) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(if (isCheckedIn) "Check Out" else "Check In", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stats Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GamificationStatCard("Streak", "$userStreak 🔥", Modifier.weight(1f))
                GamificationStatCard("Points", "$userPoints ⚡", Modifier.weight(1f))
                Box(modifier = Modifier.weight(1f).clickable {
                    selectedGym?.let { gym ->
                        onNavigateToHistory(gym.gymId, gym.name)
                    }
                }) {
                    GamificationStatCard("Visits", "$visitCount 🏋️", Modifier.fillMaxWidth())
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun GeminiInsightCard(state: AnalyticsState, hourlyStats: Map<Int, Int>, onRetry: () -> Unit) {
    var selectedInsightsTab by remember { mutableStateOf(0) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
        border = BorderStroke(1.dp, Color(0xFF2A2A2A))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Segmented pill toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0D0D0D))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selectedInsightsTab == 0) Color(0xFF22252A) else Color.Transparent)
                        .clickable { selectedInsightsTab = 0 }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AI Insights",
                        fontSize = 13.sp,
                        fontWeight = if (selectedInsightsTab == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedInsightsTab == 0) Color(0xFF00E5A0) else Color(0xFF9E9E9E)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selectedInsightsTab == 1) Color(0xFF22252A) else Color.Transparent)
                        .clickable { selectedInsightsTab = 1 }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Hourly Chart",
                        fontSize = 13.sp,
                        fontWeight = if (selectedInsightsTab == 1) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedInsightsTab == 1) Color(0xFF00E5A0) else Color(0xFF9E9E9E)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedInsightsTab == 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF00E5A0), CircleShape))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("GymPulse AI Insights", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5A0))
                }
                Spacer(modifier = Modifier.height(10.dp))
                when (state) {
                    is AnalyticsState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(CircleShape), color = Color(0xFF00E5A0))
                    is AnalyticsState.Disabled -> Text("AI Insights are turned off in Profile & Settings", fontSize = 14.sp, color = Color(0xFF9E9E9E), lineHeight = 20.sp)
                    is AnalyticsState.Success -> Text(state.insight, fontSize = 14.sp, color = Color.White, lineHeight = 20.sp)
                    is AnalyticsState.Error -> {
                        Text(state.message, color = Color(0xFFFF5252))
                        TextButton(onClick = onRetry) { Text("Retry", color = Color(0xFF00E5A0)) }
                    }
                    else -> {}
                }
            } else {
                Text("Peak vs. Quiet Hours", fontSize = 12.sp, color = Color(0xFF9E9E9E))
                Spacer(modifier = Modifier.height(12.dp))

                if (hourlyStats.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No historical data available yet.",
                            fontSize = 13.sp,
                            color = Color(0xFF9E9E9E)
                        )
                    }
                } else {
                    val sortedEntries = hourlyStats.entries.sortedBy { it.key }
                    val maxCount = sortedEntries.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
                    val peakHour = sortedEntries.maxByOrNull { it.value }?.key
                    val nonZeroEntries = sortedEntries.filter { it.value > 0 }
                    val quietHour = if (nonZeroEntries.isNotEmpty()) nonZeroEntries.minByOrNull { it.value }?.key else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val maxBarHeight = 76.dp
                            val minBarHeight = 8.dp

                            sortedEntries.forEach { (hour, count) ->
                                val barHeight = if (count <= 0) minBarHeight else (maxBarHeight * (count.toFloat() / maxCount.toFloat())).coerceAtLeast(minBarHeight)
                                val barColor = when (hour) {
                                    peakHour -> Color(0xFFFF7070)
                                    quietHour -> Color(0xFF00E5A0)
                                    else -> Color(0xFF2F3338)
                                }
                                val displayHour = when {
                                    hour == 0 -> "12 AM"
                                    hour < 12 -> "$hour AM"
                                    hour == 12 -> "12 PM"
                                    else -> "${hour - 12} PM"
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.width(52.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        fontSize = 10.sp,
                                        color = Color(0xFF9E9E9E),
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .height(maxBarHeight)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(22.dp)
                                                .height(barHeight)
                                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                .background(barColor)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = displayHour,
                                        fontSize = 10.sp,
                                        color = Color(0xFF9E9E9E),
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
