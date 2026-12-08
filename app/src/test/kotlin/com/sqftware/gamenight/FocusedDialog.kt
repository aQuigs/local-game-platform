package com.sqftware.gamenight

import android.app.Dialog
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowViewRootImpl

/** Robolectric leaves a dialog's window without the focus a device gives it. */
@Implements(Dialog::class)
class FocusedDialog : ShadowDialog() {
    @RealObject
    private lateinit var dialog: Dialog

    @Implementation
    override fun show() {
        super.show()
        Shadow.extract<ShadowViewRootImpl>(checkNotNull(dialog.window).decorView.parent).callWindowFocusChanged(true)
    }
}
