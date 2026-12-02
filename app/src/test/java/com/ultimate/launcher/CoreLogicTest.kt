package com.ultimate.launcher

import com.ultimate.launcher.data.automation.AutomationEngine
import com.ultimate.launcher.data.automation.DeviceState
import com.ultimate.launcher.data.backup.Crypto
import com.ultimate.launcher.data.db.AutomationRuleEntity
import com.ultimate.launcher.data.layout.GridEngine
import com.ultimate.launcher.data.layout.GridItem
import com.ultimate.launcher.data.search.Calculator
import com.ultimate.launcher.data.search.FuzzyMatcher
import com.ultimate.launcher.data.search.UnitConverter
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.SettingsRepository
import com.ultimate.launcher.data.settings.LauncherJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridEngineTest {
    private fun noOverlap(items: List<GridItem>) {
        for (i in items.indices) for (j in i + 1 until items.size) assertFalse("${items[i]} overlaps ${items[j]}", items[i].overlaps(items[j]))
    }

    @Test fun firstFreeSkipsWidgets() {
        val items = listOf(GridItem(1, 0, 0, 2, 2), GridItem(2, 2, 0))
        assertEquals(3 to 0, GridEngine.findFirstFree(4, 6, items))
        assertEquals(2 to 1, GridEngine.findFirstFree(4, 6, items, 2, 1))
    }

    @Test fun autoAlignInsertReflowsWithoutOverlapOrLoss() {
        val others = (0 until 6).map { GridItem(it.toLong() + 10, it % 4, it / 4) }
        val r = GridEngine.place(4, 6, others, GridItem(1, 1, 0), autoAlign = true)
        assertEquals(7, r.placed.size); assertTrue(r.overflow.isEmpty()); noOverlap(r.placed)
        assertEquals(1 to 0, r.placed.first { it.id == 1L }.let { it.x to it.y })
        assertEquals(2 to 0, r.placed.first { it.id == 11L }.let { it.x to it.y }) // shifted right
    }

    @Test fun freeModeOnlyRipplesChain() {
        val others = listOf(GridItem(10, 0, 0), GridItem(11, 1, 0), GridItem(12, 3, 3))
        val r = GridEngine.place(4, 6, others, GridItem(1, 0, 0), autoAlign = false)
        noOverlap(r.placed)
        assertEquals(3 to 3, r.placed.first { it.id == 12L }.let { it.x to it.y }) // untouched
        assertEquals(2 to 0, r.placed.first { it.id == 11L }.let { it.x to it.y })
    }

    @Test fun emptyCellDropDoesNotMoveOthersInFreeMode() {
        val others = listOf(GridItem(10, 0, 0))
        val r = GridEngine.place(4, 6, others, GridItem(1, 3, 5), autoAlign = false)
        assertEquals(3 to 5, r.placed.first { it.id == 1L }.let { it.x to it.y })
        assertEquals(0 to 0, r.placed.first { it.id == 10L }.let { it.x to it.y })
    }

    @Test fun fullPageOverflows() {
        val others = (0 until 24).map { GridItem(it.toLong() + 10, it % 4, it / 4) }
        val r = GridEngine.place(4, 6, others, GridItem(1, 0, 0), autoAlign = true)
        assertEquals(1, r.overflow.size); noOverlap(r.placed)
    }

    @Test fun widgetDisplacesApps() {
        val others = listOf(GridItem(10, 0, 0), GridItem(11, 1, 0), GridItem(12, 0, 1))
        val r = GridEngine.place(4, 6, others, GridItem(1, 0, 0, 2, 2), autoAlign = true)
        noOverlap(r.placed); assertEquals(4, r.placed.size)
    }

    @Test fun remapPreservesAllItems() {
        val items = (0 until 10).map { GridItem(it.toLong(), it % 4, it / 4) } + GridItem(99, 0, 3, 4, 2)
        val r = GridEngine.remap(4, 7, 3, items)
        assertEquals(items.size, r.placed.size + r.overflow.size); noOverlap(r.placed)
    }

    @Test fun folderSizing() {
        assertEquals(1, GridEngine.folderPreviewGrid(1)); assertEquals(2, GridEngine.folderPreviewGrid(2))
        assertEquals(2, GridEngine.folderPreviewGrid(4)); assertEquals(3, GridEngine.folderPreviewGrid(9))
        assertEquals(2, GridEngine.folderPages(10, 9)); assertEquals(1, GridEngine.folderPages(0, 9))
    }
}

class SearchTest {
    @Test fun fuzzyPrefixAndTypos() {
        assertTrue(FuzzyMatcher.score("chr", "Chrome") >= 800)
        assertTrue(FuzzyMatcher.score("maps", "Google Maps") >= 800)
        assertTrue(FuzzyMatcher.score("spotfy", "Spotify") > 0)
        assertTrue(FuzzyMatcher.score("whatsap", "WhatsApp") > 0)
        assertEquals(0, FuzzyMatcher.score("xyzzy", "Camera"))
        assertTrue(FuzzyMatcher.score("cafe", "Café") >= 900)
    }

    @Test fun calculator() {
        assertEquals(7.0, Calculator.evaluate("1+2*3")!!, 1e-9)
        assertEquals(9.0, Calculator.evaluate("(1+2)^2")!!, 1e-9)
        assertEquals(36.0, Calculator.evaluate("12% * 300")!!, 1e-9)
        assertEquals(-4.0, Calculator.evaluate("-2*2")!!, 1e-9)
        assertEquals(4.0, Calculator.evaluate("sqrt(16)")!!, 1e-9)
        assertNull(Calculator.evaluate("2+"))
        assertNull(Calculator.evaluate("1/0"))
        assertEquals("0.333333333333", Calculator.format(1.0 / 3))
        assertTrue(Calculator.looksLikeExpression("2+2")); assertFalse(Calculator.looksLikeExpression("hello"))
    }

    @Test fun units() {
        assertEquals(6.2137, UnitConverter.convert("10 km to mi")!!.value, 1e-3)
        assertEquals(212.0, UnitConverter.convert("100 c in f")!!.value, 1e-9)
        assertEquals(11.0231, UnitConverter.convert("5 kg lb")!!.value, 1e-3)
        assertNull(UnitConverter.convert("5 kg to km"))
    }
}

class SecurityAndDataTest {
    @Test fun encryptedBackupRoundTrip() {
        val enc = Crypto.encrypt("hello launcher".toByteArray(), "secret123")
        assertTrue(Crypto.isEncrypted(enc))
        assertEquals("hello launcher", String(Crypto.decrypt(enc, "secret123")))
        assertTrue(runCatching { Crypto.decrypt(enc, "wrong") }.isFailure)
    }

    @Test fun pinHashing() {
        val (h, salt) = Crypto.hashPin("2580")
        assertTrue(Crypto.verifyPin("2580", h, salt)); assertFalse(Crypto.verifyPin("0000", h, salt))
    }

    @Test fun settingsSerializationIsTolerant() {
        val s = LauncherSettings(gridColumns = 5, showLabels = false)
        val json = LauncherJson.encodeToString(LauncherSettings.serializer(), s)
        assertEquals(s, SettingsRepository.decode(json))
        val old = SettingsRepository.decode("""{"gridColumns":6,"unknownFutureKey":1}""")
        assertEquals(6, old.gridColumns); assertTrue(old.showLabels)
        assertNotNull(SettingsRepository.decode("not json"))
    }

    @Test fun automationRules() {
        val night = AutomationRuleEntity(name = "n", triggerType = "TIME", triggerParams = "22:00-07:00", actionType = "SET_DND", actionParams = "true")
        val st = DeviceState(23 * 60, 2, false, 80, emptySet())
        assertTrue(AutomationEngine.matches(night, st))
        assertTrue(AutomationEngine.matches(night, st.copy(minuteOfDay = 6 * 60)))
        assertFalse(AutomationEngine.matches(night, st.copy(minuteOfDay = 12 * 60)))
        val weekday = night.copy(conditionType = "DAYS", conditionParams = "2,3,4,5,6")
        assertFalse(AutomationEngine.matches(weekday, st.copy(dayOfWeek = 1)))
        val low = AutomationRuleEntity(name = "b", triggerType = "BATTERY_BELOW", triggerParams = "20", actionType = "SET_APPEARANCE", actionParams = "DARK_GLASS")
        assertTrue(AutomationEngine.matches(low, st.copy(battery = 15))); assertFalse(AutomationEngine.matches(low, st))
    }
}
