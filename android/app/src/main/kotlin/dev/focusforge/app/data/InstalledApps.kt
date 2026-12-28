package dev.focusforge.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
    val isGame: Boolean,
)

@Singleton
class InstalledApps @Inject constructor(@ApplicationContext private val context: Context) {
    private val packages = context.packageManager

    /**
     * Apps that must always open: calls, emergency, settings, the home screen and the keyboard.
     * Read fresh each time, because the user can change the default dialler or keyboard.
     */
    fun essentialPackages(): Set<String> = buildSet {
        add(context.packageName)
        addAll(ALWAYS_ESSENTIAL)
        addAll(homePackages())
        context.getSystemService(TelecomManager::class.java)?.let { telecom ->
            telecom.defaultDialerPackage?.let(::add)
            telecom.systemDialerPackage?.let(::add)
        }
        context.getSystemService(InputMethodManager::class.java)
            ?.enabledInputMethodList?.forEach { add(it.packageName) }
    }

    fun homePackages(): Set<String> = packages
        .queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.ResolveInfoFlags.of(0),
        )
        .map { it.activityInfo.packageName }
        .toSet()

    /** Everything that can be blocked, with games first and then by name. */
    suspend fun blockable(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val essential = essentialPackages()
        packages
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                PackageManager.ResolveInfoFlags.of(0),
            )
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in essential }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(packages).toString(),
                    icon = icon(info),
                    isGame = info.category == ApplicationInfo.CATEGORY_GAME,
                )
            }
            .sortedWith(compareByDescending<InstalledApp> { it.isGame }.thenBy { it.label.lowercase() })
    }

    fun isGame(packageName: String): Boolean = category(packageName) == ApplicationInfo.CATEGORY_GAME

    fun category(packageName: String): Int = info(packageName)?.category ?: ApplicationInfo.CATEGORY_UNDEFINED

    /** Null when the app is no longer installed. */
    fun icon(packageName: String): ImageBitmap? = info(packageName)?.let(::icon)

    private fun icon(info: ApplicationInfo) = info.loadIcon(packages).toBitmap(ICON_PX, ICON_PX).asImageBitmap()

    fun label(packageName: String): String = info(packageName)?.loadLabel(packages)?.toString() ?: packageName

    private fun info(packageName: String): ApplicationInfo? = try {
        packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        const val ICON_PX = 96

        val ALWAYS_ESSENTIAL = listOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.sec.android.app.safetyassurance",
            "com.sec.android.emergencylauncher",
        )
    }
}
