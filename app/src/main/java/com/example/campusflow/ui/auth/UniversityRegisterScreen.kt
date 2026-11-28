package com.example.campusflow.ui.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campusflow.data.model.University

/**
 * Public University self-registration is intentionally disabled.
 * University accounts are provisioned by University Admins or Super Admins.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversityRegisterScreen(
    onNavigateBack: () -> Unit,
    onNavigateToStudentLogin: () -> Unit,
    onNavigateToTeacherLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("University Provisioning") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Institution-Provisioned Access",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "University student, teacher, and staff accounts are issued directly by your institution's administrator to prevent unauthorized access.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onNavigateToStudentLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Go to Student Login")
            }
            OutlinedButton(
                onClick = onNavigateToTeacherLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Go to Teacher / Staff Login")
            }
        }
    }
}

@Composable
fun UniversityDirectoryDialog(
    universities: List<University>,
    onSelect: (University) -> Unit,
    onRequestOnboarding: () -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = universities.filter {
        search.isBlank() ||
            it.name.contains(search, ignoreCase = true) ||
            it.institutionCode.contains(search, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Your University") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search institution name or code...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = if (universities.isEmpty()) {
                            "No participating institutions are listed in the directory yet."
                        } else {
                            "No universities match \"$search\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(filtered, key = { it.id }) { uni ->
                            ListItem(
                                headlineContent = { Text(uni.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    Text(
                                        uni.officialEmailDomains.firstOrNull()?.let { "Domain: $it" }
                                            ?: "Code: ${uni.institutionCode}"
                                    )
                                },
                                modifier = Modifier.clickable { onSelect(uni) }
                            )
                            HorizontalDivider()
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRequestOnboarding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close & Contact Administrator")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
