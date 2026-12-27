package com.example.gympulse.ui.theme.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gympulse.model.PeakHourSummaryUiModel
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.viewmodel.PeakHourSummaryUiState

@Composable
fun PeakHourSummaryCard(
    uiState: PeakHourSummaryUiState,
    modifier: Modifier = Modifier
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Peak-Hour Quick Stats 📊",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Past 7 Days",
                    fontSize = 11.sp,
                    color = Color(0xFF888888)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (uiState) {
                is PeakHourSummaryUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00E5A0), modifier = Modifier.size(24.dp))
                    }
                }

                is PeakHourSummaryUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.message,
                            color = Color(0xFFFF5252),
                            fontSize = 13.sp
                        )
                    }
                }

                is PeakHourSummaryUiState.Empty -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(title = "TODAY", value = "—", subtitle = "No visits", modifier = Modifier.weight(1f))
                        StatTile(title = "PEAK HOUR", value = "—", subtitle = "Not enough data", modifier = Modifier.weight(1f))
                        StatTile(title = "QUIET HOUR", value = "—", subtitle = "Not enough data", modifier = Modifier.weight(1f))
                    }
                }

                is PeakHourSummaryUiState.Success -> {
                    val summary = uiState.summary
                    val peakLabel = summary.peakHourLabel ?: "—"
                    val peakSub = formatVisitSubtitle(summary.peakHourCount)

                    val quietLabel: String
                    val quietSub: String
                    if (summary.quietHourLabel != null) {
                        quietLabel = summary.quietHourLabel
                        quietSub = formatVisitSubtitle(summary.quietHourCount)
                    } else if (summary.peakHourCount > 0) {
                        // Single-bucket tie: only 1 active hour recorded
                        quietLabel = "—"
                        quietSub = "Need more hours"
                    } else {
                        quietLabel = "—"
                        quietSub = "Not enough data"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "TODAY",
                            value = "${summary.sessionsToday}",
                            subtitle = formatVisitSubtitle(summary.sessionsToday),
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "PEAK HOUR",
                            value = peakLabel,
                            subtitle = peakSub,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "QUIET HOUR",
                            value = quietLabel,
                            subtitle = quietSub,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun formatVisitSubtitle(count: Int): String {
    return when (count) {
        0 -> "No visits"
        1 -> "1 visit"
        else -> "$count visits"
    }
}

@Composable
fun StatTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF121212)),
        border = BorderStroke(1.dp, Color(0xFF262626))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF888888),
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5A0),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = Color(0xFF666666),
                maxLines = 1
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PeakHourSummaryCardPreview() {
    val sampleSummary = PeakHourSummaryUiModel(
        sessionsToday = 12,
        peakHourLabel = "6 PM",
        peakHourCount = 14,
        quietHourLabel = "2 PM",
        quietHourCount = 2,
        hasEnoughData = true
    )

    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            PeakHourSummaryCard(
                uiState = PeakHourSummaryUiState.Success(sampleSummary)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PeakHourSummarySingleBucketPreview() {
    val sampleSummary = PeakHourSummaryUiModel(
        sessionsToday = 1,
        peakHourLabel = "6 PM",
        peakHourCount = 1,
        quietHourLabel = null,
        quietHourCount = 0,
        hasEnoughData = true
    )

    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            PeakHourSummaryCard(
                uiState = PeakHourSummaryUiState.Success(sampleSummary)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PeakHourSummaryEmptyPreview() {
    GymPulseTheme {
        Box(
            modifier = Modifier
                .background(Color(0xFF0D0D0D))
                .padding(16.dp)
        ) {
            PeakHourSummaryCard(
                uiState = PeakHourSummaryUiState.Empty
            )
        }
    }
}
