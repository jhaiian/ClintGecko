package com.jhaiian.clint.settings

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.jhaiian.clint.browser.webview.ClintGecko
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.pm.PackageInfoCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.crash.CrashHandler
import com.jhaiian.clint.crash.CrashReportItem
import com.jhaiian.clint.crash.CrashReportScreen
import com.jhaiian.clint.crash.CrashUiState
import com.jhaiian.clint.crash.MAX_CRASH_CLIP_CHARS
import com.jhaiian.clint.settings.about.AboutScreen
import com.jhaiian.clint.settings.misc.MiscScreen
import com.jhaiian.clint.settings.misc.MiscUiState
import com.jhaiian.clint.setup.SetupActivity
import com.jhaiian.clint.ui.DocumentViewer
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.launch
import android.content.pm.PackageManager
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.jhaiian.clint.util.copyToClipboard

private fun defaultBrowserSummaryText(context: Context): String {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://"))
    val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return resolveInfo?.loadLabel(context.packageManager)?.toString() ?: context.getString(R.string.default_browser_none)
}

@Composable
fun MiscPane(activity: SettingsActivity) {
    val uiState = remember {
        MiscUiState(
            initialDefaultBrowserSummary = defaultBrowserSummaryText(activity)
        )
    }

    val browserRoleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        uiState.defaultBrowserSummary = defaultBrowserSummaryText(activity)
    }

    OnResume {
        uiState.defaultBrowserSummary = defaultBrowserSummaryText(activity)
    }

    fun openDefaultBrowserPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = activity.getSystemService(RoleManager::class.java)
                if (!roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                    browserRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                    return
                }
            } catch (_: Exception) {}
        }
        activity.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    fun rerunSetup() {
        activity.applyPendingChanges()
        PreferenceManager.getDefaultSharedPreferences(activity).edit().remove("setup_complete").apply()
        val intent = Intent(activity, SetupActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    MiscScreen(
        state = uiState,
        onDefaultBrowserClick = { openDefaultBrowserPicker() },
        onRerunSetupClick = { uiState.rerunSetupConfirmDialogOpen = true },
        onRerunSetupConfirm = {
            uiState.rerunSetupConfirmDialogOpen = false
            rerunSetup()
        }
    )
}

private const val CRASH_FILENAME_DATE_FORMAT = "yyyyMMdd_HHmmss"
private const val CRASH_DISPLAY_DATE_FORMAT = "MMM d, yyyy  HH:mm:ss"

private fun readCrashReportsFromDisk(context: Context): List<CrashReportItem> {
    val appContext = context.applicationContext
    val fileDateFmt = SimpleDateFormat(CRASH_FILENAME_DATE_FORMAT, Locale.US)
    val displayFmt = SimpleDateFormat(CRASH_DISPLAY_DATE_FORMAT, Locale.US)
    CrashHandler.deleteOldReports(appContext)
    return CrashHandler.getCrashFiles(appContext).map { file ->
        val nameWithoutExt = file.nameWithoutExtension.removePrefix("crash_")
        val date = runCatching { fileDateFmt.parse(nameWithoutExt) }.getOrNull()
        val title = date?.let { displayFmt.format(it) } ?: file.name
        CrashReportItem(file, title, file.readText())
    }
}

private fun buildCrashReportTemplate(context: Context): String {
    val deviceInfo = CrashHandler.buildDeviceInfo(context)
    return buildString {
        appendLine("**Device Information**")
        deviceInfo.lines().filter { it.isNotBlank() }.forEach { appendLine("- $it") }
        appendLine()
        appendLine("**Steps to Reproduce**")
        appendLine("1. ")
        appendLine("2. ")
        appendLine("3. ")
        appendLine()
        appendLine("**Expected Behavior**")
        appendLine("")
        appendLine()
        appendLine("**Actual Behavior**")
        appendLine("")
        appendLine()
        appendLine("**Crash Report** _(paste from Debug screen above)_")
        appendLine("```")
        appendLine("(paste here)")
        appendLine("```")
    }
}

@Composable
fun DebugPane(activity: SettingsActivity) {
    val uiState = remember { CrashUiState() }
    val scope = rememberCoroutineScope()

    fun copyCrashReport(content: String) {
        val truncated = content.length > MAX_CRASH_CLIP_CHARS
        val clipped = if (truncated) content.take(MAX_CRASH_CLIP_CHARS) + "\n${activity.getString(R.string.crash_log_truncated)}" else content
        activity.copyToClipboard("Clint Crash Report", clipped, activity.getString(if (truncated) R.string.crash_copied_truncated else R.string.crash_copied))
    }

    LaunchedEffect(Unit) {
        uiState.reportTemplate = buildCrashReportTemplate(activity)
        uiState.isLoading = true
        val items = withContext(Dispatchers.IO) { readCrashReportsFromDisk(activity) }
        uiState.reports.clear()
        uiState.reports.addAll(items)
        uiState.isLoading = false
    }

    CrashReportScreen(
        state = uiState,
        onOpenReport = { uiState.detailReport = it },
        onCopyReport = { copyCrashReport(it.content) },
        onDeleteReport = { item ->
            uiState.detailReport = null
            scope.launch {
                withContext(Dispatchers.IO) { CrashHandler.deleteReportFiles(item.file) }
                uiState.reports.remove(item)
            }
        },
        onClearAllClick = { uiState.clearAllConfirmOpen = true },
        onClearAllConfirm = {
            uiState.clearAllConfirmOpen = false
            scope.launch {
                withContext(Dispatchers.IO) { CrashHandler.clearAllReports(activity.applicationContext) }
                uiState.reports.clear()
            }
        },
        onCopyTemplate = {
            activity.copyToClipboard("Bug Report Template", uiState.reportTemplate, activity.getString(R.string.crash_template_copied))
        },
        onOpenGithub = {
            ignoreErrors { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jhaiian/ClintGecko/issues/new"))) }
        }
    )
}

@Composable
fun AboutPane(activity: SettingsActivity) {
    val versionInfo = remember { aboutVersionInfoText(activity) }
    val webViewInfo = remember { aboutWebViewInfoText(activity) }
    AboutScreen(
        versionInfo = versionInfo,
        webViewInfo = webViewInfo,
        onLinkClick = { url -> aboutOpenLink(activity, url) },
        onPrivacyPolicyClick = {
            DocumentViewer.show(activity, activity.getString(R.string.document_viewer_privacy_policy_title), DocumentViewer.PRIVACY_POLICY_URL)
        },
        onTermsClick = {
            DocumentViewer.show(activity, activity.getString(R.string.document_viewer_terms_title), DocumentViewer.TERMS_URL)
        },
        onAttributionClick = {
            DocumentViewer.show(activity, activity.getString(R.string.document_viewer_attribution_title), DocumentViewer.ATTRIBUTION_URL)
        }
    )
}

private fun aboutVersionInfoText(context: Context): String {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    return context.getString(R.string.about_version_info, packageInfo.versionName, versionCode, arch)
}

private fun aboutWebViewInfoText(context: Context): String =
    context.getString(R.string.about_webview_info, "GeckoView", "org.mozilla.geckoview", ClintGecko.geckoVersion)

private fun aboutOpenLink(context: Context, url: String) {
    val intent = if (url.startsWith("mailto:")) {
        Intent(Intent.ACTION_SENDTO, Uri.parse(url)).apply { putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name)) }
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }
    ignoreErrors { context.startActivity(intent) }
}
