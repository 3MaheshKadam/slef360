package dev.focusforge.app.block

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.ui.BlockScreen
import dev.focusforge.app.ui.DisciplineBlockScreen
import dev.focusforge.app.ui.FocusTheme
import dev.focusforge.app.ui.MainActivity
import dev.focusforge.core.BlockReason
import javax.inject.Inject

/** Covers a blocked app. Leaving it goes to FocusForge or the home screen, never back to the app. */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var apps: InstalledApps

    private var blockedLabel by mutableStateOf("")
    private var reason by mutableStateOf(BlockReason.STRICT_SESSION)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        showIntent(intent)
        setContent {
            val session by sessions.active.collectAsState()
            val remaining by sessions.remainingMs.collectAsStateWithLifecycle(initialValue = null)
            BackHandler { if (reason == BlockReason.STRICT_SESSION) backToStudy() else goHome() }
            FocusTheme {
                if (reason != BlockReason.STRICT_SESSION) {
                    DisciplineBlockScreen(blockedLabel, reason, onGoHome = ::goHome, onOpenFocusForge = ::backToStudy)
                    return@FocusTheme
                }
                val phase = remaining?.let { session?.phase(it) }
                BlockScreen(
                    blockedApp = blockedLabel,
                    topic = session?.topic,
                    remainingMs = phase?.leftMs ?: remaining,
                    isBreak = phase?.isBreak == true,
                    onBackToStudy = ::backToStudy,
                    onDone = ::finishAndRemoveTask,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showIntent(intent)
    }

    private fun showIntent(intent: Intent) {
        blockedLabel = intent.getStringExtra(EXTRA_PACKAGE)?.let(apps::label).orEmpty()
        reason = BlockReason.entries.find { it.name == intent.getStringExtra(EXTRA_REASON) }
            ?: BlockReason.STRICT_SESSION
    }

    private fun backToStudy() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finishAndRemoveTask()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_REASON = "reason"
        const val EXTRA_PACKAGE = "package"
    }
}
