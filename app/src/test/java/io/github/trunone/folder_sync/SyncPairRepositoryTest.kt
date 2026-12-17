package io.github.trunone.folder_sync

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.*

class SyncPairRepositoryTest {

    @Test
    fun testSyncPairSerialization() {
        val mockContext = mock(Context::class.java)
        val mockPrefs = mock(SharedPreferences::class.java)
        val mockEditor = mock(SharedPreferences.Editor::class.java)

        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor)

        val pair = SyncPair(
            id = "test-id",
            name = "Test Pair",
            sourceUri = "content://source",
            destUri = "content://dest",
            useHash = true,
            rsyncArgs = "-av --progress"
        )

        // Mock getting empty list
        `when`(mockPrefs.getString("sync_pairs", "[]")).thenReturn("[]")

        // Save
        SyncPairRepository.saveSyncPair(mockContext, pair)

        verify(mockEditor).putString(eq("sync_pairs"), anyString())
        verify(mockEditor).apply()
    }

    @Test
    fun testRoundTripSerialization() {
        val pairs = listOf(
            SyncPair(
                id = "1",
                name = "a -> b",
                sourceUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2Fsrc",
                destUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2Fdst",
                useHash = true,
                rsyncArgs = "-av --progress --exclude=\"with space.txt\""
            ),
            SyncPair(
                id = "2",
                name = "c -> d",
                sourceUri = "content://x",
                destUri = "content://y",
                useHash = false,
                rsyncArgs = ""
            )
        )
        assertEquals(pairs, parseSyncPairs(serializeSyncPairs(pairs)))
    }

    @Test
    fun testParseLegacyPairWithoutRsyncArgs() {
        val json = "[{\"id\":\"1\",\"name\":\"n\",\"sourceUri\":\"s\",\"destUri\":\"d\",\"useHash\":true}]"
        val parsed = parseSyncPairs(json)
        assertEquals(1, parsed.size)
        assertEquals("", parsed[0].rsyncArgs)
        assertEquals(true, parsed[0].useHash)
    }
}
