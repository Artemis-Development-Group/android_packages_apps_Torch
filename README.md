# artemisOS Torch

The Torch application shipped in artemisOS, based on the original
CyanogenMod Torch app. It is licensed under the GNU General Public License,
version 3 only (GPL-3.0-only); see [COPYING](COPYING).

Original code from Nexus One Torch by Ben Buxton, released under the GPL,
version 3. New UI design by David Prieto. Modified for CyanogenMod by
Steve Kondik.

## Source and license

This repository is the corresponding source for the `Torch.apk` distributed
in artemisOS builds. The app package is `net.cactii.flash2`.

Upstream base: CyanogenMod Torch commit
`450b3bd93a772d5c7c464842c5806f5abd5c8ad2` ("Fix crash of torch app",
2014-01-16).

Modifications for artemisOS and Android 17 were made in December 2026.
The work as a whole remains licensed under GPL-3.0-only. There is no
warranty, to the extent permitted by law.

The `Torch.apk` included in the artemisOS Private Beta 2 artifacts
(built 2026-12-22) has SHA-256:

    415d464cbea43254070d08640b41fbcb2d19c3fb13f551919876a46749309b9f

## Changes for artemisOS / Android 17

- Hardware control uses Android's public `CameraManager.setTorchMode()`
  and `CameraManager.TorchCallback` APIs instead of the legacy camera/sysfs
  path. It does not open the camera or read frames, does not touch vendor
  filesystem paths, does not acquire a wake lock, and does not use sticky
  broadcasts.
- Torch state is owned by a private `TorchService` foreground service with
  the camera foreground-service type. Notifications use a notification
  channel and immutable `PendingIntent`s, and the service starts a bounded
  state check rather than retrying indefinitely.
- `CAMERA` and `POST_NOTIFICATIONS` are requested through Android runtime
  permission flows.
- The app widget and quick-toggle receiver are non-exported and validate the
  provider state; widget `PendingIntent`s are immutable. A missing camera
  permission opens the app instead of attempting a background grant.
- The original activity, layouts, lamp/bulb artwork, brightness warning and
  About dialog are retained, now on an explicit `Theme.Holo` base. The main
  layout fits system windows.
- The legacy strobe control remains visible but unavailable under the
  public Android torch APIs; old strobe preferences are left untouched and
  unused. High brightness only uses a stronger level if the hardware
  advertises one.
- Added a public-SDK Soong build module (`Android.bp`) targeting API 37 with
  min SDK 33, installed as a product app. It requests no privileged
  permissions and uses no platform certificate.

## Building

This is a Soong module for an Android 17 / AOSP source tree. Place this
repository in a vendor directory of the tree, for example:

    vendor/artemistech/packages/apps/Torch

Then build the `Torch` module:

    source build/envsetup.sh
    lunch <product>-<variant>
    m Torch

The resulting package is written under:

    out/target/product/<device>/product/app/Torch/Torch.apk

The module uses `sdk_version: "current"`, `min_sdk_version: "33"`,
`target_sdk_version: "37"`, and `product_specific: true`. It has no
platform-only build dependencies.

## Reporting source issues

Please use the issue tracker at
https://github.com/Artemis-Development-Group/android_packages_apps_Torch/issues .
