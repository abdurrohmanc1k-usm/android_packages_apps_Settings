/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.privacy.applock

import android.content.Context
import android.content.DialogInterface
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.android.settings.R
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets

/**
 * A password dialog of the App lock page: one field, or two (password and confirmation) for a new
 * password. It stays open while the caller checks the password, then the caller either closes it
 * or shows why the password was refused.
 */
class AppLockPasswordDialog(
    private val context: Context,
    @param:StringRes private val title: Int,
    private val isNewPassword: Boolean,
    private val onSubmit: (AppLockPasswordDialog, ByteArray) -> Unit,
    private val onCancel: () -> Unit,
) {
    private var neutralText = 0
    private var neutralAction: (() -> Unit)? = null
    private var dialog: AlertDialog? = null
    private lateinit var field: EditText
    private var confirmField: EditText? = null
    private lateinit var status: TextView
    private var isDone = false

    /** A third button, such as "Forgot password"; it closes the dialog without calling onCancel. */
    fun setNeutralButton(@StringRes text: Int, action: () -> Unit): AppLockPasswordDialog {
        neutralText = text
        neutralAction = action
        return this
    }

    fun show() {
        val padding = dp(24)
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, dp(8), padding, 0)
        }
        field = newField(R.string.pc_app_lock_password_hint) {
            // With a confirmation field, Enter in the first one moves to the second.
            confirmField?.requestFocus() ?: submit()
        }
        content.addView(field)
        if (isNewPassword) {
            confirmField = newField(R.string.pc_app_lock_confirm_hint) { submit() }
                .also { content.addView(it) }
        }
        status = TextView(context).apply { setPadding(0, dp(8), 0, 0) }
        content.addView(status)

        val builder = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(content)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .setOnCancelListener { cancel() }
        if (neutralAction != null) {
            builder.setNeutralButton(neutralText, null)
        }
        val created = builder.create()
        created.setCanceledOnTouchOutside(false)
        created.setOnShowListener {
            // Set here so a tap does not close the dialog before the password is checked.
            created.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener { submit() }
            created.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener {
                created.dismiss()
                cancel()
            }
            created.getButton(DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener {
                isDone = true
                created.dismiss()
                neutralAction?.invoke()
            }
            field.requestFocus()
        }
        created.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog = created
        created.show()
    }

    /** Shows why the password was refused and lets the person try again. */
    fun showError(message: CharSequence?) {
        status.text = message
        setInputEnabled(true)
    }

    fun close() {
        isDone = true
        dialog?.dismiss()
    }

    private fun cancel() {
        if (isDone) return
        isDone = true
        onCancel()
    }

    private fun submit() {
        if (isDone || !field.isEnabled) return
        val password = takeBytes(field.text)
        val confirmation = confirmField?.let { takeBytes(it.text) }
        if (password.isEmpty()) return
        if (isNewPassword) {
            val refusal = when {
                password.size < AppLockCredential.MIN_PASSWORD_LENGTH ->
                    R.string.pc_app_lock_password_too_short
                !password.contentEquals(confirmation) -> R.string.pc_app_lock_password_mismatch
                else -> 0
            }
            confirmation?.fill(0)
            if (refusal != 0) {
                password.fill(0)
                showError(context.getString(refusal))
                return
            }
        }
        status.text = null
        setInputEnabled(false)
        onSubmit(this, password)
    }

    private fun setInputEnabled(isEnabled: Boolean) {
        field.isEnabled = isEnabled
        confirmField?.isEnabled = isEnabled
        dialog?.getButton(DialogInterface.BUTTON_POSITIVE)?.isEnabled = isEnabled
        if (isEnabled) field.requestFocus()
    }

    private fun newField(@StringRes hint: Int, onEnter: () -> Unit) = EditText(context).apply {
        setHint(hint)
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        setOnEditorActionListener { _, _, _ ->
            onEnter()
            true
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()

    private companion object {
        /** The typed text as UTF-8 bytes; the field is emptied. */
        fun takeBytes(text: Editable): ByteArray {
            val chars = CharArray(text.length)
            TextUtils.getChars(text, 0, chars.size, chars, 0)
            text.clear()
            val buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(chars))
            val bytes = buffer.array().copyOfRange(buffer.position(), buffer.limit())
            chars.fill('\u0000')
            buffer.array().fill(0)
            return bytes
        }
    }
}
