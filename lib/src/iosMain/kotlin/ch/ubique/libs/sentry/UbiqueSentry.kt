package ch.ubique.libs.sentry

import cocoapods.Sentry.SentryEvent
import cocoapods.Sentry.SentryHttpStatusCodeRange
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryPlatformOptions
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNumber
import kotlin.time.Instant

/**
 * @param isProduction true if this is a production build, i.e. public release.
 * @param environment current environment (e.g. "debug", "dev", "prod").
 * @param buildTimestamp build timestamp in milliseconds since epoch.
 * @param vcsBranch current VCS branch name.
 * @param dsn optional Sentry DSN, if not provided, it will be read from the application's manifest.
 */
@OptIn(ExperimentalForeignApi::class)
fun initialize(
	isProduction: Boolean,
	environment: String,
	buildTimestamp: Long,
	vcsBranch: String?,
	dsn: String?,
) {
	initialize(
		isProduction = isProduction,
		environment = environment,
		buildTimestamp = buildTimestamp,
		vcsBranch = vcsBranch,
		dsn = dsn,
		isEnabled = UbiqueSentry.isEnabled,
		beforeSend = { event -> event },
		configuration = {},
	)
}

/**
 * @param isProduction true if this is a production build, i.e. public release.
 * @param environment current environment (e.g. "debug", "dev", "prod").
 * @param buildTimestamp build timestamp in milliseconds since epoch.
 * @param vcsBranch current VCS branch name.
 * @param dsn optional Sentry DSN, if not provided, it will be read from the application's manifest.
 * @param isEnabled if Sentry should be immediately enabled, defaults to true.
 * @param beforeSend callback to modify a SentryEvent.
 * @param configuration callback for further customizations to the SentryAndroidOptions.
 */
@OptIn(ExperimentalForeignApi::class)
fun initialize(
	isProduction: Boolean,
	environment: String,
	buildTimestamp: Long,
	vcsBranch: String?,
	dsn: String?,
	isEnabled: Boolean,
	beforeSend: (event: SentryEvent) -> SentryEvent?,
	configuration: (SentryPlatformOptions) -> Unit,
) {
	UbiqueSentry.isEnabled = isEnabled

	Sentry.initWithPlatformOptions { options ->
		dsn?.let { options.dsn = it }

		options.environment = environment

		options.enableAutoSessionTracking = false

		// opt-out from attaching a stacktrace to non-error events
		options.attachStacktrace = false

		options.beforeSend = beforeSend@{ event ->
			if (event == null || !isEnabled) {
				return@beforeSend null
			}

			event.removeIdentifiers()
			event.addBuildTags(buildTimestamp, vcsBranch)

			event.applyCaptureFingerprint()
			beforeSend(event)
		}

		if (isProduction) {
			options.enableAutoBreadcrumbTracking = false
			options.maxBreadcrumbs = 1UL
		}

		// disable performance tracing on prod
		options.tracesSampleRate = if (!isProduction) NSNumber(1.0) else null

		if (isProduction) {
			options.enableTracing = false
			options.enableNetworkBreadcrumbs = false
			options.enableCaptureFailedRequests = false
		} else {
			options.enableTracing = true
			options.enableNetworkBreadcrumbs = false
			options.enableCaptureFailedRequests = false  // Track 4xx - 5xx network errors
			options.failedRequestStatusCodes = listOf(SentryHttpStatusCodeRange(min = 400, max = 599))
		}

		configuration(options)
	}
}

@OptIn(ExperimentalForeignApi::class)
internal fun SentryEvent.removeIdentifiers() {
	user?.userId = null

	// Assign the filtered context back to the Cocoa event so serialization sees the changes.
	val sanitizedContext = context?.toMutableMap() ?: return
	(sanitizedContext["app"] as? Map<*, *>)?.let { app ->
		sanitizedContext["app"] = app.filterKeys { it != "device_app_hash" }
	}
	(sanitizedContext["device"] as? Map<*, *>)?.let { device ->
		sanitizedContext["device"] = device.filterKeys { it != "id" && it != "boot_time" }
	}
	context = sanitizedContext
}

@OptIn(ExperimentalForeignApi::class)
internal fun SentryEvent.addBuildTags(buildTimestamp: Long, vcsBranch: String?) {
	val buildTags = buildMap {
		buildTimestamp.takeIf { it != 0L }?.let {
			put("build.datetime", Instant.fromEpochMilliseconds(it).toString())
			put("build.timestamp", it.toString())
		}
		vcsBranch?.let {
			put("vcs.branch", it)
		}
	}
	if (buildTags.isNotEmpty()) {
		tags = tags.orEmpty() + buildTags
	}
}

@OptIn(ExperimentalForeignApi::class)
internal fun SentryEvent.applyCaptureFingerprint() {
	val marker = context?.get(FINGERPRINT_CONTEXT) ?: return
	context = context.orEmpty() - FINGERPRINT_CONTEXT
	readFingerprint(marker)?.let { fingerprint = it }
}
