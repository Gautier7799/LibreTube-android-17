package com.github.libretube.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DataSaverModeTest {
    @Test
    fun automaticQualityIsCappedAt480p() {
        assertEquals(480, DataSaverMode.limitVideoResolution(null))
    }

    @Test
    fun higherPreferredQualityIsCappedAt480p() {
        assertEquals(480, DataSaverMode.limitVideoResolution(1080))
        assertEquals(480, DataSaverMode.limitVideoResolution(720))
    }

    @Test
    fun lowerPreferredQualityIsPreserved() {
        assertEquals(360, DataSaverMode.limitVideoResolution(360))
        assertEquals(240, DataSaverMode.limitVideoResolution(240))
    }

    @Test
    fun exactCapIsPreserved() {
        assertEquals(480, DataSaverMode.limitVideoResolution(480))
    }
}
