package dev.vulcanlauncher.alloy.data

import dev.vulcanlauncher.alloy.model.isSafeHttpsUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkParserTest {
    @Test
    fun ssrfGuardBlocksNonHttpsAndLocalAddresses() {
        assertTrue(isSafeHttpsUrl("https://api.open-meteo.com/v1/forecast"))
        assertTrue(isSafeHttpsUrl("https://hnrss.org/frontpage"))
        assertFalse(isSafeHttpsUrl("http://example.com/feed.xml"))
        assertFalse(isSafeHttpsUrl("https://localhost/admin"))
        assertFalse(isSafeHttpsUrl("https://127.0.0.1/secret"))
        assertFalse(isSafeHttpsUrl("https://192.168.1.1/status"))
        assertFalse(isSafeHttpsUrl("https://169.254.169.254/latest/meta-data/"))
        assertFalse(isSafeHttpsUrl("https://user:pass@example.com/"))
        assertFalse(isSafeHttpsUrl("https://172.20.0.1/"))
        assertFalse(isSafeHttpsUrl("https://127.1.2.3/"))
        assertFalse(isSafeHttpsUrl("https://[::1]/"))
        assertFalse(isSafeHttpsUrl("https://router.local/"))
        assertTrue(isSafeHttpsUrl("https://172.32.0.1/"))
    }

    @Test
    fun parsesOpenMeteoForecastResponse() {
        val sample =
            """{
              "current": {
                "temperature_2m": 26.3,
                "apparent_temperature": 27.1,
                "relative_humidity_2m": 58,
                "is_day": 1,
                "weather_code": 2,
                "wind_speed_10m": 11.4
              },
              "daily": {
                "time": ["2026-07-02", "2026-07-03"],
                "weather_code": [2, 61],
                "temperature_2m_max": [29.0, 25.0],
                "temperature_2m_min": [20.0, 19.0],
                "precipitation_probability_max": [20, 80],
                "uv_index_max": [7.5, 5.0],
                "sunrise": ["2026-07-02T05:56", "2026-07-03T05:57"],
                "sunset": ["2026-07-02T18:50", "2026-07-03T18:50"]
              },
              "hourly": {
                "time": ["2026-07-02T14:00", "2026-07-02T15:00"],
                "temperature_2m": [26.3, 27.0],
                "precipitation_probability": [15, 25],
                "weather_code": [2, 3]
              }
            }"""
        val snap = parseOpenMeteoResponse(sample, "Bengaluru", 123456L)
        assertNotNull(snap)
        assertEquals("Bengaluru", snap!!.city)
        assertEquals(26.3f, snap.tempC, 0.01f)
        assertEquals("Partly cloudy", snap.condition)
        assertEquals("partly_cloudy", snap.icon)
        assertEquals(2, snap.daily.size)
        assertEquals("Rain", snap.daily[1].condition)
        assertEquals("05:56", snap.sunrise)
        assertEquals(2, snap.hourly.size)
        assertEquals("14:00", snap.hourly[0].hourLabel)
    }

    @Test
    fun slicesHourlyForecastStartingFromCurrentHour() {
        val sample =
            """{
              "current": {
                "time": "2026-12-10T09:15",
                "temperature_2m": 21.0,
                "apparent_temperature": 21.0,
                "relative_humidity_2m": 60,
                "is_day": 1,
                "weather_code": 0,
                "wind_speed_10m": 8.0
              },
              "daily": {
                "time": ["2026-12-10"],
                "weather_code": [0],
                "temperature_2m_max": [27.0],
                "temperature_2m_min": [16.0],
                "precipitation_probability_max": [5],
                "uv_index_max": [6.0],
                "sunrise": ["2026-12-10T06:31"],
                "sunset": ["2026-12-10T17:54"]
              },
              "hourly": {
                "time": [
                  "2026-12-10T00:00", "2026-12-10T08:00", "2026-12-10T09:00",
                  "2026-12-10T10:00", "2026-12-10T22:00"
                ],
                "temperature_2m": [16.0, 19.0, 21.0, 23.0, 17.0],
                "precipitation_probability": [0, 5, 10, 15, 0],
                "weather_code": [0, 0, 0, 2, 0]
              }
            }"""
        val snap = parseOpenMeteoResponse(sample, "Bengaluru", 123456L)
        assertNotNull(snap)
        assertEquals(3, snap!!.hourly.size)
        assertEquals("09:00", snap.hourly[0].hourLabel)
        assertEquals("10:00", snap.hourly[1].hourLabel)
        assertEquals("22:00", snap.hourly[2].hourLabel)
        assertEquals("sun", snap.hourly[0].icon)
        assertEquals("moon", snap.hourly[2].icon)
    }

    @Test
    fun parsesRssAndAtomFeeds() {
        val rss =
            """<rss version="2.0"><channel>
              <item><title>First Headline</title><description>Hello &lt;b&gt;world&lt;/b&gt;</description><link>https://example.com/1</link></item>
              <item><title>Second Story</title><link>https://example.com/2</link></item>
            </channel></rss>"""
        val items = parseRssOrAtomXml(rss)
        assertEquals(2, items.size)
        assertEquals("First Headline", items[0].title)
        assertEquals("https://example.com/1", items[0].link)

        val atom =
            """<feed><entry><title>Atom Post</title><summary>Summary text</summary><link href="https://example.com/a"/></entry></feed>"""
        val atomItems = parseRssOrAtomXml(atom)
        assertEquals(1, atomItems.size)
        assertEquals("Atom Post", atomItems[0].title)
        assertEquals("https://example.com/a", atomItems[0].link)
    }

    @Test
    fun parsesOpenMeteoAirQualityResponse() {
        val aqiJson =
            """{
              "current": {
                "us_aqi": 72,
                "european_aqi": 45,
                "pm2_5": 21.4,
                "pm10": 38.0,
                "ozone": 61.5
              }
            }"""
        val aqi = parseOpenMeteoAqi(aqiJson, 999L)
        assertNotNull(aqi)
        assertEquals(72, aqi!!.usAqi)
        assertEquals(45, aqi.euAqi)
        assertEquals(21.4f, aqi.pm25, 0.01f)
        assertEquals("Moderate", aqi.label)
    }

    @Test
    fun apiConnectionUrlGuardJsonFlattenerAndCodec() {
        assertTrue(isAllowedApiUrl("https://api.github.com/repos/a/b", allowLocalLan = false))
        assertFalse(isAllowedApiUrl("http://192.168.1.50:8123/api/states", allowLocalLan = false))
        assertTrue(isAllowedApiUrl("http://192.168.1.50:8123/api/states", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://127.0.0.1:8123/api/states", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://169.254.169.254/latest/meta-data", allowLocalLan = true))

        // IPv6 loopback with brackets must be blocked even when allowLocalLan=true.
        assertFalse(isAllowedApiUrl("http://[::1]:8123/api/states", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[::1]/api", allowLocalLan = true))
        // Additional loopback, link-local, obfuscated literals, and userinfo bypasses with allowLocalLan=true.
        assertFalse(isAllowedApiUrl("http://localhost.:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://sub.localhost:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://127.0.0.2:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://0.1.2.3:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://2130706433:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://0x7f000001:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://0x7f.0.0.1:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("https://0x7f.0.0.1/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://127.1:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("https://127.1/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://0177.0.0.1:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://127.0.0.01:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://user:pass@192.168.1.50:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://192.168.1.50\\@127.0.0.1/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[fe80::1%25eth0]:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[::]:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[0:0:0:0:0:0:0:1]:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[fe80::1]:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[::ffff:127.0.0.1]:8123/api", allowLocalLan = true))
        assertFalse(isAllowedApiUrl("http://[::ffff:169.254.169.254]/latest/meta-data", allowLocalLan = true))
        assertTrue(isAllowedApiUrl("http://[fd00::1]:8123/api/states", allowLocalLan = true))
        assertTrue(isAllowedApiUrl("http://homeassistant.local:8123/api/states", allowLocalLan = true))

        val paths = extractJsonPaths("""{"bitcoin":{"usd":95120},"items":[{"title":"Ship"}]}""")
        assertTrue(paths.any { it.first == "bitcoin.usd" && it.second == "95120" })
        assertTrue(paths.any { it.first == "items.0.title" && it.second == "Ship" })

        val sample =
            listOf(
                ApiConnection("gh", "GitHub", "https://api.github.com/user", "GET", mapOf("Authorization" to "Bearer secret"), "", false),
                ApiConnection("ha", "Home", "http://192.168.1.50:8123/api/states", "POST", mapOf("X-Key" to "123"), """{"on":true}""", true),
            )
        val roundTrip = decodeApiConnections(encodeApiConnections(sample))
        assertEquals(2, roundTrip.size)
        assertEquals("Bearer secret", roundTrip[0].headers["Authorization"])
        assertTrue(roundTrip[1].allowLocalLan)
    }
}
