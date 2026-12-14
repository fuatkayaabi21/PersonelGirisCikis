package com.personeltakip.app.domain

import android.app.Activity
import android.view.WindowManager
import com.personeltakip.app.data.model.TabletUsageMode

fun applyKioskScreenFlag(activity: Activity, mode: TabletUsageMode) {
    if (mode == TabletUsageMode.KIOSK) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
