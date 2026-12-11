package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenericIntentValidatorTest {
    @Test
    fun allowsDialNavigateSettingsAndOwnExportedActivity() {
        val dial =
            GenericIntentValidator.validate(
                action = "android.intent.action.DIAL",
                dataUri = "tel:5550199",
            )
        assertTrue(dial is IntentValidationResult.Allowed)
        val dialSpec = (dial as IntentValidationResult.Allowed).spec
        assertEquals("android.intent.action.DIAL", dialSpec.action)
        assertEquals("tel:5550199", dialSpec.dataUri)
        assertNull(dialSpec.packageName)

        val nav =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                dataUri = "geo:0,0?q=coffee",
                packageName = "com.google.android.apps.maps",
                extras = mapOf("source" to "alloy"),
            )
        assertTrue(nav is IntentValidationResult.Allowed)
        val navSpec = (nav as IntentValidationResult.Allowed).spec
        assertEquals("com.google.android.apps.maps", navSpec.packageName)
        assertEquals(mapOf("source" to "alloy"), navSpec.extras)

        val settings =
            GenericIntentValidator.validate(
                action = "android.settings.WIFI_SETTINGS",
            )
        assertTrue(settings is IntentValidationResult.Allowed)

        val ownExported =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                packageName = GenericIntentValidator.ALLOY_PACKAGE_NAME,
                className = ".ui.MainActivity",
            )
        assertTrue(ownExported is IntentValidationResult.Allowed)
        assertEquals(
            "dev.vulcanlauncher.alloy.ui.MainActivity",
            (ownExported as IntentValidationResult.Allowed).spec.className,
        )
    }

    @Test
    fun stripsContentAndFileUriGrantFlags() {
        val hostileFlags =
            GenericIntentValidator.FLAG_GRANT_READ_URI_PERMISSION or
                GenericIntentValidator.FLAG_GRANT_WRITE_URI_PERMISSION or
                GenericIntentValidator.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                GenericIntentValidator.FLAG_GRANT_PREFIX_URI_PERMISSION
        val res =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                dataUri = "content://com.android.calendar/time",
                requestedFlags = hostileFlags,
            )
        assertTrue(res is IntentValidationResult.Allowed)
        val spec = (res as IntentValidationResult.Allowed).spec
        assertEquals(GenericIntentValidator.FLAG_ACTIVITY_NEW_TASK, spec.flags)
        assertEquals(0, spec.flags and GenericIntentValidator.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, spec.flags and GenericIntentValidator.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertEquals(0, spec.flags and GenericIntentValidator.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        assertEquals(0, spec.flags and GenericIntentValidator.FLAG_GRANT_PREFIX_URI_PERMISSION)
    }

    @Test
    fun refusesDangerousDeniedActions() {
        val dangerous =
            listOf(
                "android.intent.action.CALL",
                "ANDROID.INTENT.ACTION.CALL",
                "android.intent.action.CALL_PRIVILEGED",
                "android.intent.action.INSTALL_PACKAGE",
                "android.intent.action.UNINSTALL_PACKAGE",
                "android.intent.action.DELETE",
                "android.intent.action.FACTORY_RESET",
                "android.intent.action.MASTER_CLEAR",
                "android.intent.action.REBOOT",
                "android.app.action.ADD_DEVICE_ADMIN",
                "android.app.action.WIPE_DATA",
            )
        for (act in dangerous) {
            val res = GenericIntentValidator.validate(action = act, dataUri = "tel:911")
            assertTrue("Expected $act to be refused", res is IntentValidationResult.Refused)
            assertEquals("denied_action", (res as IntentValidationResult.Refused).reason)
        }
    }

    @Test
    fun refusesOwnNonExportedComponentsAndInternalActions() {
        val nonExportedFull =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                packageName = GenericIntentValidator.ALLOY_PACKAGE_NAME,
                className = "dev.vulcanlauncher.alloy.host.WidgetActionReceiver",
            )
        assertTrue(nonExportedFull is IntentValidationResult.Refused)
        assertEquals("non_exported_own_component", (nonExportedFull as IntentValidationResult.Refused).reason)

        val nonExportedShort =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                packageName = GenericIntentValidator.ALLOY_PACKAGE_NAME,
                className = ".host.ReliableUpdateService",
            )
        assertTrue(nonExportedShort is IntentValidationResult.Refused)
        assertEquals("non_exported_own_component", (nonExportedShort as IntentValidationResult.Refused).reason)

        val internalAction =
            GenericIntentValidator.validate(
                action = "dev.vulcanlauncher.alloy.ACTION_HOTSPOT",
            )
        assertTrue(internalAction is IntentValidationResult.Refused)
        assertEquals("internal_own_action", (internalAction as IntentValidationResult.Refused).reason)
    }

    @Test
    fun refusesMissingActionBareClassAndHostileUris() {
        assertTrue(GenericIntentValidator.validate(action = "   ") is IntentValidationResult.Refused)

        val bareClass =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                className = "com.example.HiddenActivity",
            )
        assertTrue(bareClass is IntentValidationResult.Refused)
        assertEquals("class_requires_package", (bareClass as IntentValidationResult.Refused).reason)

        val intentScheme =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                dataUri = "intent:#Intent;action=android.intent.action.CALL;end",
            )
        assertTrue(intentScheme is IntentValidationResult.Refused)
        assertEquals("disallowed_uri_scheme", (intentScheme as IntentValidationResult.Refused).reason)

        val ownProvider =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                dataUri = "content://dev.vulcanlauncher.alloy.render/widget_1",
            )
        assertTrue(ownProvider is IntentValidationResult.Refused)
        assertEquals("own_content_provider", (ownProvider as IntentValidationResult.Refused).reason)

        val privateFile =
            GenericIntentValidator.validate(
                action = "android.intent.action.VIEW",
                dataUri = "file:///data/data/dev.vulcanlauncher.alloy/files/secret",
            )
        assertTrue(privateFile is IntentValidationResult.Refused)
        assertEquals("private_file_uri", (privateFile as IntentValidationResult.Refused).reason)
    }
}
