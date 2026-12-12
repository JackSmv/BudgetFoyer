package com.foyer.budget

import com.foyer.budget.data.parseConflictVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictVersionsTest {
    @Test
    fun parsesVersionsAndDeletion() {
        val v = parseConflictVersions(
            """[{"appareil":"Hubby NP","maj_ms":1,"montant":35000,"description":"Marché"},""" +
                """{"appareil":"Wifey NP","maj_ms":2,"action":"suppression"}]"""
        )
        assertEquals(2, v.size)
        assertEquals(3_500_000L, v[0].amountCents)
        assertEquals("Marché", v[0].description)
        assertTrue(v[1].deleted)
        assertNull(v[1].amountCents)
    }

    @Test
    fun invalidOrEmptyGivesNothing() {
        assertTrue(parseConflictVersions(null).isEmpty())
        assertTrue(parseConflictVersions("pas du json").isEmpty())
    }
}
