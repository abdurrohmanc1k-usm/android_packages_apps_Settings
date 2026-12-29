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
import android.os.SystemProperties

import com.android.settings.core.BasePreferenceController

/**
 * "Restart to Windows" on a PC that also starts Windows: the preference's intent opens PcInstaller's
 * RestartToWindowsActivity, which asks, sets GRUB's next entry and restarts (it needs
 * org.lineageos.pcinstaller.permission.RESTART_TO_WINDOWS, in the manifest). pc-installd puts
 * androidboot.pc.windows on the LineageOS entries only when the startup menu shows a Windows entry and
 * can start it once, so it shows only while ro.boot.pc.windows is set and the activity is there: the
 * same rule as SystemUI's power menu (globalactions RestartToWindows.isAvailable).
 */
class PcRestartToWindowsPreferenceController(context: Context, preferenceKey: String) :
    BasePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int =
        if (canRestartToWindows()) AVAILABLE else UNSUPPORTED_ON_DEVICE

    private fun canRestartToWindows(): Boolean =
        SystemProperties.get(PROP_WINDOWS_ENTRY).isNotEmpty() &&
            mContext.packageManager.resolveActivity(
                Intent(ACTION).setPackage(PACKAGE), 0) != null

    private companion object {
        const val PROP_WINDOWS_ENTRY = "ro.boot.pc.windows"
        const val ACTION = "org.lineageos.pcinstaller.action.RESTART_TO_WINDOWS"
        const val PACKAGE = "org.lineageos.pcinstaller"
    }
}
