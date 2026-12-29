package com.example.gympulse.ui.theme.screens

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gympulse.geofence.GeofenceManager
import com.example.gympulse.repository.AuthRepository
import com.example.gympulse.repository.UserPreferencesRepository
import com.example.gympulse.ui.theme.GymPulseTheme
import com.example.gympulse.util.ImageUtils
import com.example.gympulse.viewmodel.AuthViewModel
import com.example.gympulse.viewmodel.GymViewModel
import com.example.gympulse.viewmodel.PhotoUpdateState
import com.example.gympulse.viewmodel.UserUpdateState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    gymId: String,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onChangeGym: () -> Unit,
    onNavigateToHistory: (String, String) -> Unit,
    authViewModel: AuthViewModel = viewModel(),
    gymViewModel: GymViewModel = viewModel(),
    sessionViewModel: com.example.gympulse.viewmodel.SessionViewModel = viewModel()
) {
    val isPreview = LocalInspectionMode.current
    if (isPreview) {
        ProfileSettingsScreenContent(
            gymId = gymId,
            displayName = "Alex Morgan",
            userEmail = "alex.morgan@gympulse.com",
            userId = "usr_1234567890",
            selectedGymName = "Metro Fitness Gym",
            selectedGymAddress = "123 Fitness Ave, Suite 4",
            selectedGymId = "gym_123",
            quietAlertsEnabled = true,
            autoCheckInEnabled = true,
            aiInsightsEnabled = true,
            isOffline = false,
            isLoadingProfile = false,
            isSavingName = false,
            profileBitmap = null,
            photoBase64 = null,
            isProcessingPhoto = false,
            onBack = onBack,
            onLogout = onLogout,
            onChangeGym = onChangeGym,
            onNavigateToHistory = onNavigateToHistory,
            onUpdateName = {},
            onQuietAlertsChange = {},
            onAutoCheckInChange = {},
            onAiInsightsChange = {},
            onChoosePhoto = {},
            onRemovePhoto = {}
        )
        return
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val geofenceManager = remember { GeofenceManager(context) }
    val userPrefsRepository = remember { UserPreferencesRepository(context) }
    val networkMonitor = remember { com.example.gympulse.util.NetworkMonitor(context) }
    val isOffline by networkMonitor.isOffline.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            networkMonitor.unregister()
        }
    }

    val selectedGym by gymViewModel.selectedGym.collectAsStateWithLifecycle()
    val userUpdateState by authViewModel.userUpdateState.collectAsStateWithLifecycle()
    val photoUpdateState by authViewModel.photoUpdateState.collectAsStateWithLifecycle()

    val currentUser = FirebaseAuth.getInstance().currentUser
    val userId = currentUser?.uid ?: ""
    val userEmail = currentUser?.email ?: "No email available"

    var displayName by remember { mutableStateOf(userPrefsRepository.cachedUserName) }
    var isLoadingProfile by remember { mutableStateOf(displayName.isEmpty()) }

    var profileBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    // Preference switch states
    var quietAlertsEnabled by remember { mutableStateOf(userPrefsRepository.quietGymAlerts) }
    var autoCheckInEnabled by remember { mutableStateOf(userPrefsRepository.geofenceAutoCheckIn) }
    var aiInsightsEnabled by remember { mutableStateOf(userPrefsRepository.aiWorkoutInsights) }
    var showActivePresenceEnabled by remember { mutableStateOf(true) }

    // Photo Picker Launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            coroutineScope.launch {
                val encoded = ImageUtils.processAndEncodeImage(context, uri)
                if (encoded != null) {
                    authViewModel.updateUserPhotoBase64(encoded)
                } else {
                    isProcessingPhoto = false
                }
            }
        }
    }

    // Load active gym if gymId is available
    LaunchedEffect(gymId) {
        if (gymId.isNotEmpty() && selectedGym == null) {
            gymViewModel.loadGymById(gymId)
        }
    }

    // Asynchronously decode photoBase64 off the main thread with LRU caching
    LaunchedEffect(photoBase64) {
        profileBitmap = ImageUtils.decodeBase64ToBitmap(photoBase64)
    }

    // Fetch user profile & photo from Firestore
    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            AuthRepository().listenToUser(userId).collect { user ->
                if (user != null) {
                    showActivePresenceEnabled = user.showActivePresence
                    if (user.name.isNotBlank()) {
                        displayName = user.name
                        userPrefsRepository.cachedUserName = user.name
                    }
                    if (user.photoBase64.isNotBlank()) {
                        photoBase64 = user.photoBase64
                    }
                } else if (displayName.isBlank()) {
                    val fallback = currentUser?.displayName
                        ?: currentUser?.email?.substringBefore("@")
                        ?: "Member"
                    displayName = fallback
                    userPrefsRepository.cachedUserName = fallback
                }
                isLoadingProfile = false
            }
        } else {
            isLoadingProfile = false
        }
    }

    // React to user profile update state
    LaunchedEffect(userUpdateState) {
        when (val state = userUpdateState) {
            is UserUpdateState.Success -> {
                displayName = state.newName
                userPrefsRepository.cachedUserName = state.newName
                authViewModel.resetUserUpdateState()
            }
            is UserUpdateState.Error -> {
                authViewModel.resetUserUpdateState()
            }
            else -> {}
        }
    }

    // React to photo update state
    LaunchedEffect(photoUpdateState) {
        when (val state = photoUpdateState) {
            is PhotoUpdateState.Success -> {
                photoBase64 = state.photoBase64
                isProcessingPhoto = false
                authViewModel.resetPhotoUpdateState()
            }
            is PhotoUpdateState.Error -> {
                isProcessingPhoto = false
                authViewModel.resetPhotoUpdateState()
            }
            else -> {}
        }
    }

    // Permission launcher for POST_NOTIFICATIONS on Android 13+
    val postNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.d("ProfileSettings", "POST_NOTIFICATIONS granted: $granted")
        val activeGym = selectedGym?.gymId ?: gymId
        com.example.gympulse.fcm.FcmTopicManager.syncQuietGymSubscription(
            context = context,
            isEnabled = true,
            currentGymId = activeGym
        )
    }

    ProfileSettingsScreenContent(
        gymId = gymId,
        displayName = displayName,
        userEmail = userEmail,
        userId = userId,
        selectedGymName = selectedGym?.name,
        selectedGymAddress = selectedGym?.address,
        selectedGymId = selectedGym?.gymId,
        quietAlertsEnabled = quietAlertsEnabled,
        autoCheckInEnabled = autoCheckInEnabled,
        aiInsightsEnabled = aiInsightsEnabled,
        isOffline = isOffline,
        isLoadingProfile = isLoadingProfile,
        isSavingName = userUpdateState is UserUpdateState.Loading,
        profileBitmap = profileBitmap,
        photoBase64 = photoBase64,
        isProcessingPhoto = isProcessingPhoto || photoUpdateState is PhotoUpdateState.Loading,
        onBack = onBack,
        onLogout = {
            val activeGym = selectedGym?.gymId ?: gymId
            com.example.gympulse.fcm.FcmTopicManager.unsubscribeFromQuietGym(activeGym)
            if (userPrefsRepository.lastSubscribedGymId.isNotBlank()) {
                com.example.gympulse.fcm.FcmTopicManager.unsubscribeFromQuietGym(userPrefsRepository.lastSubscribedGymId)
                userPrefsRepository.lastSubscribedGymId = ""
            }
            geofenceManager.removeAllGeofences()
            authViewModel.logout(gymViewModel, sessionViewModel)
            onLogout()
        },
        onChangeGym = onChangeGym,
        onNavigateToHistory = onNavigateToHistory,
        onUpdateName = { newName ->
            authViewModel.updateUserName(newName, context)
        },
        onQuietAlertsChange = { checked ->
            quietAlertsEnabled = checked
            userPrefsRepository.quietGymAlerts = checked
            val activeGym = selectedGym?.gymId ?: gymId
            if (checked) {
                val needPermission = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.POST_NOTIFICATIONS
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED

                if (needPermission) {
                    postNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    com.example.gympulse.fcm.FcmTopicManager.syncQuietGymSubscription(
                        context = context,
                        isEnabled = true,
                        currentGymId = activeGym
                    )
                }
            } else {
                com.example.gympulse.fcm.FcmTopicManager.syncQuietGymSubscription(
                    context = context,
                    isEnabled = false,
                    currentGymId = activeGym
                )
            }
        },
        onAutoCheckInChange = { checked ->
            autoCheckInEnabled = checked
            userPrefsRepository.geofenceAutoCheckIn = checked
        },
        onAiInsightsChange = { checked ->
            aiInsightsEnabled = checked
            userPrefsRepository.aiWorkoutInsights = checked
        },
        showActivePresenceEnabled = showActivePresenceEnabled,
        onShowActivePresenceChange = { checked ->
            showActivePresenceEnabled = checked
            authViewModel.updateUserShowActivePresence(checked)
        },
        onChoosePhoto = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemovePhoto = {
            authViewModel.removeUserPhotoBase64()
            profileBitmap = null
            photoBase64 = null
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreenContent(
    gymId: String,
    displayName: String,
    userEmail: String,
    userId: String,
    selectedGymName: String?,
    selectedGymAddress: String?,
    selectedGymId: String?,
    quietAlertsEnabled: Boolean,
    autoCheckInEnabled: Boolean,
    aiInsightsEnabled: Boolean,
    showActivePresenceEnabled: Boolean = true,
    isOffline: Boolean,
    isLoadingProfile: Boolean,
    isSavingName: Boolean,
    profileBitmap: Bitmap?,
    photoBase64: String?,
    isProcessingPhoto: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onChangeGym: () -> Unit,
    onNavigateToHistory: (String, String) -> Unit,
    onUpdateName: (String) -> Unit,
    onQuietAlertsChange: (Boolean) -> Unit,
    onAutoCheckInChange: (Boolean) -> Unit,
    onAiInsightsChange: (Boolean) -> Unit,
    onShowActivePresenceChange: (Boolean) -> Unit = {},
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedNameText by remember { mutableStateOf("") }
    var showPhotoSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color(0xFF0D0D0D),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Profile & Settings",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Account & Preferences",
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Offline Banner
            com.example.gympulse.ui.theme.components.OfflineBanner(isOffline = isOffline)

            // --- Dark-Mode Photo Management Sheet Dialog ---
            if (showPhotoSheet) {
                Dialog(onDismissRequest = { showPhotoSheet = false }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E2229),
                        border = BorderStroke(1.dp, Color(0xFF3A3F47)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Profile Photo",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    showPhotoSheet = false
                                    onChoosePhoto()
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5A0)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose Photo", color = Color.Black, fontWeight = FontWeight.Bold)
                            }

                            if (!photoBase64.isNullOrBlank() || profileBitmap != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        showPhotoSheet = false
                                        onRemovePhoto()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF5252))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = Color(0xFFFF5252),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Remove Photo", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(
                                onClick = { showPhotoSheet = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cancel", color = Color(0xFF9E9E9E))
                            }
                        }
                    }
                }
            }

            // --- Edit Name Dialog ---
            if (showEditNameDialog) {
                Dialog(onDismissRequest = { showEditNameDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E2229),
                        border = BorderStroke(1.dp, Color(0xFF3A3F47)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "Edit Display Name",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = editedNameText,
                                onValueChange = { editedNameText = it },
                                label = { Text("Display Name", color = Color(0xFF9E9E9E)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF00E5A0),
                                    unfocusedBorderColor = Color(0xFF3A3F47)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showEditNameDialog = false }) {
                                    Text("Cancel", color = Color(0xFF9E9E9E))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (editedNameText.isNotBlank()) {
                                            onUpdateName(editedNameText.trim())
                                            showEditNameDialog = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5A0)),
                                    shape = RoundedCornerShape(8.dp),
                                    enabled = editedNameText.isNotBlank() && !isSavingName
                                ) {
                                    if (isSavingName) {
                                        CircularProgressIndicator(
                                            color = Color.Black,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("Save", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. PROFILE CARD
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF181818)),
                border = BorderStroke(1.dp, Color(0xFF2A2A2A))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val initials = getInitials(displayName)
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .clickable { showPhotoSheet = true }
                    ) {
                        if (profileBitmap != null) {
                            Image(
                                bitmap = profileBitmap.asImageBitmap(),
                                contentDescription = "Profile Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF00E5A0)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }

                        if (isProcessingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF00E5A0),
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        }

                        // Camera Badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E2229))
                                .border(1.dp, Color(0xFF00E5A0), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Photo",
                                tint = Color(0xFF00E5A0),
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isLoadingProfile) {
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF2A2A2A))
                                )
                            } else {
                                Text(
                                    text = displayName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            IconButton(
                                onClick = {
                                    editedNameText = displayName
                                    showEditNameDialog = true
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Name",
                                    tint = Color(0xFF00E5A0),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = userEmail,
                            fontSize = 13.sp,
                            color = Color(0xFF9E9E9E)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        val truncatedUid = if (userId.length > 10) {
                            "UID: ${userId.take(6)}...${userId.takeLast(4)}"
                        } else {
                            "UID: $userId"
                        }
                        Text(
                            text = truncatedUid,
                            fontSize = 11.sp,
                            color = Color(0xFF666666)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. ACTIVE GYM CARD
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF181818)),
                border = BorderStroke(1.dp, Color(0xFF2A2A2A))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        text = "ACTIVE GYM",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9E9E9E),
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedGymName ?: "No Gym Selected",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = selectedGymAddress ?: "Tap change to select your workout location",
                                fontSize = 12.sp,
                                color = Color(0xFF888888)
                            )
                            if (selectedGymId != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "ID: $selectedGymId",
                                    fontSize = 11.sp,
                                    color = Color(0xFF666666)
                                )
                            }
                        }

                        TextButton(
                            onClick = onChangeGym
                        ) {
                            Text(
                                text = "Change",
                                color = Color(0xFF00E5A0),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. PREFERENCES CARD
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF181818)),
                border = BorderStroke(1.dp, Color(0xFF2A2A2A))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        text = "PREFERENCES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9E9E9E),
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Quiet Gym Alerts Toggle
                    PreferenceToggleRow(
                        icon = Icons.Default.Notifications,
                        title = "Quiet Gym Alerts",
                        subtitle = "Receive notifications when your gym crowd drops",
                        checked = quietAlertsEnabled,
                        onCheckedChange = onQuietAlertsChange
                    )

                    HorizontalDivider(
                        color = Color(0xFF262626),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    // Geofence Auto Check-In Toggle
                    PreferenceToggleRow(
                        icon = Icons.Default.LocationOn,
                        title = "Geofence Auto Check-In",
                        subtitle = "Automatically trigger check-in prompts near gym",
                        checked = autoCheckInEnabled,
                        onCheckedChange = onAutoCheckInChange
                    )

                    HorizontalDivider(
                        color = Color(0xFF262626),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    // AI Workout Insights Toggle
                    PreferenceToggleRow(
                        icon = Icons.Default.Settings,
                        title = "AI Workout Insights",
                        subtitle = "Generate smart AI recommendations for peak hours",
                        checked = aiInsightsEnabled,
                        onCheckedChange = onAiInsightsChange
                    )

                    HorizontalDivider(
                        color = Color(0xFF262626),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    // Show My Name When Checked In Toggle
                    PreferenceToggleRow(
                        icon = Icons.Default.Person,
                        title = "Show my name when checked in",
                        subtitle = "Let members of your gym see your name while you're working out",
                        checked = showActivePresenceEnabled,
                        onCheckedChange = onShowActivePresenceChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. QUICK NAVIGATION: SESSION HISTORY
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        selectedGymId?.let { gId ->
                            onNavigateToHistory(gId, selectedGymName ?: "Gym")
                        } ?: onNavigateToHistory(gymId, "Gym")
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF181818)),
                border = BorderStroke(1.dp, Color(0xFF2A2A2A))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF00E5A0).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⏱️",
                                fontSize = 18.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Session History",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "View past workout visits and durations",
                                fontSize = 12.sp,
                                color = Color(0xFF888888)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Navigate",
                        tint = Color(0xFF888888)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // 5. SIGN OUT BUTTON
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFFFF5252)
                )
            ) {
                Text(
                    text = "Sign Out",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF5252)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun PreferenceToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color(0xFF00E5A0),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = Color(0xFF888888),
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color(0xFF00E5A0),
                uncheckedThumbColor = Color(0xFF888888),
                uncheckedTrackColor = Color(0xFF262626),
                uncheckedBorderColor = Color(0xFF3A3F47)
            )
        )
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
fun ProfileSettingsScreenPreview() {
    GymPulseTheme {
        ProfileSettingsScreenContent(
            gymId = "gym_123",
            displayName = "Alex Morgan",
            userEmail = "alex.morgan@gympulse.com",
            userId = "usr_1234567890",
            selectedGymName = "Metro Fitness Gym",
            selectedGymAddress = "123 Fitness Ave, Suite 4",
            selectedGymId = "gym_123",
            quietAlertsEnabled = true,
            autoCheckInEnabled = true,
            aiInsightsEnabled = true,
            isOffline = false,
            isLoadingProfile = false,
            isSavingName = false,
            profileBitmap = null,
            photoBase64 = null,
            isProcessingPhoto = false,
            onBack = {},
            onLogout = {},
            onChangeGym = {},
            onNavigateToHistory = { _, _ -> },
            onUpdateName = {},
            onQuietAlertsChange = {},
            onAutoCheckInChange = {},
            onAiInsightsChange = {},
            onChoosePhoto = {},
            onRemovePhoto = {}
        )
    }
}
