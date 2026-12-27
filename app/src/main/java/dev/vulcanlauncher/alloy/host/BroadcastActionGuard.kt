package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.model.GenericIntentValidator

/**
 * Pure-JVM validator for `SEND_BROADCAST` touch-action targets.
 *
 * Widget documents are untrusted input (imported from links/marketplace). A `sendBroadcast`
 * with an arbitrary action string can trigger any manifest-registered receiver on the device,
 * including system receivers and Alloy's own internal ones. This guard rejects:
 * - blank actions or actions containing ISO control characters,
 * - actions in the `android.*` / `com.android.*` namespaces (system-internal broadcasts),
 * - Alloy's own `dev.vulcanlauncher.alloy.*` actions (prevents self-triggering loops),
 * - actions on [GenericIntentValidator.DENIED_INTENT_ACTIONS] (CALL, FACTORY_RESET, etc.).
 */
object BroadcastActionGuard {
    private val BLOCKED_PREFIXES =
        listOf(
            "android.",
            "com.android.",
            "dev.vulcanlauncher.alloy.",
        )

    fun isAllowed(action: String): Boolean {
        val clean = action.trim()
        if (clean.isEmpty()) return false
        if (clean.any { it.isISOControl() }) return false
        if (BLOCKED_PREFIXES.any { clean.startsWith(it, ignoreCase = true) }) return false
        if (GenericIntentValidator.DENIED_INTENT_ACTIONS.any { it.equals(clean, ignoreCase = true) }) return false
        return true
    }
}
