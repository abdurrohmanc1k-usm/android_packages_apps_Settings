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

import android.os.SystemProperties
import android.system.Os
import com.android.settings.core.BasePreferenceController
import java.io.File

/**
 * Whether nouveau drives a GPU: the driver link of a /sys/class/drm/cardN device ends in "nouveau"
 * (only cardN, not the connectors like card0-eDP-1). The links are read by name with readlink: every
 * domain may read sysfs links and search sysfs folders (system/sepolicy domain.te), but system_app
 * may not list /sys/class/drm under an enforcing policy. Read each time, so a GPU added later counts.
 */
internal object PcNouveau {
    private const val DRM = "/sys/class/drm"
    private const val DRIVER = "nouveau"

    // DRM primary nodes are card0 upwards; a PC has a few at most.
    private const val MAX_CARDS = 16

    fun isPresent(): Boolean = (0 until MAX_CARDS).any { driverOf(it) == DRIVER }


    private fun driverOf(card: Int): String? =
        runCatching { File(Os.readlink("$DRM/card$card/device/driver")).name }.getOrNull()
}

/** What decides which Graphics options show: nouveau, or the Intel Gen7 Vulkan driver offered (#664). */
internal object PcGpuOptions {
    private const val VULKAN_OPT_IN = "vendor.pc.gpu.vulkan_opt_in"
    private const val HASVK_GEN7 = "hasvk_gen7"

    fun isHasvkGen7Offered(): Boolean = SystemProperties.get(VULKAN_OPT_IN) == HASVK_GEN7

    fun hasAny(): Boolean = PcNouveau.isPresent() || isHasvkGen7Offered()

    fun availability(isShown: Boolean): Int =
        if (isShown) BasePreferenceController.AVAILABLE
        else BasePreferenceController.UNSUPPORTED_ON_DEVICE
}
