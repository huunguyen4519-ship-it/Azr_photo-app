package com.azr.photo.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Các icon/tên hiển thị trên launcher, tương ứng với các activity-alias trong AndroidManifest. */
enum class AppIcon(val alias: String, val label: String) {
    AZR(".LauncherAzr", "azr photo"),
    CALC(".LauncherCalc", "Máy tính"),
    NOTES(".LauncherNotes", "Ghi chú"),
    MINIMAL(".LauncherMinimal", "Tối giản")
}

object AppIconSwitcher {

    fun current(context: Context): AppIcon =
        AppIcon.values().firstOrNull { isEnabled(context, it) } ?: AppIcon.AZR

    /**
     * Bật alias đích trước rồi mới tắt các alias còn lại, để launcher không bị mất icon.
     * DONT_KILL_APP giữ app chạy trong lúc đổi.
     */
    fun switchTo(context: Context, target: AppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        pm.setComponentEnabledSetting(
            ComponentName(pkg, pkg + target.alias),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        AppIcon.values().filter { it != target }.forEach {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, pkg + it.alias),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    private fun isEnabled(context: Context, icon: AppIcon): Boolean {
        val pkg = context.packageName
        val state = context.packageManager.getComponentEnabledSetting(ComponentName(pkg, pkg + icon.alias))
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }
}
