# ADB Enabler for Android head units

Tiny app that tries to switch on USB / Wi-Fi debugging (ADB) on a head unit.

**Download:** [ADB-Enabler.apk](https://github.com/sufyan-motala/headunit-adb-enabler/releases/latest/download/ADB-Enabler.apk)

Tries, in order: WRITE_SECURE_SETTINGS write, root (`su`, also sets tcp port 5555), then opens hidden Developer options.
Grant the permission from a PC once if needed:
`adb shell pm grant ca.sufyan.adbenabler android.permission.WRITE_SECURE_SETTINGS`

Then: `adb connect <unit-ip>:5555`. Android 4.1+.
