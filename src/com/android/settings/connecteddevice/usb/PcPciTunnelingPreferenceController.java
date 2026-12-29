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

package com.android.settings.connecteddevice.usb;

import android.content.Context;
import android.hardware.usb.UsbManager;
import android.hardware.usb.flags.Flags;

import androidx.annotation.Nullable;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

import java.util.Map;

/**
 * The PCI tunnels switch of {@link UsbDetailsPciTunnelingController} in Connected devices > Connection
 * preferences, so it can be turned on before a dock is plugged in: USB Details only opens while a
 * USB-C partner is connected. Shown when the flag is on and the USB service supports the control
 * (UsbManager#getPciTunnelingControlAllowedStatus is not PCI_TUNNEL_CTRL_UNSUPPORTED); greyed out with
 * the reason when it is not allowed for this user.
 */
public class PcPciTunnelingPreferenceController extends TogglePreferenceController {

    /** Control status to the summary that says why the switch is greyed out. */
    private static final Map<Integer, Integer> DISALLOWED_SUMMARIES = Map.of(
            UsbManager.PCI_TUNNEL_CTRL_DISALLOWED_FOR_NONADMIN_USER,
            R.string.usb_pci_tunnel_control_disallowed_nonadmin_summary,
            UsbManager.PCI_TUNNEL_CTRL_DISALLOWED_BY_ENTERPRISE_POLICY,
            R.string.usb_pci_tunnel_control_disallowed_by_enterprise_summary,
            UsbManager.PCI_TUNNEL_CTRL_DISALLOWED_BY_APM,
            R.string.usb_pci_tunnel_control_disallowed_by_apm_summary);

    @Nullable
    private final UsbManager mUsbManager;

    public PcPciTunnelingPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
        mUsbManager = context.getSystemService(UsbManager.class);
    }

    @Override
    public int getAvailabilityStatus() {
        if (!Flags.enablePciTunnelControl() || mUsbManager == null) {
            return UNSUPPORTED_ON_DEVICE;
        }
        return controlStatus() == UsbManager.PCI_TUNNEL_CTRL_UNSUPPORTED
                ? UNSUPPORTED_ON_DEVICE : AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return mUsbManager != null && mUsbManager.isPciTunnelingEnabled();
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        if (mUsbManager == null) {
            return false;
        }
        mUsbManager.setPciTunnelingEnabled(isChecked);
        return true;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        preference.setEnabled(controlStatus() == UsbManager.PCI_TUNNEL_CTRL_SUPPORTED);
        refreshSummary(preference);
    }

    @Override
    public CharSequence getSummary() {
        return mContext.getText(DISALLOWED_SUMMARIES.getOrDefault(
                controlStatus(), R.string.usb_pci_tunnel_control_summary));
    }

    @Override
    public boolean isSliceable() {
        return false;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_connected_devices;
    }

    private int controlStatus() {
        return mUsbManager == null
                ? UsbManager.PCI_TUNNEL_CTRL_UNSUPPORTED
                : mUsbManager.getPciTunnelingControlAllowedStatus();
    }
}
