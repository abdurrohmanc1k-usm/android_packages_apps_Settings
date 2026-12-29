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

package com.android.settings.wifi

import android.content.Context
import android.os.PowerManager
import android.os.SystemProperties

import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceScreen

import com.android.settings.R
import com.android.settings.core.TogglePreferenceController

import java.io.File

/**
 * Wi-Fi Direct, off when unset: persist.sys.pc.wifi_direct. A system rc file of the device
 * (pc-wifi-direct.rc, the way pc-gpu.rc keeps the graphics choices) creates or removes
 * /metadata/pc-wifi-direct, which wifi/pc-wifi-features.sh reads at the next start to keep or hide
 * android.hardware.wifi.direct. Shown only when some radio has a P2P device (vendor.pc.wifi.p2p, set by
 * pc-wifi-features.sh) and the image has that rc file; without it the choice would never reach /metadata.
 * A change asks for a restart.
 */
class PcWifiDirectPreferenceController(context: Context, preferenceKey: String) :
    TogglePreferenceController(context, preferenceKey) {

    private var preference: Preference? = null

    override fun getAvailabilityStatus(): Int =
        if (SystemProperties.getBoolean(PROP_P2P, false) && File(INIT_FILE).exists()) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun isChecked(): Boolean = SystemProperties.getBoolean(PROP_CHOICE, false)

    override fun setChecked(isChecked: Boolean): Boolean {
        val saved = runCatching { SystemProperties.set(PROP_CHOICE, isChecked.toString()) }.isSuccess
        if (saved) preference?.let { showRestartDialog(it.context) }
        return saved
    }

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_network

    private fun showRestartDialog(context: Context) {
        AlertDialog.Builder(context)
            .setTitle(R.string.pc_wifi_direct_restart_title)
            .setPositiveButton(R.string.pc_wifi_direct_restart) { _, _ ->
                context.getSystemService(PowerManager::class.java)?.reboot(null)
            }
            .setNegativeButton(R.string.pc_wifi_direct_later, null)
            .show()
    }

    private companion object {
        const val PROP_CHOICE = "persist.sys.pc.wifi_direct"
        const val PROP_P2P = "vendor.pc.wifi.p2p"
        const val INIT_FILE = "/system_ext/etc/init/pc-wifi-direct.rc"
    }
}
