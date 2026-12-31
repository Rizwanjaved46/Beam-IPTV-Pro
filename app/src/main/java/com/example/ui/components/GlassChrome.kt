package com.example.ui.components
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountProfile
import com.example.ui.theme.BeamTokens
import com.example.ui.theme.LocalBeamGlass
import com.example.ui.theme.beamGlassSheen
import java.text.SimpleDateFormat
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

/**
 * Keeps the screen on while [keepOn] is true (video playing/buffering) and
 * clears FLAG_KEEP_SCREEN_ON as soon as it turns false or the caller leaves
 * composition, so catalogs/settings/login still time out normally.
 */
@Composable
fun KeepScreenOnEffect(keepOn: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, keepOn) {
        val window = context.findActivity()?.window
        if (keepOn && window != null) {
            // Reference-counted: fullscreen -> Live preview transitions can
            // briefly compose both holders; the flag must survive until the
            // last playing surface releases it.
            KeepScreenOnHolders.acquire(window)
            onDispose { KeepScreenOnHolders.release(window) }
        } else {
            onDispose { }
        }
    }
}

private object KeepScreenOnHolders {
    private var holders = 0

    fun acquire(window: android.view.Window) {
        holders++
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    fun release(window: android.view.Window) {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders == 0) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

enum class BeamTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Rounded.Home),
    LIVE_TV("Live TV", Icons.Rounded.Sensors, Icons.Rounded.Sensors),
    MOVIES("Movies", Icons.Rounded.LocalMovies, Icons.Rounded.LocalMovies),
    SERIES("Series", Icons.Rounded.Subscriptions, Icons.Rounded.Subscriptions),
    FAVORITES("Favorites", Icons.Rounded.Star, Icons.Rounded.Star)
}

@Composable
fun Modifier.glassPanel(
    cornerRadius: Dp = BeamTokens.RadiusMd,
    strongBorder: Boolean = false
): Modifier {
    val glass = LocalBeamGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    return this
        // Soft, large, neutral shadow: depth comes from shadow spread,
        // not from a saturated fill. No colored glow on panels.
        .shadow(
            elevation = 14.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.38f),
            spotColor = Color.Black.copy(alpha = 0.30f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    glass.panelSurface.copy(
                        alpha = (glass.panelSurface.alpha + 0.10f).coerceAtMost(0.95f)
                    ),
                    glass.panelSurface,
                    glass.panelSurface.copy(
                        alpha = (glass.panelSurface.alpha - 0.06f).coerceAtLeast(0f)
                    )
                )
            ),
            shape = shape
        )
        .beamGlassSheen()
        .border(
            width = BeamTokens.Hairline,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (strongBorder) 0.34f else 0.24f),
                    if (strongBorder) glass.borderStrong else glass.borderSubtle,
                    Color.White.copy(alpha = 0.06f)
                )
            ),
            shape = shape
        )
}

/**
 * Liquid Glass navigation rail:
 * - Smoothly animates between full width (172.dp with labels) and compact icon rail (64.dp)
 * - Glossy top specular sheen + crisp gradient rim border
 * - Rounded icons with liquid-glass translucent lens bubbles for active tabs
 */
@Composable
fun BeamNavigationRail(
    selectedTab: BeamTab,
    isSettingsActive: Boolean,
    expanded: Boolean,
    isSyncing: Boolean,
    onToggleExpand: () -> Unit,
    onSelectTab: (BeamTab) -> Unit,
    onRefreshDb: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val shape = RoundedCornerShape(24.dp)

    // Batch 6.1: ONE spring drives width; labels derive alpha/offset from the
    // same fraction. Previously width tween + label expandHorizontally +
    // instant Arrangement/padding swaps fought each other (icon jump, label
    // squeeze/ellipsis mid-flight).
    val railWidth by animateDpAsState(
        targetValue = if (expanded) 172.dp else 64.dp,
        animationSpec = spring(
            dampingRatio = BeamTokens.NavSpringDamping,
            stiffness = BeamTokens.NavSpringStiffness
        ),
        label = "railWidth"
    )
    val expandFraction = ((railWidth - 64.dp) / 108.dp).coerceIn(0f, 1f)

    val railBrush = Brush.verticalGradient(
        colors = listOf(
            glass.railTop.copy(alpha = 0.72f),
            glass.railMid.copy(alpha = 0.64f),
            glass.railBottom.copy(alpha = 0.74f)
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.50f),
            Color.White.copy(alpha = 0.18f),
            glass.linkCyan.copy(alpha = 0.25f)
        )
    )

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = glass.accentGlow.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(railBrush, shape)
            .drawWithContent {
                drawContent()
                // Subtle top liquid-glass specular sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.28f
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height * 0.28f),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                )
            }
            .border(0.5.dp, rimBrush, shape)
            .padding(vertical = 4.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top branded logo header (tap to expand/collapse rail)
        RailBrandHeader(
            expandFraction = expandFraction,
            onClick = onToggleExpand
        )

        Spacer(Modifier.height(2.dp))

        // Show primary tabs (Home, Live TV, Movies, Series, Favorites) without scrolling on 412dp landscape
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf(
                BeamTab.HOME,
                BeamTab.LIVE_TV,
                BeamTab.MOVIES,
                BeamTab.SERIES,
                BeamTab.FAVORITES
            ).forEach { tab ->
                val isSelected = !isSettingsActive && selectedTab == tab
                RailItemButton(
                    icon = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                    label = tab.label,
                    selected = isSelected,
                    expandFraction = expandFraction,
                    testTag = "rail_tab_${tab.name.lowercase()}",
                    onClick = { onSelectTab(tab) }
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 3.dp, horizontal = 8.dp),
            color = Color.White.copy(alpha = 0.22f)
        )

        RailItemButton(
            icon = Icons.Rounded.Sync,
            label = if (isSyncing) "Syncing..." else stringResource(R.string.nav_refresh_db),
            selected = false,
            expandFraction = expandFraction,
            iconTint = if (isSyncing) glass.linkCyan else glass.textPrimary,
            testTag = "rail_refresh_db_button",
            onClick = onRefreshDb
        )

        RailItemButton(
            icon = Icons.Rounded.Tune,
            label = stringResource(R.string.nav_settings),
            selected = isSettingsActive,
            expandFraction = expandFraction,
            testTag = "rail_settings_button",
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun RailBrandHeader(
    expandFraction: Float,
    onClick: () -> Unit
) {
    val expanded = expandFraction > 0.5f
    val glass = LocalBeamGlass.current
    val pillShape = RoundedCornerShape(24.dp)
    val contentDesc = if (expanded) {
        stringResource(R.string.cd_collapse_menu)
    } else {
        stringResource(R.string.cd_expand_menu)
    }

    Box(
        modifier = Modifier
            .testTag("rail_expand_button")
            .fillMaxWidth()
            .height(48.dp)
            .clip(pillShape)
            .background(
                if (glass.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.45f),
                pillShape
            )
            .border(
                width = BeamTokens.Hairline,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (glass.isDark) Color.White.copy(alpha = 0.34f) else glass.borderStrong,
                        glass.linkCyan.copy(alpha = if (glass.isDark) 0.28f else 0.45f)
                    )
                ),
                shape = pillShape
            )
            .tvClickable(shape = pillShape, focusedScale = 1.03f, onClick = onClick)
            // Fixed padding: logo x-position is identical collapsed/expanded,
            // so it never jumps sideways during the spring.
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(12.dp),
                        ambientColor = glass.linkCyan.copy(alpha = 0.45f),
                        spotColor = glass.accentGlow.copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .border(0.75.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.beam_logo_mark),
                    contentDescription = contentDesc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Always composed (focus/semantics stable); fades+slides with the
            // width spring and is clipped by the pill, never squeezed.
            Row(
                    modifier = Modifier
                        .requiredWidth(104.dp)
                        .alpha(labelAlpha(expandFraction))
                        .graphicsLayer { translationX = -8.dp.toPx() * (1f - expandFraction) }
                        .clearAndSetSemantics {}
                        .padding(start = 8.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 14.sp
                            ),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "by ${stringResource(R.string.credit_author)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            ),
                            color = if (glass.isDark) glass.linkCyan.copy(alpha = 0.88f) else glass.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = null,
                        tint = glass.textPrimary.copy(alpha = 0.82f),
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(16.dp)
                    )
            }
        }
    }
}

/** Labels fade in over the second half of expansion, out over the first half of collapse. */
private fun labelAlpha(expandFraction: Float): Float =
    ((expandFraction - 0.35f) / 0.65f).coerceIn(0f, 1f)

@Composable
private fun RailItemButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expandFraction: Float,
    isHeader: Boolean = false,
    iconTint: Color? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val pillShape = RoundedCornerShape(24.dp)

    val activeFill = Brush.verticalGradient(
        colors = listOf(
            glass.accent.copy(alpha = 0.95f),
            glass.accentGlow.copy(alpha = 0.85f)
        )
    )
    val inactiveBubbleFill = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.04f)
        )
    )
    val activeBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.65f),
            glass.linkCyan.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.18f)
        )
    )
    val idleBorder = Color.White.copy(alpha = if (isHeader) 0.24f else 0.12f)

    Box(
        modifier = Modifier
            .testTag(testTag)
            .fillMaxWidth()
            .height(42.dp)
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = pillShape,
                        ambientColor = glass.accentGlow,
                        spotColor = glass.accentGlow
                    )
                } else Modifier
            )
            .clip(pillShape)
            .then(
                if (selected) {
                    Modifier
                        .background(activeFill, pillShape)
                        .border(0.5.dp, activeBorder, pillShape)
                } else {
                    Modifier
                        .background(
                            color = if (isHeader) Color.White.copy(alpha = 0.10f) else Color.Transparent,
                            shape = pillShape
                        )
                        .border(
                            width = if (isHeader) 1.dp else 0.dp,
                            color = if (isHeader) idleBorder else Color.Transparent,
                            shape = pillShape
                        )
                }
            )
            .tvClickable(shape = pillShape, focusedScale = 1.025f, onClick = onClick)
            // Fixed padding both states: icon stays at the same x (centered
            // when collapsed) for the whole spring â€” no sideways jump.
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // Liquid-glass inner glossy highlight bar on active pill
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent)
                        )
                    )
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            // Circular liquid-glass lens around the icon itself
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .then(
                        if (!selected && !isHeader) {
                            Modifier
                                .background(inactiveBubbleFill, CircleShape)
                                .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint ?: if (selected) Color.White else glass.textPrimary.copy(alpha = 0.92f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Fixed-width label, clipped by the pill while collapsing:
            // no ellipsis squeeze, no wrap, fades with the width spring.
            // Semantics cleared â€” the icon already carries the label, and the
            // node stays composed so D-pad focus survives collapse/expand.
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected || isHeader) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color.White else glass.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .requiredWidth(104.dp)
                    .alpha(labelAlpha(expandFraction))
                    .graphicsLayer { translationX = -8.dp.toPx() * (1f - expandFraction) }
                    .clearAndSetSemantics {}
                    .padding(start = 10.dp, end = 6.dp)
            )
        }
    }
}

@Composable
fun BeamTopHeaderBar(
    account: AccountProfile,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val pillShape = RoundedCornerShape(24.dp)
    val expiryText = formatAccountStatus(account)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glass.headerSurface.copy(alpha = (glass.headerSurface.alpha + 0.14f).coerceAtMost(0.9f)),
                        glass.headerSurface
                    )
                ),
                pillShape
            )
            .border(
                width = BeamTokens.Hairline,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.40f),
                        glass.borderStrong,
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = pillShape
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Global search pill
        Row(
            modifier = Modifier
                .testTag("header_search_pill")
                .weight(1f, fill = false)
                .minimumInteractiveComponentSize()
                .width(300.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(glass.searchFill)
                .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(50))
                .tvClickable(shape = RoundedCornerShape(50), focusedScale = 1.02f, onClick = onOpenSearch)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = glass.linkCyan.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.search_placeholder),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textPlaceholder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Centered Beam Pro wordmark (Rizwan's PNG, theme-aware:
        // the dark variant carries light text for dark themes)
        Image(
            painter = painterResource(
                id = if (glass.isDark) {
                    R.drawable.beam_wordmark_dark
                } else {
                    R.drawable.beam_wordmark_light
                }
            ),
            contentDescription = "Beam IPTV Pro",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .height(30.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Live account status pill
            val isActive = account.isConfigured && !account.status.equals("Expired", ignoreCase = true)
            val statusColor = if (isActive) glass.statusGreen else glass.textSecondary
            val statusFill = if (isActive) glass.statusGreenFill else glass.searchFill
            Row(
                modifier = Modifier
                    .testTag("header_account_status_pill")
                    .height(30.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(statusFill)
                    .border(0.5.dp, statusColor, RoundedCornerShape(16.dp))
                    .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.04f, onClick = onOpenAccount)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = expiryText,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1
                )
            }

            // Liquid-glass account avatar button
            Box(
                modifier = Modifier
                    .testTag("header_account_avatar")
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(glass.linkCyan.copy(alpha = 0.55f), glass.accent)
                        ),
                        CircleShape
                    )
                    .border(0.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .tvClickable(shape = CircleShape, focusedScale = 1.08f, onClick = onOpenAccount),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = account.avatarLetter,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun QualityBadge(tag: String, modifier: Modifier = Modifier) {
    if (tag.isBlank()) return
    val glass = LocalBeamGlass.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(0.5.dp, glass.badgeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = glass.linkCyan
        )
    }
}

@Composable
fun LiveBadge(label: String = stringResource(R.string.live_badge), modifier: Modifier = Modifier) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(glass.liveRed)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
fun CatchUpBadge(modifier: Modifier = Modifier) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(glass.accent.copy(alpha = 0.25f))
            .border(0.5.dp, glass.linkCyan, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.catchup_badge),
            style = MaterialTheme.typography.labelSmall,
            color = glass.linkCyan
        )
    }
}

fun formatAccountStatus(account: AccountProfile): String {
    if (!account.isConfigured) return "Connect account"
    val dateLabel = if (account.expiryEpochSec > 0L) {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        fmt.format(Date(account.expiryEpochSec * 1000L))
    } else {
        "Active"
    }
    return "$dateLabel • ${account.activeConnections}/${account.maxConnections}"
}


/**
 * Apple-style hovering selection lens (Liquid Glass tab bar).
 *
 * The selected pill is not a flat fill inside the bar: it is a thin
 * glass lens that hovers just above it — barely taller than the bar,
 * mostly transparent with an accent tint and a fine specular rim —
 * and springs between tabs, stretching slightly while it travels.
 * The selected icon/label sit above the lens in accent color, slightly
 * magnified. Keep the fill faint: a milky opaque blob reads as a
 * waterdrop, not glass (device verdict, 2026-12-31).
 *
 * [target] is the selected item's bounds in the parent container's
 * coordinates (items report via onGloballyPositioned/positionInParent).
 */
@Composable
internal fun BeamHoverLens(target: IntRect?, modifier: Modifier = Modifier) {
    val glass = LocalBeamGlass.current
    val density = LocalDensity.current
    // Inset the lens inside the item bounds so the icon+label group
    // sits optically centred in a tight pill, not lost in a wide oval
    // bubble the full width/height of the touch target. All nav
    // items share one fixed slot size, so this lens is the identical
    // pill on every tab — only its X springs.
    val insetXPx = with(density) { 4.dp.toPx() }
    // Negative Y inset: lens stands 2dp proud of the item top/bottom.
    // Capsule item is 50dp (7 pad + 20 icon + 2 gap + 14 label + 7
    // pad), so lens is 54dp in the 58dp capsule and the 36dp
    // icon+label group gets 9dp breathing room top and bottom,
    // pixel-centred. A +4 inset left only 2dp margins and the label
    // sat on the pill edge (device, 2026-12-31).
    val insetYPx = with(density) { (-2).dp.toPx() }
    val position = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val lensSize = remember { Animatable(Size.Zero, Size.VectorConverter) }
    var placed by remember { mutableStateOf(false) }

    LaunchedEffect(target, insetXPx, insetYPx) {
        val rect = target ?: return@LaunchedEffect
        val pos = Offset(rect.left + insetXPx, rect.top + insetYPx)
        val size = Size(
            (rect.width - insetXPx * 2f).coerceAtLeast(0f),
            (rect.height - insetYPx * 2f).coerceAtLeast(0f)
        )
        if (!placed) {
            position.snapTo(pos)
            lensSize.snapTo(size)
            placed = true
        } else {
            val spec = spring<Offset>(dampingRatio = 0.80f, stiffness = 280f)
            // Snap Y and size, spring X only: tab travel is purely
            // horizontal; springing Y/size made the lens lag
            // above/below the icon group and settle off-centre.
            position.snapTo(Offset(position.value.x, pos.y))
            lensSize.snapTo(size)
            position.animateTo(pos, spec)
        }
    }
    if (!placed) return

    val travel = target?.let {
        kotlin.math.abs(it.left + insetXPx - position.value.x)
    } ?: 0f
    val stretch = 1f + (travel / 900f).coerceAtMost(0.06f)
    val shape = BeamTokens.ShapeCapsule
    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    position.value.x.roundToInt(),
                    position.value.y.roundToInt()
                )
            }
            .size(
                width = with(density) { lensSize.value.width.toDp() },
                height = with(density) { lensSize.value.height.toDp() }
            )
            .graphicsLayer {
                // No vertical proud scale: it pushed the lens past the
                // capsule edges and made the icon group look off-centre.
                // Only the slight travel stretch remains.
                scaleY = 1f
                scaleX = stretch
            }
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.20f)
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.38f),
                        glass.accent.copy(alpha = if (glass.isDark) 0.14f else 0.10f)
                    )
                ),
                shape = shape
            )
            .border(
                width = BeamTokens.Hairline,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.45f),
                        Color.White.copy(alpha = 0.10f),
                        glass.linkCyan.copy(alpha = 0.28f)
                    )
                ),
                shape = shape
            )
    )
}

/**
 * tvOS Cinema floating capsule navigation bar, locked in place:
 * bottom-centred on touch, top-centred on Android TV. Always
 * visible — no drag, collapse, or idle fade (B-orb removed
 * 2026-12-31). Hover lens springs between tabs above the bar.
 */
@Composable
fun BeamCapsuleNavBar(
    selectedTab: BeamTab,
    isSettingsActive: Boolean,
    isSyncing: Boolean,
    onSelectTab: (BeamTab) -> Unit,
    onRefreshDb: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val shape = BeamTokens.ShapeCapsule

    val capsuleBrush = Brush.horizontalGradient(
        colors = listOf(
            glass.railTop.copy(alpha = 0.88f),
            glass.railMid.copy(alpha = 0.82f),
            glass.railBottom.copy(alpha = 0.88f)
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.14f),
            glass.linkCyan.copy(alpha = 0.22f)
        )
    )

    // Hovering lens: items report their bounds, the lens springs between
    // the selected ones above the bar (refresh is an action, not a tab,
    // so the lens passes over it like iOS search).
    val itemBounds = remember { mutableStateMapOf<Int, IntRect>() }
    val selectedIndex = if (isSettingsActive) BeamTab.entries.size
    else selectedTab.ordinal

    BoxWithConstraints(modifier = modifier.testTag("beam_locked_nav")) {
        // Narrow-width guards: labels drop first, then refresh;
        // items keep 48dp targets either way.
        val showLabels = maxWidth >= 480.dp
        val showRefresh = maxWidth >= 420.dp
        // Uniform slots: every item — tabs, refresh, settings — gets
        // the SAME width, so the hover lens is one fixed pill shape
        // on every tab. Sizing items to their label made the lens
        // round on Home and a wide ellipse on Favorites/Settings
        // (device verdict, 2026-12-31). Width scales with the label
        // font (11sp phone, 18sp TV) and the user's font scale:
        // 6.18 x font size = 68dp on phone, where the longest label
        // ("Favorites", ~49dp bold) sits inside the 60dp lens with
        // ~5dp to spare each side; 111dp on TV, same proportions.
        // Capped so the capsule always fits the available width.
        val itemCount = BeamTab.entries.size + 1 + if (showRefresh) 1 else 0
        val density = LocalDensity.current
        val desiredItemWidth = if (showLabels) {
            (MaterialTheme.typography.labelSmall.fontSize.value *
                6.18f * density.fontScale).dp
        } else {
            54.dp
        }
        val fitItemWidth = (maxWidth - BeamTokens.Space8 * 2 -
            BeamTokens.Space4 * (itemCount - 1)) / itemCount
        val itemWidth = minOf(desiredItemWidth, fitItemWidth)
            .coerceAtLeast(BeamTokens.MinTouchTarget)
    Box(
        modifier = Modifier.shadow(
            elevation = 16.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = Color.Black.copy(alpha = 0.35f)
        )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(capsuleBrush, shape)
                .border(BeamTokens.Hairline, rimBrush, shape)
        )
        // Padding on this wrapper, not the Row: lens is a sibling of
        // the Row while items report bounds in Row coordinates, so
        // Row padding offset the lens by (8, 4)dp from the icon group.
        Box(
            modifier = Modifier.padding(
                horizontal = BeamTokens.Space8,
                vertical = BeamTokens.Space4
            )
        ) {
        BeamHoverLens(target = itemBounds[selectedIndex])
        Row(
            horizontalArrangement = Arrangement.spacedBy(BeamTokens.Space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
        BeamTab.entries.forEach { tab ->
            val selected = !isSettingsActive && selectedTab == tab
            CapsuleNavItem(
                label = tab.label,
                icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                selected = selected,
                showLabel = showLabels,
                itemWidth = itemWidth,
                onClick = { onSelectTab(tab) },
                testTag = "capsule_tab_${tab.name.lowercase()}",
                modifier = Modifier.onGloballyPositioned { coords ->
                    val pos = coords.positionInParent()
                    itemBounds[tab.ordinal] = IntRect(
                        pos.x.roundToInt(), pos.y.roundToInt(),
                        pos.x.roundToInt() + coords.size.width,
                        pos.y.roundToInt() + coords.size.height
                    )
                }
            )
        }

        // Refresh action (drops out on narrow widths)
        if (showRefresh) Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                // Same slot as every tab: uniform rhythm, and the
                // lens passing over refresh keeps its one shape.
                .width(itemWidth)
                .height(50.dp)
                .clip(BeamTokens.ShapeCapsule)
                .clickable(onClick = onRefreshDb)
                .testTag("capsule_refresh_db_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh",
                tint = if (isSyncing) glass.accent
                else if (glass.isDark) Color.White.copy(alpha = 0.80f)
                else Color(0xFF1A2233).copy(alpha = 0.80f),
                modifier = Modifier.size(BeamTokens.IconMedium)
            )
        }

        // Settings action
        CapsuleNavItem(
            label = "Settings",
            icon = Icons.Rounded.Settings,
            selected = isSettingsActive,
            showLabel = showLabels,
            itemWidth = itemWidth,
            onClick = onOpenSettings,
            testTag = "capsule_settings_button",
            modifier = Modifier.onGloballyPositioned { coords ->
                val pos = coords.positionInParent()
                itemBounds[BeamTab.entries.size] = IntRect(
                    pos.x.roundToInt(), pos.y.roundToInt(),
                    pos.x.roundToInt() + coords.size.width,
                    pos.y.roundToInt() + coords.size.height
                )
            }
        )
        }
        }
    }
    }
}

@Composable
private fun CapsuleNavItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    showLabel: Boolean = true,
    itemWidth: Dp,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val magnify by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = BeamTokens.NavSpringDamping,
            stiffness = BeamTokens.NavSpringStiffness
        ),
        label = "capsuleItemMagnify"
    )
    val contentColor = if (selected) glass.accent
    else if (glass.isDark) Color.White.copy(alpha = 0.85f)
    else Color(0xFF1A2233).copy(alpha = 0.85f)

    Column(
        modifier = modifier
            .clip(BeamTokens.ShapeCapsule)
            .clickable(onClick = onClick)
            // Fixed uniform slot (see BeamCapsuleNavBar): same width
            // and height for every item, so the lens never changes
            // shape between tabs. 50dp = 7 pad + 20 icon + 2 gap +
            // 14 label + 7 pad; icon-only mode centres in the same
            // 50dp so the capsule height never jumps.
            .width(itemWidth)
            .height(50.dp)
            .padding(horizontal = 4.dp, vertical = 7.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            2.dp,
            Alignment.CenterVertically
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(BeamTokens.IconMedium)
                .graphicsLayer {
                    scaleX = magnify
                    scaleY = magnify
                }
        )
        if (showLabel) {
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}


