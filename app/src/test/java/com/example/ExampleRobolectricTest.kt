package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppLanguage
import com.example.core.DateTimeUtil
import com.example.core.LocalizationManager
import com.example.core.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and localized strings load for English Marathi and Hindi`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NearSeva", base.getString(R.string.app_name))

        val mrCtx = LocalizationManager.wrapContext(base, AppLanguage.MARATHI.code)
        val hiCtx = LocalizationManager.wrapContext(base, AppLanguage.HINDI.code)

        assertEquals("साइन इन करा", mrCtx.getString(R.string.sign_in_title))
        assertEquals("साइन इन करें", hiCtx.getString(R.string.sign_in_title))
        assertEquals("शिरपूर • धुळे जिल्हा", mrCtx.getString(R.string.city_badge_shirpur))
        assertEquals("शिरपुर • धुले जिला", hiCtx.getString(R.string.city_badge_shirpur))
    }

    @Test
    fun `utc timestamp formats in Asia Kolkata IST and INR money formats cleanly`() {
        val ist = DateTimeUtil.formatUtcAsIst("2026-12-06T09:00:00Z")
        assertTrue("Expected IST suffix, got: $ist", ist.endsWith("IST"))
        assertTrue("Expected 02:30 PM in IST, got: $ist", ist.contains("02:30 PM"))

        val inr = MoneyFormatter.formatPaise(19900)
        assertTrue("Expected Rupee symbol, got: $inr", inr.contains("₹"))
        assertTrue("Expected 199, got: $inr", inr.contains("199"))
    }

    @Test
    fun `shirpur serviceability auto matches Karvand Naka Nimzari Naka and flags outside coverage`() {
        val karvand = com.example.core.ShirpurServiceability.checkCoordinates(
            lat = 21.3540,
            lng = 74.8810,
            geocodedAddress = "Karvand Naka, Shirpur, Maharashtra 425405",
        )
        assertTrue(karvand.isServiceable)
        assertEquals("22222222-2222-4222-8222-222222222001", karvand.matchedLocalityId)
        assertEquals("Karvand Naka", karvand.matchedLocalityName)

        val nimzari = com.example.core.ShirpurServiceability.checkCoordinates(
            lat = 21.3447,
            lng = 74.8725,
            geocodedAddress = null,
        )
        assertTrue(nimzari.isServiceable)
        assertEquals("22222222-2222-4222-8222-222222222002", nimzari.matchedLocalityId)

        val mumbai = com.example.core.ShirpurServiceability.checkCoordinates(
            lat = 19.0760,
            lng = 72.8777,
            geocodedAddress = "Mumbai, Maharashtra",
        )
        assertTrue(!mumbai.isServiceable)
    }
}
