package com.example.gympulse.ui.theme.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gympulse.model.User
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.ui.theme.components.OfflineBanner
import com.example.gympulse.util.ImageUtils
import com.example.gympulse.util.NetworkMonitor
import com.example.gympulse.viewmodel.LeaderboardUiState
import com.example.gympulse.viewmodel.LeaderboardViewModel
import com.google.firebase.auth.FirebaseAuth

@Composable
fun LeaderboardScreen(
    gymId: String,
    gymName: String,
    onBack: () -> Unit,
    viewModel: LeaderboardViewModel = viewModel()
) {
    val isPreview = LocalInspectionMode.current
    if (isPreview) {
        val sampleUsers = listOf(
            User(uid = "1", name = "Alex Morgan", points = 180, streakCount = 7, role = "MEMBER"),
            User(uid = "2", name = "Sarah Connor", points = 140, streakCount = 5, role = "MEMBER"),
            User(uid = "curr", name = "John Doe (You)", points = 110, streakCount = 4, role = "MEMBER"),
            User(uid = "4", name = "David Miller", points = 80, streakCount = 2, role = "MEMBER"),
            User(uid = "5", name = "Emma Watson", points = 50, streakCount = 1, role = "MEMBER")
        )
        LeaderboardContent(
            gymName = gymName,
            uiState = LeaderboardUiState.Success(sampleUsers),
            currentUserId = "curr",
            isOffline = false,
            onBack = onBack
        )
        return
    }

    val context = LocalContext.current
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val networkMonitor = remember { NetworkMonitor(context) }
    val isOffline by networkMonitor.isOffline.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            networkMonitor.unregister()
        }
    }

    LaunchedEffect(gymId) {
        if (gymId.isNotEmpty()) {
            viewModel.loadLeaderboard(gymId)
        }
    }

    LeaderboardContent(
        gymName = gymName,
        uiState = uiState,
        currentUserId = currentUserId,
        isOffline = isOffline,
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardContent(
    gymName: String,
    uiState: LeaderboardUiState,
    currentUserId: String,
    isOffline: Boolean,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = Color(0xFF0D0D0D),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Gym Leaderboard 🏆",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = gymName,
                            fontSize = 13.sp,
                            color = Color(0xFF9E9E9E),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0D0D0D)
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0D0D0D))
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Offline Banner
            OfflineBanner(isOffline = isOffline)

            when (uiState) {
                is LeaderboardUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E5A0))
                    }
                }

                is LeaderboardUiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.message,
                            color = Color(0xFFFF5252),
                            fontSize = 14.sp
                        )
                    }
                }

                is LeaderboardUiState.Empty -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No leaderboard rankings available yet for this gym.",
                            color = Color(0xFF9E9E9E),
                            fontSize = 14.sp
                        )
                    }
                }

                is LeaderboardUiState.Success -> {
                    val members = uiState.members
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(members) { index, user ->
                            LeaderboardUserRow(
                                rank = index + 1,
                                user = user,
                                isCurrentUser = user.uid == currentUserId
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardUserRow(
    rank: Int,
    user: User,
    isCurrentUser: Boolean
) {
    val rankBadgeText = when (rank) {
        1 -> "🥇 #1"
        2 -> "🥈 #2"
        3 -> "🥉 #3"
        else -> "#$rank"
    }

    val rankBadgeColor = when (rank) {
        1 -> Color(0xFFFFD700)
        2 -> Color(0xFFC0C0C0)
        3 -> Color(0xFFCD7F32)
        else -> Color(0xFF888888)
    }

    val avatarBitmap by produceState<Bitmap?>(initialValue = null, key1 = user.photoBase64) {
        value = ImageUtils.decodeBase64ToBitmap(user.photoBase64)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) Color(0xFF00E5A0).copy(alpha = 0.12f) else Color(0xFF161616)
        ),
        border = BorderStroke(
            width = if (isCurrentUser) 1.5.dp else 1.dp,
            color = if (isCurrentUser) Color(0xFF00E5A0) else Color(0xFF2A2A2A)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Rank Badge
                Text(
                    text = rankBadgeText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = rankBadgeColor,
                    modifier = Modifier.width(44.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Avatar
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5A0)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap!!.asImageBitmap(),
                            contentDescription = "Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = getInitials(user.name),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.name.ifBlank { "Member" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (isCurrentUser) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF00E5A0))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "YOU",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "🔥 ${user.streakCount}-day streak",
                        fontSize = 12.sp,
                        color = Color(0xFF888888)
                    )
                }
            }

            Text(
                text = "${user.points} ⚡",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5A0)
            )
        }
    }
}

private fun getInitials(name: String): String {
    if (name.isBlank()) return "M"
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 && parts[0].isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "M"
    }
}

@Preview(showBackground = true)
@Composable
fun LeaderboardScreenPreview() {
    val sampleUsers = listOf(
        User(uid = "1", name = "Alex Morgan", points = 180, streakCount = 7, role = "MEMBER"),
        User(uid = "2", name = "Sarah Connor", points = 140, streakCount = 5, role = "MEMBER"),
        User(uid = "curr", name = "John Doe (You)", points = 110, streakCount = 4, role = "MEMBER"),
        User(uid = "4", name = "David Miller", points = 80, streakCount = 2, role = "MEMBER"),
        User(uid = "5", name = "Emma Watson", points = 50, streakCount = 1, role = "MEMBER")
    )
    GymPulseTheme {
        LeaderboardContent(
            gymName = "Metro Fitness Gym",
            uiState = LeaderboardUiState.Success(sampleUsers),
            currentUserId = "curr",
            isOffline = false,
            onBack = {}
        )
    }
}
