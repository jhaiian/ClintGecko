package com.jhaiian.clint.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jhaiian.clint.R

enum class AppIcon(
    private val aliasSuffix: String,
    @StringRes val titleRes: Int,
    @ColorRes val backgroundRes: Int,
    @DrawableRes val foregroundRes: Int
) {
    CLASSIC("Classic", R.string.app_icon_classic, R.color.ic_launcher_bg, R.drawable.ic_launcher_foreground),
    DAYLIGHT("Daylight", R.string.app_icon_daylight, R.color.ic_launcher_bg_daylight, R.drawable.ic_launcher_foreground),
    VIOLET("Violet", R.string.app_icon_violet, R.color.ic_launcher_bg_violet, R.drawable.ic_launcher_foreground_white),
    OCEAN("Ocean", R.string.app_icon_ocean, R.color.ic_launcher_bg_ocean, R.drawable.ic_launcher_foreground_white),
    FOREST("Forest", R.string.app_icon_forest, R.color.ic_launcher_bg_forest, R.drawable.ic_launcher_foreground_white),
    SUNSET("Sunset", R.string.app_icon_sunset, R.color.ic_launcher_bg_sunset, R.drawable.ic_launcher_foreground_white),
    ROSE("Rose", R.string.app_icon_rose, R.color.ic_launcher_bg_rose, R.drawable.ic_launcher_foreground_white),
    MIDNIGHT("Midnight", R.string.app_icon_midnight, R.color.ic_launcher_bg_midnight, R.drawable.ic_launcher_foreground_cyan),
    NOIR("Noir", R.string.app_icon_noir, R.color.ic_launcher_bg_noir, R.drawable.ic_launcher_foreground_white),
    CHRISTMAS("Christmas", R.string.app_icon_christmas, R.color.ic_launcher_bg_christmas, R.drawable.ic_launcher_foreground_white),
    DOOMSDAY("Doomsday", R.string.app_icon_doomsday, R.color.ic_launcher_bg_doomsday, R.drawable.ic_launcher_foreground_doom);

    fun component(context: Context): ComponentName =
        ComponentName(context, "com.jhaiian.clint.appicon.Launcher$aliasSuffix")

    companion object {
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull { icon ->
                when (pm.getComponentEnabledSetting(icon.component(context))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == CLASSIC
                    else -> false
                }
            } ?: CLASSIC
        }

        fun apply(context: Context, icon: AppIcon) {
            if (current(context) == icon) return
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            entries.filter { it != icon }.forEach { other ->
                pm.setComponentEnabledSetting(
                    other.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
