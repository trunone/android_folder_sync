package io.github.trunone.folder_sync

import java.io.File

object SyncLogic {

    private val PROGRESS_REGEX = Regex("^[\\d,]+\\s+\\d+%")

    /**
     * Builds the complete rsync argument list from the user supplied argument
     * string, appending the source (with a trailing slash so its contents are
     * copied) and the destination path.
     *
     * @throws IllegalArgumentException if the argument string is malformed.
     */
    fun buildArguments(sourcePath: String, destPath: String, rsyncArgs: String): List<String> {
        val args = tokenizeArgs(rsyncArgs).toMutableList()
        args.add(prepareSourcePath(sourcePath))
        args.add(destPath)
        return args
    }

    internal fun prepareSourcePath(sourcePath: String): String {
        return if (sourcePath.endsWith("/")) sourcePath else "$sourcePath/"
    }

    /**
     * Returns an error message if the source/destination combination is unsafe
     * or pointless, or null if the paths are acceptable.
     */
    fun validatePaths(sourcePath: String, destPath: String): String? {
        val sourceCanonical = File(sourcePath).canonicalFile.path.trimEnd(File.separatorChar)
        val destCanonical = File(destPath).canonicalFile.path.trimEnd(File.separatorChar)
        if (sourceCanonical == destCanonical) {
            return "Source and destination are the same folder."
        }
        if (destCanonical.startsWith("$sourceCanonical${File.separator}")) {
            return "Destination cannot be inside the source folder."
        }
        if (sourceCanonical.startsWith("$destCanonical${File.separator}")) {
            return "Source cannot be inside the destination folder."
        }
        return null
    }

    /**
     * True if the parsed arguments ask rsync to delete extraneous destination files.
     */
    fun isDeleteRequested(args: List<String>): Boolean {
        return args.any { arg -> arg == "--del" || arg.startsWith("--delete") }
    }

    /**
     * True if the parsed arguments enable checksum based comparison.
     */
    fun isChecksumRequested(args: List<String>): Boolean {
        return args.any { arg ->
            if (arg == "--checksum") {
                true
            } else {
                arg.startsWith("-") && !arg.startsWith("--") && arg.length > 1 && arg.substring(1).contains('c')
            }
        }
    }

    /**
     * True for rsync --progress output lines, which should be shown as the
     * current progress instead of being appended to the log.
     */
    fun isProgressLine(line: String): Boolean {
        val trimmed = line.trim()
        return PROGRESS_REGEX.containsMatchIn(trimmed) || trimmed.startsWith("(xfr#")
    }

    /**
     * Splits the user supplied rsync arguments into tokens. Whitespace separates
     * arguments; single quotes, double quotes and backslash escapes are supported
     * (for example: --exclude="my file.txt" or --exclude=my\ file.txt).
     *
     * @throws IllegalArgumentException if a quote is unterminated or the string
     * ends with a dangling backslash.
     */
    fun tokenizeArgs(command: String): List<String> {
        val args = mutableListOf<String>()
        val current = StringBuilder()
        var tokenStarted = false
        var quote: Char? = null
        var i = 0

        while (i < command.length) {
            val char = command[i]
            when {
                quote == '\'' -> {
                    if (char == '\'') {
                        quote = null
                    } else {
                        current.append(char)
                    }
                }
                quote == '"' -> {
                    when {
                        char == '"' -> quote = null
                        char == '\\' && i + 1 < command.length &&
                            (command[i + 1] == '"' || command[i + 1] == '\\') -> {
                            current.append(command[i + 1])
                            i++
                        }
                        else -> current.append(char)
                    }
                }
                char.isWhitespace() -> {
                    if (tokenStarted) {
                        args.add(current.toString())
                        current.clear()
                        tokenStarted = false
                    }
                }
                char == '\'' || char == '"' -> {
                    quote = char
                    tokenStarted = true
                }
                char == '\\' -> {
                    if (i + 1 >= command.length) {
                        throw IllegalArgumentException("Trailing backslash in rsync arguments")
                    }
                    current.append(command[i + 1])
                    i++
                    tokenStarted = true
                }
                else -> {
                    current.append(char)
                    tokenStarted = true
                }
            }
            i++
        }

        if (quote != null) {
            throw IllegalArgumentException("Unterminated quote in rsync arguments")
        }
        if (tokenStarted) {
            args.add(current.toString())
        }
        return args
    }
}
