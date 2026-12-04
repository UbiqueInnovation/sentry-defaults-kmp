package ch.ubique.libs.sentry

import io.sentry.kotlin.multiplatform.Sentry
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class CaptureFingerprintTest {
	@Test
	fun fingerprintAppliesToOneCapture() {
		val dsn = "https://public@localhost/1"
		val parts = listOf("api", "link.result", "invalid_client")
		val captured = mutableListOf<List<*>>()
		val contexts = mutableListOf<Map<*, *>>()
		initialize(false, "test", 0, null, dsn, true, beforeSend = { event ->
			val serialized = event.serialize()
			captured.add(serialized["fingerprint"] as? List<*> ?: emptyList<String>())
			contexts.add(serialized["contexts"] as? Map<*, *> ?: emptyMap<String, Any>())
			null
		}, configuration = {})
		try {
			Sentry.captureException(Exception("first")) { scope ->
				scope.setEventFingerprint(parts)
				scope.setContext("other", mapOf("key" to "value"))
			}
			Sentry.captureException(Exception("second"))
			assertEquals<List<List<*>>>(listOf(parts, emptyList<String>()), captured)
			assertTrue(contexts.none { FINGERPRINT_CONTEXT in it })
			assertEquals(mapOf("key" to "value"), contexts.first()["other"])
		} finally {
			Sentry.close()
		}
	}
}
