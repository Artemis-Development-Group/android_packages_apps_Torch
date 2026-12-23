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
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Switch;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.widget.CompoundButton;
import android.widget.CompoundButton.OnCheckedChangeListener;

public class MainActivity extends Activity {
    private TorchWidgetProvider mWidgetProvider;

    private ToggleButton mButtonOn;
    private Switch mStrobeSwitch;
    private Switch mBrightSwitch;

    private boolean mBright;
    private boolean mTorchOn;

    private static final int REQUEST_CAMERA = 1;
    private static final int REQUEST_NOTIFICATIONS = 2;
    private FlashDevice mFlash;

    // Preferences
    private SharedPreferences mPrefs;

    private boolean mHasBrightSetting = false;

    private final BroadcastReceiver mStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateBigButtonState();
            if (TorchSwitch.TORCH_FAILED.equals(intent.getAction())) {
                Toast.makeText(MainActivity.this, R.string.a17_torch_failed, Toast.LENGTH_SHORT).show();
            }
        }
    };

    /** Called when the activity is first created. */
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.main);

        mButtonOn = (ToggleButton) findViewById(R.id.buttonOn);
        mStrobeSwitch = (Switch) findViewById(R.id.strobe_switch);
        mBrightSwitch = (Switch) findViewById(R.id.bright_switch);

        mFlash = FlashDevice.instance(this);

        mWidgetProvider = TorchWidgetProvider.getInstance();

        // Preferences
        mPrefs = PreferenceManager.getDefaultSharedPreferences(this);

        mHasBrightSetting = mFlash.supportsHighBrightness();
        {
            mBright = mPrefs.getBoolean("bright", false)
                    && mPrefs.getBoolean(TorchSwitch.BRIGHT_CONFIRMED, false);
            mBrightSwitch.setChecked(mBright);
            mBrightSwitch.setOnCheckedChangeListener(new OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (isChecked && mPrefs.getBoolean(TorchSwitch.BRIGHT_CONFIRMED, false)) {
                        mBright = true;
                        mPrefs.edit().putBoolean("bright", true).apply();
                    } else if (isChecked) {
                        openBrightDialog();
                    } else {
                        mBright = false;
                        mPrefs.edit().putBoolean("bright", false).commit();
                    }
                }
            });
        }

        mStrobeSwitch.setChecked(false);
        mStrobeSwitch.setEnabled(false);
        mStrobeSwitch.setContentDescription(getString(R.string.a17_strobe_unavailable));
        findViewById(R.id.strobeRow).setVisibility(View.GONE);

        mButtonOn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                updateBigButtonState();
                if (!TorchService.isActive()
                        && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] { Manifest.permission.CAMERA }, REQUEST_CAMERA);
                    return;
                }
                boolean starting = !TorchService.isActive();
                TorchSwitch.toggle(MainActivity.this, mBright);
                if (starting && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                        && !mPrefs.getBoolean("a17_notification_prompt_shown", false)) {
                    mPrefs.edit().putBoolean("a17_notification_prompt_shown", true).apply();
                    requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS },
                            REQUEST_NOTIFICATIONS);
                }
            }
        });
        updateBigButtonState();

        // Show the about dialog, the first time the user runs the app.
        if (!mPrefs.getBoolean("aboutSeen", false)) {
            openAboutDialog();
            mPrefs.edit().putBoolean("aboutSeen", true).commit();
        }
    }

    @Override
    public void onPause() {
        updateWidget();
        unregisterReceiver(mStateReceiver);
        super.onPause();
    }

    @Override
    public void onDestroy() {
        updateWidget();
        super.onDestroy();
    }

    @Override
    public void onResume() {
        updateBigButtonState();
        updateWidget();
        IntentFilter filter = new IntentFilter(TorchSwitch.TORCH_STATE_CHANGED);
        filter.addAction(TorchSwitch.TORCH_FAILED);
        registerReceiver(mStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        super.onResume();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (menuItem.getItemId() == R.id.action_about) {
            openAboutDialog();
            return true;
        }
        return false;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == REQUEST_CAMERA && results.length != 0) {
            Toast.makeText(this, results[0] == PackageManager.PERMISSION_GRANTED
                    ? R.string.a17_torch_permission_granted : R.string.a17_torch_permission_denied,
                    Toast.LENGTH_SHORT).show();
            updateBigButtonState();
            updateWidget();
        }
    }

    private void openAboutDialog() {
        LayoutInflater inflater = LayoutInflater.from(this);
        View view = inflater.inflate(R.layout.aboutview, null);

        new AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setView(view)
                .setNegativeButton(R.string.about_close, null)
                .show();
    }

    private void openBrightDialog() {
        LayoutInflater inflater = LayoutInflater.from(this);
        View view = inflater.inflate(R.layout.brightwarn, null);

        new AlertDialog.Builder(this)
                .setTitle(R.string.warning_label)
                .setView(view)
                .setNegativeButton(R.string.brightwarn_negative, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int whichButton) {
                        mBrightSwitch.setChecked(false);
                    }
                })
                .setPositiveButton(R.string.brightwarn_accept, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int whichButton) {
                        mBright = true;
                        mPrefs.edit().putBoolean("bright", true)
                                .putBoolean(TorchSwitch.BRIGHT_CONFIRMED, true).apply();
                    }
                })
                .show();
    }

    private void updateWidget() {
        mWidgetProvider.updateAllStates(this);
    }

    private void updateBigButtonState() {
        mTorchOn = mFlash.getFlashMode() != FlashDevice.OFF;
        mButtonOn.setChecked(mTorchOn);
        boolean permissionMissing = checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED;
        mButtonOn.setEnabled(mFlash.hasRearFlash() || TorchService.isActive()
                || (permissionMissing && getPackageManager()
                        .hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)));
        mHasBrightSetting = mFlash.supportsHighBrightness();
        mBrightSwitch.setVisibility(mHasBrightSetting ? View.VISIBLE : View.GONE);
        findViewById(R.id.ruler2).setVisibility(mHasBrightSetting ? View.VISIBLE : View.GONE);
        mButtonOn.setContentDescription(getString(mTorchOn ? R.string.not_torch_toggle
                : R.string.a17_turn_torch_on));
        mBrightSwitch.setEnabled(!mFlash.hasRequest() && mHasBrightSetting);
    }
}
