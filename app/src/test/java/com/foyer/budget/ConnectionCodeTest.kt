package com.foyer.budget

import com.foyer.budget.data.SyncConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectionCodeTest {
    private val config = SyncConfig("https://script.google.com/macros/s/AB-c_d/exec", "a1b2&c=3")

    @Test
    fun roundTrip() {
        assertEquals(config, SyncConfig.fromConnectionCode(config.toConnectionCode()))
    }

    /** Same format as connectionCode_() in google-sheets/Code.gs (encodeURIComponent). */
    @Test
    fun readsCodeFromTheSheet() {
        val code = "budgetfoyer://connect?url=https%3A%2F%2Fscript.google.com%2Fmacros%2Fs%2FABC%2Fexec&key=0f3e"
        assertEquals(SyncConfig("https://script.google.com/macros/s/ABC/exec", "0f3e"), SyncConfig.fromConnectionCode(code))
    }

    @Test
    fun ignoresSurroundingTextOfAMessage() {
        val pasted = "Voici le code : ${config.toConnectionCode()} (ne pas partager)"
        assertEquals(config, SyncConfig.fromConnectionCode(pasted))
    }

    @Test
    fun rejectsOtherText() {
        assertNull(SyncConfig.fromConnectionCode("https://script.google.com/macros/s/ABC/exec"))
        assertNull(SyncConfig.fromConnectionCode("budgetfoyer://connect?url=http%3A%2F%2Fx&key=k"))
        assertNull(SyncConfig.fromConnectionCode("budgetfoyer://connect?url=https%3A%2F%2Fx"))
    }
}
