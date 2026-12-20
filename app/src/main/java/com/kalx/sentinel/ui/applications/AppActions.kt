package com.kalx.sentinel.ui.applications

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import com.kalx.sentinel.data.apps.AppRepository
import com.kalx.sentinel.di.LocalAppContainer
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.ui.components.toast

/** UI-side app actions (need the Activity context / window view for animations). */
class AppActions(
    private val context: Context,
    private val view: View,
    private val repository: AppRepository,
) {
    fun launch(entry: AppEntry, bounds: android.graphics.Rect?) {
        // The app window grows out of the tapped icon.
        val options = bounds?.let {
            ActivityOptions.makeClipRevealAnimation(view, it.left, it.top, it.width(), it.height()).toBundle()
        }
        if (!repository.launch(entry.key, bounds, options)) context.toast("Couldn't open ${entry.label}")
    }

    fun openInfo(entry: AppEntry) {
        if (!repository.openAppDetails(entry.key, null)) context.toast("App info unavailable")
    }

    /** Opens the system uninstall confirmation; the user always confirms. */
    fun uninstall(entry: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", entry.packageName, null))
        repository.userHandle(entry.key)?.let { intent.putExtra(Intent.EXTRA_USER, it) }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            context.toast("Uninstall unavailable")
        }
    }

    fun searchStore(query: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, ("market://search?q=" + Uri.encode(query)).toUri()))
        } catch (e: Exception) {
            context.toast("No app store available")
        }
    }
}

@Composable
fun rememberAppActions(): AppActions {
    val context = LocalContext.current
    val view = LocalView.current
    val repository = LocalAppContainer.current.apps
    return remember(context, view, repository) { AppActions(context, view, repository) }
}
