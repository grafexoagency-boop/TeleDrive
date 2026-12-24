package com.drdisagree.teledrive.core.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpTest {

    // RFC 6238 Appendix B secret (ASCII), SHA-1.
    private val rfcSecret = "12345678901234567890".toByteArray(Charsets.US_ASCII)

    @Test
    fun `rfc6238 sha1 vectors (8 digit)`() {
        val vectors = listOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130",
        )
        for ((time, expected) in vectors) {
            assertEquals("T=$time", expected, Totp.totp(rfcSecret, time, digits = 8))
        }
    }

    @Test
    fun `six digit code is the low six digits, zero padded`() {
        assertEquals("287082", Totp.totp(rfcSecret, 59L))
        assertEquals("081804", Totp.totp(rfcSecret, 1111111109L))
    }

    @Test
    fun `verify accepts current and neighbouring step, rejects others`() {
        val code = Totp.totp(rfcSecret, 59L)
        assertTrue(Totp.verify(rfcSecret, code, 59L))
        assertTrue(Totp.verify(rfcSecret, code, 59L + 30L)) // one step late
        assertTrue(Totp.verify(rfcSecret, code, 59L - 30L)) // one step early
        assertFalse(Totp.verify(rfcSecret, code, 59L + 90L))
        assertFalse(Totp.verify(rfcSecret, "000000", 59L))
        assertFalse(Totp.verify(rfcSecret, "12345", 59L))
        assertFalse(Totp.verify(rfcSecret, "abcdef", 59L))
        assertFalse(Totp.verify(rfcSecret, "", 59L))
    }

    @Test
    fun `base32 rfc4648 vectors and round trip`() {
        assertEquals("MY", Totp.base32Encode("f".toByteArray()))
        assertEquals("MZXQ", Totp.base32Encode("fo".toByteArray()))
        assertEquals("MZXW6", Totp.base32Encode("foo".toByteArray()))
        assertEquals("MZXW6YQ", Totp.base32Encode("foob".toByteArray()))
        assertEquals("MZXW6YTB", Totp.base32Encode("fooba".toByteArray()))
        assertEquals("MZXW6YTBOI", Totp.base32Encode("foobar".toByteArray()))
        assertEquals(
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
            Totp.base32Encode(rfcSecret),
        )
        assertArrayEquals(rfcSecret, Totp.base32Decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        // Grouped / lower-case input (as pasted from the setup key) decodes too.
        assertArrayEquals(
            rfcSecret,
            Totp.base32Decode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq"),
        )
    }

    @Test
    fun `setup key grouping and masking`() {
        val secret = Totp.base32Encode(rfcSecret)
        assertEquals("GEZD GNBV GY3T QOJQ GEZD GNBV GY3T QOJQ", Totp.groupedSetupKey(secret))
        assertEquals("GEZD GNBV •••• •••• •••• •••• •••• ••••", Totp.maskedSetupKey(secret))
    }

    @Test
    fun `otpauth uri uses Megh Drive issuer and masked gmail account`() {
        val uri = Totp.otpauthUri(Totp.base32Encode(rfcSecret), "ri****8@gmail.com")
        // URLEncoder leaves '*' as-is; ':' and '@' are percent-encoded.
        assertTrue(uri.startsWith("otpauth://totp/Megh%20Drive%3Ari****8%40gmail.com?"))
        assertTrue("secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" in uri)
        assertTrue("issuer=Megh%20Drive" in uri)
        assertTrue("algorithm=SHA1" in uri)
        assertTrue("digits=6" in uri)
        assertTrue("period=30" in uri)
        // The full Gmail must never be in the URI.
        assertFalse("ritom" in uri.lowercase())
    }

    @Test
    fun `generated secret is 160 bit and encodes to 32 base32 chars`() {
        val secret = Totp.generateSecret()
        assertEquals(20, secret.size)
        assertEquals(32, Totp.base32Encode(secret).length)
    }
}
