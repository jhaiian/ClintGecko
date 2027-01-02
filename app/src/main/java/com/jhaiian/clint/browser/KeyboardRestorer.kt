package com.jhaiian.clint.browser

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.jhaiian.clint.base.showSoftKeyboard

internal class KeyboardRestorer(private val window: Window) {

    private var wasOpen = false
    private var restorePending = false

    fun onFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) {
            onLeaving()
            return
        }
        wasOpen = false
        if (!restorePending) return
        restorePending = false
        window.decorView.postDelayed(::reopen, REOPEN_DELAY_MS)
    }

    fun onLeaving() {
        if (isOpen()) wasOpen = true
    }

    fun onStop() {
        restorePending = wasOpen
        val adjust = window.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
        val state = if (wasOpen) {
            WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        } else {
            WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        }
        window.setSoftInputMode(adjust or state)
    }

    private fun reopen() {
        val view = window.currentFocus ?: return
        val inputMethods = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (isOpen() || !view.hasWindowFocus() || !inputMethods.isAcceptingText) return
        view.showSoftKeyboard(window)
    }

    private fun isOpen(): Boolean {
        val decor = window.decorView
        if (ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.ime()) == true) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return false
        val visible = Rect().also(decor::getWindowVisibleDisplayFrame)
        return decor.height - visible.height() > decor.height / KEYBOARD_SHARE
    }

    private companion object {
        const val REOPEN_DELAY_MS = 300L
        const val KEYBOARD_SHARE = 5
    }
}
