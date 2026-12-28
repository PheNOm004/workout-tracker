package com.lsing.timego.ui.routines

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestoreFileNameTest {

    @Test
    fun `extractBackupFileName strips storage provider prefixes and paths`() {
        assertEquals(
            "timego-backup-2026-12-28.db",
            extractBackupFileName("primary:Download/timego-backup-2026-12-28.db"),
        )
        assertEquals(
            "timego-backup.db",
            extractBackupFileName("/storage/emulated/0/Backups/timego-backup.db"),
        )
        assertEquals(
            "backup.db",
            extractBackupFileName("document:backup.db"),
        )
        assertEquals(
            "plain.db",
            extractBackupFileName("plain.db"),
        )
    }

    @Test
    fun `extractBackupFileName returns null for blank or empty segments`() {
        assertNull(extractBackupFileName(null))
        assertNull(extractBackupFileName(""))
        assertNull(extractBackupFileName("   "))
        assertNull(extractBackupFileName("primary:"))
        assertNull(extractBackupFileName("Download/"))
    }
}
