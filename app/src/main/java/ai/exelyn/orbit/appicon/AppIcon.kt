package ai.exelyn.orbit.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ai.exelyn.orbit.R

enum class AppIcon(
    private val aliasSuffix: String,
    @StringRes val titleRes: Int,
    @ColorRes val backgroundRes: Int,
    @DrawableRes val foregroundRes: Int
) {
    CLASSIC("Classic", R.string.app_icon_classic, R.color.ic_launcher_bg, R.drawable.ic_launcher_foreground);

    fun component(context: Context): ComponentName =
        ComponentName(context, "ai.exelyn.orbit.appicon.Launcher$aliasSuffix")

    companion object {
        fun current(context: Context): AppIcon = CLASSIC

        fun apply(context: Context, icon: AppIcon) = Unit
    }
}
