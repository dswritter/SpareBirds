package app.sparebirds

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.sparebirds.di.Backend
import app.sparebirds.ui.SpareBirdsRoot
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.auth.handleDeeplinks
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var backend: Backend

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAuthDeepLink(intent)
        // Debug builds only: `--ei preview <n>` opens one screen of the sample-data gallery directly.
        val preview = if (BuildConfig.DEBUG && intent.hasExtra("preview")) intent.getIntExtra("preview", 0) else null
        setContent { SpareBirdsRoot(preview = preview) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthDeepLink(intent)
    }

    /** sparebirds://auth-callback (email magic links / OAuth) hands the session to supabase-kt. */
    private fun handleAuthDeepLink(intent: Intent?) {
        val client = backend.client ?: return
        if (intent?.data?.scheme == "sparebirds") client.handleDeeplinks(intent)
    }
}
