package ch.ubique.libs.sentry

import io.sentry.Sentry
import io.sentry.SentryOptions
import io.sentry.kotlin.multiplatform.Sentry as SentryKmp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CaptureFingerprintTest {
	@Test
	fun fingerprintAppliesToOneCapture() {
		val dsn = "https://public@localhost/1"
		val parts = listOf("api", "link.result", "invalid_client")
		val captured = mutableListOf<List<*>>()
		val otherContexts = mutableListOf<Any?>()
		val markers = mutableListOf<Any?>()
		Sentry.init { options: SentryOptions ->
			options.dsn = dsn
			options.setBeforeSend { event, _ ->
				event.applyCaptureFingerprint()
				captured.add(event.fingerprints.orEmpty())
				otherContexts.add(event.contexts["other"])
				markers.add(event.contexts[FINGERPRINT_CONTEXT])
				null
			}
		}
		try {
			SentryKmp.captureException(Exception("first")) { scope ->
				scope.setEventFingerprint(parts)
				scope.setContext("other", mapOf("key" to "value"))
			}
			SentryKmp.captureException(Exception("second"))
			assertEquals<List<List<*>>>(listOf(parts, emptyList<String>()), captured)
			assertTrue(markers.all { it == null })
			assertEquals(mapOf("key" to "value"), otherContexts.first())
		} finally {
			SentryKmp.close()
		}
	}
}
