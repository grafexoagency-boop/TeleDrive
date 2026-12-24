package com.drdisagree.teledrive.core.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenVaultCryptoTest {

    private val crypto = HiddenVaultCrypto()

    @Test
    fun `seal to public opens only with the private key`() {
        val pair = crypto.generateKeyPair()
        val plain = "secret entry metadata".toByteArray()
        val sealed = crypto.sealToPublic(pair.publicX509, "entry:abc", plain)
        assertArrayEquals(plain, crypto.openWithPrivate(pair.privatePkcs8, "entry:abc", sealed))
        // Wrong info (swapped between entries) must fail.
        assertNull(crypto.openWithPrivate(pair.privatePkcs8, "entry:xyz", sealed))
        // Wrong private key must fail.
        val other = crypto.generateKeyPair()
        assertNull(crypto.openWithPrivate(other.privatePkcs8, "entry:abc", sealed))
    }

    @Test
    fun `tampered sealed blob fails`() {
        val pair = crypto.generateKeyPair()
        val sealed = crypto.sealToPublic(pair.publicX509, "file-key:1", ByteArray(32) { it.toByte() })
        val tampered = sealed.copyOf()
        tampered[tampered.size - 3] = (tampered[tampered.size - 3] + 1).toByte()
        assertNull(crypto.openWithPrivate(pair.privatePkcs8, "file-key:1", tampered))
        assertNull(crypto.openWithPrivate(pair.privatePkcs8, "file-key:1", sealed.copyOf(10)))
        assertNull(crypto.openWithPrivate(pair.privatePkcs8, "file-key:1", ByteArray(0)))
    }

    @Test
    fun `entry id is deterministic per file identity, not per name`() {
        val a = HiddenVaultCrypto.entryId(7L, "file-1", "hash-a")
        assertEquals(a, HiddenVaultCrypto.entryId(7L, "file-1", "hash-a"))
        // Same content in a different file (different folder) is a different entry.
        assertNotEquals(a, HiddenVaultCrypto.entryId(7L, "file-2", "hash-a"))
        // Same file, changed content is a different entry.
        assertNotEquals(a, HiddenVaultCrypto.entryId(7L, "file-1", "hash-b"))
        // Different account is a different entry.
        assertNotEquals(a, HiddenVaultCrypto.entryId(8L, "file-1", "hash-a"))
    }

    private fun entry(id: String, docId: Long, createdAt: Long = 1L) =
        HiddenVaultDoc.EntryDoc(
            docId,
            HiddenEntryRecord(
                id = id, name = "$id.jpg", mimeType = "image/jpeg",
                category = "IMAGE", sizeBytes = 10, plainHash = "h-$id",
                messageId = docId + 1000, remoteFileId = "r-$id",
                wrappedFileKey = "w", createdAt = createdAt, sourceFileId = "src-$id"
            )
        )

    @Test
    fun `two devices hiding at once merge without entry loss`() {
        // Device A and B both append entry documents; neither overwrites.
        val merged = mergeHiddenDocs(
            listOf(entry("a", 10), entry("b", 11), entry("c", 12))
        )
        assertEquals(setOf("a", "b", "c"), merged.entries.map { it.id }.toSet())
        assertTrue(merged.duplicateDocs.isEmpty())
        assertTrue(merged.deadEntryDocs.isEmpty())
    }

    @Test
    fun `tombstone wins over entry from any device`() {
        val merged = mergeHiddenDocs(
            listOf(
                entry("a", 10),
                entry("b", 11),
                HiddenVaultDoc.TombstoneDoc(12, HiddenTombstoneRecord("a", 99L))
            )
        )
        assertEquals(listOf("b"), merged.entries.map { it.id })
        assertEquals(listOf("a"), merged.deadEntryDocs.map { it.record.id })
        assertTrue("a" in merged.tombstonedIds)
    }

    @Test
    fun `re-hide after unhide survives its old tombstone`() {
        // Unhide tombstones the entry; hiding the same phone file
        // again writes a NEW entry under the same deterministic id,
        // created after the tombstone. It must stay live, and only
        // the old copy is dead.
        val merged = mergeHiddenDocs(
            listOf(
                entry("a", 10, createdAt = 100L),
                HiddenVaultDoc.TombstoneDoc(12, HiddenTombstoneRecord("a", 200L)),
                entry("a", 20, createdAt = 300L)
            ),
            locallyTombstoned = setOf("a")
        )
        assertEquals(1, merged.entries.size)
        assertEquals(1020L, merged.entries.single().messageId)
        assertEquals(listOf(10L), merged.deadEntryDocs.map { it.docMessageId })
    }

    @Test
    fun `duplicate entry docs keep the smallest document id deterministically`() {
        val merged = mergeHiddenDocs(listOf(entry("a", 20), entry("a", 15), entry("a", 18)))
        assertEquals(1, merged.entries.size)
        assertEquals(1015L, merged.entries.single().messageId)
        assertEquals(listOf(18L, 20L), merged.duplicateDocs.map { it.docMessageId }.sorted())
    }

    @Test
    fun `local rollback guard keeps deleted entries deleted`() {
        // Old entry document reappears (replay), tombstone document gone,
        // but this phone remembers the deletion.
        val merged = mergeHiddenDocs(
            listOf(entry("a", 10), entry("b", 11)),
            locallyTombstoned = setOf("a")
        )
        assertEquals(listOf("b"), merged.entries.map { it.id })
    }

    @Test
    fun `orphan documents collect cleanup message ids`() {
        val merged = mergeHiddenDocs(
            listOf(
                entry("a", 10),
                HiddenVaultDoc.OrphanDoc(11, HiddenOrphanRecord(555L, 1L)),
                HiddenVaultDoc.OrphanDoc(12, HiddenOrphanRecord(555L, 2L)),
                HiddenVaultDoc.OrphanDoc(13, HiddenOrphanRecord(777L, 3L))
            )
        )
        assertEquals(listOf(555L, 777L), merged.orphanMessageIds.sorted())
        assertEquals(1, merged.entries.size)
    }

    @Test
    fun `wrong recovery code does not open the key backup`() {
        val codec = KeyBackupCodec(PassphraseKdf(), StreamCrypto())
        val pair = crypto.generateKeyPair()
        val payload = pair.privatePkcs8
        val blob = codec.encode(payload, "ABCDE-FGHJK-MNPQR-STUVW".toCharArray(), null)
        assertArrayEquals(
            payload,
            codec.decode(blob, "ABCDE-FGHJK-MNPQR-STUVW".toCharArray())
        )
        assertNull(codec.decode(blob, "ZZZZZ-ZZZZZ-ZZZZZ-ZZZZZ".toCharArray()))
        val tampered = blob.copyOf()
        tampered[tampered.size - 2] = (tampered[tampered.size - 2] + 1).toByte()
        assertNull(codec.decode(tampered, "ABCDE-FGHJK-MNPQR-STUVW".toCharArray()))
    }
}
