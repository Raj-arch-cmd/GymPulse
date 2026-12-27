package com.example.gympulse.ui.theme.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.util.ImageUtils
import com.example.gympulse.viewmodel.ActiveMembersUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActiveMembersSection(
    uiState: ActiveMembersUiState,
    modifier: Modifier = Modifier,
    onResetOccupancyClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
        border = BorderStroke(1.dp, Color(0xFF2A2A2A))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header with Count Badge & Reset Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Active Members",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5A0))
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val countText = when (uiState) {
                        is ActiveMembersUiState.Success -> "${uiState.members.size} live"
                        is ActiveMembersUiState.Empty -> "0 live"
                        else -> "--"
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF00E5A0).copy(alpha = 0.15f))
                            .border(1.dp, Color(0xFF00E5A0).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = countText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5A0)
                        )
                    }

                    if (onResetOccupancyClick != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFFF5252).copy(alpha = 0.12f))
                                .border(1.dp, Color(0xFFFF5252).copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .clickable { onResetOccupancyClick() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Reset",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF5252)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Body Content per state
            when (uiState) {
                is ActiveMembersUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E5A0), modifier = Modifier.size(28.dp))
                    }
                }

                is ActiveMembersUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.message,
                            color = Color(0xFFFF5252),
                            fontSize = 13.sp
                        )
                    }
                }

                is ActiveMembersUiState.Empty -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No members checked in right now",
                            fontSize = 14.sp,
                            color = Color(0xFF888888)
                        )
                    }
                }

                is ActiveMembersUiState.Success -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        uiState.members.forEach { member ->
                            ActiveMemberRow(member = member)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveMemberRow(member: ActiveMemberUiModel) {
    val checkInTimeFormatted = remember(member.checkInTimeMillis) {
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        timeFormat.format(Date(member.checkInTimeMillis))
    }

    val avatarBitmap by produceState<Bitmap?>(initialValue = null, key1 = member.photoBase64) {
        value = ImageUtils.decodeBase64ToBitmap(member.photoBase64)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121212))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(40.dp)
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
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = member.displayName.ifBlank { "Member" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Checked in at $checkInTimeFormatted",
                    fontSize = 11.sp,
                    color = Color(0xFF888888)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Elapsed Duration Badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF00E5A0).copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "${member.elapsedMinutes} min",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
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
fun ActiveMembersSectionPreview() {
    val sampleMembers = listOf(
        ActiveMemberUiModel(
            sessionId = "s1",
            userId = "u1",
            displayName = "Alex Morgan",
            checkInTimeMillis = System.currentTimeMillis() - (42 * 60 * 1000),
            elapsedMinutes = 42
        ),
        ActiveMemberUiModel(
            sessionId = "s2",
            userId = "u2",
            displayName = "Sarah Connor",
            checkInTimeMillis = System.currentTimeMillis() - (18 * 60 * 1000),
            elapsedMinutes = 18
        ),
        ActiveMemberUiModel(
            sessionId = "s3",
            userId = "u3",
            displayName = "David Miller",
            checkInTimeMillis = System.currentTimeMillis() - (5 * 60 * 1000),
            elapsedMinutes = 5
        )
    )

    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            ActiveMembersSection(
                uiState = ActiveMembersUiState.Success(sampleMembers)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ActiveMembersEmptyPreview() {
    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            ActiveMembersSection(
                uiState = ActiveMembersUiState.Empty
            )
        }
    }
}
