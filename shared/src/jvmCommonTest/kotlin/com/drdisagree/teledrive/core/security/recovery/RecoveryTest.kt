package com.drdisagree.teledrive.core.security.recovery

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RecoveryTest {

    @Test
    fun `masked gmail is first two, four stars, last one`() {
        assertEquals("ri****8@gmail.com", MaskedGmail.mask("ritom12345678@gmail.com"))
        assertEquals("ab****d@gmail.com", MaskedGmail.mask("abcd@gmail.com"))
        assertEquals("a****c@gmail.com", MaskedGmail.mask("abc@gmail.com"))
        assertEquals("a****b@gmail.com", MaskedGmail.mask("ab@gmail.com"))
        assertEquals("a****@gmail.com", MaskedGmail.mask("a@gmail.com"))
        assertEquals("****", MaskedGmail.mask("not-an-email"))
        // The middle of the address never survives masking.
        assertFalse("tom123" in MaskedGmail.mask("ritom12345678@gmail.com"))
    }

    @Test
    fun `gmail shape check`() {
        assertTrue(MaskedGmail.isPlausibleGmail("some.one@gmail.com"))
        assertTrue(MaskedGmail.isPlausibleGmail("  SomeOne@Gmail.com "))
        assertFalse(MaskedGmail.isPlausibleGmail("someone@yahoo.com"))
        assertFalse(MaskedGmail.isPlausibleGmail("@gmail.com"))
        assertFalse(MaskedGmail.isPlausibleGmail("some one@gmail.com"))
        assertFalse(MaskedGmail.isPlausibleGmail(".some@gmail.com"))
        assertFalse(MaskedGmail.isPlausibleGmail("some..one@gmail.com"))
        assertFalse(MaskedGmail.isPlausibleGmail(""))
    }

    @Test
    fun `setup advances only in order and completes after all three`() {
        var state = SetupState()
        // Out-of-order verifications do nothing.
        state = state.onTelegramVerified()
        assertEquals(SetupStep.GMAIL, state.step)
        state = state.onAuthenticatorVerified()
        assertEquals(SetupStep.GMAIL, state.step)
        assertFalse(state.complete)

        state = state.onGmailVerified()
        assertEquals(SetupStep.TELEGRAM, state.step)
        state = state.onAuthenticatorVerified() // still cannot skip Telegram
        assertEquals(SetupStep.TELEGRAM, state.step)

        state = state.onTelegramVerified()
        assertEquals(SetupStep.AUTHENTICATOR, state.step)
        assertFalse(state.complete)

        state = state.onAuthenticatorVerified()
        assertEquals(SetupStep.DONE, state.step)
        assertTrue(state.complete)
    }

    @Test
    fun `changing gmail restarts setup`() {
        val state = SetupState().onGmailVerified().onTelegramVerified()
        val reset = state.onGmailChanged()
        assertEquals(SetupStep.GMAIL, reset.step)
        assertFalse(reset.gmailVerified)
        assertFalse(reset.telegramVerified)
        assertFalse(reset.complete)
    }

    @Test
    fun `gate never bricks existing users and blocks new enable without backend`() {
        val unavailable = RecoveryAvailability.Unavailable("not yet")
        // Already enabled (recovery-code user): untouched in every case.
        assertEquals(
            RecoveryGateDecision.LEGACY_ALREADY_ENABLED,
            RecoveryGate.decide(alreadyEnabled = true, setupComplete = false, unavailable),
        )
        assertEquals(
            RecoveryGateDecision.LEGACY_ALREADY_ENABLED,
            RecoveryGate.decide(
                alreadyEnabled = true,
                setupComplete = false,
                RecoveryAvailability.Available,
            ),
        )
        // New enable, backend not live: blocked even if setup somehow done.
        assertEquals(
            RecoveryGateDecision.BACKEND_UNAVAILABLE,
            RecoveryGate.decide(alreadyEnabled = false, setupComplete = true, unavailable),
        )
        // New enable, backend live, setup missing: setup first.
        assertEquals(
            RecoveryGateDecision.SETUP_REQUIRED,
            RecoveryGate.decide(
                alreadyEnabled = false,
                setupComplete = false,
                RecoveryAvailability.Available,
            ),
        )
        // New enable, backend live, setup complete: allowed.
        assertEquals(
            RecoveryGateDecision.ALLOWED,
            RecoveryGate.decide(
                alreadyEnabled = false,
                setupComplete = true,
                RecoveryAvailability.Available,
            ),
        )
    }

    @Test
    fun `unavailable backend fails closed, never fakes success`() = runBlocking {
        assertTrue(UnavailableRecoveryBackend.availability is RecoveryAvailability.Unavailable)
        assertEquals(null, UnavailableRecoveryBackend.telegramBotUsername)
        assertFalse(UnavailableRecoveryBackend.setupStatus().complete)
        val calls: List<suspend () -> Unit> = listOf(
            { UnavailableRecoveryBackend.sendGmailCode("a@gmail.com", RecoveryPurpose.SETUP) },
            { UnavailableRecoveryBackend.verifyGmailCode("a@gmail.com", "123456", RecoveryPurpose.SETUP) },
            { UnavailableRecoveryBackend.sendTelegramCode(RecoveryPurpose.SETUP) },
            { UnavailableRecoveryBackend.verifyTelegramCode("123456", RecoveryPurpose.SETUP) },
            { UnavailableRecoveryBackend.beginAuthenticatorEnrollment("a****b@gmail.com") },
            { UnavailableRecoveryBackend.verifyAuthenticatorCode("123456", RecoveryPurpose.SETUP) },
            { UnavailableRecoveryBackend.completeSetup() },
            { UnavailableRecoveryBackend.startRecovery("111111", "222222", "333333") },
            { UnavailableRecoveryBackend.beginAuthenticatorReset("111111", "222222") },
            { UnavailableRecoveryBackend.confirmAuthenticatorReset("333333") },
            { UnavailableRecoveryBackend.recoveryStatus("id") },
            { UnavailableRecoveryBackend.cancelRecovery("id") },
            { UnavailableRecoveryBackend.finishRecovery("id") },
            { UnavailableRecoveryBackend.startDecryptVerification("1", "2", "3") },
            { UnavailableRecoveryBackend.finishDecryptVerification("id") },
            { UnavailableRecoveryBackend.startChangeRecoveryGmail("a@gmail.com", "2", "3", "hidden") },
            { UnavailableRecoveryBackend.finishChangeRecoveryGmail("id") },
        )
        for (call in calls) {
            try {
                call()
                fail("unavailable backend must throw")
            } catch (expected: RecoveryUnavailableException) {
                // expected
            }
        }
    }

    @Test
    fun `24 hour wait uses server time, not device clock`() {
        val serverNow = 1_000_000_000L
        val request = RecoveryRequest(
            requestId = "r1",
            readyAtEpochMs = serverNow + RecoveryWait.WAIT_MS,
            serverNowEpochMs = serverNow,
            gmailWarningSent = true,
            telegramWarningSent = true,
        )
        val deviceAtResponse = 5_000L // device clock wildly different
        assertEquals(
            RecoveryWait.WAIT_MS,
            RecoveryWait.remainingMs(request, deviceAtResponse, deviceAtResponse),
        )
        assertFalse(RecoveryWait.isReady(request, deviceAtResponse, deviceAtResponse))
        // 23h59m later on the device: still waiting.
        val almost = deviceAtResponse + RecoveryWait.WAIT_MS - 60_000L
        assertEquals(60_000L, RecoveryWait.remainingMs(request, deviceAtResponse, almost))
        assertFalse(RecoveryWait.isReady(request, deviceAtResponse, almost))
        // Full 24h later: ready, and never negative after that.
        val done = deviceAtResponse + RecoveryWait.WAIT_MS
        assertTrue(RecoveryWait.isReady(request, deviceAtResponse, done))
        assertEquals(0L, RecoveryWait.remainingMs(request, deviceAtResponse, done + 999_999L))
    }

    @Test
    fun `countdown and resend formatting`() {
        assertEquals("24:00:00", RecoveryWait.formatCountdown(RecoveryWait.WAIT_MS))
        assertEquals("23:59:12", RecoveryWait.formatCountdown(23 * 3600_000L + 59 * 60_000L + 12_000L))
        assertEquals("00:00:00", RecoveryWait.formatCountdown(0L))
        assertEquals("01:00", ResendCooldown.format(60_000L))
        assertEquals("00:42", ResendCooldown.format(42_000L))
        assertEquals("00:00", ResendCooldown.format(0L))
    }

    @Test
    fun `resend cooldown`() {
        assertTrue(ResendCooldown.canResend(null, nowEpochMs = 0L))
        assertFalse(ResendCooldown.canResend(lastSentAtEpochMs = 1_000L, nowEpochMs = 1_000L))
        assertFalse(ResendCooldown.canResend(lastSentAtEpochMs = 1_000L, nowEpochMs = 60_999L))
        assertTrue(ResendCooldown.canResend(lastSentAtEpochMs = 1_000L, nowEpochMs = 61_000L))
    }

    @Test
    fun `otp entry keeps six digits only`() {
        assertEquals("123456", OtpEntry.sanitize("12 34-56"))
        assertEquals("123456", OtpEntry.sanitize("123456789"))
        assertEquals("12", OtpEntry.sanitize("a1b2"))
        // Bangla/Hindi keyboard digits must become ASCII, or a
        // correct-looking code fails the server hash check.
        assertEquals("123456", OtpEntry.sanitize("১২৩৪৫৬"))
        assertEquals("123456", OtpEntry.sanitize("१२३४५६"))
        assertFalse(OtpEntry.isComplete("১২৩৪৫৬"))
        assertTrue(OtpEntry.isComplete("123456"))
        assertFalse(OtpEntry.isComplete("12345"))
        assertFalse(OtpEntry.isComplete("12345a"))
    }

    @Test
    fun `decrypt old files needs all three factors and the 24 hour wait`() {
        assertFalse(DecryptOldFilesGate.canStart(false, true, true))
        assertFalse(DecryptOldFilesGate.canStart(true, false, true))
        assertFalse(DecryptOldFilesGate.canStart(true, true, false))
        assertTrue(DecryptOldFilesGate.canStart(true, true, true))
        val serverNow = 1_000_000_000L
        val request = RecoveryRequest("d1", serverNow + RecoveryWait.WAIT_MS, serverNow, true, true)
        assertFalse(DecryptOldFilesGate.canDecrypt(request, 0L, RecoveryWait.WAIT_MS - 1))
        assertTrue(DecryptOldFilesGate.canDecrypt(request, 0L, RecoveryWait.WAIT_MS))
        val progress = DecryptOldFilesProgress(total = 4, completed = 3, failed = 1)
        assertEquals(1f, progress.fraction)
        assertTrue(progress.finished)
    }

    @Test
    fun `change gmail hacker with logged in phone is blocked without local proof`() {
        // Hacker: unlocked logged-in phone, even with new Gmail + Telegram +
        // Authenticator codes, but no Hidden password.
        assertFalse(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = true, newGmailVerified = true,
                telegramVerified = true, authenticatorVerified = true,
                hiddenSetup = true, appLockSetup = true,
                localProofVerified = LocalProofKind.NONE,
            )
        )
        // App-lock proof does not substitute for Hidden proof.
        assertFalse(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = true, newGmailVerified = true,
                telegramVerified = true, authenticatorVerified = true,
                hiddenSetup = true, appLockSetup = true,
                localProofVerified = LocalProofKind.APP_LOCK,
            )
        )
        // Owner with Hidden proof passes; any single factor failure blocks.
        assertTrue(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = true, newGmailVerified = true,
                telegramVerified = true, authenticatorVerified = true,
                hiddenSetup = true, appLockSetup = true,
                localProofVerified = LocalProofKind.HIDDEN,
            )
        )
        assertFalse(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = true, newGmailVerified = true,
                telegramVerified = false, authenticatorVerified = true,
                hiddenSetup = true, appLockSetup = false,
                localProofVerified = LocalProofKind.HIDDEN,
            )
        )
        // No Hidden: App lock proof required. Neither set up: three factors.
        assertEquals(LocalProofKind.APP_LOCK, ChangeRecoveryGmailGate.requiredLocalProof(false, true))
        assertEquals(LocalProofKind.NONE, ChangeRecoveryGmailGate.requiredLocalProof(false, false))
        assertFalse(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = false, newGmailVerified = true,
                telegramVerified = true, authenticatorVerified = true,
            )
        )
        assertTrue(
            ChangeRecoveryGmailGate.canStart(
                appLoggedIn = true, newGmailVerified = true,
                telegramVerified = true, authenticatorVerified = true,
            )
        )
    }
}
