package com.example.campusflow.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campusflow.BuildConfig
import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.ui.theme.ThemeMode
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.AuthViewModel
import com.example.campusflow.viewmodel.ProfileViewModel

private enum class SettingsInfoDialog {
    PRIVACY_INFO,
    DATA_MANAGEMENT,
    TERMS_OF_SERVICE,
    PRIVACY_POLICY,
    CONTACT_SUPPORT,
    ABOUT_CAMPUSFLOW
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navigateBack: () -> Unit,
    onNavigateToEditProfile: () -> Unit = {},
    onNavigateToVerificationStatus: () -> Unit = {},
    onNavigateToErpConnection: () -> Unit = {},
    onNavigateToErpSync: () -> Unit = {},
    authViewModel: AuthViewModel = viewModel(factory = AppViewModelProvider.Factory),
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by viewModel.userProfile.collectAsState()
    val statusState by viewModel.statusState.collectAsState()
    val authUiState by authViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeDialog by remember { mutableStateOf<SettingsInfoDialog?>(null) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusState.errorMessage, statusState.successMessage) {
        val msg = statusState.errorMessage ?: statusState.successMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessages()
        }
    }

    LaunchedEffect(authUiState.errorMessage, authUiState.successMessage) {
        val msg = authUiState.errorMessage ?: authUiState.successMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            authViewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // SECTION 1: ACCOUNT
            SettingsSectionHeader("ACCOUNT")

            ListItem(
                headlineContent = { Text("Edit Profile") },
                supportingContent = { Text(profile.fullName.ifBlank { profile.email }) },
                leadingContent = { Icon(Icons.Default.Person, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { onNavigateToEditProfile() }
            )

            ListItem(
                headlineContent = { Text("Account Type") },
                supportingContent = {
                    Text(
                        if (profile.accountType == AccountType.UNIVERSITY) "University Account"
                        else "Personal Account"
                    )
                },
                leadingContent = {
                    Icon(
                        if (profile.accountType == AccountType.UNIVERSITY) Icons.Default.AccountBalance
                        else Icons.Default.Person,
                        contentDescription = null
                    )
                }
            )

            if (profile.accountType == AccountType.UNIVERSITY) {
                ListItem(
                    headlineContent = { Text("University Connection") },
                    supportingContent = {
                        Text("${profile.universityName ?: "Not linked"} • ID: ${profile.maskedStudentId}")
                    },
                    leadingContent = { Icon(Icons.Default.AccountBalance, contentDescription = null) }
                )

                ListItem(
                    headlineContent = { Text("Verification Status") },
                    supportingContent = { Text(profile.verificationStatus.name.replace("_", " ")) },
                    leadingContent = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clickable { onNavigateToVerificationStatus() }
                )
            }

            if (BuildConfig.DEBUG ||
                profile.role.isTeacherOrStaff ||
                profile.role == UserRole.UNIVERSITY_ADMIN ||
                profile.role == UserRole.SUPER_ADMIN
            ) {
                ListItem(
                    headlineContent = { Text("Mock ERP API Connection (Dev)") },
                    supportingContent = { Text("Configure URL, token & test FastAPI endpoints") },
                    leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clickable { onNavigateToErpConnection() }
                )
            }

            if (BuildConfig.DEBUG ||
                profile.role == UserRole.UNIVERSITY_ADMIN ||
                profile.role == UserRole.SUPER_ADMIN
            ) {
                ListItem(
                    headlineContent = { Text("ERP Sync Dashboard (Admin)") },
                    supportingContent = { Text("Import, conflict resolution & sync history") },
                    leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clickable { onNavigateToErpSync() }
                )
            }

            ListItem(
                headlineContent = { Text("Change Password") },
                supportingContent = { Text("Send a password reset email") },
                leadingContent = { Icon(Icons.Default.LockReset, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { showChangePasswordDialog = true }
            )

            ListItem(
                headlineContent = { Text("Logout") },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                modifier = Modifier.clickable { onSignOut() }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // SECTION 2: PREFERENCES
            SettingsSectionHeader("PREFERENCES")

            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )

            ThemeMode.entries.forEach { mode ->
                val isSelected = profile.themeMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateProfile(profile.copy(themeMode = mode))
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { viewModel.updateProfile(profile.copy(themeMode = mode)) }
                    )
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = when (mode) {
                                ThemeMode.LIGHT -> "Light Theme"
                                ThemeMode.DARK -> "Dark Theme"
                                ThemeMode.SYSTEM -> "System Default"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (mode == ThemeMode.SYSTEM) {
                            Text(
                                text = "Follow your device theme settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notification Preferences", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Reminders for upcoming assignments, tasks, and study sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.notificationsEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.updateProfile(profile.copy(notificationsEnabled = enabled))
                    }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // SECTION 3: DATA AND PRIVACY
            SettingsSectionHeader("DATA AND PRIVACY")

            ListItem(
                headlineContent = { Text("Privacy Information") },
                supportingContent = { Text("How your account and study records are isolated") },
                leadingContent = { Icon(Icons.Default.PrivacyTip, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.PRIVACY_INFO }
            )

            ListItem(
                headlineContent = { Text("Data Management") },
                supportingContent = { Text("Cloud sync and local cache refresh") },
                leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.DATA_MANAGEMENT }
            )

            ListItem(
                headlineContent = {
                    Text("Account Deletion", color = MaterialTheme.colorScheme.error)
                },
                supportingContent = { Text("Permanently remove your CampusFlow account") },
                leadingContent = {
                    Icon(
                        Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                modifier = Modifier.clickable { showDeleteAccountDialog = true }
            )

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // SECTION 4: ABOUT
            SettingsSectionHeader("ABOUT")

            ListItem(
                headlineContent = { Text("About CampusFlow") },
                supportingContent = { Text("Independent student productivity platform") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.ABOUT_CAMPUSFLOW }
            )

            ListItem(
                headlineContent = { Text("Terms of Service") },
                leadingContent = { Icon(Icons.Default.Description, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.TERMS_OF_SERVICE }
            )

            ListItem(
                headlineContent = { Text("Privacy Policy") },
                leadingContent = { Icon(Icons.Default.PrivacyTip, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.PRIVACY_POLICY }
            )

            ListItem(
                headlineContent = { Text("App Version") },
                supportingContent = { Text("1.0.0") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) }
            )

            ListItem(
                headlineContent = { Text("Contact and Support") },
                supportingContent = { Text("support@campusflow.app") },
                leadingContent = { Icon(Icons.Default.SupportAgent, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { activeDialog = SettingsInfoDialog.CONTACT_SUPPORT }
            )
        }
    }

    if (showChangePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Text("Send a password reset link to ${profile.email.ifBlank { "your registered email" }}?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showChangePasswordDialog = false
                        if (profile.email.isNotBlank()) {
                            authViewModel.sendPasswordReset(profile.email)
                        }
                    }
                ) { Text("Send Reset Email") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Account") },
            text = {
                Text("Deleting your account permanently removes your CampusFlow profile and authentication access. This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteAccountDialog = false
                        authViewModel.deleteAccount(onDeleted = onSignOut)
                    }
                ) { Text("Delete Account") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") }
            }
        )
    }

    activeDialog?.let { dialog ->
        val (title, body, extraAction) = when (dialog) {
            SettingsInfoDialog.ABOUT_CAMPUSFLOW -> Triple(
                "About CampusFlow",
                "CampusFlow is a student productivity platform designed to help students organize their academic life, manage tasks, track assignments, monitor attendance, plan study sessions and improve learning outcomes.",
                null
            )
            SettingsInfoDialog.PRIVACY_INFO -> Triple(
                "Privacy Information",
                "All tasks, assignments, attendance records, notes, quiz results, and study sessions are isolated to your authenticated user ID and protected by Firebase Authentication and Cloud Firestore security rules.",
                null
            )
            SettingsInfoDialog.DATA_MANAGEMENT -> Triple(
                "Data Management",
                "Your data syncs securely in real time with Cloud Firestore. You can refresh your local cache from the cloud at any time.",
                "Refresh Cache" to { viewModel.clearLocalCache() }
            )
            SettingsInfoDialog.TERMS_OF_SERVICE -> Triple(
                "Terms of Service",
                "CampusFlow provides personal academic productivity tools and optional verified university integrations. Users are responsible for the accuracy of their submitted academic records and institution identifiers.",
                null
            )
            SettingsInfoDialog.PRIVACY_POLICY -> Triple(
                "Privacy Policy",
                "CampusFlow collects only the account and productivity information you provide, stores credentials exclusively through Firebase Authentication, and never exposes passwords or private student records to other users.",
                null
            )
            SettingsInfoDialog.CONTACT_SUPPORT -> Triple(
                "Contact and Support",
                "Need assistance with your Personal or University account, institution onboarding, or verification status? Reach our support team at support@campusflow.app.",
                null
            )
        }

        AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                if (extraAction != null) {
                    TextButton(
                        onClick = {
                            extraAction.second.invoke()
                            activeDialog = null
                        }
                    ) { Text(extraAction.first) }
                } else {
                    TextButton(onClick = { activeDialog = null }) { Text("Close") }
                }
            },
            dismissButton = if (extraAction != null) {
                { TextButton(onClick = { activeDialog = null }) { Text("Close") } }
            } else null
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}
