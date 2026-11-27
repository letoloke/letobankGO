package com.letobank.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingTest {
    @Test
    fun parsesDesktopPairingLink() {
        val pairing = Pairing.parse(
            "letobankgo://connect?url=http%3A%2F%2F192.168.1.5%3A8787" +
                "&token=secret-token",
        )

        assertEquals("http://192.168.1.5:8787", pairing?.serverUrl)
        assertEquals("secret-token", pairing?.token)
    }

    @Test
    fun rejectsUnrelatedQrCodes() {
        assertNull(Pairing.parse("https://example.com"))
        assertNull(Pairing.parse("letobankgo://connect?url=http%3A%2F%2Fhost"))
        assertNull(Pairing.parse("letobankgo://other?url=x&token=y"))
    }
}
