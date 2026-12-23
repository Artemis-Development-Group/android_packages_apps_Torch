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

import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.util.Log;

/** A17 hardware adapter for the original CM Torch app. */
public final class FlashDevice {
    public static final int STROBE = -1;
    public static final int OFF = 0;
    public static final int ON = 1;
    public static final int HIGH = 128;
    public static final int DEATH_RAY = 3;

    private static FlashDevice instance;
    private final Context context;
    private final CameraManager manager;
    private String cameraId;
    private int maximum = 1;
    private int normal = 1;
    private boolean known;
    private boolean available;
    private boolean enabled;
    private int requested = OFF;

    private FlashDevice(Context app) {
        context = app;
        manager = app.getSystemService(CameraManager.class);
        if (manager != null) {
            manager.registerTorchCallback(app.getMainExecutor(), new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String id, boolean on) {
                    update(id, true, on);
                }

                @Override
                public void onTorchModeUnavailable(String id) {
                    update(id, false, false);
                }
            });
        }
    }

    public static synchronized FlashDevice instance(Context context) {
        if (instance == null) {
            instance = new FlashDevice(context.getApplicationContext());
        }
        return instance;
    }

    // Read the current HAL-backed flash capabilities. Never open the camera or a preview.
    public synchronized void prepare() {
        if (manager == null || cameraId != null) {
            return;
        }
        try {
            for (String candidate : manager.getCameraIdList()) {
                CameraCharacteristics info = manager.getCameraCharacteristics(candidate);
                Integer lens = info.get(CameraCharacteristics.LENS_FACING);
                if (!Boolean.TRUE.equals(info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))
                        || lens == null || lens != CameraCharacteristics.LENS_FACING_BACK) {
                    continue;
                }
                cameraId = candidate;
                Integer max = info.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                Integer base = info.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL);
                maximum = max == null ? 1 : max;
                normal = base == null ? 1 : base;
                break;
            }
        } catch (CameraAccessException | IllegalArgumentException | SecurityException unavailable) {
            Log.w("TorchDevice", "Rear flash capability unavailable", unavailable);
        }
    }

    private synchronized void update(String id, boolean ready, boolean on) {
        prepare();
        if (!id.equals(cameraId)) {
            return;
        }
        known = true;
        available = ready;
        enabled = on;
        if (!ready || !on) {
            requested = OFF;
        }
        context.sendBroadcast(new Intent(TorchSwitch.TORCH_STATE_CHANGED)
                .setPackage(context.getPackageName()).putExtra("state", getFlashMode() == OFF ? 0 : 1));
    }

    public synchronized boolean hasRearFlash() {
        prepare();
        return cameraId != null;
    }

    public synchronized boolean supportsHighBrightness() {
        prepare();
        return cameraId != null && maximum > normal;
    }

    public synchronized boolean isStateKnown() {
        return known;
    }

    public synchronized boolean hasRequest() {
        return requested != OFF;
    }

    public synchronized boolean setFlashMode(int mode) {
        prepare();
        if (cameraId == null || !known || !available) {
            return false;
        }
        try {
            if (mode == OFF) {
                if (requested == OFF) {
                    return true;
                }
                manager.setTorchMode(cameraId, false);
                requested = OFF;
                return true;
            }
            if ((mode != ON && mode != HIGH && mode != DEATH_RAY)
                    || (enabled && requested == OFF)) {
                return false;
            }
            if (mode != ON) {
                if (!supportsHighBrightness()) {
                    return false;
                }
                manager.turnOnTorchWithStrengthLevel(cameraId, maximum);
            } else if (requested != OFF && requested != ON && supportsHighBrightness()) {
                manager.turnOnTorchWithStrengthLevel(cameraId, normal);
            } else {
                manager.setTorchMode(cameraId, true);
            }
            requested = mode;
            return true;
        } catch (CameraAccessException | IllegalArgumentException | SecurityException unavailable) {
            Log.w("TorchDevice", "Android could not change the rear torch", unavailable);
            return false;
        }
    }

    public synchronized int getFlashMode() {
        return available && enabled ? requested : OFF;
    }
}
