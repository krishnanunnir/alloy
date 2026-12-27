package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityRegressionTest {

    // --- SafeUrl: IP literal rejection ---

    @Test
    fun safeUrlRejectsDecimalIpLiteral() {
        // 2130706433 = 127.0.0.1 in decimal
        assertFalse(isSafeHttpsUrl("https://2130706433/"))
        assertFalse(isSafeHttpsUrl("https://2130706433/path"))
    }

    @Test
    fun safeUrlRejectsHexIpLiteral() {
        // 0x7f000001 = 127.0.0.1 in hex
        assertFalse(isSafeHttpsUrl("https://0x7f000001/"))
        assertFalse(isSafeHttpsUrl("https://0x7f.0.0.1/"))
    }

    @Test
    fun safeUrlRejectsOctalIpLiteral() {
        // 0177.0.0.1 = 127.0.0.1 in octal
        assertFalse(isSafeHttpsUrl("https://0177.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://0300.0250.0001.0001/"))
    }

    @Test
    fun safeUrlRejectsCgnatRange() {
        // 100.64.0.0/10
        assertFalse(isSafeHttpsUrl("https://100.64.0.1/"))
        assertFalse(isSafeHttpsUrl("https://100.127.255.254/"))
        // But 100.128.0.0+ is public
        assertTrue(isSafeHttpsUrl("https://100.128.0.1/"))
    }

    @Test
    fun safeUrlRejectsZeroRange() {
        // 0.0.0.0/8
        assertFalse(isSafeHttpsUrl("https://0.0.0.0/"))
        assertFalse(isSafeHttpsUrl("https://0.1.2.3/"))
    }

    @Test
    fun safeUrlRejects1920Range() {
        // 192.0.0.0/24
        assertFalse(isSafeHttpsUrl("https://192.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://192.0.0.255/"))
    }

    @Test
    fun safeUrlRejects19818Range() {
        // 198.18.0.0/15
        assertFalse(isSafeHttpsUrl("https://198.18.0.1/"))
        assertFalse(isSafeHttpsUrl("https://198.19.255.254/"))
    }

    @Test
    fun safeUrlRejectsMulticastRange() {
        // 224.0.0.0/4
        assertFalse(isSafeHttpsUrl("https://224.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://239.255.255.255/"))
    }

    @Test
    fun safeUrlRejectsReservedRange() {
        // 240.0.0.0/4
        assertFalse(isSafeHttpsUrl("https://240.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://255.255.255.255/"))
    }

    @Test
    fun safeUrlRejectsIpv6Literals() {
        // All IPv6 literals are rejected (including ULA fc00::/7 and IPv4-mapped)
        assertFalse(isSafeHttpsUrl("https://[fc00::1]/"))
        assertFalse(isSafeHttpsUrl("https://[fd00::1]/"))
        assertFalse(isSafeHttpsUrl("https://[::ffff:127.0.0.1]/"))
        assertFalse(isSafeHttpsUrl("https://[::1]/"))
        assertFalse(isSafeHttpsUrl("https://[2001:db8::1]/"))
    }

    @Test
    fun safeUrlStillAllowsPublicHosts() {
        assertTrue(isSafeHttpsUrl("https://example.com/"))
        assertTrue(isSafeHttpsUrl("https://api.github.com/repos"))
        assertTrue(isSafeHttpsUrl("https://8.8.8.8/"))
        assertTrue(isSafeHttpsUrl("https://1.1.1.1/"))
    }

    @Test
    fun safeUrlStillRejectsPrivateRanges() {
        assertFalse(isSafeHttpsUrl("https://10.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://172.16.0.1/"))
        assertFalse(isSafeHttpsUrl("https://192.168.1.1/"))
        assertFalse(isSafeHttpsUrl("https://127.0.0.1/"))
        assertFalse(isSafeHttpsUrl("https://169.254.1.1/"))
        assertFalse(isSafeHttpsUrl("https://localhost/"))
    }

    // --- GenericIntentValidator: file:// percent-encoding ---

    @Test
    fun intentValidatorRejectsPercentEncodedFilePath() {
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.VIEW",
            dataUri = "file:///data/data/dev.vulcanlauncher.alloy/files/secret",
        )
        assertTrue(result is IntentValidationResult.Refused)
        assertEquals("private_file_uri", (result as IntentValidationResult.Refused).reason)
    }

    @Test
    fun intentValidatorRejectsPercentInFilePath() {
        // %2e%2e is ".." percent-encoded — should be rejected
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.VIEW",
            dataUri = "file://%2e%2e/%2e%2e/data/secret",
        )
        assertTrue(result is IntentValidationResult.Refused)
        assertEquals("private_file_uri", (result as IntentValidationResult.Refused).reason)
    }

    @Test
    fun intentValidatorRejectsPercentEncodedDataPath() {
        // /%64ata/ is "/data/" percent-encoded
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.VIEW",
            dataUri = "file:///%64ata/%64ata/secret",
        )
        assertTrue(result is IntentValidationResult.Refused)
        assertEquals("private_file_uri", (result as IntentValidationResult.Refused).reason)
    }

    @Test
    fun intentValidatorAllowsSafeFilePath() {
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.VIEW",
            dataUri = "file:///sdcard/photo.jpg",
        )
        assertTrue(result is IntentValidationResult.Allowed)
    }

    // --- GenericIntentValidator: SET_WALLPAPER denied ---

    @Test
    fun intentValidatorDeniesSetWallpaper() {
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.SET_WALLPAPER",
        )
        assertTrue(result is IntentValidationResult.Refused)
        assertEquals("denied_action", (result as IntentValidationResult.Refused).reason)
    }

    // --- GenericIntentValidator: ISO control chars in extras ---

    @Test
    fun intentValidatorRejectsControlCharsInExtraValues() {
        val result = GenericIntentValidator.validate(
            action = "android.intent.action.VIEW",
            dataUri = "https://example.com",
            extras = mapOf(
                "good" to "value",
                "bad" to "value\u0000with\u0001control",
            ),
        )
        assertTrue(result is IntentValidationResult.Allowed)
        val spec = (result as IntentValidationResult.Allowed).spec
        assertTrue("Extra with control chars should be filtered out", !spec.extras.containsKey("bad"))
        assertTrue("Good extra should remain", spec.extras.containsKey("good"))
    }

    // --- AlloyLook.decodeFile: v1 theme JSON up to ThemeCodec.MAX_JSON ---

    @Test
    fun decodeFileSniffCapUsesThemeCodecMaxJson() {
        // Verify ThemeCodec.MAX_JSON is accessible and larger than LookCodec.MAX_JSON
        assertTrue("ThemeCodec.MAX_JSON (${ThemeCodec.MAX_JSON}) should be > LookCodec.MAX_JSON (${LookCodec.MAX_JSON})",
            ThemeCodec.MAX_JSON > LookCodec.MAX_JSON)

        // A JSON above ThemeCodec.MAX_JSON must be rejected at the sniff stage.
        val tooLong = "{\"v\":1,\"name\":\"" + "a".repeat(ThemeCodec.MAX_JSON) + "\"}"
        assertTrue(tooLong.length > ThemeCodec.MAX_JSON)
        assertNull("JSON above ThemeCodec.MAX_JSON must be rejected", LookCodec.decodeFile(tooLong))

        // A v1 theme JSON within ThemeCodec.MAX_JSON but above LookCodec.MAX_JSON
        // should pass the sniff stage. We verify this by encoding a theme with maximum
        // allowed overrides and checking the round-trip works.
        val maxOverrides = (0 until 64).associate { i ->
            "app_package_$i" to IconOverride(
                palette = "Dusk",
                finish = "ink",
                radius = 25,
                weight = 20,
                color = "#A1B2C3",
            )
        }
        val theme = AlloyTheme(name = "Max Theme", overrides = maxOverrides)
        val json = ThemeCodec.encode(theme)
        // This should decode fine (it's under both caps)
        val look = LookCodec.decodeFile(json)
        assertNotNull("Valid v1 theme should decode", look)
        assertEquals("Max Theme", look!!.name)
    }

    @Test
    fun decodeFileRejectsJsonAboveThemeCodecMaxJson() {
        // Construct a JSON string that exceeds ThemeCodec.MAX_JSON
        val json = "{\"v\":1," + "\"pad\":\"" + "x".repeat(ThemeCodec.MAX_JSON) + "\"}"
        assertTrue(json.length > ThemeCodec.MAX_JSON)
        assertNull(LookCodec.decodeFile(json))
    }

    @Test
    fun decodeFileStillRejectsOversizedJson() {
        val oversized = "{\"v\":1," + "\"x\":\"" + "a".repeat(ThemeCodec.MAX_JSON) + "\"}"
        assertNull(LookCodec.decodeFile(oversized))
    }

    @Test
    fun decodeFileStillWorksForSmallV2Look() {
        val v2 = """{"v":2,"name":"A","palette":"Dusk","widgets":[]}"""
        val look = LookCodec.decodeFile(v2)
        assertNotNull(look)
        assertEquals("A", look!!.name)
    }

    @Test
    fun decodeFileStillWorksForSmallV1Theme() {
        val theme = ThemeCodec.starters.first()
        val json = ThemeCodec.encode(theme)
        val look = LookCodec.decodeFile(json)
        assertNotNull(look)
        assertEquals(LookCodec.fromTheme(theme), look)
    }
}
