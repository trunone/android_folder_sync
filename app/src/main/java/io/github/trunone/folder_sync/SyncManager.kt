package io.github.trunone.folder_sync

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SyncState(
    val running: Boolean = false,
    val logLines: List<String> = emptyList(),
    val currentFile: String? = null,
    val finished: Boolean = false,
    val success: Boolean = false,
    val cancelled: Boolean = false
) {
    val logText: String
        get() = logLines.joinToString("\n")
}

/**
 * Runs rsync in an application-wide coroutine scope so that a sync keeps
 * running (and its log/progress stays observable) when an Activity is
 * recreated, for example on rotation. Only one sync can run at a time.
 */
object SyncManager {
    private const val MAX_LOG_LINES = 2000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val lock = Any()

    @Volatile
    private var activeProcess: Process? = null

    @Volatile
    private var cancelRequested: Boolean = false

    /**
     * Appends a message to the log (used for UI messages outside of a sync).
     */
    fun appendMessage(message: String) {
        _state.update { it.copy(logLines = appendLine(it.logLines, message)) }
    }

    private fun appendLog(message: String) {
        _state.update { it.copy(logLines = appendLine(it.logLines, message)) }
    }

    private fun appendLine(lines: List<String>, line: String): List<String> {
        val updated = lines + line
        return if (updated.size > MAX_LOG_LINES) updated.takeLast(MAX_LOG_LINES) else updated
    }

    /**
     * Starts a sync. Returns false and does nothing if a sync is already running.
     */
    fun start(context: Context, sourcePath: String, destPath: String, rsyncArgs: String): Boolean {
        synchronized(lock) {
            if (_state.value.running) {
                return false
            }
            cancelRequested = false
            activeProcess = null
            _state.value = SyncState(running = true, logLines = listOf("Starting sync..."))
            val appContext = context.applicationContext
            scope.launch {
                runSync(appContext, sourcePath, destPath, rsyncArgs)
            }
            return true
        }
    }

    /**
     * Cancels the running sync, if any, by terminating the rsync process.
     */
    fun cancel() {
        if (!_state.value.running) {
            return
        }
        cancelRequested = true
        activeProcess?.let { process ->
            terminateProcess(process)
        }
        appendLog("Cancelling sync...")
    }

    private fun terminateProcess(process: Process) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.destroyForcibly()
            } else {
                process.destroy()
            }
        }
    }

    private fun runSync(context: Context, sourcePath: String, destPath: String, rsyncArgs: String) {
        val args = try {
            SyncLogic.buildArguments(sourcePath, destPath, rsyncArgs)
        } catch (e: IllegalArgumentException) {
            appendLog("Invalid rsync arguments: ${e.message}")
            appendLog("Sync failed.")
            finish(success = false, cancelled = false)
            return
        }

        appendLog("Resolving paths for rsync...")
        appendLog("Source: $sourcePath")
        appendLog("Dest: $destPath")
        appendLog("Executing rsync command: rsync ${args.joinToString(" ")}")

        val exitCode = RsyncHelper.execute(
            context = context,
            args = args,
            onProcess = { process ->
                activeProcess = process
                if (process != null && cancelRequested) {
                    terminateProcess(process)
                }
            },
            onLine = { line ->
                when {
                    line.isBlank() -> Unit
                    // Closing the streams of a cancelled process can surface as a read error.
                    cancelRequested && line.startsWith("Error reading rsync output") -> Unit
                    SyncLogic.isProgressLine(line) -> _state.update { it.copy(currentFile = line.trim()) }
                    else -> appendLog(line)
                }
            }
        )
        activeProcess = null

        when {
            cancelRequested -> {
                appendLog("Sync cancelled.")
                finish(success = false, cancelled = true)
            }
            exitCode == 0 -> {
                appendLog("Rsync finished successfully.")
                appendLog("Sync completed successfully.")
                finish(success = true, cancelled = false)
            }
            else -> {
                appendLog("Rsync failed with exit code: $exitCode")
                appendLog("Sync failed.")
                finish(success = false, cancelled = false)
            }
        }
    }

    private fun finish(success: Boolean, cancelled: Boolean) {
        _state.update {
            it.copy(
                running = false,
                currentFile = null,
                finished = true,
                success = success,
                cancelled = cancelled
            )
        }
    }
}
