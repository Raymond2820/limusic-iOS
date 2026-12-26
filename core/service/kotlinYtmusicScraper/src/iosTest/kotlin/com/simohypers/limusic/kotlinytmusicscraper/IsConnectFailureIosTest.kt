package com.simohypers.limusic.kotlinytmusicscraper

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorDomain
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IsConnectFailureIosTest {
    private fun darwin(
        code: Long,
        domain: String? = NSURLErrorDomain,
    ) = DarwinHttpRequestException(NSError.errorWithDomain(domain, code, null))

    @Test
    fun neverSentCodesAreConnectFailures() {
        for (code in listOf(-1009L, -1003L, -1004L)) assertTrue(isConnectFailure(darwin(code)), "code $code")
    }

    @Test
    fun maybeSentCodesAreNot() {
        for (code in listOf(-1001L, -1005L)) assertFalse(isConnectFailure(darwin(code)), "code $code")
    }

    @Test
    fun wrappedCauseCountsOtherDomainDoesNot() {
        assertTrue(isConnectFailure(IllegalStateException("wrapped", darwin(-1009))))
        assertFalse(isConnectFailure(darwin(-1009, domain = "SomeOtherDomain")))
        assertFalse(isConnectFailure(IllegalStateException("plain")))
    }
}
