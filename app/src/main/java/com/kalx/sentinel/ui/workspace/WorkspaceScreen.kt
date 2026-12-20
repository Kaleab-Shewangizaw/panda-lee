package com.kalx.sentinel.ui.workspace

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.activity.ActivityPage
import com.kalx.sentinel.ui.applications.ApplicationsPage
import com.kalx.sentinel.ui.components.ConsumeLeftoverScroll
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.home.HomePage
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.Overlay
import com.kalx.sentinel.ui.navigation.WorkspacePage
import com.kalx.sentinel.ui.planner.PlannerPage
import com.kalx.sentinel.ui.screentime.ScreenTimePage
import com.kalx.sentinel.ui.theme.SentinelTheme

private val WorkspacePage.icon: ImageVector
    get() = when (this) {
        WorkspacePage.HOME -> Icons.Home
        WorkspacePage.APPS -> Icons.Apps
        WorkspacePage.SCREEN_TIME -> Icons.Hourglass
        WorkspacePage.ACTIVITY -> Icons.Activity
        WorkspacePage.PLANNER -> Icons.ListCheck
    }

/**
 * The workspace: a sidebar, five pages stacked vertically, and a page
 * indicator with up/down controls.
 *
 *   ┌──────────┬───────────────────────────────────┬──┐
 *   │ Search   │                                   │ ⌃│
 *   │ Home     │   current page                    │ •│
 *   │ Apps     │   (swipe up / down between pages) │ •│
 *   │ …        │                                   │ ⌄│
 *   │ Tools    │                                   │  │
 *   └──────────┴───────────────────────────────────┴──┘
 *
 * Swiping on a list scrolls the list only; it never changes the page (see
 * [ConsumeLeftoverScroll]). Narrow windows collapse the sidebar to icons.
 */
@Composable
fun WorkspaceScreen(navigator: LauncherViewModel, systemActions: SystemActions, modifier: Modifier = Modifier) {
    val pages = WorkspacePage.entries
    val pager = rememberPagerState(initialPage = navigator.page.ordinal) { pages.size }
    val reduce = SentinelTheme.reduceMotion

    // Navigator → pager (sidebar, HOME button, palette, notifications).
    LaunchedEffect(navigator.page) {
        val target = navigator.page.ordinal
        if (pager.currentPage != target || pager.currentPageOffsetFraction != 0f) {
            if (reduce) pager.scrollToPage(target) else pager.animateScrollToPage(target, animationSpec = tween(320))
        }
    }
    // Pager → navigator (user swipes), with a light haptic tick on each new page.
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(pager) {
        var last = pager.settledPage
        snapshotFlow { pager.settledPage }.collect { settled ->
            if (settled != last) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
            last = settled
            navigator.onPageSettled(settled)
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        Row(Modifier.fillMaxSize()) {
            Sidebar(navigator, compact, Modifier.fillMaxHeight())
            VerticalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                // Arranging priority apps uses drag gestures; don't compete with them.
                userScrollEnabled = !navigator.editMode,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = tween(if (reduce) 0 else 280)),
                key = { pages[it].name },
            ) { index ->
                Box(
                    Modifier
                        .fillMaxSize()
                        // Depth while swiping: the leaving page recedes and fades, the arriving one settles in.
                        .graphicsLayer {
                            if (!reduce) {
                                val offset = ((pager.currentPage - index) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                                val d = kotlin.math.abs(offset)
                                alpha = 1f - 0.45f * d
                                scaleX = 1f - 0.05f * d
                                scaleY = 1f - 0.05f * d
                                translationY = offset * size.height * 0.12f
                            }
                        }
                        .nestedScroll(ConsumeLeftoverScroll)
                        .padding(start = Space.lg, end = Space.sm, top = Space.md, bottom = Space.md),
                ) {
                    when (pages[index]) {
                        WorkspacePage.HOME -> HomePage(navigator, systemActions)
                        WorkspacePage.APPS -> ApplicationsPage(navigator, systemActions)
                        WorkspacePage.SCREEN_TIME -> ScreenTimePage(navigator, systemActions)
                        WorkspacePage.ACTIVITY -> ActivityPage(navigator, systemActions)
                        WorkspacePage.PLANNER -> PlannerPage()
                    }
                }
            }
            PageIndicator(
                current = pager.currentPage,
                count = pages.size,
                onGo = { navigator.goTo(pages[it]) },
                modifier = Modifier.fillMaxHeight().width(40.dp),
            )
        }
    }
}

@Composable
private fun Sidebar(navigator: LauncherViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val c = SentinelTheme.colors
    val width: Dp = if (compact) 64.dp else 168.dp
    Row(modifier) {
        Column(
            Modifier
                .width(width)
                .fillMaxHeight()
                .padding(horizontal = Space.sm, vertical = Space.md),
        ) {
            SidebarItem("Search", Icons.Search, selected = false, compact = compact, role = Role.Button, trailing = "⌃K") { navigator.openPalette() }
            VoiceItem(compact) { navigator.openVoice() }
            Spacer(Modifier.height(Space.sm))
            // One highlight slides between the pages instead of jumping.
            val showSelection = navigator.overlay == Overlay.NONE
            val reduce = SentinelTheme.reduceMotion
            val selY by animateDpAsState(
                (navigator.page.ordinal * 40).dp,
                if (reduce) snap() else androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "sidebarSelection",
            )
            Box {
                if (showSelection) {
                    Box(
                        Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(0, selY.roundToPx()) }
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(ControlShape)
                            .background(c.surfaceRaised),
                    ) {
                        Box(Modifier.align(Alignment.CenterStart).width(3.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
                    }
                }
                Column {
                    WorkspacePage.entries.forEach { p ->
                        SidebarItem(
                            p.title, p.icon, selected = showSelection && navigator.page == p, compact = compact, highlight = false,
                        ) { navigator.goTo(p) }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            SidebarItem("Tools", Icons.Terminal, selected = navigator.overlay == Overlay.TOOLBOX, compact = compact, role = Role.Button) { navigator.openToolbox() }
            SidebarItem("Settings", Icons.Settings, selected = navigator.overlay == Overlay.SETTINGS, compact = compact, role = Role.Button) { navigator.openSettings() }
        }
        Box(Modifier.fillMaxHeight().width(1.dp).background(c.border))
    }
}

@Composable
private fun SidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    compact: Boolean,
    role: Role = Role.Tab,
    trailing: String? = null,
    highlight: Boolean = true,
    onClick: () -> Unit,
) {
    val c = SentinelTheme.colors
    val tint by androidx.compose.animation.animateColorAsState(if (selected) c.accent else c.textSecondary, tween(220), label = "sidebarTint")
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(ControlShape)
            .background(if (selected && highlight) c.surfaceRaised else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(selected, role = role, onClick = onClick)
            .then(if (compact) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = if (compact) 0.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
    ) {
        Icon(icon, null, tint, size = 18.dp)
        if (!compact) {
            Spacer(Modifier.width(10.dp))
            SText(label, style = SentinelTheme.type.body, color = if (selected) c.textPrimary else c.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
            if (trailing != null) SText(trailing, style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1)
        }
    }
}

/** "Voice": opens the orb. Its mic glows gently so it's easy to find. */
@Composable
private fun VoiceItem(compact: Boolean, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    val reduce = SentinelTheme.reduceMotion
    val glow by androidx.compose.animation.core.rememberInfiniteTransition(label = "voiceGlow").animateFloat(
        0.25f, 0.7f,
        androidx.compose.animation.core.infiniteRepeatable(tween(1600), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "glow",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(ControlShape)
            .clickable(role = Role.Button, onClickLabel = "Voice commands", onClick = onClick)
            .then(if (compact) Modifier.semantics { contentDescription = "Voice" } else Modifier)
            .padding(horizontal = if (compact) 0.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(26.dp).background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(c.accent.copy(alpha = if (reduce) 0.35f else glow * 0.6f), androidx.compose.ui.graphics.Color.Transparent),
                    ),
                    CircleShape,
                ),
            )
            Icon(Icons.Mic, null, c.accent, size = 18.dp)
        }
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            SText("Voice", style = SentinelTheme.type.body, color = c.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
        }
    }
}

/** Dots for the five pages, with explicit up / down buttons. */
@Composable
private fun PageIndicator(current: Int, count: Int, onGo: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = SentinelTheme.colors
    val reduce = SentinelTheme.reduceMotion
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        ArrowButton(Icons.ChevronUp, "Previous page", enabled = current > 0) { onGo(current - 1) }
        Spacer(Modifier.height(Space.sm))
        Column(
            Modifier.semantics(mergeDescendants = true) { stateDescription = "Page ${current + 1} of $count" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            repeat(count) { i ->
                val selected = i == current
                val h by animateDpAsState(if (selected) 18.dp else 6.dp, if (reduce) snap() else tween(200), label = "dot")
                Box(
                    Modifier
                        .size(width = 24.dp, height = h + 10.dp)
                        .clickable(onClickLabel = "Go to page ${i + 1}") { onGo(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(width = 6.dp, height = h).clip(RoundedCornerShape(3.dp))
                            .background(if (selected) c.accent else c.borderStrong),
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.sm))
        ArrowButton(Icons.ChevronDown, "Next page", enabled = current < count - 1) { onGo(current + 1) }
    }
}

@Composable
private fun ArrowButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, if (enabled) c.textSecondary else c.border, size = 18.dp) }
}
