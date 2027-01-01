package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountProfile
import com.example.data.local.NavLabelMode
import com.example.ui.theme.BeamTokens
import com.example.ui.theme.LocalBeamGlass
import com.example.ui.theme.beamGlassSheen
import java.text.SimpleDateFormat
import kotlinx.coroutines.delay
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

enum class BeamTab(val label: String, val glyph: BeamNavGlyph) {
    HOME("Home", BeamNavGlyph.HOME),
    LIVE_TV("Live TV", BeamNavGlyph.LIVE_TV),
    MOVIES("Movies", BeamNavGlyph.MOVIES),
    SERIES("Series", BeamNavGlyph.SERIES),
    FAVORITES("Favs", BeamNavGlyph.FAVS)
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
                    glass.rimTint.copy(alpha = 0.14f)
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
                    glyph = tab.glyph,
                    iconSelected = isSelected,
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
            glyph = BeamNavGlyph.REFRESH,
            iconSelected = false,
            label = if (isSyncing) "Syncing..." else stringResource(R.string.nav_refresh_db),
            selected = false,
            expandFraction = expandFraction,
            iconTint = if (isSyncing) glass.linkCyan else glass.textPrimary,
            testTag = "rail_refresh_db_button",
            onClick = onRefreshDb
        )

        RailItemButton(
            glyph = BeamNavGlyph.SETTINGS,
            iconSelected = isSettingsActive,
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
    glyph: BeamNavGlyph,
    iconSelected: Boolean,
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
                BeamNavIcon(
                    glyph = glyph,
                    selected = iconSelected,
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
    modifier: Modifier = Modifier,
    // Patch 20 (Rizwan, approved preview): on Movies/Series
    // this header line is Category pill + Search + Cine logo
    // + green pill ONLY (Sort/Uploaded removed, provider
    // order internally). Null on every other tab, where the
    // header is exactly as before.
    catalogControls: (@Composable RowScope.() -> Unit)? = null
) {
    val glass = LocalBeamGlass.current
    val pillShape = RoundedCornerShape(24.dp)

    // Patch 20: with Sort/Uploaded gone the line is roomy
    // again - full-size logo on phone; TV width (~928dp,
    // scaled type) keeps a slightly tighter logo. Category
    // and Search flex (category ellipsises first).
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val compactHeader = catalogControls != null && maxWidth < 950.dp
    Row(
        modifier = Modifier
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
        horizontalArrangement = if (catalogControls != null) {
            // Search sits right beside Category (Rizwan);
            // logo + green pill stay in the right cluster.
            Arrangement.spacedBy(6.dp)
        } else {
            Arrangement.Start
        }
    ) {
        // Patch 20 order: Category pill first, then Search,
        // then wordmark + expiry pill right cluster (logo
        // next to green pill). Other tabs: search left as
        // before. Flex weights absorb both rotations,
        // light/dark and TV, so nothing overlaps.
        if (catalogControls != null) {
            catalogControls()
        }

        Box(
            modifier = if (catalogControls != null) {
                Modifier.weight(1.4f)
            } else {
                Modifier.weight(1f)
            },
            contentAlignment = Alignment.CenterStart
        ) {
        Row(
            modifier = Modifier
                .testTag("header_search_pill")
                .minimumInteractiveComponentSize()
                .widthIn(max = if (catalogControls != null) 520.dp else 280.dp)
                .fillMaxWidth()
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
        }

        // Cine IPTV wordmark, right cluster with expiry pill (blue play + Cine IPTV, theme-aware:
        // the dark variant carries light text for dark themes)
        Image(
            painter = painterResource(
                id = if (glass.isDark) {
                    R.drawable.cine_wordmark_dark
                } else {
                    R.drawable.cine_wordmark_light
                }
            ),
            contentDescription = "Cine IPTV",
            contentScale = ContentScale.Fit,
            // Patch 14 size kept; Patch 16 moves it beside
            // the expiry pill with a fixed 12dp gap.
            modifier = Modifier
                .width(if (compactHeader) 118.dp else 148.dp)
                .height(40.dp)
        )

        if (catalogControls == null) {
            Spacer(modifier = Modifier.width(12.dp))
        }

        // Profile lives only in bottom nav (Patch 11) — no
        // duplicate profile/avatar in header. Expiry pill is
        // information only: no click, no navigation. It
        // always renders, so the logo/pill cluster width is
        // stable in both rotations.
        Box(
            contentAlignment = Alignment.CenterEnd
        ) {
            // Patch 13: pill must actually show. Pre-Patch-11 it
            // always rendered (formatAccountStatus falls back to
            // "Active" when the provider sends no exp_date); the
            // restored version hid it whenever expiryEpochSec was
            // 0, which is exactly Rizwan's provider state, so the
            // header right sat empty on device. Always render:
            // green configured, red at <=7 days / expired status,
            // neutral only when no account is connected.
            run {
                val secondsLeft = account.expiryEpochSec -
                    System.currentTimeMillis() / 1000L
                val expiringSoon = account.isConfigured && (
                    account.status.equals("Expired", ignoreCase = true) ||
                        (account.expiryEpochSec > 0L &&
                            secondsLeft <= 7L * 24L * 60L * 60L)
                    )
                val pillColor = when {
                    expiringSoon -> glass.liveRed
                    account.isConfigured -> glass.statusGreen
                    else -> glass.textSecondary
                }
                val pillFill = when {
                    expiringSoon -> glass.liveRed.copy(alpha = 0.16f)
                    account.isConfigured -> glass.statusGreenFill
                    else -> glass.searchFill
                }
                Row(
                    modifier = Modifier
                        .testTag("header_expiry_pill")
                        .height(30.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillFill)
                        .border(0.5.dp, pillColor, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                    )
                    Text(
                        text = formatAccountStatus(account),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary,
                        maxLines = 1
                    )
                }
            }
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
 * Beam Animated Nav (Patch 11, locked spec 2026-12-31).
 *
 * 8 items: Home, Live TV, Movies, Series, Favs, Settings,
 * Refresh (action), Profile last. Phone capsule locked
 * bottom-centre 640x72dp radius 36; TV top-centred, no
 * animations, instant lens + accent ring + dot.
 *
 * Geometry is concentric, non-negotiable: uniform 76x60dp lens
 * radius 30, inset exactly 6dp top/bottom/end on first/last
 * item, centres 78.86dp apart (44dp from ends). Narrow/cutout
 * widths scale capsule+lens+centres proportionally; touch
 * targets stay >= 48dp. Lens springs damping 0.80 stiffness
 * 280, stretch max 6%, never outward past capsule end.
 */
private data class NavEntry(
    val label: String,
    val glyph: BeamNavGlyph,
    val testTag: String
)

@Composable
fun BeamCapsuleNavBar(
    selectedTab: BeamTab,
    isSettingsActive: Boolean,
    isSyncing: Boolean,
    onSelectTab: (BeamTab) -> Unit,
    onRefreshDb: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    labelMode: NavLabelMode = NavLabelMode.SELECTED_LABEL,
    isTv: Boolean = false,
    // Caller caps this so a screen-centred capsule never
    // overlaps the camera pill (see MainActivity).
    maxCapsuleWidth: Dp = 640.dp,
    onOpenProfile: () -> Unit = {}
) {
    val glass = LocalBeamGlass.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Reduced motion: system animator duration scale 0.
    val reducedMotion = remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    val animate = !isTv && !reducedMotion

    val entries = remember {
        listOf(
            NavEntry("Home", BeamNavGlyph.HOME, "capsule_tab_home"),
            NavEntry("Live TV", BeamNavGlyph.LIVE_TV, "capsule_tab_live_tv"),
            NavEntry("Movies", BeamNavGlyph.MOVIES, "capsule_tab_movies"),
            NavEntry("Series", BeamNavGlyph.SERIES, "capsule_tab_series"),
            NavEntry("Favs", BeamNavGlyph.FAVS, "capsule_tab_favorites"),
            NavEntry("Settings", BeamNavGlyph.SETTINGS, "capsule_settings_button"),
            NavEntry("Refresh", BeamNavGlyph.REFRESH, "capsule_refresh_db_button"),
            NavEntry("Profile", BeamNavGlyph.PROFILE, "capsule_profile_button")
        )
    }
    // Destination index the lens rests on. Refresh (6) is an
    // action: lens visits for 1s then returns to previous tab.
    val destinationIndex = if (isSettingsActive) 5 else selectedTab.ordinal
    var lensIndex by remember { mutableIntStateOf(destinationIndex) }
    var refreshVisiting by remember { mutableStateOf(false) }
    var refreshSpinKey by remember { mutableIntStateOf(0) }
    var settingsSpinKey by remember { mutableIntStateOf(0) }
    var moviesSplitKey by remember { mutableIntStateOf(0) }
    var favsPopKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(destinationIndex) {
        if (!refreshVisiting) lensIndex = destinationIndex
    }
    // Refresh lens return after 1s, normal and force alike; the
    // icon keeps rotating in its slot while sync runs.
    LaunchedEffect(refreshVisiting) {
        if (refreshVisiting) {
            delay(1000)
            refreshVisiting = false
            lensIndex = destinationIndex
        }
    }

    BoxWithConstraints(modifier = modifier.testTag("beam_locked_nav")) {
        // Scale proportionally to the caller-capped width
        // (symmetric shrink on narrow/cutout screens, capsule
        // stays screen-centred); never squeeze labels.
        val capsuleWidth = minOf(640.dp, maxCapsuleWidth, maxWidth)
        val scale = (capsuleWidth / 640.dp).coerceIn(0.55f, 1f)
        val capsuleHeight = 72.dp * scale
        val lensWidth = 76.dp * scale
        val lensHeight = 60.dp * scale
        val inset = 6.dp * scale
        val centreSpacing = (capsuleWidth - 88.dp * scale) / 7f
        val firstCentre = 44.dp * scale
        val iconSize = 30.dp * scale
        val density = LocalDensity.current
        // Cap nav label font scale at 1.15x.
        val labelFontSize = (11f * minOf(density.fontScale, 1.15f) / density.fontScale * scale).sp

        // Lens X springs between centres; TV/reduced = instant.
        val targetLensX = firstCentre + centreSpacing * lensIndex.toFloat() - lensWidth / 2
        val lensX = remember { Animatable(targetLensX.value) }
        var lensPlaced by remember { mutableStateOf(false) }
        LaunchedEffect(targetLensX, animate) {
            if (!lensPlaced || !animate) {
                lensX.snapTo(targetLensX.value)
                lensPlaced = true
            } else {
                // Patch 14/17: critically damped - no overshoot,
                // and stiffer (380) so far-tab travel settles
                // fast instead of trailing a ghost second lens
                // across the capsule (Rizwan video).
                lensX.animateTo(
                    targetLensX.value,
                    spring(dampingRatio = 1f, stiffness = 380f)
                )
            }
        }
        // Patch 14: no travel stretch. Stretching the lens while
        // it springs drew a second inner edge (double bubble);
        // one clean lens, fixed 76x60, slides only.

        val capsuleShape = RoundedCornerShape(36.dp * scale)
        val lensShape = RoundedCornerShape(30.dp * scale)
        Box(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight)
                .shadow(
                    elevation = 16.dp,
                    shape = capsuleShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .clip(capsuleShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            glass.railTop.copy(alpha = 0.88f),
                            glass.railMid.copy(alpha = 0.82f),
                            glass.railBottom.copy(alpha = 0.88f)
                        )
                    ),
                    capsuleShape
                )
                .beamGlassSheen()
                .border(
                    BeamTokens.Hairline,
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.14f),
                            glass.rimTint.copy(alpha = 0.26f)
                        )
                    ),
                    capsuleShape
                )
        ) {
            // Hovering lens with the dot INSIDE it (Patch 14):
            // dot is locked to the lens centre, same offset, no
            // separate spring/position maths, so it can never
            // trail as a small bubble inside the big one.
            Box(
                modifier = Modifier
                    .offset(x = lensX.value.dp, y = inset)
                    .width(lensWidth)
                    .height(lensHeight)
                    // Patch 17: NO lens shadow. The offset shadow
                    // read as a second trailing circle behind the
                    // lens in motion (Rizwan video); the capsule
                    // shadow already grounds the bar. One lens.
                    .clip(lensShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.38f),
                                glass.accent.copy(alpha = if (glass.isDark) 0.14f else 0.10f)
                            )
                        ),
                        lensShape
                    )
                    .border(
                        width = if (isTv) 2.dp else BeamTokens.Hairline,
                        brush = Brush.verticalGradient(
                            colors = if (isTv) {
                                listOf(glass.accent, glass.accent)
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    Color.White.copy(alpha = 0.10f),
                                    glass.rimTint.copy(alpha = 0.32f)
                                )
                            }
                        ),
                        shape = lensShape
                    )
            ) {
                // Dot 5dp, soft neutral shadow, centred in lens,
                // tight under the label/icon group.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (labelMode == NavLabelMode.ICONS_ONLY) {
                                4.dp * scale
                            } else {
                                1.dp * scale
                            }
                        )
                        .size(5.dp * scale)
                        // Patch 17: no dot shadow - its offset
                        // shadow read as a duplicated dot during
                        // settle (Home, Rizwan video). One dot.
                        .clip(CircleShape)
                        .background(
                            // Live TV selected is always LIVE red,
                            // every theme; other tabs accent dot.
                            if (entries[lensIndex].glyph == BeamNavGlyph.LIVE_TV) {
                                glass.liveRed
                            } else {
                                Color(0xFF0A84FF)
                            }
                        )
                )
            }

            entries.forEachIndexed { index, entry ->
                val centreX = firstCentre + centreSpacing * index.toFloat()
                val selected = index == lensIndex
                val isDestination = index == destinationIndex
                AnimatedNavItem(
                    entry = entry,
                    selected = selected,
                    isDestination = isDestination,
                    labelMode = labelMode,
                    animate = animate,
                    iconSize = iconSize,
                    labelFontSize = labelFontSize,
                    scale = scale,
                    isSyncing = isSyncing,
                    refreshSpinKey = refreshSpinKey,
                    settingsSpinKey = settingsSpinKey,
                    moviesSplitKey = moviesSplitKey,
                    favsPopKey = favsPopKey,
                    modifier = Modifier
                        .offset(x = centreX - centreSpacing / 2, y = 0.dp)
                        .width(centreSpacing)
                        .height(capsuleHeight),
                    onClick = {
                        if (animate) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        when (index) {
                            in 0..4 -> {
                                lensIndex = index
                                if (index == 2) moviesSplitKey++
                                if (index == 4) favsPopKey++
                                onSelectTab(BeamTab.entries[index])
                            }
                            5 -> {
                                lensIndex = index
                                settingsSpinKey++
                                onOpenSettings()
                            }
                            6 -> {
                                // Normal tap refresh.
                                refreshVisiting = true
                                lensIndex = 6
                                refreshSpinKey++
                                onRefreshDb()
                            }
                            else -> {
                                lensIndex = index
                                onOpenProfile()
                            }
                        }
                    },
                    onLongClick = if (index == 6) {
                        {
                            // Force refresh: lens returns after 1s
                            // immediately, icon keeps rotating
                            // while sync runs.
                            if (animate) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            refreshVisiting = true
                            lensIndex = 6
                            refreshSpinKey++
                            onRefreshDb()
                        }
                    } else null
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnimatedNavItem(
    entry: NavEntry,
    selected: Boolean,
    isDestination: Boolean,
    labelMode: NavLabelMode,
    animate: Boolean,
    iconSize: Dp,
    labelFontSize: androidx.compose.ui.unit.TextUnit,
    scale: Float,
    isSyncing: Boolean,
    refreshSpinKey: Int,
    settingsSpinKey: Int,
    moviesSplitKey: Int,
    favsPopKey: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val glass = LocalBeamGlass.current
    // Live TV selected icon+label always LIVE red, every glass
    // theme, dark/light. Other tabs keep theme accent; inactive
    // stays monochrome.
    val contentColor = if (selected && entry.glyph == BeamNavGlyph.LIVE_TV) {
        glass.liveRed
    } else if (selected) glass.accent
    else if (glass.isDark) Color.White.copy(alpha = 0.85f)
    else Color(0xFF1A2233).copy(alpha = 0.85f)

    val showLabel = labelMode == NavLabelMode.SELECTED_LABEL && selected
    val magnifyTarget = when {
        !selected -> 1f
        labelMode == NavLabelMode.SELECTED_LABEL -> 1.06f
        else -> 1.18f
    }
    val magnify by animateFloatAsState(
        targetValue = magnifyTarget,
        animationSpec = if (animate) {
            spring(dampingRatio = 1f, stiffness = 280f)
        } else {
            tween(0)
        },
        label = "navMagnify"
    )
    val fillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        // Patch 17: deselect snaps off instantly - the old
        // icon fill fading out beside the new one was half
        // the ghost. Select still fades in softly.
        animationSpec = tween(if (animate && selected) 180 else 0),
        label = "navFill"
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (showLabel) 1f else 0f,
        // Patch 17: label waits ~140ms for the lens to arrive
        // instead of appearing at the empty destination while
        // the lens is still travelling (ghost label).
        animationSpec = if (animate && showLabel) {
            tween(200, delayMillis = 140)
        } else {
            tween(0)
        },
        label = "navLabel"
    )
    // Icons rest dead-centre in the capsule (icons-only geometry,
    // device-perfect). Only an item showing a label lifts, by half
    // the label slot, so icon + 2dp gap + label group stays
    // optically centred in the lens instead of pushed to the top.
    // Selected-label: inactive icons never move; only the
    // highlighted icon lifts for its label.
    val lift by animateFloatAsState(
        targetValue = if (showLabel) -7.5f else 0f,
        animationSpec = if (animate) {
            spring(dampingRatio = 1f, stiffness = 280f)
        } else {
            tween(0)
        },
        label = "navLift"
    )

    // Per-icon animations.
    val rotationAnim = remember { Animatable(0f) }
    val spinKey = if (entry.glyph == BeamNavGlyph.REFRESH) refreshSpinKey else settingsSpinKey
    LaunchedEffect(spinKey) {
        val key = spinKey
        if (key == 0 || !animate) return@LaunchedEffect
        val duration = if (entry.glyph == BeamNavGlyph.REFRESH) 2000 else 2400
        val start = rotationAnim.value
        rotationAnim.animateTo(
            start + 360f,
            tween(duration, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        )
    }
    // Force refresh: keep rotating clockwise until sync finishes.
    LaunchedEffect(isSyncing, entry.glyph) {
        if (entry.glyph != BeamNavGlyph.REFRESH || !animate) return@LaunchedEffect
        while (isSyncing) {
            val start = rotationAnim.value
            rotationAnim.animateTo(
                start + 360f,
                tween(2000, easing = LinearEasing)
            )
        }
    }
    val rotation = rotationAnim.value

    var moviesSplit by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moviesSplitKey) {
        if (entry.glyph != BeamNavGlyph.MOVIES || moviesSplitKey == 0) {
            return@LaunchedEffect
        }
        if (!animate) return@LaunchedEffect
        // Split -> join -> normal, 1100ms total, ends complete.
        val anim = Animatable(0f)
        launch {
            anim.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) {
                moviesSplit = value
            }
            delay(180)
            anim.animateTo(0f, tween(540, easing = FastOutSlowInEasing)) {
                moviesSplit = value
            }
            moviesSplit = 0f
        }
    }

    var favsPop by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(favsPopKey) {
        if (entry.glyph != BeamNavGlyph.FAVS || favsPopKey == 0 || !animate) {
            return@LaunchedEffect
        }
        val anim = Animatable(1f)
        anim.animateTo(1.18f, tween(140, easing = FastOutSlowInEasing)) {
            favsPop = value
        }
        anim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 320f)) {
            favsPop = value
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(36.dp * scale))
            .combinedClickable(
                // Patch 17: no tap ripple. The default ripple
                // circle at the tap point was the ghost second
                // lens trailing every nav transition.
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                contentDescription = entry.label
                this.selected = isDestination
                role = Role.Tab
            }
            .testTag(entry.testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (lift * scale).dp)
                .graphicsLayer {
                    scaleX = magnify * favsPop
                    scaleY = magnify * favsPop
                    rotationZ = if (
                        entry.glyph == BeamNavGlyph.REFRESH ||
                        entry.glyph == BeamNavGlyph.SETTINGS
                    ) rotation else 0f
                }
        ) {
            BeamNavIcon(
                glyph = entry.glyph,
                selected = selected,
                tint = contentColor,
                fillAlpha = fillAlpha,
                moviesSplit = moviesSplit,
                modifier = Modifier.size(iconSize)
            )
        }
        // Patch 14: only the selected label is composed. The
        // deselected label used to fade/slide out beside the new
        // one - the ghost half of the double bubble.
        if (showLabel) {
            Text(
                text = entry.label,
                color = contentColor,
                fontSize = labelFontSize,
                lineHeight = labelFontSize * 1.15f,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.Center)
                    // Label centre 23.5dp below icon centre:
                    // 15 (half icon) + 2 gap + 6.5 (half label).
                    // Slides up in as lens arrives, down out on
                    // deselect; resting baseline never jumps.
                    .offset(y = ((lift + 23.5f) * scale).dp)
                    .alpha(labelAlpha)
                    .clearAndSetSemantics {}
            )
        }
    }
}
