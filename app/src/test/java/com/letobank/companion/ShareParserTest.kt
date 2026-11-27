package com.letobank.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareParserTest {

    @Test
    fun `card purchase with currency and merchant`() {
        val draft = ShareParser.parse(
            "Compra por \$1,250.40 en SUPERMERCADO LA ESTRELLA con tu tarjeta",
        )
        assertEquals("1250.40", draft.amount)
        assertEquals("SUPERMERCADO LA ESTRELLA", draft.payee)
        assertTrue(draft.expense)
        assertTrue(draft.memo.contains("SUPERMERCADO"))
    }

    @Test
    fun `cargo with MXN prefix and trailing date`() {
        val draft = ShareParser.parse(
            "Se realizó un cargo por MXN 850.00 en CAFE CENTRAL el 26/11",
        )
        assertEquals("850.00", draft.amount)
        assertEquals("CAFE CENTRAL", draft.payee)
        assertTrue(draft.expense)
    }

    @Test
    fun `abono is income`() {
        val draft = ShareParser.parse("Recibiste un abono de \$5,000.00 de CLIENTE SA")
        assertEquals("5000.00", draft.amount)
        assertEquals("CLIENTE SA", draft.payee)
        assertFalse(draft.expense)
    }

    @Test
    fun `spanish decimal comma`() {
        val draft = ShareParser.parse("Pago de 1.234,56 en TIENDA")
        assertEquals("1234.56", draft.amount)
        assertEquals("TIENDA", draft.payee)
    }

    @Test
    fun `merchant after en wins over trailing keyword`() {
        val draft = ShareParser.parse("Compra en OXXO por 45.5")
        assertEquals("45.50", draft.amount)
        assertEquals("OXXO", draft.payee)
    }

    @Test
    fun `text without an amount still becomes a memo`() {
        val draft = ShareParser.parse("Hola, sin montos aquí")
        assertEquals("", draft.amount)
        assertEquals("", draft.payee)
        assertTrue(draft.memo.startsWith("Hola"))
        assertTrue(draft.expense)
    }

    @Test
    fun `bare amount with thousands separator`() {
        assertEquals("1234.56", ShareParser.normaliseAmount("1.234,56"))
        assertEquals("1250.40", ShareParser.normaliseAmount("1,250.40"))
        assertEquals("1250.00", ShareParser.normaliseAmount("1,250"))
        assertEquals("85.50", ShareParser.normaliseAmount("85.5"))
    }

    @Test
    fun `blank share is harmless`() {
        assertEquals(SharedDraft(), ShareParser.parse("   "))
    }
}
