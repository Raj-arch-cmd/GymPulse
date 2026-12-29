package com.example.gympulse.ui.theme.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gympulse.model.BestTimeRecommendation
import com.example.gympulse.ui.theme.GymPulseTheme

@Composable
fun BestTimeCard(
    recommendation: BestTimeRecommendation,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
        border = BorderStroke(1.dp, Color(0xFF2A2A2A))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Clock / Schedule Badge
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5A0).copy(alpha = 0.15f))
                        .border(1.dp, Color(0xFF00E5A0).copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⏱️",
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "BEST TIME TO VISIT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF888888),
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    if (recommendation.hasEnoughData) {
                        val prefix = if (recommendation.isToday) "Today" else "Tomorrow"
                        Text(
                            text = "$prefix: ${recommendation.timeRangeLabel}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = recommendation.timeRangeLabel.ifBlank { "Not enough visit data yet" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF888888)
                        )
                    }
                }
            }

            if (recommendation.hasEnoughData) {
                Spacer(modifier = Modifier.width(8.dp))

                // Tag Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00E5A0).copy(alpha = 0.12f))
                        .border(1.dp, Color(0xFF00E5A0).copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = recommendation.tagText.ifBlank { "Usually quiet" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5A0)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BestTimeCardPreview() {
    val sampleRec = BestTimeRecommendation(
        timeRangeLabel = "2 PM – 4 PM",
        isToday = true,
        tagText = "Usually quiet",
        hasEnoughData = true
    )

    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            BestTimeCard(recommendation = sampleRec)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BestTimeCardEmptyPreview() {
    val sampleRec = BestTimeRecommendation(
        timeRangeLabel = "Not enough visit data yet",
        isToday = true,
        hasEnoughData = false
    )

    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            BestTimeCard(recommendation = sampleRec)
        }
    }
}
