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
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.preference.PreferenceManager;
import android.widget.RemoteViews;

public class TorchWidgetProvider extends AppWidgetProvider {
    private static final String TOGGLE_WIDGET = "net.cactii.flash2.TOGGLE_WIDGET";
    private static final TorchWidgetProvider INSTANCE = new TorchWidgetProvider();

    static TorchWidgetProvider getInstance() { return INSTANCE; }

    static boolean ownsWidget(Context context, int id) {
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            return false;
        }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id);
        return info != null && new ComponentName(context, TorchWidgetProvider.class)
                .equals(info.provider);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) {
            updateState(context, id);
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (TOGGLE_WIDGET.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (!ownsWidget(context, id)) {
                return;
            }
            SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(context);
            TorchSwitch.toggle(context, p.getBoolean("widget_bright_" + id, false));
        } else if (TorchSwitch.TORCH_STATE_CHANGED.equals(intent.getAction())) {
            updateAllStates(context);
        }
    }

    private static PendingIntent control(Context context, int id) {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                && !TorchService.isActive()) {
            return PendingIntent.getActivity(context, id, new Intent(context, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE);
        }
        Intent toggle = new Intent(context, TorchWidgetProvider.class).setAction(TOGGLE_WIDGET)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        return PendingIntent.getBroadcast(context, id, toggle,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public void updateAllStates(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, TorchWidgetProvider.class))) {
            updateState(context, id);
        }
    }

    void updateState(Context context, int id) {
        if (!ownsWidget(context, id)) {
            return;
        }
        FlashDevice f = FlashDevice.instance(context);
        boolean on = f.getFlashMode() != FlashDevice.OFF;
        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(context);
        boolean bright = f.supportsHighBrightness() && p.getBoolean(TorchSwitch.BRIGHT_CONFIRMED, false)
                && p.getBoolean("widget_bright_" + id, false);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        views.setImageViewResource(R.id.img_torch, on ? R.drawable.ic_appwidget_torch_on
                : R.drawable.ic_appwidget_torch_off);
        views.setImageViewResource(R.id.ind_torch, on ? R.drawable.ind_bar_on
                : R.drawable.ind_bar_off);
        views.setTextViewText(R.id.ind_text, bright ? context.getString(R.string.label_high) : "");
        views.setContentDescription(R.id.btn, context.getString(on ? R.string.not_torch_toggle
                : R.string.a17_turn_torch_on));
        views.setOnClickPendingIntent(R.id.btn, control(context, id));
        AppWidgetManager.getInstance(context).updateAppWidget(id, views);
    }
}
