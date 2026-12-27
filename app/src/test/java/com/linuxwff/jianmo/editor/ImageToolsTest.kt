package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageToolsTest {
    @Test fun compressionThreshold() {
        assertFalse(ImageTools.shouldCompress(2L * 1024 * 1024))
        assertTrue(ImageTools.shouldCompress(2L * 1024 * 1024 + 1))
    }

    @Test fun targetSizeScalesLargerDimension() {
        assertEquals(1920 to 1440, ImageTools.targetSize(4000, 3000))
        assertEquals(960 to 1920, ImageTools.targetSize(1000, 2000))
        assertEquals(1000 to 800, ImageTools.targetSize(1000, 800))
        assertEquals(0 to 0, ImageTools.targetSize(0, 100))
    }
}
