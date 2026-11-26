package com.semo.keyboard.ui.keyboard

import com.semo.keyboard.domain.model.EditAction

enum class KeyFeedback { STANDARD, DELETE, MODIFIER, SPACE, RETURN, SELECTION, LONG_PRESS }

interface InputBridge {
    fun commitText(text: String)
    fun deleteBackward()
    /** Types [open] and [close] together and leaves the cursor between them. */
    fun commitPair(open: String, close: String)
    /** If [close] is right after the cursor, moves past it and returns true. */
    fun stepOverClosing(close: String): Boolean
    /** Deletes the character before the cursor together with [close] right after it; false when it is not there. */
    fun deletePair(close: String): Boolean
    fun deleteSurrounding(count: Int)
    fun performEnter()
    fun switchKeyboard()
    fun hideKeyboard()
    fun commitImage(fileName: String, mime: String): Boolean
    fun commitFile(fileName: String, mime: String, label: String): Boolean
    fun copyFileToClipboard(fileName: String, mime: String, label: String)
    fun copyLargeTextToClipboard(text: String)
    fun cancelPaste()
    fun copyToClipboard(text: String)
    fun copyImageToClipboard(fileName: String, mime: String)
    fun textBeforeCursor(length: Int): String
    fun textAfterCursor(length: Int): String = ""
    fun replaceBeforeCursor(deleteCount: Int, text: String)
    fun fieldText(): String
    fun replaceFieldText(text: String)
    fun textBeforeCursorWithin(length: Int, timeoutMs: Long, skipIfSlow: Boolean): String?
    fun keyFeedback(sound: Boolean, haptic: Boolean, kind: KeyFeedback = KeyFeedback.STANDARD, volume: Float = 1f)
    fun moveCursor(delta: Int)
    fun moveCursorVertical(lines: Int)
    fun performEdit(action: EditAction)
    fun startVoiceInput()
    fun voiceStart(languageTag: String, options: com.semo.keyboard.domain.model.VoiceOptions)
    fun voiceFinish()
    fun voiceCancel()
    fun openSettings()
    fun openVoiceSettings()
}
