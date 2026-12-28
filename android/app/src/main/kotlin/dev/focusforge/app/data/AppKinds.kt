package dev.focusforge.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.AppKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Which apps count as distracting or productive: the user's choice, or else a sensible guess. */
@Singleton
class AppKinds @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apps: InstalledApps,
    modes: ModeStore,
) {
    private val chosen: Flow<Map<String, AppKind>> = context.preferences.data.map { saved ->
        saved[KINDS].orEmpty().mapNotNull { text ->
            AppKind.entries.find { it.name == text.substringAfter('=') }?.let { text.substringBefore('=') to it }
        }.toMap()
    }

    /** Looks up one app. Emits again when a choice or a tick in the app list changes the answer. */
    val current: Flow<(String) -> AppKind> = combine(chosen, modes.settings) { chosen, settings ->
        { name -> chosen[name] ?: if (name in settings.selected) AppKind.DISTRACTING else guess(name) }
    }

    suspend fun set(packageName: String, kind: AppKind) {
        context.preferences.edit {
            val others = it[KINDS].orEmpty().filterNot { saved -> saved.substringBefore('=') == packageName }
            it[KINDS] = (others + "$packageName=${kind.name}").toSet()
        }
    }

    private fun guess(packageName: String): AppKind = when (packageName) {
        in DISTRACTING -> AppKind.DISTRACTING
        in PRODUCTIVE -> AppKind.PRODUCTIVE
        in MESSAGES -> AppKind.OTHER
        else -> when (apps.category(packageName)) {
            ApplicationInfo.CATEGORY_GAME,
            ApplicationInfo.CATEGORY_SOCIAL,
            ApplicationInfo.CATEGORY_VIDEO -> AppKind.DISTRACTING
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppKind.PRODUCTIVE
            else -> AppKind.OTHER
        }
    }

    private companion object {
        val KINDS = stringSetPreferencesKey("app_kinds")

        // Many apps do not tell Android their category, so the common ones are named here.
        val DISTRACTING = setOf(
            "com.instagram.android", "com.google.android.youtube", "com.facebook.katana", "com.twitter.android",
            "com.reddit.frontpage", "com.snapchat.android", "com.netflix.mediaclient", "in.startv.hotstar",
            "com.amazon.avod.thirdpartyclient", "com.pubg.imobile", "com.instagram.barcelona",
        )
        val PRODUCTIVE = setOf(
            "com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard", "com.linkedin.android",
            "naukriApp.appModules.login", "com.github.android", "com.amazon.kindle", "notion.id",
            "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets", "com.google.android.keep",
            "com.google.android.calendar", "com.samsung.android.app.notes", "com.adobe.reader",
            "org.coursera.android", "com.udemy.android",
        )
        val MESSAGES = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.facebook.orca",
            "com.google.android.apps.messaging", "com.samsung.android.messaging",
        )
    }
}
