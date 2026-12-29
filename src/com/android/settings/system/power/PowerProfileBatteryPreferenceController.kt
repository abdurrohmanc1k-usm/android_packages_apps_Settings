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

package com.android.settings.system.power

import android.content.Context

import androidx.preference.Preference
import androidx.preference.PreferenceScreen

import com.android.settings.R
import com.android.settings.Utils

/**
 * Performance mode on battery (persist.sys.pc.power.profile_battery), an opt-in: "Same as plugged in",
 * the default, clears it and the HAL keeps one mode for both. Shown on PCs with a battery when the HAL
 * offers modes. Choosing one renames the main choice to "when plugged in".
 */
class PowerProfileBatteryPreferenceController(context: Context, preferenceKey: String) :
    PowerListPreferenceController(context, preferenceKey) {

    private var pluggedIn: Preference? = null

    override fun getAvailabilityStatus(): Int =
        if (PowerProfiles.offered().isNotEmpty() && Utils.isBatteryPresent(mContext)) AVAILABLE
        else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        pluggedIn = screen.findPreference(KEY_PLUGGED_IN)
    }

    override fun choices(): Map<String, Int> =
        linkedMapOf(SAME to R.string.pc_power_profile_battery_same) + PowerProfiles.offered()

    override fun readValue(): String =
        PowerProfiles.currentOnBattery().takeIf { it in PowerProfiles.offered() } ?: SAME

    override fun writeValue(value: String): Boolean {
        val stored = PowerProfiles.writeOnBattery(if (value == SAME) "" else value)
        pluggedIn?.setTitle(PowerProfiles.pluggedInTitle())
        return stored
    }

    private companion object {
        /** The list's own value for "Same as plugged in", stored as an empty property. */
        const val SAME = "same"
        const val KEY_PLUGGED_IN = "pc_power_profile"
    }
}
