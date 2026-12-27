package dev.vulcanlauncher.alloy.host

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BroadcastActionGuardTest {
    @Test
    fun allowsCustomAppActions() {
        assertTrue(BroadcastActionGuard.isAllowed("com.example.myapp.MY_ACTION"))
        assertTrue(BroadcastActionGuard.isAllowed("org.mozilla.firefox.ACTION"))
        assertTrue(BroadcastActionGuard.isAllowed("my.custom.action"))
    }

    @Test
    fun rejectsBlankAndControlChars() {
        assertFalse(BroadcastActionGuard.isAllowed(""))
        assertFalse(BroadcastActionGuard.isAllowed("   "))
        assertFalse(BroadcastActionGuard.isAllowed("\t"))
        assertFalse(BroadcastActionGuard.isAllowed("com.example.\u0000action"))
        assertFalse(BroadcastActionGuard.isAllowed("com.example.\naction"))
        assertFalse(BroadcastActionGuard.isAllowed("com.example.\u0007action"))
    }

    @Test
    fun rejectsAndroidSystemNamespaces() {
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.BATTERY_CHANGED"))
        assertFalse(BroadcastActionGuard.isAllowed("android.net.conn.CONNECTIVITY_CHANGE"))
        assertFalse(BroadcastActionGuard.isAllowed("android.provider.Telephony.SMS_RECEIVED"))
        assertFalse(BroadcastActionGuard.isAllowed("com.android.calendar.ACTION_EVENT_REMINDER"))
        assertFalse(BroadcastActionGuard.isAllowed("com.android.vending.billing.PURCHASES_UPDATED"))
        // Case-insensitive prefix matching.
        assertFalse(BroadcastActionGuard.isAllowed("ANDROID.intent.action.VIEW"))
        assertFalse(BroadcastActionGuard.isAllowed("Com.Android.some.action"))
    }

    @Test
    fun rejectsAlloyInternalActions() {
        assertFalse(BroadcastActionGuard.isAllowed("dev.vulcanlauncher.alloy.ACTION_HOTSPOT"))
        assertFalse(BroadcastActionGuard.isAllowed("dev.vulcanlauncher.alloy.ACTION_TICK"))
        assertFalse(BroadcastActionGuard.isAllowed("dev.vulcanlauncher.alloy.ACTION_WALLPAPER_UPDATED"))
        assertFalse(BroadcastActionGuard.isAllowed("dev.vulcanlauncher.alloy.ACTION_SET_VAR"))
        assertFalse(BroadcastActionGuard.isAllowed("dev.vulcanlauncher.alloy.ACTION_PIN_COMPLETE"))
        assertFalse(BroadcastActionGuard.isAllowed("DEV.VULCANLAUNCHER.ALLOY.ACTION_HOTSPOT"))
    }

    @Test
    fun rejectsDeniedIntentActions() {
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.CALL"))
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.CALL_PRIVILEGED"))
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.FACTORY_RESET"))
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.MASTER_CLEAR"))
        assertFalse(BroadcastActionGuard.isAllowed("android.intent.action.REBOOT"))
        assertFalse(BroadcastActionGuard.isAllowed("android.app.action.ADD_DEVICE_ADMIN"))
        assertFalse(BroadcastActionGuard.isAllowed("android.app.action.WIPE_DATA"))
        // Case-insensitive.
        assertFalse(BroadcastActionGuard.isAllowed("Android.Intent.Action.Call"))
    }

    @Test
    fun trimsWhitespaceBeforeValidating() {
        // Leading/trailing whitespace is trimmed, then the clean value is checked.
        assertTrue(BroadcastActionGuard.isAllowed("  com.example.valid  "))
        assertFalse(BroadcastActionGuard.isAllowed("  android.intent.action.CALL  "))
        assertFalse(BroadcastActionGuard.isAllowed("  dev.vulcanlauncher.alloy.ACTION_TICK  "))
    }
}
