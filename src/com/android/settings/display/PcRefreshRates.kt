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

package com.android.settings.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display

/**
 * The refresh rates of the internal display (Settings > Display > Refresh rate).
 *
 * They are the modes the composer reports for the resolution in use, one per rounded rate. A rate
 * is applied as the display's preferred mode, so the panel really switches to it, and as the peak
 * refresh rate setting, which caps the rate the display mode director may pick. The minimum stays
 * at its default: set equal to the peak it held SurfaceFlinger at that rate during a 30 or 60 fps
 * video and made the browser render at it (#681).
 */
object PcRefreshRates {

    /** [mode] is the monitor mode to switch to, always at the size in use. */
    data class Choice(val key: String, val label: String, val mode: Display.Mode)

    fun choices(context: Context): List<Choice> {
        val display = display(context)
        val current = display.mode
        return display.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }
            .groupBy { Math.round(it.refreshRate) }
            .map { (rate, modes) -> choice(rate, modes.minByOrNull { Math.abs(it.refreshRate - rate) }!!) }
            .sortedBy { it.mode.refreshRate }
    }

    fun currentKey(context: Context): String = key(Math.round(display(context).mode.refreshRate))

    fun currentLabel(context: Context): String =
        choices(context).firstOrNull { it.key == currentKey(context) }?.label
            ?: label(Math.round(display(context).mode.refreshRate))

    fun apply(context: Context, choice: Choice) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        displayManager.setUserPreferredDisplayMode(Display.DEFAULT_DISPLAY, choice.mode, true)
        // Back to the default, also for a minimum an older version set to the peak (#681).
        Settings.System.putFloat(context.contentResolver, Settings.System.MIN_REFRESH_RATE, 0f)
        Settings.System.putFloat(context.contentResolver, Settings.System.PEAK_REFRESH_RATE, choice.mode.refreshRate)
    }

    private fun choice(rate: Int, mode: Display.Mode) = Choice(key(rate), label(rate), mode)

    private fun key(rate: Int) = rate.toString()

    private fun label(rate: Int) = "$rate Hz"

    private fun display(context: Context): Display =
        context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
}
