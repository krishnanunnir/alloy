package dev.vulcanlauncher.alloy.model

import java.util.Locale

data class ValidatedGenericIntent(
    val action: String,
    val dataUri: String?,
    val packageName: String?,
    val className: String?,
    val extras: Map<String, String>,
    val flags: Int,
)

sealed class IntentValidationResult {
    data class Allowed(val spec: ValidatedGenericIntent) : IntentValidationResult()

    data class Refused(val reason: String) : IntentValidationResult()
}

/**
 * Pure-JVM security validator for untrusted `LAUNCH_INTENT` widget touch actions.
 *
 * Enforces the trust boundary for documents imported from a marketplace or shared link:
 * - Activities only (enforced at launch via `startActivity` + `resolveActivity`).
 * - Never targets Alloy's own non-exported components or internal action strings.
 * - Strips all `content:` / `file:` URI permission grant flags.
 * - Refuses dangerous actions listed in [DENIED_INTENT_ACTIONS].
 */
object GenericIntentValidator {
    const val ALLOY_PACKAGE_NAME = "dev.vulcanlauncher.alloy"

    // Only MainActivity is an exported Activity in Alloy's AndroidManifest.
    val EXPORTED_OWN_ACTIVITIES: Set<String> =
        setOf(
            "dev.vulcanlauncher.alloy.ui.MainActivity",
        )

    const val FLAG_ACTIVITY_NEW_TASK = 0x10000000
    const val FLAG_GRANT_READ_URI_PERMISSION = 0x00000001
    const val FLAG_GRANT_WRITE_URI_PERMISSION = 0x00000002
    const val FLAG_GRANT_PERSISTABLE_URI_PERMISSION = 0x00000040
    const val FLAG_GRANT_PREFIX_URI_PERMISSION = 0x00000080

    private const val URI_GRANT_FLAGS_MASK =
        FLAG_GRANT_READ_URI_PERMISSION or
            FLAG_GRANT_WRITE_URI_PERMISSION or
            FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            FLAG_GRANT_PREFIX_URI_PERMISSION

    // Refuse actions that place direct calls, install/uninstall packages, wipe/reboot the device, or escalate device-admin privileges from untrusted widgets.
    val DENIED_INTENT_ACTIONS: Set<String> =
        setOf(
            "android.intent.action.CALL",
            "android.intent.action.CALL_PRIVILEGED",
            "android.intent.action.CALL_EMERGENCY",
            "android.intent.action.INSTALL_PACKAGE",
            "android.intent.action.UNINSTALL_PACKAGE",
            "android.intent.action.DELETE",
            "android.intent.action.FACTORY_RESET",
            "android.intent.action.MASTER_CLEAR",
            "android.intent.action.REBOOT",
            "android.intent.action.ACTION_REQUEST_SHUTDOWN",
            "android.app.action.ADD_DEVICE_ADMIN",
            "android.app.action.WIPE_DATA",
            "android.intent.action.SET_WALLPAPER",
        )

    private const val MAX_EXTRAS = 16

    fun stripUriGrantFlags(flags: Int): Int = flags and URI_GRANT_FLAGS_MASK.inv()

    fun validate(
        action: String,
        dataUri: String = "",
        packageName: String = "",
        className: String = "",
        extras: Map<String, String> = emptyMap(),
        requestedFlags: Int = FLAG_ACTIVITY_NEW_TASK,
        ownPackageName: String = ALLOY_PACKAGE_NAME,
        exportedOwnActivities: Set<String> = EXPORTED_OWN_ACTIVITIES,
    ): IntentValidationResult {
        val cleanAction = action.trim()
        if (cleanAction.isEmpty()) return IntentValidationResult.Refused("missing_action")
        if (cleanAction.any { it.isISOControl() }) return IntentValidationResult.Refused("invalid_action")
        if (DENIED_INTENT_ACTIONS.any { it.equals(cleanAction, ignoreCase = true) }) {
            return IntentValidationResult.Refused("denied_action")
        }
        if (cleanAction.startsWith("$ownPackageName.", ignoreCase = true)) {
            return IntentValidationResult.Refused("internal_own_action")
        }

        val cleanPkg = packageName.trim()
        val rawCls = className.trim()
        if (rawCls.isNotEmpty() && cleanPkg.isEmpty()) {
            return IntentValidationResult.Refused("class_requires_package")
        }
        val fullCls =
            when {
                rawCls.isEmpty() -> ""
                rawCls.startsWith(".") -> cleanPkg + rawCls
                else -> rawCls
            }
        val targetsOwnPkg =
            cleanPkg.equals(ownPackageName, ignoreCase = true) ||
                fullCls.startsWith("$ownPackageName.", ignoreCase = true)
        if (targetsOwnPkg && fullCls.isNotEmpty() && exportedOwnActivities.none { it.equals(fullCls, ignoreCase = true) }) {
            return IntentValidationResult.Refused("non_exported_own_component")
        }

        val cleanData = dataUri.trim()
        if (cleanData.isNotEmpty()) {
            if (cleanData.any { it.isISOControl() }) return IntentValidationResult.Refused("invalid_data_uri")
            val colon = cleanData.indexOf(':')
            if (colon <= 0) return IntentValidationResult.Refused("invalid_data_uri")
            val scheme = cleanData.substring(0, colon).lowercase(Locale.US)
            if (scheme == "intent") return IntentValidationResult.Refused("disallowed_uri_scheme")
            val ssp = cleanData.substring(colon + 1)
            if (scheme == "content") {
                val authorityRaw = ssp.trimStart('/').substringBefore('/').substringBefore('?').substringBefore('#')
                val authority = authorityRaw.substringAfterLast('@').substringBefore(':')
                if (authority.equals(ownPackageName, ignoreCase = true) ||
                    authority.startsWith("$ownPackageName.", ignoreCase = true)
                ) {
                    return IntentValidationResult.Refused("own_content_provider")
                }
            }
            if (scheme == "file") {
                val rawNoQuery = ssp.substringBefore('?').substringBefore('#')
                // Reject percent-encoding in file:// paths to prevent bypassing /data/ checks via %2e%2e etc.
                if (rawNoQuery.contains('%')) return IntentValidationResult.Refused("private_file_uri")
                val rawPath =
                    if (rawNoQuery.startsWith("//")) {
                        val afterSlashes = rawNoQuery.removePrefix("//")
                        val slashIdx = afterSlashes.indexOf('/')
                        if (slashIdx < 0) {
                            return IntentValidationResult.Refused("private_file_uri")
                        }
                        val authority = afterSlashes.substring(0, slashIdx)
                        if (authority.isNotEmpty() && !authority.equals("localhost", ignoreCase = true)) {
                            return IntentValidationResult.Refused("private_file_uri")
                        }
                        afterSlashes.substring(slashIdx)
                    } else {
                        rawNoQuery
                    }
                val normalized = rawPath.replace(Regex("/+"), "/").lowercase(Locale.US)
                val ownLower = ownPackageName.lowercase(Locale.US)
                if (normalized.contains("/../") || normalized.endsWith("/..") || normalized == ".." ||
                    normalized == "/data" || normalized.startsWith("/data/") ||
                    normalized.contains("/$ownLower/") || normalized.endsWith("/$ownLower")
                ) {
                    return IntentValidationResult.Refused("private_file_uri")
                }
            }
        }

        val cleanExtras = LinkedHashMap<String, String>()
        for ((k, v) in extras) {
            if (cleanExtras.size >= MAX_EXTRAS) break
            val ck = k.trim()
            if (ck.isEmpty() || ck.length > 64 || ck.any { it.isISOControl() }) continue
            if (v.any { it.isISOControl() }) continue
            cleanExtras[ck] = v.take(512)
        }

        val safeFlags = stripUriGrantFlags(requestedFlags) or FLAG_ACTIVITY_NEW_TASK
        return IntentValidationResult.Allowed(
            ValidatedGenericIntent(
                action = cleanAction,
                dataUri = cleanData.ifEmpty { null },
                packageName = cleanPkg.ifEmpty { null },
                className = fullCls.ifEmpty { null },
                extras = cleanExtras,
                flags = safeFlags,
            ),
        )
    }
}
