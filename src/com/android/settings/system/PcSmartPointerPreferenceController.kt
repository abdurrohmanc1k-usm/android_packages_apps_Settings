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

package com.android.settings.system

import android.content.Context
import android.content.Intent
import android.provider.Settings

import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.core.TogglePreferenceController

/**
 * Smart pointer (packages/apps/PcSmartPointer): Settings.Secure pc_smart_pointer_enabled, off when unset.
 * SystemUI listens for the pointer shake and opens it on Meta+G only while it is on. Shown only where the
 * app is installed (the microG edition; the Google apps edition hides it and has Google's Magic Pointer).
 */
class PcSmartPointerPreferenceController(context: Context, preferenceKey: String) :
    TogglePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = PcSmartPointer.availability(mContext)

    override fun isChecked(): Boolean =
        Settings.Secure.getInt(mContext.contentResolver, SETTING, 0) != 0

    override fun setChecked(isChecked: Boolean): Boolean =
        Settings.Secure.putInt(mContext.contentResolver, SETTING, if (isChecked) 1 else 0)

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_system

    companion object {
        /** SystemUI ContextualCursorInteractor and PcSmartPointer PointerSettings: the names must match. */
        private const val SETTING = "pc_smart_pointer_enabled"
    }
}

/** Opens the app's own screen (shake, sensitivity, assistant); same availability as the switch. */
class PcSmartPointerPreferencesController(context: Context, preferenceKey: String) :
    BasePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = PcSmartPointer.availability(mContext)
}

object PcSmartPointer {
    private const val ACTION_SETTINGS = "org.lineageos.pcsmartpointer.action.SETTINGS"

    fun availability(context: Context): Int =
        context.packageManager.resolveActivity(Intent(ACTION_SETTINGS), 0)
            ?.let { BasePreferenceController.AVAILABLE }
            ?: BasePreferenceController.UNSUPPORTED_ON_DEVICE
}
