package com.raj.pdfflashcards

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.raj.pdfflashcards.notifications.ReminderScheduler
import com.raj.pdfflashcards.ui.MainViewModel
import com.raj.pdfflashcards.ui.RajPdfAppRoot

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var sharedPdfUris by mutableStateOf<List<Uri>>(emptyList())
    private var sharedImageUris by mutableStateOf<List<Uri>>(emptyList())
    private var openDueStudyTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            RajPdfAppRoot(
                viewModel = viewModel,
                pendingSharedPdfUris = sharedPdfUris,
                pendingSharedImageUris = sharedImageUris,
                openDueStudyTrigger = openDueStudyTrigger,
                onConsumeSharedUris = {
                    sharedPdfUris = emptyList()
                    sharedImageUris = emptyList()
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_DUE_STUDY, false)) {
            openDueStudyTrigger++
            intent.removeExtra(ReminderScheduler.EXTRA_OPEN_DUE_STUDY)
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = getParcelableUri(intent, Intent.EXTRA_STREAM) ?: return
                val mime = intent.type.orEmpty()
                if (mime == "application/pdf") {
                    sharedPdfUris = listOf(uri)
                } else if (mime.startsWith("image/")) {
                    sharedImageUris = listOf(uri)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = getParcelableUriList(intent, Intent.EXTRA_STREAM)
                if (uris.isEmpty()) return
                val mime = intent.type.orEmpty()
                if (mime == "application/pdf") {
                    sharedPdfUris = uris
                } else if (mime.startsWith("image/")) {
                    sharedImageUris = uris
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUri(intent: Intent, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUriList(intent: Intent, key: String): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(key, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(key).orEmpty()
        }
    }
}
