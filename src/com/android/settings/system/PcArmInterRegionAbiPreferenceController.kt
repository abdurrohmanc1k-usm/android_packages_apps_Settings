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
import android.os.SystemProperties

import androidx.preference.Preference
import androidx.preference.PreferenceScreen

import com.android.settings.R
import com.android.settings.core.TogglePreferenceController

/**
 * The arm64 translator's optimized inter-region ABI (#700), off when unset:
 * persist.sys.pc.arm.inter_region_abi. init (device rootdir/pc-arm-cpuinfo.rc) turns it into
 * ro.berberis.flags=opt-inter-region-abi before zygote starts, so it applies from the next start on.
 * Shown only where the image has the arm64 translator (ro.dalvik.vm.isa.arm64). The switch is the
 * saved choice; while it differs from the running flags the summary asks for a restart.
 */
class PcArmInterRegionAbiPreferenceController(context: Context, preferenceKey: String) :
    TogglePreferenceController(context, preferenceKey) {

    private var preference: Preference? = null

    override fun getAvailabilityStatus(): Int =
        if (SystemProperties.get(PROP_ARM64_ISA).isNotEmpty()) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun isChecked(): Boolean = SystemProperties.getBoolean(PROP_CHOICE, false)

    override fun setChecked(isChecked: Boolean): Boolean {
        val saved = runCatching { SystemProperties.set(PROP_CHOICE, isChecked.toString()) }.isSuccess
        refreshSummary(preference)
        return saved
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        refreshSummary(preference)
    }

    override fun getSummary(): CharSequence =
        mContext.getString(
            if (isChecked() == isRunning()) R.string.pc_arm_inter_region_abi_summary
            else R.string.pc_arm_inter_region_abi_restart
        )

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_system

    private fun isRunning(): Boolean = SystemProperties.get(PROP_FLAGS).contains(FLAG)

    private companion object {
        const val PROP_CHOICE = "persist.sys.pc.arm.inter_region_abi"
        const val PROP_ARM64_ISA = "ro.dalvik.vm.isa.arm64"
        const val PROP_FLAGS = "ro.berberis.flags"
        const val FLAG = "opt-inter-region-abi"
    }
}
