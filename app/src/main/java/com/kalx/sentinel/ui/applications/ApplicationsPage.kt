package com.kalx.sentinel.ui.applications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.LauncherSettings
import com.kalx.sentinel.domain.usage.formatDuration
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.components.AppIcon
import com.kalx.sentinel.ui.components.AppTile
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.DialogCard
import com.kalx.sentinel.ui.components.Divider
import com.kalx.sentinel.ui.components.EmptyState
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.InfoLine
import com.kalx.sentinel.ui.components.PageHeader
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.components.toast
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.screentime.LimitDialog
import com.kalx.sentinel.ui.screentime.UsageViewModel
import com.kalx.sentinel.ui.screentime.limitLabel
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.flow.drop

/**
 * Page 2: every launchable app, with search, categories, pinning to Home,
 * and per-app daily limits (long-press or the app sheet).
 */
@Composable
fun ApplicationsPage(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { LibraryViewModel(it.apps, it.settings) }
    val usageVm = containerViewModel { UsageViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val usage by usageVm.state.collectAsStateWithLifecycle()
    val actions = rememberAppActions()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()
    var sheetFor by remember { mutableStateOf<AppEntry?>(null) }
    var limitFor by remember { mutableStateOf<AppEntry?>(null) }

    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    LaunchedEffect(Unit) {
        snapshotFlow { vm.query.text.toString() to vm.filter }.drop(1).collect { gridState.scrollToItem(0) }
    }

    val onFull = { context.toast("Home holds ${LauncherSettings.MAX_PRIORITY} apps. Unpin one first.") }
    val launch: (AppEntry, android.graphics.Rect?) -> Unit = { e, b ->
        keyboard?.hide()
        actions.launch(e, b)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 560.dp
        Column(Modifier.fillMaxSize()) {
            PageHeader(
                "Applications",
                if (state.loading) "Indexing…" else "${state.total} apps · hold an app for options",
            ) {
                if (wide) SearchField(vm, Modifier.width(260.dp), onGo = { state.topResult?.let { launch(it, null) } })
            }
            Spacer(Modifier.height(Space.md))
            if (!wide) {
                SearchField(vm, Modifier.fillMaxWidth(), onGo = { state.topResult?.let { launch(it, null) } })
                Spacer(Modifier.height(Space.sm))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    items(state.filters, key = { it.first.label }) { (f, n) -> FilterItem(f.label, n, vm.filter == f) { vm.filter = f } }
                }
                Spacer(Modifier.height(Space.sm))
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide) {
                    LazyColumn(Modifier.width(176.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(state.filters, key = { it.first.label }) { (f, n) ->
                            FilterItem(f.label, n, vm.filter == f, Modifier.fillMaxWidth()) { vm.filter = f }
                        }
                    }
                    Spacer(Modifier.width(Space.lg))
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        !state.loading && state.apps.isEmpty() -> EmptyResult(vm, actions, Modifier.fillMaxSize())
                        else -> LazyVerticalGrid(
                            columns = GridCells.Adaptive(84.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = Space.lg),
                        ) {
                            items(state.apps, key = { it.key.flatten() }) { entry ->
                                val pinned = entry.key.flatten() in state.pinned
                                AppTile(
                                    entry = entry,
                                    iconSize = 44.dp,
                                    onClick = { b -> launch(entry, b) },
                                    onLongClick = { sheetFor = entry },
                                    onClickLabel = "Open",
                                    modifier = Modifier.padding(vertical = Space.sm),
                                    badge = { m -> if (pinned) PinnedDot(m) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    sheetFor?.let { entry ->
        val pinned = entry.key.flatten() in state.pinned
        AppSheet(
            entry = entry,
            pinned = pinned,
            limitMinutes = state.limits[entry.packageName] ?: 0,
            usedMs = if (usage.hasAccess) usage.usage(entry.packageName)?.usedMs ?: 0L else null,
            onDismiss = { sheetFor = null },
            onOpen = { sheetFor = null; launch(entry, null) },
            onTogglePinned = { vm.togglePinned(entry, onFull) },
            onLimit = { sheetFor = null; limitFor = entry },
            onInfo = { sheetFor = null; actions.openInfo(entry) },
            onUninstall = { sheetFor = null; actions.uninstall(entry) },
        )
    }
    limitFor?.let { entry ->
        LaunchedEffect(entry) { usageVm.refresh() }
        LimitDialog(
            appLabel = entry.label,
            currentMinutes = state.limits[entry.packageName] ?: 0,
            usedMs = if (usage.hasAccess) usage.usage(entry.packageName)?.usedMs ?: 0L else null,
            hasAccess = navigator.permissions.usageAccess,
            onSelect = { minutes ->
                usageVm.setLimit(entry.packageName, minutes)
                limitFor = null
                if (minutes > 0) navigator.askNotifications(NotificationReason.LIMITS)
            },
            onDismiss = { limitFor = null },
            onGrantAccess = systemActions::openUsageAccess,
        )
    }
}

@Composable
private fun PinnedDot(modifier: Modifier) {
    val c = SentinelTheme.colors
    Box(
        modifier.offset(x = 4.dp, y = (-2).dp).size(10.dp).clip(CircleShape).background(c.accent)
            .border(2.dp, c.background, CircleShape)
            .semantics { contentDescription = "Pinned to Home" },
    )
}

@Composable
private fun FilterItem(label: String, count: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    Row(
        modifier
            .heightIn(min = 36.dp)
            .clip(ControlShape)
            .background(if (selected) c.surfaceRaised else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SText(label, style = SentinelTheme.type.body, color = if (selected) c.textPrimary else c.textSecondary, maxLines = 1,
            modifier = Modifier.weight(1f, fill = false).widthIn(max = 140.dp))
        Spacer(Modifier.width(Space.sm))
        SText(count.toString(), style = SentinelTheme.type.caption, color = if (selected) c.accent else c.textMuted, maxLines = 1)
    }
}

@Composable
private fun SearchField(vm: LibraryViewModel, modifier: Modifier, onGo: () -> Unit) {
    val c = SentinelTheme.colors
    BasicTextField(
        state = vm.query,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = SentinelTheme.type.body.copy(color = c.textPrimary),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
        onKeyboardAction = { onGo() },
        modifier = modifier,
        decorator = { inner ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(ControlShape).background(c.surface).border(1.dp, c.border, ControlShape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Search, null, c.textMuted, size = 16.dp)
                Spacer(Modifier.width(Space.sm))
                Box(Modifier.weight(1f)) {
                    if (vm.query.text.isEmpty()) SText("Search apps", style = SentinelTheme.type.body, color = c.textMuted, maxLines = 1)
                    inner()
                }
                if (vm.query.text.isNotEmpty()) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Clear search") { vm.query.clearText() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Close, "Clear search", c.textMuted, size = 14.dp) }
                }
            }
        },
    )
}

@Composable
private fun EmptyResult(vm: LibraryViewModel, actions: AppActions, modifier: Modifier) {
    val q = vm.query.text.toString()
    EmptyState(
        if (q.isBlank()) "No apps here" else "No apps match \"$q\"",
        if (vm.filter == AppFilter.Pinned && q.isBlank()) "Hold an app and choose Pin to add it to Home." else null,
        modifier,
    ) {
        if (q.isNotBlank()) PillButton("Search the store", { actions.searchStore(q) }, icon = Icons.Search)
    }
}

/** Options for one app. The package name is never the label; it isn't shown at all. */
@Composable
private fun AppSheet(
    entry: AppEntry,
    pinned: Boolean,
    limitMinutes: Int,
    usedMs: Long?,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onTogglePinned: () -> Unit,
    onLimit: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val c = SentinelTheme.colors
    BackHandler(onBack = onDismiss)
    DialogCard(onDismiss, Modifier.width(380.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(entry, 44.dp)
                Spacer(Modifier.width(Space.md))
                Column(Modifier.weight(1f)) {
                    SText(entry.label, style = SentinelTheme.type.title, maxLines = 1)
                    SText(
                        listOfNotNull(
                            entry.category.label.takeIf { entry.category != com.kalx.sentinel.domain.model.AppCategory.OTHER },
                            if (entry.isWorkProfile) "Work profile" else null,
                            if (entry.isSystemApp) "System app" else null,
                        ).joinToString(" · ").ifEmpty { "App" },
                        style = SentinelTheme.type.caption, color = c.textMuted, maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(Space.md))
            Divider()
            Spacer(Modifier.height(Space.xs))
            InfoLine("Used today", usedMs?.let { if (it == 0L) "Not used" else formatDuration(it) } ?: "Needs Usage access")
            Row(
                Modifier.fillMaxWidth().clip(ControlShape).clickable(role = Role.Button, onClickLabel = "Change daily limit", onClick = onLimit),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoLine("Daily limit", limitLabel(limitMinutes), Modifier.weight(1f), valueColor = if (limitMinutes > 0) c.accent else c.textPrimary)
                Spacer(Modifier.width(Space.xs))
                Icon(Icons.ArrowRight, null, c.textMuted, size = 14.dp)
            }
            Spacer(Modifier.height(Space.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                PillButton("Open", onOpen, Modifier.weight(1f), icon = Icons.Open, style = ButtonStyle.ACCENT)
                PillButton(if (pinned) "Unpin" else "Pin to Home", onTogglePinned, Modifier.weight(1f), icon = Icons.Pin)
            }
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                PillButton("App info", onInfo, Modifier.weight(1f), icon = Icons.Info, style = ButtonStyle.QUIET)
                if (!entry.isSystemApp) PillButton("Uninstall", onUninstall, Modifier.weight(1f), icon = Icons.Trash, style = ButtonStyle.DANGER)
            }
        }
    }
}
