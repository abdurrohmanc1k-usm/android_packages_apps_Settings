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
import android.os.SystemProperties
import android.text.format.DateFormat

import androidx.preference.Preference

import com.android.settings.R
import com.android.settings.core.TogglePreferenceController

import java.util.Date

/**
 * Adaptive charging (device power/AdaptiveCharging.cpp), off when unset:
 * persist.sys.pc.power.adaptive_charging. The Power HAL holds the battery at 80% and charges it to full
 * shortly before the PC is usually unplugged. Shown where the HAL controls charging (the same check as
 * [ChargeLimitPreferenceController]), and greyed out while the charge limit is on, which the HAL then
 * follows instead. The summary follows the HAL's state, vendor.pc.power.adaptive_charging, which
 * changes every few minutes and is read again each time the page shows.
 */
class AdaptiveChargingPreferenceController(context: Context, preferenceKey: String) :
    TogglePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int =
        if (SystemProperties.getInt(PROP_SUPPORTED, 0) == 1) AVAILABLE else UNSUPPORTED_ON_DEVICE

    override fun isChecked(): Boolean = SystemProperties.getBoolean(PROP_ENABLED, false)

    override fun setChecked(isChecked: Boolean): Boolean =
        runCatching { SystemProperties.set(PROP_ENABLED, isChecked.toString()) }.isSuccess

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        preference.isEnabled = !isChargeLimitOn()
        refreshSummary(preference)
    }

    override fun getSummary(): CharSequence =
        if (isChargeLimitOn()) mContext.getString(R.string.pc_power_adaptive_charging_limit_on)
        else stateSummary() ?: mContext.getString(R.string.pc_power_adaptive_charging_summary)

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_system

    /** A charge limit below 100% (ChargeLimitPreferenceController): the HAL ignores adaptive charging. */
    private fun isChargeLimitOn(): Boolean = SystemProperties.getInt(PROP_CHARGE_LIMIT, 0) in 1..99

    /**
     * The HAL's state in words: "learning", or "holding <epoch>" / "finishing <epoch>" with the time the
     * battery should be full (UTC epoch seconds). Null for "off", "idle" and anything else.
     */
    private fun stateSummary(): CharSequence? {
        val state = SystemProperties.get(PROP_STATE).trim().split(' ')
        return when (state.first()) {
            STATE_LEARNING -> mContext.getString(R.string.pc_power_adaptive_charging_learning)
            STATE_HOLDING, STATE_FINISHING -> state.getOrNull(1)?.toLongOrNull()?.let { fullBy(it) }
            else -> null
        }
    }

    private fun fullBy(epochSeconds: Long): CharSequence =
        mContext.getString(
            R.string.pc_power_adaptive_charging_full_by,
            DateFormat.getTimeFormat(mContext).format(Date(epochSeconds * 1000L)),
        )

    private companion object {
        const val PROP_SUPPORTED = "vendor.pc.power.charge_limit"
        const val PROP_ENABLED = "persist.sys.pc.power.adaptive_charging"
        const val PROP_STATE = "vendor.pc.power.adaptive_charging"
        const val PROP_CHARGE_LIMIT = "persist.sys.pc.power.charge_limit"
        const val STATE_LEARNING = "learning"
        const val STATE_HOLDING = "holding"
        const val STATE_FINISHING = "finishing"
    }
}
