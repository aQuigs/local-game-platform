package com.sqftware.gamenight

import android.graphics.HardwareRenderer
import org.robolectric.annotation.ClassName
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowNativeHardwareRenderer
import org.robolectric.util.ReflectionHelpers.ClassParameter
import org.robolectric.util.ReflectionHelpers.callInstanceMethod

/** Draws only what a test takes a picture of, since drawing every frame takes most of the time the tests do. */
@Implements(HardwareRenderer::class, callNativeMethodsByDefault = true)
class UndrawnFrames : ShadowNativeHardwareRenderer() {
    @Implementation(methodName = "syncAndDrawFrame")
    protected fun drawIfPictured(@ClassName("android.graphics.FrameInfo") frame: Any): Int =
        if (isPictured) callInstanceMethod(this, "syncAndDrawFrame", ClassParameter(frame.javaClass, frame)) else 0
}
