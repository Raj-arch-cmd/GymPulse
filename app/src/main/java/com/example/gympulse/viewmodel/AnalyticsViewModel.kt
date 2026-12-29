package com.example.gympulse.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.BestTimeRecommendation
import com.example.gympulse.repository.AnalyticsRepository
import com.example.gympulse.BuildConfig
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class AnalyticsState {
    object Idle : AnalyticsState()
    object Loading : AnalyticsState()
    object Disabled : AnalyticsState()
    data class Success(val insight: String) : AnalyticsState()
    data class Error(val message: String) : AnalyticsState()
}

class AnalyticsViewModel : ViewModel() {

    private val repository = AnalyticsRepository()

    private val _analyticsState = MutableStateFlow<AnalyticsState>(AnalyticsState.Idle)
    val analyticsState: StateFlow<AnalyticsState> = _analyticsState

    private val _hourlyStats = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val hourlyStats: StateFlow<Map<Int, Int>> = _hourlyStats

    private val _bestTimeRecommendation = MutableStateFlow(BestTimeRecommendation())
    val bestTimeRecommendation: StateFlow<BestTimeRecommendation> = _bestTimeRecommendation

    private val generativeModel: GenerativeModel? by lazy {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            Log.e("GymPulseAI", "Gemini API Key is missing in local.properties")
            null
        } else {
            GenerativeModel(
                modelName = "gemini-3.5-flash-lite",
                apiKey = apiKey
            )
        }
    }

    fun getAIInsights(gymId: String, gymName: String, aiInsightsEnabled: Boolean = true) {
        viewModelScope.launch {
            if (!aiInsightsEnabled) {
                Log.d("GymPulseAI", "AI Insights are disabled by user preference.")
                _analyticsState.value = AnalyticsState.Disabled
                try {
                    val analyticsResult = repository.getGymHourlyStats(gymId)
                    _hourlyStats.value = analyticsResult.hourlyMap
                    computeBestTimeRecommendation(analyticsResult.hourlyMap, gymId)
                } catch (e: Exception) {
                    Log.e("GymPulseAI", "Failed to fetch hourly stats when AI is disabled: ${e.message}")
                }
                return@launch
            }

            _analyticsState.value = AnalyticsState.Loading
            
            if (generativeModel == null) {
                Log.w("GymPulseAI", "AI Insights skipped: Missing API Key")
                handleFailure("AI insights are currently unavailable (Missing API Key).")
                return@launch
            }

            try {
                Log.d("GymPulseAI", "Fetching historical data for: $gymName")
                val analyticsResult = repository.getGymHourlyStats(gymId)
                _hourlyStats.value = analyticsResult.hourlyMap
                computeBestTimeRecommendation(analyticsResult.hourlyMap, gymId)
                val stats = analyticsResult.statsString
                if (stats.contains("No historical data") || stats.contains("Error retrieving")) {
                    Log.w("GymPulseAI", "Skipping Gemini call due to insufficient/failed stats: $stats")
                    handleFailure(stats)
                    return@launch
                }
                Log.d("GymPulseAI", "Sending request to Gemini with stats: $stats")
                processWithGemini(stats, gymName)
            } catch (e: Exception) {
                Log.e("GymPulseAI", "General Error: ${e.message}")
                handleFailure("Technical glitch. Using local pattern analysis.")
            }
        }
    }

    fun computeBestTimeRecommendation(hourlyMap: Map<Int, Int>, gymId: String) {
        val totalPracticalVisits = hourlyMap.filterKeys { it in 6..21 }.values.sum()

        if (hourlyMap.isEmpty() || totalPracticalVisits == 0) {
            val emptyRec = BestTimeRecommendation(
                timeRangeLabel = "Not enough visit data yet",
                isToday = true,
                hasEnoughData = false
            )
            _bestTimeRecommendation.value = emptyRec
            Log.d("GymPulseDebug", "AnalyticsVM: BestTime for $gymId -> Not enough visit data yet")
            return
        }

        val calendar = java.util.Calendar.getInstance()
        val currentHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)

        // Evaluate candidate windows starting between 6 AM and 8 PM (hours 6..20)
        val rec: BestTimeRecommendation = if (currentHour < 20) {
            val startHour = maxOf(6, currentHour)
            val candidateStarts = (startHour..20).toList()
            val bestStart = candidateStarts.minByOrNull { h ->
                (hourlyMap[h] ?: 0) + (hourlyMap[h + 1] ?: 0)
            } ?: 6

            BestTimeRecommendation(
                timeRangeLabel = "${formatHour(bestStart)} – ${formatHour(bestStart + 2)}",
                isToday = true,
                tagText = "Usually quiet",
                hasEnoughData = true
            )
        } else {
            val candidateStarts = (6..20).toList()
            val bestStart = candidateStarts.minByOrNull { h ->
                (hourlyMap[h] ?: 0) + (hourlyMap[h + 1] ?: 0)
            } ?: 7

            BestTimeRecommendation(
                timeRangeLabel = "${formatHour(bestStart)} – ${formatHour(bestStart + 2)}",
                isToday = false,
                tagText = "Usually quiet",
                hasEnoughData = true
            )
        }

        _bestTimeRecommendation.value = rec
        Log.d("GymPulseDebug", "AnalyticsVM: BestTime for $gymId -> ${if (rec.isToday) "Today" else "Tomorrow"} ${rec.timeRangeLabel}")
    }

    private fun formatHour(hour: Int): String {
        return when {
            hour == 0 -> "12 AM"
            hour == 12 -> "12 PM"
            hour > 12 -> "${hour - 12} PM"
            else -> "$hour AM"
        }
    }

    private suspend fun processWithGemini(stats: String, gymName: String) {
        val prompt = """
            Context: GymPulse is a crowd-sourced gym occupancy app.
            Gym Name: $gymName
            Weekly visit stats by hour: $stats
            
            Task:
            1. Identify the Peak Hour (busiest time).
            2. Identify the Quiet Zone (best time for solo workout).
            3. Give one short motivating tip for a gym goer.
            
            Tone: Motivating, concise, smart. Max 50 words total.
        """.trimIndent()

        try {
            Log.d("GymPulseAI", "Calling Gemini API...")
            val response = generativeModel?.generateContent(prompt)
            val resultText = response?.text

            if (!resultText.isNullOrEmpty()) {
                Log.d("GymPulseAI", "AI Response received: $resultText")
                _analyticsState.value = AnalyticsState.Success(resultText)
            } else {
                Log.w("GymPulseAI", "Empty response from Gemini")
                handleFailure("AI returned empty response.")
            }
        } catch (e: Exception) {
            Log.e("GymPulseAI", "Gemini Call Failed: ${e.message}")
            handleFailure("Could not reach AI. Stay consistent anyway!")
        }
    }

    private fun handleFailure(reason: String) {
        val fallbackInsight = "Peak time is usually 6 PM - 8 PM. " +
                "Mornings (7 AM) are perfect for a quiet session. " +
                "Consistency is the key to progress!"
        Log.w("GymPulseAI", "Using fallback: $reason")
        _analyticsState.value = AnalyticsState.Success(fallbackInsight)
    }
}
