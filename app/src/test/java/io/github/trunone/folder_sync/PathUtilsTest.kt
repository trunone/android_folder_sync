package io.github.trunone.folder_sync

import android.content.Context
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.*

class PathUtilsTest {

    @Test
    fun testFileScheme() {
        val mockContext = mock(Context::class.java)
        val mockUri = mock(Uri::class.java)

        `when`(mockUri.scheme).thenReturn("file")
        `when`(mockUri.path).thenReturn("/storage/emulated/0/Download")

        val path = PathUtils.getPath(mockContext, mockUri)
        assertEquals("/storage/emulated/0/Download", path)
    }

    @Test
    fun testParseDocIdKeepsColonsInPath() {
        assertEquals("primary" to "Download/colon:test", PathUtils.parseDocId("primary:Download/colon:test"))
        assertEquals(
            "primary" to "Download/foo:bar/baz:qux",
            PathUtils.parseDocId("primary:Download/foo:bar/baz:qux")
        )
        assertEquals("1A2B-3C4D" to "Backups/2026:01", PathUtils.parseDocId("1A2B-3C4D:Backups/2026:01"))
    }

    @Test
    fun testParseDocIdEdgeCases() {
        assertEquals("primary" to "", PathUtils.parseDocId("primary:"))
        assertEquals("no-colon" to "", PathUtils.parseDocId("no-colon"))
        assertEquals("" to "Download", PathUtils.parseDocId(":Download"))
    }

    @Test
    fun testJoinPath() {
        assertEquals(
            "/storage/emulated/0/Download/colon:test",
            PathUtils.joinPath("/storage/emulated/0", "Download/colon:test")
        )
        assertEquals("/storage/emulated/0", PathUtils.joinPath("/storage/emulated/0/", ""))
        assertEquals("/storage/emulated/0/x", PathUtils.joinPath("/storage/emulated/0/", "/x"))
        assertEquals("/storage/1A2B-3C4D/Backups", PathUtils.joinPath("/storage/1A2B-3C4D", "Backups"))
    }
}
