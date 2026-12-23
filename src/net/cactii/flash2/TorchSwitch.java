/*
 * Copyright (C) 2013 The CyanogenMod Project
 * Copyright (C) 2026 Artemis Development Group
 *
 * Modified for artemisOS (Android 17) on 2026-12-18.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 3 as published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston,
 * MA  02110-1301, USA.
 */

package net.cactii.flash2;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.preference.PreferenceManager;

public class TorchSwitch extends BroadcastReceiver {
    public static final String TOGGLE_FLASHLIGHT = "net.cactii.flash2.TOGGLE_FLASHLIGHT";
    public static final String TORCH_STATE_CHANGED = "net.cactii.flash2.TORCH_STATE_CHANGED";
    static final String TORCH_FAILED = "net.cactii.flash2.TORCH_FAILED";
    static final String BRIGHT_CONFIRMED = "a17_bright_confirmed";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (TOGGLE_FLASHLIGHT.equals(intent.getAction())) {
            toggle(context, intent.getBooleanExtra("bright", false));
        }
    }

    static void toggle(Context context, boolean bright) {
        FlashDevice flash = FlashDevice.instance(context);
        Intent service = new Intent(context, TorchService.class);
        if (TorchService.isActive()) {
            context.stopService(service);
            return;
        }
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                || !flash.hasRearFlash()) {
            reportFailure(context);
            return;
        }
        boolean useBright = bright && flash.supportsHighBrightness()
                && PreferenceManager.getDefaultSharedPreferences(context)
                        .getBoolean(BRIGHT_CONFIRMED, false);
        try {
            context.startForegroundService(service.setAction(TorchService.ACTION_ON)
                    .putExtra("bright", useBright));
        } catch (IllegalStateException | SecurityException unavailable) {
            reportFailure(context);
        }
    }

    static void reportFailure(Context context) {
        context.sendBroadcast(new Intent(TORCH_FAILED).setPackage(context.getPackageName()));
    }
}
