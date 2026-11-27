package com.letobank.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaTest {

    private val payload = """
        {
          "accounts": [
            {"name": "Checking", "kind": "Bank"},
            {"name": "Cash", "kind": "Cash"}
          ],
          "categories": [
            {"name": "Food : Coffee", "kind": "expense"}
          ],
          "payees": ["Cafe", "Market"],
          "payments": ["Cash", "Card"],
          "tags": ["weekly", "work"],
          "statuses": ["none", "cleared", "reconciled"]
        }
    """.trimIndent()

    @Test
    fun `parses the desktop payload`() {
        val meta = Meta.parse(payload)!!
        assertEquals(listOf("Checking", "Cash"), meta.accounts)
        assertEquals(listOf("Food : Coffee"), meta.categories)
        assertEquals(listOf("Cafe", "Market"), meta.payees)
        assertEquals(listOf("Cash", "Card"), meta.payments)
        assertEquals(listOf("weekly", "work"), meta.tags)
        assertEquals(listOf("none", "cleared", "reconciled"), meta.statuses)
    }

    @Test
    fun `invalid json is rejected`() {
        assertNull(Meta.parse("{not json"))
        assertNull(Meta.parse(""))
    }

    @Test
    fun `missing statuses fall back to the defaults`() {
        val meta = Meta.parse("""{"accounts": []}""")!!
        assertTrue(meta.statuses.contains("cleared"))
        assertTrue(meta.accounts.isEmpty())
    }
}
