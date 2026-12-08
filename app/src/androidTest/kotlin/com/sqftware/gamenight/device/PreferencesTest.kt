package com.sqftware.gamenight.device

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** In the device's own storage. */
@RunWith(AndroidJUnit4::class)
class PreferencesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val saved get() = Preferences(context, "test")

    @Test
    fun whatIsKeptIsThereUntilItIsForgotten() {
        saved["a"] = "1"
        assertEquals("1", saved["a"])
        assertNull(Preferences(context, "another")["a"])

        saved["a"] = null
        assertNull(saved["a"])
    }
}
