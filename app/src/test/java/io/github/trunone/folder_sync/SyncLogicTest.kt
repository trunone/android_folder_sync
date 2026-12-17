package io.github.trunone.folder_sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncLogicTest {

    @Test
    fun tokenizePlainArgs() {
        assertEquals(
            listOf("-av", "--delete", "--progress"),
            SyncLogic.tokenizeArgs("-av --delete --progress")
        )
    }

    @Test
    fun tokenizeDoubleQuotes() {
        assertEquals(
            listOf("-av", "--exclude=with space.txt"),
            SyncLogic.tokenizeArgs("-av --exclude=\"with space.txt\"")
        )
    }

    @Test
    fun tokenizeSingleQuotes() {
        assertEquals(
            listOf("--exclude=*.tmp", "--exclude=a b"),
            SyncLogic.tokenizeArgs("--exclude='*.tmp' --exclude='a b'")
        )
    }

    @Test
    fun tokenizeBackslashEscapes() {
        assertEquals(
            listOf("-av", "--exclude=with space.txt"),
            SyncLogic.tokenizeArgs("-av --exclude=with\\ space.txt")
        )
    }

    @Test
    fun tokenizeQuoteInsideOtherQuote() {
        assertEquals(
            listOf("--exclude=it's.txt"),
            SyncLogic.tokenizeArgs("--exclude=\"it's.txt\"")
        )
        assertEquals(
            listOf("--exclude=say \"hi\""),
            SyncLogic.tokenizeArgs("--exclude='say \"hi\"'")
        )
    }

    @Test
    fun tokenizeAdjacentQuotedSegments() {
        assertEquals(
            listOf("--exclude=ab cd"),
            SyncLogic.tokenizeArgs("--exclude=\"ab\"' 'cd")
        )
    }

    @Test
    fun tokenizeWhitespaceVariants() {
        assertEquals(
            listOf("-av", "--progress"),
            SyncLogic.tokenizeArgs("  -av\t--progress\n")
        )
    }

    @Test
    fun tokenizeEmptyQuotedArg() {
        assertEquals(
            listOf("--exclude=", ""),
            SyncLogic.tokenizeArgs("--exclude= \"\"")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun tokenizeUnterminatedDoubleQuoteThrows() {
        SyncLogic.tokenizeArgs("-av --exclude=\"abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun tokenizeUnterminatedSingleQuoteThrows() {
        SyncLogic.tokenizeArgs("-av --exclude='abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun tokenizeTrailingBackslashThrows() {
        SyncLogic.tokenizeArgs("-av \\")
    }

    @Test
    fun buildArgumentsAppendsPaths() {
        assertEquals(
            listOf("-av", "--progress", "/storage/src/", "/storage/dst"),
            SyncLogic.buildArguments("/storage/src", "/storage/dst", "-av --progress")
        )
    }

    @Test
    fun buildArgumentsKeepsTrailingSlashOnSource() {
        assertEquals(
            listOf("/storage/src/", "/storage/dst/"),
            SyncLogic.buildArguments("/storage/src/", "/storage/dst/", "")
        )
    }

    @Test
    fun validatePathsRejectsSameFolder() {
        assertNotNull(SyncLogic.validatePaths("/tmp/sync_a", "/tmp/sync_a"))
    }

    @Test
    fun validatePathsRejectsDestInsideSource() {
        assertNotNull(SyncLogic.validatePaths("/tmp/sync_a", "/tmp/sync_a/sub"))
    }

    @Test
    fun validatePathsRejectsSourceInsideDest() {
        assertNotNull(SyncLogic.validatePaths("/tmp/sync_a/sub", "/tmp/sync_a"))
    }

    @Test
    fun validatePathsAcceptsSiblingsAndSimilarPrefix() {
        assertNull(SyncLogic.validatePaths("/tmp/sync_a", "/tmp/sync_b"))
        assertNull(SyncLogic.validatePaths("/tmp/sync", "/tmp/sync2"))
    }

    @Test
    fun deleteDetection() {
        assertTrue(SyncLogic.isDeleteRequested(listOf("--delete")))
        assertTrue(SyncLogic.isDeleteRequested(listOf("--delete-after")))
        assertTrue(SyncLogic.isDeleteRequested(listOf("--del")))
        assertFalse(SyncLogic.isDeleteRequested(listOf("--delay-updates")))
        assertFalse(SyncLogic.isDeleteRequested(listOf("--exclude=--delete")))
        assertFalse(SyncLogic.isDeleteRequested(listOf("-av", "--progress")))
    }

    @Test
    fun checksumDetection() {
        assertTrue(SyncLogic.isChecksumRequested(listOf("-c")))
        assertTrue(SyncLogic.isChecksumRequested(listOf("-avc")))
        assertTrue(SyncLogic.isChecksumRequested(listOf("--checksum")))
        assertFalse(SyncLogic.isChecksumRequested(listOf("--no-checksum")))
        assertFalse(SyncLogic.isChecksumRequested(listOf("--exclude=abc")))
        assertFalse(SyncLogic.isChecksumRequested(listOf("-av", "--progress")))
    }

    @Test
    fun progressLineDetection() {
        assertTrue(SyncLogic.isProgressLine("294,912   5%  108.34kB/s    0:00:45"))
        assertTrue(SyncLogic.isProgressLine("  5,242,880 100%  108.50kB/s    0:00:47 (xfr#1, to-chk=0/5)"))
        assertTrue(SyncLogic.isProgressLine("(xfr#1, to-chk=0/5)"))
        assertFalse(SyncLogic.isProgressLine("100% done.txt"))
        assertFalse(SyncLogic.isProgressLine("sending incremental file list"))
    }
}
