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

package com.android.settings.system.graphics

import android.content.Context
import android.os.SystemProperties
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settings.core.TogglePreferenceController

/** The System page's entry for the Graphics page: only when nouveau drives a GPU. */
class PcGraphicsEntryPreferenceController(context: Context, preferenceKey: String) :
    BasePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = PcNouveau.availability()
}

/**
 * A switch on the Graphics page: a boolean system property ("true" or "false", off when unset),
 * shown only when nouveau drives a GPU. The property types and who reads them are in
 * device/pc/pc_x86_64 (sepolicy pc_gpu_settings_prop, README "NVIDIA options"). One more option is
 * a subclass below that names its property, plus its entry in pc_graphics_settings.xml.
 */
abstract class PcNouveauPropertyPreferenceController(
    context: Context,
    preferenceKey: String,
    private val property: String,
) : TogglePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = PcNouveau.availability()

    override fun isChecked(): Boolean = SystemProperties.getBoolean(property, false)

    override fun setChecked(isChecked: Boolean): Boolean {
        SystemProperties.set(property, isChecked.toString())
        return true
    }

    override fun isSliceable(): Boolean = false

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_system
}

/**
 * NVIDIA reclocking: init.pc.rc runs pc-gpu-clock.sh at each change, which sets a Kepler or
 * GeForce GT 2xx/3xx card to its fastest level, and back to its slowest when turned off.
 */
class PcGpuReclockPreferenceController(context: Context, preferenceKey: String) :
    PcNouveauPropertyPreferenceController(context, preferenceKey, "persist.sys.pc.gpu.reclock")

/**
 * NVK for NVIDIA cards older than Turing: pc-gpu.rc keeps it as /metadata/pc-nvk-older, read by
 * pc-drivers.sh at the next start.
 */
class PcGpuNvkOlderPreferenceController(context: Context, preferenceKey: String) :
    PcNouveauPropertyPreferenceController(context, preferenceKey, "persist.sys.pc.gpu.nvk_older")

/** OpenGL through Zink on NVK (GeForce RTX 20 to 40, GTX 16), from the next start. */
class PcGpuZinkPreferenceController(context: Context, preferenceKey: String) :
    PcNouveauPropertyPreferenceController(context, preferenceKey, "persist.sys.pc.gpu.zink")
