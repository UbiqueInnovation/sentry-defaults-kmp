package ch.ubique.libs.sentry

import io.sentry.kotlin.multiplatform.Scope

// Sentry KMP 0.26 exposes contexts on capture scopes and fingerprints only on native events.
internal const val FINGERPRINT_CONTEXT = "ch.ubique.sentry.fingerprint"

/** Sets the grouping fingerprint on the scope supplied to a UbiqueSentry capture callback. */
fun Scope.setEventFingerprint(components: List<String>) {
	if (components.isEmpty()) {
		removeContext(FINGERPRINT_CONTEXT)
	} else {
		setContext(FINGERPRINT_CONTEXT, mapOf("components" to components.toList()))
	}
}

internal fun readFingerprint(context: Any?): List<String>? {
	val parts = (context as? Map<*, *>)?.get("components") as? List<*> ?: return null
	if (parts.isEmpty()) return null
	return parts.map { it as? String ?: return null }
}
