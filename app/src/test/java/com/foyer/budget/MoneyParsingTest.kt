package com.foyer.budget

import com.foyer.budget.ui.components.MoneySettings
import com.foyer.budget.ui.components.centsToInput
import com.foyer.budget.ui.components.formatMoney
import com.foyer.budget.ui.components.parseMoneyToCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyParsingTest {
    @Test fun parsesCommaDotAndSpaces() {
        assertEquals(1250L, parseMoneyToCents("12,50"))
        assertEquals(1250L, parseMoneyToCents("12.5"))
        assertEquals(15_000_000L, parseMoneyToCents("150 000"))
        assertEquals(1L, parseMoneyToCents("0,005"))
    }

    @Test fun rejectsInvalid() {
        assertNull(parseMoneyToCents(""))
        assertNull(parseMoneyToCents("abc"))
    }

    @Test fun roundTrip() {
        assertEquals(1999L, parseMoneyToCents(centsToInput(1999L)))
        assertEquals("150000", centsToInput(15_000_000L))
    }

    @Test fun formatsAriaryWithoutDecimals() {
        MoneySettings.currencyCode = "MGA"
        val text = formatMoney(125_000_000L).replace(' ', ' ').replace(' ', ' ')
        assertEquals("1 250 000 Ar", text)
    }
}
