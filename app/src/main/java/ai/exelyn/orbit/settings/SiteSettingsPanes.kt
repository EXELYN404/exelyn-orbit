package ai.exelyn.orbit.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.settings.accessibility.AccessibilityPrefs
import ai.exelyn.orbit.settings.accessibility.AccessibilityScreen
import ai.exelyn.orbit.settings.accessibility.AccessibilityUiState
import ai.exelyn.orbit.settings.datasaver.DataSaverScreen
import ai.exelyn.orbit.settings.datasaver.DataSaverUiState
import ai.exelyn.orbit.settings.desktopmode.DesktopModeActivity
import ai.exelyn.orbit.settings.webtheme.WebThemeActivity
import ai.exelyn.orbit.settings.quiverguardexception.QuiverGuardExceptionActivity
import ai.exelyn.orbit.settings.datasaver.DataSaverExceptionActivity
import ai.exelyn.orbit.settings.site.SiteSettingsScreen
import ai.exelyn.orbit.settings.site.SiteSettingsUiState
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionActivity
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionDatabase
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionManager
import ai.exelyn.orbit.settings.accessibility.WebsiteColorFilterDialog

@Composable
fun SiteSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }

    fun behaviorFor(type: String): String = SitePermissionManager.defaultBehavior(activity, type)

    fun desktopModeSaveState(): String =
        prefs.getString(DesktopModeActivity.PREF_DESKTOP_MODE_SAVE_STATE, DesktopModeActivity.VALUE_SAVE_STATE) ?: DesktopModeActivity.VALUE_SAVE_STATE

    fun webThemeSaveState(): String =
        prefs.getString(WebThemeActivity.PREF_WEB_THEME_SAVE_STATE, WebThemeActivity.VALUE_DO_NOT_SAVE) ?: WebThemeActivity.VALUE_DO_NOT_SAVE

    val uiState = remember {
        SiteSettingsUiState(
            initialCameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA),
            initialMicBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC),
            initialLocationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION),
            initialNotificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION),
            initialClipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD),
            initialDesktopModeSaveState = desktopModeSaveState(),
            initialWebThemeSaveState = webThemeSaveState(),
            initialOpenInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
        )
    }

    fun openPermission(type: String) {
        activity.startActivity(Intent(activity, SitePermissionActivity::class.java).putExtra(SitePermissionActivity.EXTRA_TYPE, type))
    }

    OnResume {
        uiState.cameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA)
        uiState.micBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC)
        uiState.locationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION)
        uiState.notificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION)
        uiState.clipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD)
        uiState.desktopModeSaveState = desktopModeSaveState()
        uiState.webThemeSaveState = webThemeSaveState()
        uiState.openInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
    }

    SiteSettingsScreen(
        state = uiState,
        onCameraClick = { openPermission(SitePermissionDatabase.TYPE_CAMERA) },
        onMicClick = { openPermission(SitePermissionDatabase.TYPE_MIC) },
        onLocationClick = { openPermission(SitePermissionDatabase.TYPE_LOCATION) },
        onNotificationsClick = { openPermission(SitePermissionDatabase.TYPE_NOTIFICATION) },
        onClipboardClick = { openPermission(SitePermissionDatabase.TYPE_CLIPBOARD) },
        onOpenInAppClick = { openPermission(SitePermissionDatabase.TYPE_OPEN_IN_APP) },
        onDesktopModeClick = { activity.startActivity(Intent(activity, DesktopModeActivity::class.java)) },
        onWebThemeClick = { activity.startActivity(Intent(activity, WebThemeActivity::class.java)) },
        onDataSaverClick = { activity.startActivity(Intent(activity, DataSaverExceptionActivity::class.java)) },
        onQuiverGuardClick = { activity.startActivity(Intent(activity, QuiverGuardExceptionActivity::class.java)) }
    )
}

@Composable
fun DataSaverPane(activity: SettingsActivity) {
    val uiState = remember { DataSaverUiState(PreferenceManager.getDefaultSharedPreferences(activity)) }
    DataSaverScreen(state = uiState, onToggle = uiState::toggle)
}

@Composable
fun AccessibilityPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val uiState = remember {
        AccessibilityUiState(
            initialAutoFontSize = AccessibilityPrefs.autoFontSize(prefs),
            initialFontSizePercent = AccessibilityPrefs.fontSizePercent(prefs),
            initialForceZoom = AccessibilityPrefs.forceZoom(prefs),
            initialColorFilter = AccessibilityPrefs.colorFilter(prefs),
            initialColorFilterKeepImages = AccessibilityPrefs.colorFilterKeepImages(prefs)
        )
    }
    var showColorFilterDialog by remember { mutableStateOf(false) }

    if (showColorFilterDialog) {
        WebsiteColorFilterDialog(
            current = uiState.colorFilter,
            onSelect = { value ->
                showColorFilterDialog = false
                if (value != uiState.colorFilter) {
                    prefs.edit().putString(AccessibilityPrefs.PREF_COLOR_FILTER, value).apply()
                    uiState.colorFilter = value
                }
            },
            onDismiss = { showColorFilterDialog = false }
        )
    }

    AccessibilityScreen(
        state = uiState,
        onAutoFontSizeClick = {
            val newValue = !uiState.autoFontSize
            prefs.edit().putBoolean(AccessibilityPrefs.PREF_AUTO_FONT_SIZE, newValue).apply()
            uiState.autoFontSize = newValue
        },
        onFontSizeChange = { percent ->
            if (!uiState.autoFontSize) uiState.fontSizePercent = percent
        },
        onFontSizeChangeFinished = {
            if (!uiState.autoFontSize) {
                prefs.edit().putInt(AccessibilityPrefs.PREF_FONT_SIZE_PERCENT, uiState.fontSizePercent).apply()
            }
        },
        onForceZoomClick = {
            val newValue = !uiState.forceZoom
            prefs.edit().putBoolean(AccessibilityPrefs.PREF_FORCE_ZOOM, newValue).apply()
            uiState.forceZoom = newValue
        },
        onColorFilterClick = { showColorFilterDialog = true },
        onKeepImageColorsClick = {
            if (uiState.colorFilter != AccessibilityPrefs.COLOR_FILTER_OFF) {
                val newValue = !uiState.colorFilterKeepImages
                prefs.edit().putBoolean(AccessibilityPrefs.PREF_COLOR_FILTER_KEEP_IMAGES, newValue).apply()
                uiState.colorFilterKeepImages = newValue
            }
        }
    )
}
