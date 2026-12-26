package com.simohypers.limusic.kotlinytmusicscraper

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSLocale
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNotConnectedToInternet
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.languageCode

actual fun getCountry(): String = NSLocale.currentLocale.countryCode ?: ""

actual fun getLanguage(): String = NSLocale.currentLocale.languageCode

/** The NSURLError codes where the request never left the device (offline, no DNS, nothing listening). */
private val neverSentCodes = setOf(NSURLErrorNotConnectedToInternet, NSURLErrorCannotFindHost, NSURLErrorCannotConnectToHost)

/**
 * Darwin surfaces every failure as a [DarwinHttpRequestException], so the NSError code decides.
 * A timeout (−1001) or a dropped connection (−1005) may have sent the request, so they stay false.
 */
actual fun isConnectFailure(e: Throwable): Boolean =
    generateSequence(e) { it.cause }.take(8).any {
        it is DarwinHttpRequestException && it.origin.domain == NSURLErrorDomain && it.origin.code in neverSentCodes
    }
