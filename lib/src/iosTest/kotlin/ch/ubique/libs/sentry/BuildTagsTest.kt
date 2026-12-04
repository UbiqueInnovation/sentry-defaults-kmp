package ch.ubique.libs.sentry

import cocoapods.Sentry.SentryEvent
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalForeignApi::class)
class BuildTagsTest {
	@Test
	fun buildTagsPreserveExistingTagsAndReplaceMatchingKeys() {
		val event = SentryEvent().apply {
			tags = mapOf("flow" to "registration", "error_code" to "UNKNOWN", "vcs.branch" to "old")
		}

		event.addBuildTags(buildTimestamp = 1000L, vcsBranch = "main")

		assertEquals(
			mapOf(
				"flow" to "registration",
				"error_code" to "UNKNOWN",
				"vcs.branch" to "main",
				"build.datetime" to "1970-01-01T00:00:01Z",
				"build.timestamp" to "1000",
			),
			event.serialize()["tags"],
		)
	}
}
