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

package com.android.settings.security

import android.content.Context
import android.os.SystemProperties

import com.android.settings.R
import com.android.settings.core.TogglePreferenceController

import java.io.File

/**
 * USB protection while locked (device usblock/), off when unset: persist.sys.pc.usb_lock.enabled.
 * With it on, pc-usb-lock.rc keeps USB devices plugged in while the screen is locked off until the
 * unlock (keyboards and mice still work); turned off, init lets in what was kept off. Shown only where
 * the image has the feature (/vendor/etc/init/pc-usb-lock.rc; Waydroid builds do not ship it).
 */
class UsbLockPreferenceController(context: Context, preferenceKey: String) :
    TogglePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int =
        if (File(INIT_FILE).exists()) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun isChecked(): Boolean = SystemProperties.getBoolean(PROP, false)

    override fun setChecked(isChecked: Boolean): Boolean =
        runCatching { SystemProperties.set(PROP, isChecked.toString()) }.isSuccess

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_security

    private companion object {
        const val PROP = "persist.sys.pc.usb_lock.enabled"
        const val INIT_FILE = "/vendor/etc/init/pc-usb-lock.rc"
    }
}
