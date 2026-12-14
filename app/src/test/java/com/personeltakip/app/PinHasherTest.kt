package com.personeltakip.app

import com.personeltakip.app.domain.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun hashesAndVerifiesPinAccurately() {
        val hash = PinHasher.hash("1234")
        assertTrue(PinHasher.verify("1234", hash))
        assertFalse(PinHasher.verify("4321", hash))
        assertFalse(PinHasher.verify("", hash))
    }
}
