package com.example.campusflow.ui.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.University
import com.example.campusflow.data.model.VerificationStatus
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.ProfileViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversityVerificationScreen(
    onContinueToDashboard: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by viewModel.userProfile.collectAsState()
    val statusState by viewModel.statusState.collectAsState()
    val universities by viewModel.authorizedUniversities.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var isResubmitting by remember { mutableStateOf(false) }
    var selectedUniversity by remember { mutableStateOf<University?>(null) }
    var studentIdInput by remember { mutableStateOf(profile.studentId.orEmpty()) }
    var universityEmailInput by remember { mutableStateOf(profile.universityEmail.orEmpty()) }
    var showDirectoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(profile) {
        if (!isResubmitting) {
            studentIdInput = profile.studentId.orEmpty()
            universityEmailInput = profile.universityEmail.orEmpty()
            if (!profile.universityId.isNullOrBlank() && !profile.universityName.isNullOrBlank()) {
                selectedUniversity = University(
                    id = profile.universityId!!,
                    name = profile.universityName!!,
                    institutionCode = profile.universityId!!
                )
            }
        }
    }

    LaunchedEffect(statusState.errorMessage, statusState.successMessage) {
        val msg = statusState.errorMessage ?: statusState.successMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("University Verification") },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshProfile() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Status")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (profile.accountType == AccountType.PERSONAL) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Personal Account Active",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "University verification is not required for Personal accounts. You have full access to all independent CampusFlow productivity tools.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onContinueToDashboard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continue to CampusFlow")
                }
                return@Column
            }

            when (profile.verificationStatus) {
                VerificationStatus.PENDING -> {
                    VerificationStatusCard(
                        icon = Icons.Default.HourglassTop,
                        tint = Color(0xFFD97706),
                        containerColor = Color(0xFFF59E0B).copy(alpha = 0.12f),
                        title = "Your university verification is pending.",
                        description = "We have received your institution details. University resources will become available after your details are verified."
                    )
                }

                VerificationStatus.NEEDS_REVIEW -> {
                    VerificationStatusCard(
                        icon = Icons.Default.ErrorOutline,
                        tint = Color(0xFFD97706),
                        containerColor = Color(0xFFF59E0B).copy(alpha = 0.12f),
                        title = "Additional review required.",
                        description = profile.verificationMessage
                            ?: "Your institution submission requires review. Please verify your student ID and university details."
                    )
                }

                VerificationStatus.REJECTED -> {
                    VerificationStatusCard(
                        icon = Icons.Default.ErrorOutline,
                        tint = MaterialTheme.colorScheme.error,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        title = "Your verification could not be completed.",
                        description = profile.verificationMessage
                            ?: "Please review your university selection and student ID, then resubmit for verification."
                    )
                }

                VerificationStatus.VERIFIED -> {
                    VerificationStatusCard(
                        icon = Icons.Default.Verified,
                        tint = Color(0xFF16A34A),
                        containerColor = Color(0xFF16A34A).copy(alpha = 0.12f),
                        title = "Your university account is verified.",
                        description = "Your institution affiliation has been confirmed. Institutional resources published by your university are unlocked for this account."
                    )
                }

                VerificationStatus.NOT_REQUIRED -> Unit
            }

            // Institution Summary Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Institution Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    DetailRow("University", profile.universityName ?: "Not specified")
                    DetailRow("Student ID", profile.maskedStudentId)
                    DetailRow("Verification Status", profile.verificationStatus.name.replace("_", " "))
                    if (!profile.course.isNullOrBlank()) {
                        DetailRow("Course", profile.course!!)
                    }
                    if (!profile.enrollmentYear.isNullOrBlank()) {
                        DetailRow("Enrollment Year", profile.enrollmentYear!!)
                    }
                }
            }

            // Institutional Access Notice (locked when not verified)
            if (profile.verificationStatus != VerificationStatus.VERIFIED) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Institution-specific courses, announcements, and campus resources remain locked until verified. You can continue using all personal productivity features in the meantime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Resubmit form when REJECTED or NEEDS_REVIEW
            if (profile.verificationStatus == VerificationStatus.REJECTED ||
                profile.verificationStatus == VerificationStatus.NEEDS_REVIEW
            ) {
                if (!isResubmitting) {
                    OutlinedButton(
                        onClick = { isResubmitting = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Review & Resubmit Details")
                    }
                } else {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Update Verification Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = selectedUniversity?.name ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("University Name") },
                                leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },
                                trailingIcon = {
                                    TextButton(onClick = { showDirectoryDialog = true }) {
                                        Text("Change")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDirectoryDialog = true }
                            )
                            OutlinedTextField(
                                value = studentIdInput,
                                onValueChange = { studentIdInput = it },
                                label = { Text("University Student ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = universityEmailInput,
                                onValueChange = { universityEmailInput = it },
                                label = { Text("University Email (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { isResubmitting = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        selectedUniversity?.let { uni ->
                                            viewModel.resubmitUniversityVerification(
                                                university = uni,
                                                studentId = studentIdInput,
                                                universityEmail = universityEmailInput
                                            )
                                            isResubmitting = false
                                        }
                                    },
                                    enabled = selectedUniversity != null && !statusState.isSaving,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Resubmit")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onContinueToDashboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Continue to CampusFlow", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showDirectoryDialog) {
        UniversityDirectoryDialog(
            universities = universities,
            onSelect = { uni ->
                selectedUniversity = uni
                showDirectoryDialog = false
            },
            onRequestOnboarding = { showDirectoryDialog = false },
            onDismiss = { showDirectoryDialog = false }
        )
    }
}

@Composable
private fun VerificationStatusCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    containerColor: Color,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
