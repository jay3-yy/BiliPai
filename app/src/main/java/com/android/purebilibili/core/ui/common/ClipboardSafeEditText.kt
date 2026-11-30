package com.android.purebilibili.core.ui.common

import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText

/** A denied clipboard query must not abort an accessibility request for this editor. */
internal open class ClipboardSafeEditText(context: Context) : EditText(context) {
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        try {
            super.onInitializeAccessibilityNodeInfo(info)
        } catch (error: SecurityException) {
            if (!error.isClipboardReadDenied()) throw error
            // TextView fills in the text and editing semantics before querying paste availability.
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean =
        try {
            super.performAccessibilityAction(action, arguments)
        } catch (error: SecurityException) {
            if (action != AccessibilityNodeInfo.ACTION_PASTE || !error.isClipboardReadDenied()) throw error
            false
        }

    override fun onTextContextMenuItem(id: Int): Boolean =
        try {
            super.onTextContextMenuItem(id)
        } catch (error: SecurityException) {
            if ((id != android.R.id.paste && id != android.R.id.pasteAsPlainText) ||
                !error.isClipboardReadDenied()
            ) throw error
            false
        }
}

private fun SecurityException.isClipboardReadDenied(): Boolean =
    message?.contains("READ_CLIPBOARD") == true
