package io.github.trunone.folder_sync

import android.content.Context
import java.io.File

object RsyncHelper {

    fun execute(
        context: Context,
        args: List<String>,
        onProcess: (Process?) -> Unit = {},
        onLine: (String) -> Unit
    ): Int {
        // The binary is packaged as a native library so it is extracted to nativeLibraryDir.
        // Note: The file must be named lib<name>.so for Android to extract it.
        val rsyncFile = File(context.applicationInfo.nativeLibraryDir, "librsync.so")

        if (!rsyncFile.exists()) {
            onLine("Error: rsync binary not found at ${rsyncFile.absolutePath}")
            return -1
        }

        // Check if executable
        if (!rsyncFile.canExecute()) {
            onLine("Error: rsync binary is not executable at ${rsyncFile.absolutePath}")
            return -1
        }

        val command = listOf(rsyncFile.absolutePath) + args

        try {
            val process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()
            onProcess(process)
            try {
                process.inputStream.bufferedReader().use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        onLine(line)
                        line = reader.readLine()
                    }
                }
            } catch (e: Exception) {
                // A killed/cancelled process closes its streams; only report real read failures.
                if (isProcessRunning(process)) {
                    onLine("Error reading rsync output: ${e.message}")
                }
            } finally {
                onProcess(null)
            }
            return process.waitFor()
        } catch (e: Exception) {
            onLine("Error executing rsync: ${e.message}")
            return -1
        }
    }

    private fun isProcessRunning(process: Process): Boolean {
        return try {
            process.exitValue()
            false
        } catch (e: IllegalThreadStateException) {
            true
        }
    }
}
