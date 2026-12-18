package com.example.gympulse.ui.theme.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gympulse.model.Session
import com.example.gympulse.util.Constants
import com.example.gympulse.viewmodel.HistoryUiState
import com.example.gympulse.viewmodel.SessionViewModel
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionHistoryScreen(
    gymId: String,
    gymName: String,
    onBack: () -> Unit,
    sessionViewModel: SessionViewModel = viewModel()
) {
    val historyState by sessionViewModel.sessionHistory.collectAsStateWithLifecycle()
    val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""

    LaunchedEffect(gymId, userId) {
        if (userId.isNotEmpty() && gymId.isNotEmpty()) {
            sessionViewModel.loadGymSessionHistory(userId, gymId)
        }
    }

    Scaffold(
        containerColor = Color(0xFF0D0D0D),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Session History",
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0D0D0D))
        ) {
            when (val state = historyState) {
                is HistoryUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E5A0))
                    }
                }
                is HistoryUiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            color = Color(0xFFFF5252),
                            fontSize = 14.sp
                        )
                    }
                }
                is HistoryUiState.Empty -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No past sessions at this gym yet.",
                            color = Color(0xFF9E9E9E),
                            fontSize = 15.sp
                        )
                    }
                }
                is HistoryUiState.Success -> {
                    val sessions = state.sessions
                    val totalVisits = state.totalVisits
                    val totalHours = state.totalMinutes / 60
                    val totalMinsRemainder = state.totalMinutes % 60
                    val totalTimeFormatted = if (totalHours > 0) {
                        "${totalHours}h ${totalMinsRemainder}m"
                    } else {
                        "${totalMinsRemainder}m"
                    }
                    val avgDurationFormatted = "${state.avgMinutes} min"

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        // Summary Strip Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
                            border = BorderStroke(1.dp, Color(0xFF2A2A2A))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Total Visits
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Total Visits",
                                        fontSize = 12.sp,
                                        color = Color(0xFF9E9E9E)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$totalVisits",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF00E5A0)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "at $gymName",
                                        fontSize = 10.sp,
                                        color = Color(0xFF757575)
                                    )
                                }

                                // Vertical Divider
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(40.dp)
                                        .background(Color(0xFF2A2A2A))
                                )

                                // Total Time
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Total Time",
                                        fontSize = 12.sp,
                                        color = Color(0xFF9E9E9E)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = totalTimeFormatted,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "worked out",
                                        fontSize = 10.sp,
                                        color = Color(0xFF757575)
                                    )
                                }

                                // Vertical Divider
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(40.dp)
                                        .background(Color(0xFF2A2A2A))
                                )

                                // Avg. Duration
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Avg. Duration",
                                        fontSize = 12.sp,
                                        color = Color(0xFF9E9E9E)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = avgDurationFormatted,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "per session",
                                        fontSize = 10.sp,
                                        color = Color(0xFF757575)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Header: Past Workouts
                        Text(
                            text = "PAST WORKOUTS ($totalVisits)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9E9E9E),
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // List of Session Cards
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(sessions) { session ->
                                SessionCard(session = session)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SessionCard(session: Session) {
    val checkInDate = session.checkInTime?.toDate() ?: Date()
    val checkOutDate = session.checkOutTime?.toDate()

    val dateString = formatDateLabel(checkInDate)
    val timeRangeString = formatTimeRange(checkInDate, checkOutDate)

    val durationHours = session.duration / 60
    val durationMins = session.duration % 60
    val durationString = if (durationHours > 0) {
        "${durationHours}h ${durationMins}m"
    } else {
        "${durationMins}m"
    }

    val isAuto = session.checkoutType == Constants.CHECKOUT_TYPE_AUTO
    val badgeText = if (isAuto) "Auto Checkout" else "Manual Checkout"
    val badgeColor = if (isAuto) Color(0xFFFFA500) else Color(0xFF00E5A0)
    val badgeBg = badgeColor.copy(alpha = 0.15f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
        border = BorderStroke(1.dp, Color(0xFF2A2A2A))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = dateString,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = durationString,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timeRangeString,
                    fontSize = 13.sp,
                    color = Color(0xFF9E9E9E)
                )

                Box(
                    modifier = Modifier
                        .background(badgeBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(color = Color(0xFF22252A), thickness = 1.dp)

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Simple Dumbbell / Session icon placeholder or text indicator
                Text(
                    text = "🏋️",
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${session.duration} min session",
                    fontSize = 12.sp,
                    color = Color(0xFF9E9E9E)
                )
            }
        }
    }
}

private fun formatDateLabel(date: Date): String {
    val cal = Calendar.getInstance()
    val today = cal.time
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = cal.time

    val dateOnlyFormat = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault())
    val formattedToday = dateOnlyFormat.format(today)
    val formattedYesterday = dateOnlyFormat.format(yesterday)
    val formattedTarget = dateOnlyFormat.format(date)

    return when (formattedTarget) {
        formattedToday -> {
            val timeLabel = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(date)
            "Today, $timeLabel"
        }
        formattedYesterday -> {
            val timeLabel = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(date)
            "Yesterday, $timeLabel"
        }
        else -> {
            java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault()).format(date)
        }
    }
}

private fun formatTimeRange(checkIn: Date, checkOut: Date?): String {
    val timeFormat = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
    val inStr = timeFormat.format(checkIn)
    val outStr = if (checkOut != null) timeFormat.format(checkOut) else "Now"
    return "$inStr - $outStr"
}
