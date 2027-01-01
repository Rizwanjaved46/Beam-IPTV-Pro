package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountProfile
import com.example.data.local.UserAgentPreset
import com.example.ui.components.glassPanel
import com.example.ui.theme.LocalBeamGlass

@Composable
fun AccountProfileModal(
    account: AccountProfile,
    currentUserAgent: UserAgentPreset,
    saving: Boolean,
    feedback: String?,
    onSaveAndRefresh: (profileName: String, serverUrl: String, username: String, password: String, userAgent: UserAgentPreset) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalBeamGlass.current

    var profileName by remember(account.profileName) { mutableStateOf(account.profileName) }
    var serverUrl by remember(account.serverUrl) { mutableStateOf(account.serverUrl) }
    var username by remember(account.username) { mutableStateOf(account.username) }
    // Never pre-fill the saved password; blank means "unchanged".
    var password by remember(account.username) { mutableStateOf("") }
    var selectedUa by remember(currentUserAgent) { mutableStateOf(currentUserAgent) }
    val credentialsChanged = !account.isConfigured ||
        !account.serverUrl.trimEnd('/').equals(serverUrl.trim().trimEnd('/'), ignoreCase = true) ||
        account.username != username.trim() ||
        (password.isNotBlank() && account.password != password.trim())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(glass.canvas.copy(alpha = 0.96f))
                .border(0.5.dp, glass.borderStrong, RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (account.isConfigured) "Account Profile" else "Connect Xtream Codes",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Direct OkHttp + Media3 streaming (http:// and https:// supported)",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = glass.textPrimary)
                }
            }

            OutlinedTextField(
                value = profileName,
                onValueChange = { profileName = it },
                label = { Text("Profile Name (display name only)") },
                placeholder = { Text(username.ifBlank { "e.g. Living Room" }) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_profile_name_input")
            )
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("Server URL (e.g. http://example.com:8080)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_server_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("account_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (account.isConfigured) "Password (blank = unchanged)" else "Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f).testTag("account_password_input")
                )
            }

            if (serverUrl.isNotBlank() &&
                !serverUrl.trim().startsWith("https://", ignoreCase = true)
            ) {
                Text(
                    text = "⚠ This server may use HTTP: your username and password " +
                        "would be sent unencrypted. HTTPS is tried first when no scheme is entered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.liveRed
                )
            }

            Text(
                text = "Player User-Agent",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UserAgentPreset.entries) { preset ->
                    val selected = preset == selectedUa
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) glass.accentFill else glass.searchFill)
                            .border(0.5.dp, if (selected) glass.accent else glass.borderSubtle, RoundedCornerShape(50))
                            .clickable { selectedUa = preset }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else glass.textSecondary
                        )
                    }
                }
            }

            if (!feedback.isNullOrBlank()) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = glass.liveRed
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (account.isConfigured) {
                    Row(
                        modifier = Modifier
                            .testTag("account_logout_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .border(0.5.dp, glass.liveRed.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .clickable(onClick = onLogout)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = glass.liveRed, modifier = Modifier.size(16.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelMedium, color = glass.liveRed)
                    }
                } else {
                    Spacer(Modifier.height(1.dp))
                }

                Row(
                    modifier = Modifier
                        .testTag("account_save_refresh_button")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(glass.accentFill)
                        .clickable(enabled = !saving) {
                            onSaveAndRefresh(profileName, serverUrl, username, password, selectedUa)
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = when {
                            saving -> "Connecting..."
                            credentialsChanged -> "Save & Refresh"
                            else -> "Save Profile"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}
