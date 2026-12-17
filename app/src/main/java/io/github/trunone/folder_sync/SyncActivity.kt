package io.github.trunone.folder_sync

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.chip.Chip
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.util.UUID

class SyncActivity : AppCompatActivity() {

    private lateinit var btnBack: View
    private lateinit var tvTitle: TextView
    private lateinit var btnSource: View
    private lateinit var tvSourcePath: TextView
    private lateinit var btnDest: View
    private lateinit var tvDestPath: TextView
    private lateinit var etRsyncArgs: TextInputEditText
    private lateinit var btnSync: Button
    private lateinit var btnCancel: Button
    private lateinit var tvCurrentFile: TextView
    private lateinit var tvLog: TextView
    private lateinit var progressBar: LinearProgressIndicator
    private lateinit var scrollView: ScrollView
    private lateinit var btnSave: Button

    private var sourceUri: Uri? = null
    private var destUri: Uri? = null
    private var currentPairId: String? = null

    private val requestLegacyPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private val selectSourceLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            sourceUri = uri
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                SyncManager.appendMessage("Warning: could not persist access to the selected source folder.")
            }
            tvSourcePath.text = displayPath(uri)
            SyncManager.appendMessage("Source selected: ${displayPath(uri)}")
        }
    }

    private val selectDestLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            destUri = uri
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: SecurityException) {
                SyncManager.appendMessage("Warning: could not persist access to the selected destination folder.")
            }
            tvDestPath.text = displayPath(uri)
            SyncManager.appendMessage("Destination selected: ${displayPath(uri)}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sync)

        btnBack = findViewById(R.id.btn_back)
        tvTitle = findViewById(R.id.tv_title)
        btnSource = findViewById(R.id.btn_source)
        tvSourcePath = findViewById(R.id.tv_source_path)
        btnDest = findViewById(R.id.btn_dest)
        tvDestPath = findViewById(R.id.tv_dest_path)
        etRsyncArgs = findViewById(R.id.et_rsync_args)
        btnSync = findViewById(R.id.btn_sync)
        btnCancel = findViewById(R.id.btn_cancel)
        tvCurrentFile = findViewById(R.id.tv_current_file)
        tvLog = findViewById(R.id.tv_log)
        progressBar = findViewById(R.id.progress_bar)
        scrollView = findViewById(R.id.scrollView)
        btnSave = findViewById(R.id.btn_save)

        // Keep initial focus off the arguments field so the keyboard does not pop up on open.
        scrollView.post {
            etRsyncArgs.clearFocus()
            tvTitle.requestFocus()
        }

        btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        findViewById<Chip>(R.id.chip_standard).setOnClickListener {
            applyPreset(ARGS_STANDARD)
        }
        findViewById<Chip>(R.id.chip_mirror).setOnClickListener {
            applyPreset(ARGS_MIRROR)
        }
        findViewById<Chip>(R.id.chip_checksum).setOnClickListener {
            applyPreset(ARGS_CHECKSUM)
        }

        btnSource.setOnClickListener {
            selectSourceLauncher.launch(null)
        }

        btnDest.setOnClickListener {
            selectDestLauncher.launch(null)
        }

        btnSync.setOnClickListener {
            startSync()
        }

        btnCancel.setOnClickListener {
            SyncManager.cancel()
        }

        btnSave.setOnClickListener {
            saveSyncPair()
        }

        // Keep the UI in sync with the shared SyncManager state. Collecting in
        // the STARTED state means a running sync survives rotation and its
        // progress/log are restored when the activity is recreated.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SyncManager.state.collect { state ->
                    render(state)
                }
            }
        }

        // Check for Intent Extras
        val pairId = intent.getStringExtra("SYNC_PAIR_ID")
        if (pairId != null) {
            currentPairId = pairId
            loadSyncPair(pairId, logLoaded = savedInstanceState == null)
        } else if (savedInstanceState != null) {
            restoreSelection(savedInstanceState)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SOURCE_URI, sourceUri?.toString())
        outState.putString(STATE_DEST_URI, destUri?.toString())
        outState.putString(STATE_PAIR_ID, currentPairId)
    }

    private fun restoreSelection(state: Bundle) {
        currentPairId = state.getString(STATE_PAIR_ID)
        state.getString(STATE_SOURCE_URI)?.let { restored ->
            val uri = restored.toUri()
            sourceUri = uri
            tvSourcePath.text = displayPath(uri)
        }
        state.getString(STATE_DEST_URI)?.let { restored ->
            val uri = restored.toUri()
            destUri = uri
            tvDestPath.text = displayPath(uri)
        }
    }

    private fun displayPath(uri: Uri): String {
        val file = DocumentFile.fromTreeUri(this, uri)
        return PathUtils.getPath(this, uri) ?: file?.name ?: uri.path ?: uri.toString()
    }

    private fun render(state: SyncState) {
        tvLog.text = state.logText.ifEmpty { getString(R.string.logs_default) }
        if (state.running) {
            // Follow the log while a sync is running without jumping around while editing.
            scrollView.post {
                scrollView.fullScroll(ScrollView.FOCUS_DOWN)
            }
        }

        tvCurrentFile.text = when {
            state.currentFile != null -> state.currentFile
            state.cancelled -> getString(R.string.current_file_cancelled)
            state.finished && !state.success -> getString(R.string.current_file_failed)
            state.finished -> getString(R.string.current_file_done)
            else -> getString(R.string.current_file_initial)
        }

        val percent = state.currentFile?.let { parsePercent(it) }
        when {
            state.running && percent == null -> progressBar.isIndeterminate = true
            state.running -> {
                progressBar.isIndeterminate = false
                progressBar.setProgressCompat(percent ?: 0, true)
            }
            state.finished && state.success -> {
                progressBar.isIndeterminate = false
                progressBar.setProgressCompat(100, true)
            }
            else -> {
                progressBar.isIndeterminate = false
                progressBar.setProgressCompat(0, false)
            }
        }

        btnSync.isEnabled = !state.running
        btnCancel.isEnabled = state.running
    }

    private fun applyPreset(args: String) {
        etRsyncArgs.setText(args)
        etRsyncArgs.setSelection(etRsyncArgs.text?.length ?: 0)
    }

    private fun parsePercent(text: String): Int? {
        return PERCENT_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
    }

    private fun loadSyncPair(id: String, logLoaded: Boolean) {
        val pair = SyncPairRepository.getSyncPair(this, id)
        if (pair != null) {
            tvTitle.setText(R.string.title_edit_pair)
            sourceUri = pair.sourceUri.toUri()
            destUri = pair.destUri.toUri()

            val sourceFile = DocumentFile.fromTreeUri(this, sourceUri!!)
            val destFile = DocumentFile.fromTreeUri(this, destUri!!)
            val sourcePath = PathUtils.getPath(this, sourceUri!!)
            val destPath = PathUtils.getPath(this, destUri!!)

            tvSourcePath.text = sourcePath ?: sourceFile?.name ?: pair.sourceUri
            tvDestPath.text = destPath ?: destFile?.name ?: pair.destUri

            val args = if (pair.rsyncArgs.isNotEmpty()) {
                pair.rsyncArgs
            } else {
                if (pair.useHash) "-av --progress -c" else "-av --progress"
            }
            etRsyncArgs.setText(args)

            if (logLoaded) {
                SyncManager.appendMessage("Loaded Sync Pair: ${pair.name}")
            }
        }
    }

    private fun saveSyncPair() {
        if (sourceUri == null || destUri == null) {
            SyncManager.appendMessage("Cannot save: Source or Destination not selected.")
            return
        }

        val sourceFile = DocumentFile.fromTreeUri(this, sourceUri!!)
        val destFile = DocumentFile.fromTreeUri(this, destUri!!)
        val name = "${sourceFile?.name ?: "Source"} -> ${destFile?.name ?: "Dest"}"
        val rsyncArgs = etRsyncArgs.text?.toString().orEmpty()
        val useHash = try {
            SyncLogic.isChecksumRequested(SyncLogic.tokenizeArgs(rsyncArgs))
        } catch (e: IllegalArgumentException) {
            false
        }

        // If we are editing an existing pair, reuse its ID. Otherwise create a new one.
        val idToSave = currentPairId ?: UUID.randomUUID().toString()

        val pair = SyncPair(
            id = idToSave,
            name = name,
            sourceUri = sourceUri.toString(),
            destUri = destUri.toString(),
            useHash = useHash,
            rsyncArgs = rsyncArgs
        )

        SyncPairRepository.saveSyncPair(this, pair)
        finish()
    }

    private fun startSync() {
        if (sourceUri == null || destUri == null) {
            SyncManager.appendMessage("Source or Destination not selected.")
            return
        }

        if (!StoragePermissions.hasStorageAccess(this)) {
            SyncManager.appendMessage("Storage permission not granted. Grant \"All files access\" to run rsync.")
            requestStoragePermission()
            return
        }

        val sourceDir = DocumentFile.fromTreeUri(this, sourceUri!!)
        val destDir = DocumentFile.fromTreeUri(this, destUri!!)

        if (sourceDir == null || destDir == null || !sourceDir.exists() || !destDir.exists()) {
            SyncManager.appendMessage("Invalid source or destination directory.")
            return
        }

        val sourcePath = PathUtils.getPath(this, sourceUri!!)
        val destPath = PathUtils.getPath(this, destUri!!)
        if (sourcePath == null || destPath == null) {
            SyncManager.appendMessage("Error: Could not resolve paths for rsync. Ensure you are selecting local storage.")
            SyncManager.appendMessage("Source resolved: $sourcePath")
            SyncManager.appendMessage("Dest resolved: $destPath")
            return
        }

        val pathError = SyncLogic.validatePaths(sourcePath, destPath)
        if (pathError != null) {
            SyncManager.appendMessage("Error: $pathError")
            return
        }

        val rsyncArgs = etRsyncArgs.text?.toString().orEmpty()
        val args = try {
            SyncLogic.tokenizeArgs(rsyncArgs)
        } catch (e: IllegalArgumentException) {
            SyncManager.appendMessage("Error: ${e.message}")
            return
        }

        if (SyncManager.state.value.running) {
            return
        }

        if (SyncLogic.isDeleteRequested(args)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.delete_warning_title)
                .setMessage(R.string.delete_warning_message)
                .setPositiveButton(R.string.run_anyway) { _, _ ->
                    executeSync(sourcePath, destPath, rsyncArgs)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        } else {
            executeSync(sourcePath, destPath, rsyncArgs)
        }
    }

    private fun executeSync(sourcePath: String, destPath: String, rsyncArgs: String) {
        if (!SyncManager.start(this, sourcePath, destPath, rsyncArgs)) {
            SyncManager.appendMessage("A sync is already running.")
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(StoragePermissions.allFilesAccessIntent(this))
            } catch (e: Exception) {
                SyncManager.appendMessage("Could not open All files access settings: ${e.message}")
            }
        } else {
            requestLegacyPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    companion object {
        private const val STATE_SOURCE_URI = "state_source_uri"
        private const val STATE_DEST_URI = "state_dest_uri"
        private const val STATE_PAIR_ID = "state_pair_id"
        private val PERCENT_REGEX = Regex("(\\d{1,3})%")
        private const val ARGS_STANDARD = "-av --progress"
        private const val ARGS_MIRROR = "-av --progress --delete"
        private const val ARGS_CHECKSUM = "-av --progress -c"
    }
}
