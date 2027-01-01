package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SyncProgress
import com.example.data.local.AccountProfile
import com.example.data.local.UserAgentPreset
import com.example.ui.components.tvClickable
import com.example.ui.theme.LocalBeamGlass

@Composable
fun LoginScreen(
    account: AccountProfile,
    currentUserAgent: UserAgentPreset,
    saving: Boolean,
    feedback: String?,
    syncActive: Boolean,
    syncCompleted: Boolean,
    syncProgress: SyncProgress,
    onLogin: (profileName: String, serverUrl: String, username: String, password: String, userAgent: UserAgentPreset) -> Unit,
    onRetrySync: () -> Unit,
    onSkipToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showSyncView = saving || syncActive || syncCompleted

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = showSyncView,
            transitionSpec = {
                (fadeIn(tween(340, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)))
                    .togetherWith(fadeOut(tween(240, easing = FastOutSlowInEasing)))
            },
            label = "loginToSyncTransition"
        ) { isSyncingView ->
            if (isSyncingView) {
                SyncAnimationView(
                    profileName = account.displayName,
                    saving = saving,
                    syncCompleted = syncCompleted,
                    syncProgress = syncProgress,
                    onRetrySync = onRetrySync,
                    onSkipToHome = onSkipToHome
                )
            } else {
                LoginFormView(
                    account = account,
                    currentUserAgent = currentUserAgent,
                    feedback = feedback,
                    onLogin = onLogin
                )
            }
        }
    }
}

@Composable
private fun LoginFormView(
    account: AccountProfile,
    currentUserAgent: UserAgentPreset,
    feedback: String?,
    onLogin: (profileName: String, serverUrl: String, username: String, password: String, userAgent: UserAgentPreset) -> Unit
) {
    val glass = LocalBeamGlass.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var profileName by remember(account.profileName) { mutableStateOf(account.profileName) }
    var serverUrl by remember(account.serverUrl) { mutableStateOf(account.serverUrl) }
    var username by remember(account.username) { mutableStateOf(account.username) }
    // Never pre-fill the saved password; blank reuses it for the same account.
    var password by remember(account.username) { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedUa by remember(currentUserAgent) { mutableStateOf(currentUserAgent) }

    val submit = {
        keyboard?.hide()
        onLogin(profileName, serverUrl, username, password, selectedUa)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = glass.linkCyan,
        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = glass.linkCyan,
        unfocusedLabelColor = glass.textSecondary,
        cursorColor = glass.linkCyan,
        focusedContainerColor = Color.White.copy(alpha = 0.06f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
    )

    Row(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Branding Column
        Column(
            modifier = Modifier
                .weight(0.40f)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = Color(0xFF42E8F5).copy(alpha = 0.45f),
                        spotColor = Color(0xFFB35CFF).copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        width = 0.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.55f), glass.linkCyan.copy(alpha = 0.45f))
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.beam_logo_mark),
                    contentDescription = stringResource(R.string.cd_beam_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = Color.White
            )
            Text(
                text = stringResource(R.string.splash_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 1.2.sp),
                color = glass.linkCyan.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LoginFeatureRow(Icons.Rounded.LiveTv, "MPEG-TS Live TV & Inline EPG")
                LoginFeatureRow(Icons.Rounded.LocalMovies, "Latest Movies & Series Sorted First")
                LoginFeatureRow(Icons.Rounded.Schedule, "Fast Offline Catalog Sync")
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White.copy(alpha = 0.65f))) {
                        append(stringResource(R.string.credit_prefix))
                        append(" ")
                    }
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                        append(stringResource(R.string.credit_author))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center
            )
        }

        // Right Glass Login Card
        Column(
            modifier = Modifier
                .weight(0.60f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.canvas.copy(alpha = 0.80f),
                            glass.canvas.copy(alpha = 0.72f)
                        )
                    )
                )
                .border(
                    width = 0.5.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            glass.linkCyan.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Sign in to your IPTV account",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("Profile Name", maxLines = 1) },
                    placeholder = { Text("e.g. Home TV", color = glass.textPlaceholder.copy(alpha = 0.55f)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, null, tint = glass.linkCyan.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier.weight(0.45f).testTag("login_profile_name_input")
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Server URL", maxLines = 1) },
                    placeholder = { Text("http://host:8080", color = glass.textPlaceholder.copy(alpha = 0.55f)) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier.weight(0.55f).testTag("login_server_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username", maxLines = 1) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier.weight(1f).testTag("login_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (account.isConfigured) "Password (blank = saved)" else "Password", maxLines = 1) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = glass.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f).testTag("login_password_input")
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Player UA:",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(UserAgentPreset.entries) { preset ->
                        val selected = preset == selectedUa
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(30.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) glass.accentFill else Color.White.copy(alpha = 0.08f))
                                .border(
                                    1.dp,
                                    if (selected) glass.linkCyan.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f),
                                    RoundedCornerShape(16.dp)
                                )
                                .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.06f) { selectedUa = preset }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else glass.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (!feedback.isNullOrBlank()) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFFF7A70),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Primary Login Action Button
            Row(
                modifier = Modifier
                    .testTag("login_submit_button")
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = glass.accentGlow,
                        spotColor = glass.accentGlow
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(glass.accentFill, glass.linkCyan)
                        )
                    )
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.03f, onClick = submit),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Login,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Login & Sync Channels",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = Color.White
                )
            }

            // Disclaimer (same wording as README.md)
            Text(
                text = "Beam IPTV is strictly a media player application. It does not " +
                    "supply, endorse, or stream any media content. Users must provide " +
                    "their own legally authorized IPTV subscription or server credentials.",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .testTag("login_disclaimer")
            )
        }
    }
}

@Composable
private fun LoginFeatureRow(icon: ImageVector, text: String) {
    val glass = LocalBeamGlass.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(glass.linkCyan.copy(alpha = 0.16f))
                .border(0.75.dp, glass.linkCyan.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = glass.linkCyan, modifier = Modifier.size(16.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun SyncAnimationView(
    profileName: String,
    saving: Boolean,
    syncCompleted: Boolean,
    syncProgress: SyncProgress,
    onRetrySync: () -> Unit,
    onSkipToHome: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val hasError = !saving && !syncProgress.isRunning && !syncProgress.error.isNullOrBlank() && !syncCompleted
    val rawFraction = when {
        syncCompleted -> 1f
        saving && !syncProgress.isRunning -> 0.08f
        else -> syncProgress.fraction.coerceIn(0f, 1f)
    }
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "syncProgressFraction"
    )

    val infinite = rememberInfiniteTransition(label = "syncOrbit")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinAngle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "syncPulse"
    )

    val cyan = Color(0xFF42E8F5)
    val emerald = Color(0xFF30D158)
    val violet = Color(0xFFB35CFF)

    val stageLabel = when {
        syncCompleted -> "All synced! Opening your home screen..."
        hasError -> syncProgress.error ?: "Sync encountered a problem."
        saving && !syncProgress.isRunning -> "Authenticating with your IPTV server..."
        syncProgress.stage.isNotBlank() -> syncProgress.stage
        else -> "Preparing your catalog..."
    }

    Column(
        modifier = Modifier
            .testTag("login_sync_animation")
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(glass.canvas.copy(alpha = 0.82f))
            .border(
                width = 0.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.40f), cyan.copy(alpha = 0.28f), violet.copy(alpha = 0.24f))
                ),
                shape = RoundedCornerShape(32.dp)
            )
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Rotating orbital ring around app logo
        Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.47f
                val center = Offset(size.width / 2f, size.height / 2f)
                // Soft glow halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (syncCompleted) emerald else if (hasError) Color(0xFFFF6B61) else cyan)
                                .copy(alpha = 0.26f * pulse),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius * 1.15f
                    ),
                    center = center,
                    radius = radius * 1.15f
                )
                // Background track
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 4.dp.toPx())
                )
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                if (syncCompleted) {
                    drawArc(
                        color = emerald,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else if (hasError) {
                    drawArc(
                        color = Color(0xFFFF6B61),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.dp.toPx())
                    )
                } else {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(cyan, violet, emerald, cyan),
                            center = center
                        ),
                        startAngle = spinAngle,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.beam_logo_mark),
                    contentDescription = stringResource(R.string.cd_beam_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (syncCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(emerald.copy(alpha = 0.78f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Synced",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                } else if (hasError) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFD92D23).copy(alpha = 0.80f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Error",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (syncCompleted) "Welcome ${profileName}" else "Syncing Your Catalog",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasError) Color(0xFFFF9A93) else glass.linkCyan,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }

        // Linear progress bar + %
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(
                progress = { animatedFraction },
                color = if (syncCompleted) emerald else if (hasError) Color(0xFFFF6B61) else cyan,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Milestone chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SyncStepPill("Auth", done = rawFraction >= 0.15f, active = rawFraction in 0.01f..0.21f)
                SyncStepPill("Live TV", done = rawFraction >= 0.50f, active = rawFraction in 0.22f..0.51f)
                SyncStepPill("Movies", done = rawFraction >= 0.76f, active = rawFraction in 0.52f..0.77f)
                SyncStepPill("Series", done = rawFraction >= 0.90f, active = rawFraction in 0.78f..0.91f)
                SyncStepPill("EPG", done = syncCompleted || rawFraction >= 0.99f, active = rawFraction in 0.92f..0.99f)
            }
        }

        if (hasError) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.accentFill)
                        .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f, onClick = onRetrySync)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Retry Sync", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                        .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f, onClick = onSkipToHome)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text("Continue to Home", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        } else {
            Text(
                text = "${(animatedFraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun SyncStepPill(label: String, done: Boolean, active: Boolean) {
    val color = when {
        done -> Color(0xFF30D158)
        active -> Color(0xFF42E8F5)
        else -> Color.White.copy(alpha = 0.42f)
    }
    Text(
        text = if (done) "✓ $label" else label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = if (done || active) FontWeight.Bold else FontWeight.Normal
        ),
        color = color
    )
}
