package com.vsekat.space.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortForwardConfigTest {

    @Test
    fun serializeRoundTrip() {
        val config = PortForwardConfig(
            "com.sky.browser", 0, 18134, 8134, lan = true, enabled = true)
        assertEquals(config, PortForwardConfig.parse(config.serialize()))
    }

    @Test
    fun loopbackIsDefaultShape() {
        val config = PortForwardConfig(
            "com.sky.browser", 1, 18931, 8931, lan = false, enabled = true)
        val parsed = PortForwardConfig.parse(config.serialize())
        assertFalse(parsed!!.lan)
        assertEquals(1, parsed.userId)
    }

    @Test
    fun invalidRejected() {
        assertNull(PortForwardConfig.parse("x|0|80|8134|false|true"))
        assertNull(PortForwardConfig.parse("x|0|18134|70000|false|true"))
        assertNull(PortForwardConfig.parse("garbage"))
        assertTrue(PortForwardConfig.isValidPort(1024))
        assertFalse(PortForwardConfig.isValidPort(1023))
    }
}
