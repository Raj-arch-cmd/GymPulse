package com.example.gympulse.ui.theme.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gympulse.ui.theme.GymPulseTheme

@Composable
fun GamificationStatsRow(
    streakCount: Int,
    points: Int,
    visitCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GamificationStatCard(label = "Streak", value = "$streakCount 🔥", modifier = Modifier.weight(1f))
        GamificationStatCard(label = "Points", value = "$points ⚡", modifier = Modifier.weight(1f))
        GamificationStatCard(label = "Visits", value = "$visitCount 🏋️", modifier = Modifier.weight(1f))
    }
}

@Composable
fun GamificationStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5A0),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = Color(0xFF888888),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GamificationStatsRowPreview() {
    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            GamificationStatsRow(
                streakCount = 5,
                points = 120,
                visitCount = 14
            )
        }
    }
}
