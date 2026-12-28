package com.example.gympulse.ui.theme.screens

import android.annotation.SuppressLint
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.model.Gym
import com.example.gympulse.repository.AuthRepository
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.ui.theme.components.ActiveMembersSection
import com.example.gympulse.ui.theme.components.GymAnnouncementCard
import com.example.gympulse.ui.theme.components.PeakHourSummaryCard
import com.example.gympulse.viewmodel.ActiveMembersUiState
import com.example.gympulse.viewmodel.AdminViewModel
import com.example.gympulse.viewmodel.AuthViewModel
import com.example.gympulse.viewmodel.GymState
import com.example.gympulse.viewmodel.GymViewModel
import com.example.gympulse.viewmodel.PeakHourSummaryUiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.auth.FirebaseAuth

@SuppressLint("MissingPermission")
@Composable
fun OwnerHomeScreen(
    onLogout: () -> Unit,
    authViewModel: AuthViewModel = viewModel(),
    gymViewModel: GymViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel()
) {
    val gymState by gymViewModel.gymState.collectAsStateWithLifecycle()
    val activeMembersUiState by adminViewModel.activeMembersUiState.collectAsStateWithLifecycle()
    val peakHourSummaryUiState by adminViewModel.peakHourSummaryUiState.collectAsStateWithLifecycle()
    val resetOccupancyUiState by adminViewModel.resetOccupancyUiState.collectAsStateWithLifecycle()
    val ownerGyms by adminViewModel.ownerGyms.collectAsStateWithLifecycle()
    val selectedGym by adminViewModel.selectedGym.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val currentUser = FirebaseAuth.getInstance().currentUser
    val ownerId = currentUser?.uid ?: ""

    var ownerName by remember { mutableStateOf("") }
    var registrationErrorMessage by remember { mutableStateOf<String?>(null) }
    var isRegistering by remember { mutableStateOf(false) }
    var resetFeedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetOccupancyUiState) {
        when (val state = resetOccupancyUiState) {
            is com.example.gympulse.viewmodel.ResetOccupancyUiState.Success -> {
                resetFeedbackMessage = state.message
                adminViewModel.resetResetOccupancyState()
            }
            is com.example.gympulse.viewmodel.ResetOccupancyUiState.Error -> {
                resetFeedbackMessage = state.message
                adminViewModel.resetResetOccupancyState()
            }
            else -> {}
        }
    }

    LaunchedEffect(ownerId) {
        if (ownerId.isNotEmpty()) {
            adminViewModel.loadOwnerDashboard(ownerId)
            AuthRepository().listenToUser(ownerId).collect { user ->
                if (user != null && user.name.isNotBlank()) {
                    ownerName = user.name
                } else if (ownerName.isBlank()) {
                    ownerName = currentUser?.displayName
                        ?: currentUser?.email?.substringBefore("@")
                        ?: "Gym Owner"
                }
            }
        }
    }

    LaunchedEffect(gymState) {
        when (val state = gymState) {
            is GymState.Success -> {
                isRegistering = false
                registrationErrorMessage = null
                if (state.gymId.isNotBlank()) {
                    adminViewModel.selectGymById(state.gymId)
                }
                gymViewModel.resetState()
            }
            is GymState.Error -> {
                isRegistering = false
                registrationErrorMessage = state.message
            }
            else -> {}
        }
    }

    OwnerHomeScreenContent(
        ownerName = ownerName.ifBlank { currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "Gym Owner" },
        selectedGym = selectedGym,
        ownerGyms = ownerGyms,
        activeMembersUiState = activeMembersUiState,
        peakHourSummaryUiState = peakHourSummaryUiState,
        gymState = gymState,
        externalErrorMessage = registrationErrorMessage,
        onClearErrorMessage = { registrationErrorMessage = null },
        onLogout = {
            adminViewModel.clearListeners()
            authViewModel.logout()
            onLogout()
        },
        onSelectGym = { gym ->
            adminViewModel.selectGym(gym)
        },
        onDeleteGym = { gymId ->
            adminViewModel.deleteGym(gymId, ownerId) { success, error ->
                if (!success && error != null) {
                    Log.e("GymPulseDebug", "Delete gym failed: $error")
                }
            }
        },
        onResetOccupancy = {
            adminViewModel.resetSelectedGymOccupancy { success, message ->
                resetFeedbackMessage = message
            }
        },
        onUpdateAnnouncement = { msg ->
            selectedGym?.gymId?.let { gId ->
                adminViewModel.updateGymAnnouncement(gId, msg)
            }
        },
        resetFeedbackMessage = resetFeedbackMessage,
        onClearResetFeedback = { resetFeedbackMessage = null },
        onRegisterGym = { name, address, onLocationError ->
            isRegistering = true
            registrationErrorMessage = null
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { location ->
                val lat = location?.latitude ?: 0.0
                val lng = location?.longitude ?: 0.0

                if (lat == 0.0 && lng == 0.0) {
                    Log.d("GymPulseDebug", "Gym registration rejected: Lat/Lng is (0.0, 0.0)")
                    isRegistering = false
                    onLocationError("Turn on device location to register gym coordinates")
                } else {
                    gymViewModel.registerGym(
                        name = name,
                        address = address,
                        latitude = lat,
                        longitude = lng,
                        ownerId = ownerId
                    )
                }
            }.addOnFailureListener { e ->
                Log.d("GymPulseDebug", "Gym registration rejected: Failed to fetch location coordinates: ${e.message}")
                isRegistering = false
                onLocationError("Turn on device location to register gym coordinates")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerHomeScreenContent(
    ownerName: String,
    selectedGym: Gym?,
    ownerGyms: List<Gym>,
    activeMembersUiState: ActiveMembersUiState,
    peakHourSummaryUiState: PeakHourSummaryUiState = PeakHourSummaryUiState.Empty,
    gymState: GymState,
    externalErrorMessage: String? = null,
    resetFeedbackMessage: String? = null,
    onClearErrorMessage: () -> Unit = {},
    onClearResetFeedback: () -> Unit = {},
    onLogout: () -> Unit,
    onSelectGym: (Gym) -> Unit,
    onDeleteGym: (String) -> Unit = {},
    onResetOccupancy: () -> Unit = {},
    onUpdateAnnouncement: (String) -> Unit = {},
    onRegisterGym: (name: String, address: String, onLocationError: (String) -> Unit) -> Unit
) {
    var showRegisterGymDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var showResetConfirmationDialog by remember { mutableStateOf(false) }
    var gymNameInput by remember { mutableStateOf("") }
    var gymAddressInput by remember { mutableStateOf("") }
    var formErrorMessage by remember { mutableStateOf("") }
    var showGymDropdown by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(resetFeedbackMessage) {
        if (!resetFeedbackMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(resetFeedbackMessage)
            onClearResetFeedback()
        }
    }

    val headerTitle = selectedGym?.name?.ifBlank { "GymPulse" } ?: "GymPulse"

    // Sync external error message (e.g. duplicate name or location off) into dialog form
    LaunchedEffect(externalErrorMessage) {
        if (!externalErrorMessage.isNullOrBlank()) {
            formErrorMessage = externalErrorMessage
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            // Dynamic Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Owner Dashboard",
                        fontSize = 14.sp,
                        color = Color(0xFF888888)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = headerTitle,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                TextButton(onClick = onLogout) {
                    Text(
                        text = "Logout",
                        color = Color(0xFFFF5252),
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Active Members Live List
            ActiveMembersSection(
                uiState = activeMembersUiState,
                onResetOccupancyClick = if (selectedGym != null) { { showResetConfirmationDialog = true } } else null
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Peak-Hour Quick Stats
            PeakHourSummaryCard(uiState = peakHourSummaryUiState)

            Spacer(modifier = Modifier.height(20.dp))

            // Registered Gym Details Card OR Register Gym Initial Card
            if (selectedGym != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1A1A1A)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF2A2A2A))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "REGISTERED GYM",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E5A0),
                                letterSpacing = 1.sp
                            )

                            // Multi-Gym Selector Pill if 2+ gyms
                            if (ownerGyms.size > 1) {
                                Box {
                                    Surface(
                                        onClick = { showGymDropdown = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF00E5A0).copy(alpha = 0.15f),
                                        border = BorderStroke(1.dp, Color(0xFF00E5A0).copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Switch Gym (${ownerGyms.size})",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF00E5A0)
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Switch Gym",
                                                tint = Color(0xFF00E5A0),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showGymDropdown,
                                        onDismissRequest = { showGymDropdown = false },
                                        modifier = Modifier.background(Color(0xFF1E2229))
                                    ) {
                                        ownerGyms.forEach { gym ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = gym.name,
                                                        color = if (gym.gymId == selectedGym.gymId) Color(0xFF00E5A0) else Color.White,
                                                        fontWeight = if (gym.gymId == selectedGym.gymId) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    showGymDropdown = false
                                                    onSelectGym(gym)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = selectedGym.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Owner: $ownerName",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF00E5A0)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = selectedGym.address,
                            fontSize = 13.sp,
                            color = Color(0xFF888888)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Gym ID: ${selectedGym.gymId}",
                                fontSize = 12.sp,
                                color = Color(0xFF666666)
                            )

                            // Guarded Delete Gym Action Button
                            TextButton(
                                onClick = { showDeleteConfirmationDialog = true }
                            ) {
                                Text(
                                    text = "Delete Gym",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF5252)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Gym Announcement Card
                GymAnnouncementCard(
                    announcement = selectedGym.announcement,
                    onPostAnnouncement = { msg -> onUpdateAnnouncement(msg) },
                    onClearAnnouncement = { onUpdateAnnouncement("") }
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1A1A1A)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Register your gym",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Add your gym so members can find and check in",
                            fontSize = 13.sp,
                            color = Color(0xFF888888),
                            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                        )

                        Button(
                            onClick = {
                                formErrorMessage = ""
                                onClearErrorMessage()
                                showRegisterGymDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5A0))
                        ) {
                            Text("Register Gym", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // What's next card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF1A1A1A)
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "What's next?",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    listOf(
                        "Members can search and find your gym",
                        "Live occupancy counter goes live",
                        "See peak hours analytics dashboard",
                        "Track active members in real-time"
                    ).forEach { item ->
                        Row(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•  ",
                                color = Color(0xFF00E5A0),
                                fontSize = 14.sp
                            )
                            Text(
                                text = item,
                                color = Color(0xFF888888),
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }

        // Mint Floating Action Button (+ Register Gym)
        FloatingActionButton(
            onClick = {
                gymNameInput = ""
                gymAddressInput = ""
                formErrorMessage = ""
                onClearErrorMessage()
                showRegisterGymDialog = true
            },
            containerColor = Color(0xFF00E5A0),
            contentColor = Color.Black,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Register Gym",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Register Gym",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.Black
                )
            }
        }

        // Snackbar Host for Reset Feedback
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 88.dp, start = 16.dp, end = 16.dp)
        )

        // Guarded Reset Occupancy Confirmation Dialog
        if (showResetConfirmationDialog && selectedGym != null) {
            AlertDialog(
                onDismissRequest = { showResetConfirmationDialog = false },
                containerColor = Color(0xFF1E2229),
                title = {
                    Text(
                        text = "Reset Occupancy?",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                text = {
                    Text(
                        text = "Reset occupancy for ${selectedGym.name}? This will close all active sessions and set live occupancy to 0.",
                        fontSize = 14.sp,
                        color = Color(0xFFCCCCCC)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetConfirmationDialog = false
                            onResetOccupancy()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                    ) {
                        Text("Reset Occupancy", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirmationDialog = false }) {
                        Text("Cancel", color = Color(0xFF9E9E9E))
                    }
                }
            )
        }

        // Guarded Delete Confirmation Dialog
        if (showDeleteConfirmationDialog && selectedGym != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmationDialog = false },
                containerColor = Color(0xFF1E2229),
                title = {
                    Text(
                        text = "Delete Gym?",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                text = {
                    Text(
                        text = "Delete ${selectedGym.name}? Active members and gym data will be removed.",
                        fontSize = 14.sp,
                        color = Color(0xFFCCCCCC)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteConfirmationDialog = false
                            onDeleteGym(selectedGym.gymId)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                    ) {
                        Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmationDialog = false }) {
                        Text("Cancel", color = Color(0xFF9E9E9E))
                    }
                }
            )
        }

        // Dark-Mode Gym Registration Dialog
        if (showRegisterGymDialog) {
            Dialog(onDismissRequest = {
                showRegisterGymDialog = false
                onClearErrorMessage()
            }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1E2229),
                    border = BorderStroke(1.dp, Color(0xFF3A3F47)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "Register New Gym",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = gymNameInput,
                            onValueChange = {
                                gymNameInput = it
                                formErrorMessage = ""
                                onClearErrorMessage()
                            },
                            label = { Text("Gym Name", color = Color(0xFF888888)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00E5A0),
                                unfocusedBorderColor = Color(0xFF333333),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = gymAddressInput,
                            onValueChange = {
                                gymAddressInput = it
                                formErrorMessage = ""
                                onClearErrorMessage()
                            },
                            label = { Text("Gym Address", color = Color(0xFF888888)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00E5A0),
                                unfocusedBorderColor = Color(0xFF333333),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        if (formErrorMessage.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = formErrorMessage,
                                color = Color(0xFFFF5252),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = {
                                showRegisterGymDialog = false
                                onClearErrorMessage()
                            }) {
                                Text("Cancel", color = Color(0xFF9E9E9E))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    formErrorMessage = ""
                                    onClearErrorMessage()
                                    if (gymNameInput.isBlank()) {
                                        formErrorMessage = "Please enter gym name"
                                    } else if (gymAddressInput.isBlank()) {
                                        formErrorMessage = "Please enter gym address"
                                    } else {
                                        onRegisterGym(gymNameInput.trim(), gymAddressInput.trim()) { locationErr ->
                                            formErrorMessage = locationErr
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5A0)),
                                enabled = gymState !is GymState.Loading
                            ) {
                                if (gymState is GymState.Loading) {
                                    CircularProgressIndicator(
                                        color = Color.Black,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Register", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OwnerHomeScreenPreview() {
    val sampleGym1 = Gym(gymId = "c95YRu7kjojn6RLMgMNz", name = "RH Gym", address = "123 Fitness Ave, Suite 4", ownerId = "owner_123")
    val sampleGym2 = Gym(gymId = "j7AlUherqITsz0X4S7J9", name = "GYM1", address = "456 Workout Blvd", ownerId = "owner_123")
    val sampleMembers = listOf(
        ActiveMemberUiModel(sessionId = "s1", userId = "u1", displayName = "Alex Morgan", checkInTimeMillis = System.currentTimeMillis() - 42 * 60 * 1000, elapsedMinutes = 42),
        ActiveMemberUiModel(sessionId = "s2", userId = "u2", displayName = "Sarah Connor", checkInTimeMillis = System.currentTimeMillis() - 18 * 60 * 1000, elapsedMinutes = 18),
        ActiveMemberUiModel(sessionId = "s3", userId = "u3", displayName = "David Miller", checkInTimeMillis = System.currentTimeMillis() - 5 * 60 * 1000, elapsedMinutes = 5)
    )
    val sampleSummary = com.example.gympulse.model.PeakHourSummaryUiModel(
        sessionsToday = 12,
        peakHourLabel = "6 PM",
        peakHourCount = 14,
        quietHourLabel = "2 PM",
        quietHourCount = 2,
        hasEnoughData = true
    )

    GymPulseTheme {
        OwnerHomeScreenContent(
            ownerName = "Alex Morgan",
            selectedGym = sampleGym1,
            ownerGyms = listOf(sampleGym1, sampleGym2),
            activeMembersUiState = ActiveMembersUiState.Success(sampleMembers),
            peakHourSummaryUiState = PeakHourSummaryUiState.Success(sampleSummary),
            gymState = GymState.Idle,
            onLogout = {},
            onSelectGym = {},
            onDeleteGym = {},
            onResetOccupancy = {},
            onRegisterGym = { _, _, _ -> }
        )
    }
}
