package com.sqftware.gamenight

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.device.DeviceMedia
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceMediaTest {
    /** Whoever else hosts is given the files themselves. */
    @Test
    fun aPageIsGivenEveryFileAsTheAppHasIt() {
        val media = DeviceMedia(ApplicationProvider.getApplicationContext())
        val files = listOf("src/main/res/drawable-nodpi", "src/main/res/raw", "src/main/res/font", "../sounds/raw").flatMap { File(it).listFiles().orEmpty().toList() }

        assertEquals(setOf("webp", "svg", "ttf", "ogg"), files.map { it.extension }.toSet())
        files.forEach { assertArrayEquals(it.name, it.readBytes(), media.read(it.name)) }
        for (none in listOf("none.webp", "music_lofi.svg")) assertNull(none, media.read(none))
    }

    /** Or anyone could have the host read one file under names without end. */
    @Test
    fun noFileIsGivenByItsNumber() {
        val media = DeviceMedia(ApplicationProvider.getApplicationContext())

        for (name in listOf("${R.drawable.desk}", "0${R.drawable.desk}", "1")) assertNull(name, media.read("$name.webp"))
    }
}
