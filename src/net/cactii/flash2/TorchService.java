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

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class TorchService extends Service {
    static final String ACTION_ON = "net.cactii.flash2.ON";
    private static final String ACTION_OFF = "net.cactii.flash2.OFF";
    private static final String CHANNEL = "torch_active";
    private static final int NOTE_ID = 0x46a57001;
    private static boolean active;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FlashDevice flash;
    private boolean pending;
    private int mode;

    private final Runnable watchdog = () -> {
        if (pending || flash.getFlashMode() == FlashDevice.OFF) {
            fail();
        }
    };
    private final BroadcastReceiver state = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!active) {
                return;
            }
            if (pending) {
                requestLight();
            } else if (!flash.hasRequest()) {
                stopSelf();
            } else if (flash.getFlashMode() != FlashDevice.OFF) {
                handler.removeCallbacks(watchdog);
                getSystemService(NotificationManager.class).notify(NOTE_ID, notice(true));
            }
        }
    };

    static boolean isActive() { return active; }

    @Override public void onCreate() {
        super.onCreate();
        flash = FlashDevice.instance(this);
        registerReceiver(state, new IntentFilter(TorchSwitch.TORCH_STATE_CHANGED),
                Context.RECEIVER_NOT_EXPORTED);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_ON.equals(intent.getAction())) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (active) {
            return START_NOT_STICKY;
        }
        try {
            startForeground(NOTE_ID, notice(false), ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);
        } catch (IllegalStateException | SecurityException unavailable) {
            fail();
            return START_NOT_STICKY;
        }
        active = true;
        pending = true;
        mode = intent.getBooleanExtra("bright", false) ? FlashDevice.HIGH : FlashDevice.ON;
        handler.postDelayed(watchdog, 1800);
        requestLight();
        return START_NOT_STICKY;
    }

    private void requestLight() {
        if (!pending || !flash.isStateKnown()) {
            return;
        }
        pending = false;
        if (!flash.setFlashMode(mode)) {
            fail();
        }
    }

    private void fail() {
        TorchSwitch.reportFailure(this);
        stopSelf();
    }

    private Notification notice(boolean on) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        PendingIntent off = PendingIntent.getService(this, 1,
                new Intent(this, TorchService.class).setAction(ACTION_OFF), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.notification_icon)
                .setContentTitle(getString(on ? R.string.not_torch_title : R.string.a17_torch_starting))
                .setContentIntent(open).setOngoing(true)
                .addAction(R.drawable.ic_appwidget_torch_off, getString(R.string.not_torch_toggle), off)
                .build();
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(state);
        pending = false;
        active = false;
        if (flash.hasRequest()) {
            flash.setFlashMode(FlashDevice.OFF);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
