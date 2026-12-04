package ch.ubique.libs.sentry

import cocoapods.Sentry.SentryEvent
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSJSONSerialization
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
class IdentifierRedactionTest {
	@Test
	fun serializedEventOmitsDeviceIdentifiers() {
		// Decode with Foundation to exercise Cocoa-backed dictionaries in the event.
		val json = NSString.create(string = """
			{
				"app": {"device_app_hash": "test-hash", "app_version": "1.0"},
				"device": {"id": "test-device", "boot_time": "test-time", "model": "iPhone"},
				"os": {"name": "iOS"}
			}
		""".trimIndent())
		val data = checkNotNull(json.dataUsingEncoding(NSUTF8StringEncoding))
		@Suppress("UNCHECKED_CAST")
		val cocoaContext = NSJSONSerialization.JSONObjectWithData(data, options = 0uL, error = null)
			as Map<Any?, *>
		val event = SentryEvent().apply { context = cocoaContext }

		event.removeIdentifiers()

		assertEquals(
			mapOf(
				"app" to mapOf("app_version" to "1.0"),
				"device" to mapOf("model" to "iPhone"),
				"os" to mapOf("name" to "iOS"),
			),
			event.serialize()["contexts"],
		)
	}
}
