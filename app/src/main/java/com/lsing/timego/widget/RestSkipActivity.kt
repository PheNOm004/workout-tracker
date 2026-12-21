package com.lsing.timego.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.lsing.timego.MainActivity
import com.lsing.timego.ui.log.RestAlert
import com.lsing.timego.ui.log.RestTimerPrefs

/** Not exported: only the rest widget's own PendingIntent can reach it, so other apps cannot cancel a rest.
 *  Clears the rest, then opens the log screen, because the widget resets to the next rotation card. */
class RestSkipActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RestTimerPrefs.clear(this)
        RestAlert.cancelAll(this)
        TimeGoWidgets.refreshRestWidgets(this)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_ROUTE, "log")
            },
        )
        finish()
    }
}
