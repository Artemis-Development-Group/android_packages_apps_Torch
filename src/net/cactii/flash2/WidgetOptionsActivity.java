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

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;
import android.view.Menu;
import android.view.MenuItem;

public class WidgetOptionsActivity extends PreferenceActivity {
    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private CheckBoxPreference bright;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent request = getIntent();
        if (request != null) {
            widgetId = request.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
        }
        setResult(RESULT_CANCELED, result());
        if (request == null || !AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(request.getAction())
                || !TorchWidgetProvider.ownsWidget(this, widgetId)) {
            finish();
            return;
        }
        addPreferencesFromResource(R.layout.optionsview);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        bright = (CheckBoxPreference) findPreference("widget_bright");
        bright.setPersistent(false);
        boolean canUseBright = FlashDevice.instance(this).supportsHighBrightness()
                && prefs.getBoolean(TorchSwitch.BRIGHT_CONFIRMED, false);
        bright.setEnabled(canUseBright);
        bright.setChecked(canUseBright && (state == null
                ? prefs.getBoolean("widget_bright_" + widgetId, false)
                : state.getBoolean("bright")));

        CheckBoxPreference strobe = (CheckBoxPreference) findPreference("widget_strobe");
        strobe.setPersistent(false);
        strobe.setChecked(false);
        strobe.setEnabled(false);
        strobe.setSummary(R.string.a17_strobe_unavailable);
        findPreference("widget_strobe_freq").setEnabled(false);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (bright != null) {
            state.putBoolean("bright", bright.isChecked());
        }
    }

    private Intent result() {
        return new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.widget, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() != R.id.saveSetting) {
            return super.onOptionsItemSelected(item);
        }
        if (bright != null && TorchWidgetProvider.ownsWidget(this, widgetId)) {
            prefs.edit().putBoolean("widget_bright_" + widgetId, bright.isEnabled()
                    && bright.isChecked()).apply();
            TorchWidgetProvider.getInstance().updateState(this, widgetId);
            setResult(RESULT_OK, result());
        }
        finish();
        return true;
    }
}
