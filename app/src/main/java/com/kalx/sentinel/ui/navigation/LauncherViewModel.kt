package com.kalx.sentinel.ui.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** The five workspace pages, in vertical order. */
enum class WorkspacePage(val title: String) {
    HOME("Home"),
    APPS("Apps"),
    SCREEN_TIME("Screen time"),
    ACTIVITY("Activity"),
    PLANNER("Planner"),
}

/** Layers that open over the workspace. */
enum class Overlay { NONE, TOOLBOX, SETTINGS }

/** Tools in the Toolbox layer. */
enum class ToolboxTool { CALCULATOR, SCRATCHPAD, DEVELOPER, TIME, CODEC, MONITOR }

/** Why SENTINEL is about to ask for the notification permission (shown before the system prompt). */
enum class NotificationReason(val title: String, val message: String) {
    TIMER(
        "Get notified when a session ends?",
        "SENTINEL can post a notification when your focus timer finishes, even while you're in another app.",
    ),
    LIMITS(
        "Get notified about screen time?",
        "SENTINEL can post a notification when an app reaches its daily limit or you reach your daily goal.",
    ),
}

/** Special permissions as last read from the system (refreshed whenever SENTINEL resumes). */
@Immutable
data class PermissionState(
    val notifications: Boolean = true,
    val usageAccess: Boolean = false,
    val exactAlarms: Boolean = true,
    val microphone: Boolean = false,
)

/**
 * Launcher navigation. Five workspace pages, moved between by vertical swipes
 * or the sidebar; Tools and Settings open over them; the command palette
 * floats above everything.
 *
 * Launcher rules this enforces:
 *  - HOME always returns to a clean Home page (onNewIntent),
 *  - Back closes the top layer, then returns to the Home page, then does nothing,
 *  - the palette closes when the user leaves for an app.
 */
class LauncherViewModel : ViewModel() {

    var page by mutableStateOf(WorkspacePage.HOME)
        private set

    var overlay by mutableStateOf(Overlay.NONE)
        private set

    var toolboxTool by mutableStateOf(ToolboxTool.CALCULATOR)
        private set

    /** Priority-app arrangement mode on the Home page. */
    var editMode by mutableStateOf(false)
        private set

    var paletteOpen by mutableStateOf(false)
        private set

    /** The voice command layer (glowing orb). */
    var voiceOpen by mutableStateOf(false)
        private set

    /** Text to pre-fill when the palette opens (e.g. a key typed on a hardware keyboard). */
    var paletteSeed by mutableStateOf("")
        private set

    var isDefaultHome by mutableStateOf(true)
        private set

    var permissions by mutableStateOf(PermissionState())
        private set

    /** Non-null while the "why notifications" explanation is showing. */
    var notificationPrompt by mutableStateOf<NotificationReason?>(null)
        private set
    private var notificationsAsked = false

    fun goTo(target: WorkspacePage) {
        paletteOpen = false
        voiceOpen = false
        overlay = Overlay.NONE
        if (target != WorkspacePage.HOME) editMode = false
        page = target
    }

    /** The pager settled on a page after a swipe. */
    fun onPageSettled(index: Int) {
        val target = WorkspacePage.entries.getOrNull(index) ?: return
        if (target != WorkspacePage.HOME) editMode = false
        page = target
    }

    fun openToolbox(tool: ToolboxTool? = null) {
        paletteOpen = false
        editMode = false
        if (tool != null) toolboxTool = tool
        overlay = Overlay.TOOLBOX
    }

    fun selectTool(tool: ToolboxTool) {
        toolboxTool = tool
    }

    fun openSettings() {
        paletteOpen = false
        editMode = false
        overlay = Overlay.SETTINGS
    }

    fun openPalette(seed: String = "") {
        paletteSeed = seed
        paletteOpen = true
    }

    fun closePalette() {
        paletteOpen = false
    }

    fun openVoice() {
        paletteOpen = false
        editMode = false
        voiceOpen = true
    }

    fun closeVoice() {
        voiceOpen = false
    }

    fun closeOverlay() {
        overlay = Overlay.NONE
    }

    fun changeEditMode(enabled: Boolean) {
        if (enabled) {
            overlay = Overlay.NONE
            paletteOpen = false
            page = WorkspacePage.HOME
        }
        editMode = enabled
    }

    /** Shows the explanation once per session if notifications are off; the caller's action proceeds regardless. */
    fun askNotifications(reason: NotificationReason) {
        if (!permissions.notifications && !notificationsAsked) {
            notificationsAsked = true
            notificationPrompt = reason
        }
    }

    fun dismissNotificationPrompt() {
        notificationPrompt = null
    }

    fun back() {
        when {
            paletteOpen -> paletteOpen = false
            voiceOpen -> voiceOpen = false
            notificationPrompt != null -> notificationPrompt = null
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            editMode -> editMode = false
            page != WorkspacePage.HOME -> page = WorkspacePage.HOME
        }
    }

    fun onHomePressed() {
        paletteOpen = false
        voiceOpen = false
        notificationPrompt = null
        overlay = Overlay.NONE
        editMode = false
        page = WorkspacePage.HOME
    }

    fun onLauncherStopped() {
        paletteOpen = false
        voiceOpen = false
    }

    fun updateDefaultHome(isDefault: Boolean) {
        isDefaultHome = isDefault
    }

    fun updatePermissions(state: PermissionState) {
        permissions = state
    }
}
