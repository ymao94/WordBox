package com.wordbox

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wordbox.ui.WordBoxScreen
import com.wordbox.ui.WordViewModel
import com.wordbox.ui.WordViewModelFactory
import com.wordbox.ui.theme.WordBoxTheme

class MainActivity : ComponentActivity() {
    private var wordViewModel: WordViewModel? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        wordViewModel?.exportWordList(uri)
    }
    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        wordViewModel?.importWordList(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()

        setContent {
            WordBoxTheme {
                val app = application as WordBoxApp
                val viewModel: WordViewModel = viewModel(
                    factory = WordViewModelFactory(
                        repository = app.repository,
                        reviewSentenceGenerator = app.reviewSentenceGenerator,
                        credentialStore = app.groqCredentialStore,
                        backupManager = app.wordBackupManager
                    )
                )
                wordViewModel = viewModel
                WordBoxScreen(
                    viewModel = viewModel,
                    onRequestExportBackup = {
                        exportBackupLauncher.launch(defaultBackupFilename())
                    },
                    onRequestImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/json"))
                    }
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun defaultBackupFilename(): String {
        return "wordbox_backup_${java.time.LocalDate.now()}.json"
    }
}
