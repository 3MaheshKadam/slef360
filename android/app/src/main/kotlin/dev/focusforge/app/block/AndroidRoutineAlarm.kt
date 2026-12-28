package dev.focusforge.app.block

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.data.RoutineAlarm
import javax.inject.Inject

class AndroidRoutineAlarm @Inject constructor(@ApplicationContext private val context: Context) : RoutineAlarm {
    override fun set(atWallMs: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        // The action keeps this apart from the alarm that ends a session.
        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, SettleReceiver::class.java).setAction("dev.focusforge.ROUTINE_START"),
            PendingIntent.FLAG_IMMUTABLE,
        )
        if (atWallMs == null) alarms.cancel(intent)
        else alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atWallMs, intent)
    }
}
