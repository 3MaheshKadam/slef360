package dev.focusforge.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.focusforge.app.data.AndroidPhoneClock
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.InterviewDao
import dev.focusforge.app.data.PauseDao
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.RoutineAlarm
import dev.focusforge.app.data.RoutineDao
import dev.focusforge.app.data.SessionDao
import dev.focusforge.app.data.SessionSignals
import dev.focusforge.app.data.StudyDao
import dev.focusforge.app.data.TimeDao
import dev.focusforge.app.data.UsageDao
import dev.focusforge.app.block.AndroidRoutineAlarm
import dev.focusforge.app.block.AndroidSessionSignals
import dev.focusforge.app.sync.Cloud
import dev.focusforge.app.sync.HttpCloud
import dev.focusforge.app.sync.SyncedDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@HiltAndroidApp
class FocusForgeApp : Application()

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): FocusDatabase =
        Room.databaseBuilder(context, FocusDatabase::class.java, "focusforge.db").build()

    @Provides
    fun sessionDao(database: FocusDatabase): SessionDao = database.sessions()

    @Provides
    fun studyDao(database: FocusDatabase): StudyDao = database.study()

    @Provides
    fun interviewDao(database: FocusDatabase): InterviewDao = database.interviews()

    @Provides
    fun routineDao(database: FocusDatabase): RoutineDao = database.routines()

    @Provides
    fun usageDao(database: FocusDatabase): UsageDao = database.usage()

    @Provides
    fun syncedDao(database: FocusDatabase): SyncedDao = database.synced()

    @Provides
    fun pauseDao(database: FocusDatabase): PauseDao = database.pauses()

    @Provides
    fun timeDao(database: FocusDatabase): TimeDao = database.time()

    @Provides
    fun cloud(cloud: HttpCloud): Cloud = cloud

    @Provides
    fun routineAlarm(alarm: AndroidRoutineAlarm): RoutineAlarm = alarm

    /** Outlives screens, so that saving a session is never cut short by closing the app. */
    @Provides
    @Singleton
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    fun clock(clock: AndroidPhoneClock): PhoneClock = clock

    @Provides
    fun signals(signals: AndroidSessionSignals): SessionSignals = signals
}
