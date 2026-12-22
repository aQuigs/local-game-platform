package com.sqftware.gamenight

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.device.DeviceMedia
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceMediaTest {
    /** Whoever else hosts is given the files themselves. */
    @Test
    fun aPageIsGivenEveryFileAsTheAppHasIt() {
        val media = DeviceMedia(ApplicationProvider.getApplicationContext())
        val files = listOf("src/main/res/drawable-nodpi", "src/main/res/font", "../sounds/raw").flatMap { File(it).listFiles().orEmpty().toList() }

        assertEquals(setOf("webp", "ttf", "ogg"), files.map { it.extension }.toSet())
        files.forEach { assertArrayEquals(it.name, it.readBytes(), media.read(it.name)) }
    }
}
