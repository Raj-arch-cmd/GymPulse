package com.example.gympulse.ui.theme.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.gympulse.model.ActiveMemberDisplayModel
import com.example.gympulse.model.ActiveMembersDisplayResult
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.ui.theme.components.OfflineBanner
import com.example.gympulse.util.ImageUtils
import com.example.gympulse.util.NetworkMonitor
import com.example.gympulse.viewmodel.ActiveMembersScreenUiState
import com.example.gympulse.viewmodel.ActiveMembersViewModel
import com.google.firebase.auth.FirebaseAuth

@Composable
fun ActiveMembersScreen(
    gymId: String,
    gymName: String,
    onBack: () -> Unit,
    viewModel: ActiveMembersViewModel = viewModel()
) {
    val isPreview = LocalInspectionMode.current
    if (isPreview) {
        val sampleMembers = listOf(
            ActiveMemberDisplayModel(userId = "curr", displayName = "Alex Morgan (You)", isCurrentUser = true),
            ActiveMemberDisplayModel(userId = "u2", displayName = "Sarah Connor"),
            ActiveMemberDisplayModel(userId = "u3", displayName = "David Miller")
        )
        val sampleResult = ActiveMembersDisplayResult(
            visibleMembers = sampleMembers,
            anonymousCount = 1,
            totalLiveCount = 4
        )
        ActiveMembersScreenContent(
            gymName = gymName,
            uiState = ActiveMembersScreenUiState.Success(sampleResult),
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

    LaunchedEffect(gymId, currentUserId) {
        if (gymId.isNotEmpty()) {
            viewModel.loadActiveMembers(gymId, currentUserId)
        }
    }

    ActiveMembersScreenContent(
        gymName = gymName,
        uiState = uiState,
        isOffline = isOffline,
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveMembersScreenContent(
    gymName: String,
    uiState: ActiveMembersScreenUiState,
    isOffline: Boolean,
    onBack: () -> Unit
) {
    val totalLiveCount = when (uiState) {
        is ActiveMembersScreenUiState.Success -> uiState.result.totalLiveCount
        else -> 0
    }

    Scaffold(
        containerColor = Color(0xFF0D0D0D),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Who's at the Gym 🏋️",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            if (totalLiveCount > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF00E5A0).copy(alpha = 0.15f))
                                        .border(1.dp, Color(0xFF00E5A0).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$totalLiveCount live",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF00E5A0)
                                    )
                                }
                            }
                        }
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
                is ActiveMembersScreenUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E5A0))
                    }
                }

                is ActiveMembersScreenUiState.Error -> {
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

                is ActiveMembersScreenUiState.Empty -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No one is checked in right now",
                            color = Color(0xFF9E9E9E),
                            fontSize = 14.sp
                        )
                    }
                }

                is ActiveMembersScreenUiState.Success -> {
                    val result = uiState.result
                    val visibleMembers = result.visibleMembers
                    val anonymousCount = result.anonymousCount

                    if (visibleMembers.isEmpty() && anonymousCount == 0) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No one is checked in right now",
                                color = Color(0xFF9E9E9E),
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(visibleMembers) { member ->
                                ActiveMemberDisplayRow(member = member)
                            }

                            if (anonymousCount > 0) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                                        border = BorderStroke(1.dp, Color(0xFF262626))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🔒",
                                                fontSize = 14.sp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "+ $anonymousCount ${if (anonymousCount == 1) "member is" else "members are"} working out privately",
                                                fontSize = 13.sp,
                                                color = Color(0xFF888888),
                                                fontWeight = FontWeight.Medium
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
    }
}

@Composable
fun ActiveMemberDisplayRow(member: ActiveMemberDisplayModel) {
    val avatarBitmap by produceState<Bitmap?>(initialValue = null, key1 = member.photoBase64) {
        value = ImageUtils.decodeBase64ToBitmap(member.photoBase64)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (member.isCurrentUser) Color(0xFF00E5A0).copy(alpha = 0.12f) else Color(0xFF161616)
        ),
        border = BorderStroke(
            width = if (member.isCurrentUser) 1.5.dp else 1.dp,
            color = if (member.isCurrentUser) Color(0xFF00E5A0) else Color(0xFF2A2A2A)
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
                // Live Dot Indicator
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5A0))
                )

                Spacer(modifier = Modifier.width(12.dp))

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
                            text = getInitials(member.displayName),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.displayName.ifBlank { "Member" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    if (member.isCurrentUser) {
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
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF00E5A0).copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Working Out",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF00E5A0)
                )
            }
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
fun ActiveMembersScreenPreview() {
    val sampleMembers = listOf(
        ActiveMemberDisplayModel(userId = "curr", displayName = "Alex Morgan", isCurrentUser = true),
        ActiveMemberDisplayModel(userId = "u2", displayName = "Sarah Connor"),
        ActiveMemberDisplayModel(userId = "u3", displayName = "David Miller")
    )
    val sampleResult = ActiveMembersDisplayResult(
        visibleMembers = sampleMembers,
        anonymousCount = 1,
        totalLiveCount = 4
    )

    GymPulseTheme {
        ActiveMembersScreenContent(
            gymName = "Metro Fitness Gym",
            uiState = ActiveMembersScreenUiState.Success(sampleResult),
            isOffline = false,
            onBack = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ActiveMembersScreenEmptyPreview() {
    GymPulseTheme {
        ActiveMembersScreenContent(
            gymName = "Metro Fitness Gym",
            uiState = ActiveMembersScreenUiState.Empty,
            isOffline = false,
            onBack = {}
        )
    }
}
