package dev.focusforge.app.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.ClockReading
import javax.inject.Inject

fun interface PhoneClock {
    fun read(): ClockReading
}

class AndroidPhoneClock @Inject constructor(@ApplicationContext context: Context) : PhoneClock {
    // The process cannot outlive a restart, so one read is enough.
    private val bootCount =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    override fun read() = ClockReading(
        wallMs = System.currentTimeMillis(),
        elapsedMs = SystemClock.elapsedRealtime(),
        bootCount = bootCount,
    )
}
