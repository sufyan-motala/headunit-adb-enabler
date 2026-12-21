package ca.sufyan.adbenabler;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final String PORT = "5555";
    private TextView status, log;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 24, 32, 24);

        status = new TextView(this);
        status.setTextSize(18);
        root.addView(status);

        root.addView(btn("1. Auto-enable (try everything)", new View.OnClickListener() {
            public void onClick(View v) { autoEnable(); }
        }));
        root.addView(btn("Enable via WRITE_SECURE_SETTINGS", new View.OnClickListener() {
            public void onClick(View v) { viaSecureSettings(); refresh(); }
        }));
        root.addView(btn("Enable via root (su)", new View.OnClickListener() {
            public void onClick(View v) { viaRoot(); refresh(); }
        }));
        root.addView(btn("Open Developer options", new View.OnClickListener() {
            public void onClick(View v) { openDeveloper(); }
        }));
        root.addView(btn("Open About / Build number (tap 7x)", new View.OnClickListener() {
            public void onClick(View v) { openAbout(); }
        }));
        root.addView(btn("Refresh status", new View.OnClickListener() {
            public void onClick(View v) { refresh(); }
        }));

        log = new TextView(this);
        log.setTextSize(14);
        log.setPadding(0, 16, 0, 0);
        root.addView(log);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        refresh();
    }

    private Button btn(String t, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(t);
        x.setOnClickListener(l);
        x.setFocusable(true);
        return x;
    }

    private void say(String s) { log.append(s + "\n"); }

    private boolean hasSecure() {
        return checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    private int g(String k) {
        try { return Settings.Global.getInt(getContentResolver(), k, 0); } catch (Throwable t) { return -1; }
    }

    private void refresh() {
        status.setText("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Developer options: " + (g("development_settings_enabled") == 1) + "\n"
                + "USB debugging (adb_enabled): " + (g("adb_enabled") == 1) + "\n"
                + "Wireless debugging flag: " + (g("adb_wifi_enabled") == 1) + "\n"
                + "WRITE_SECURE_SETTINGS: " + hasSecure() + "\n"
                + "IP address: " + ip() + "\n"
                + "Connect from PC:  adb connect " + ip() + ":" + PORT);
    }

    private String ip() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (n.isLoopback() || !n.isUp()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    String h = a.getHostAddress();
                    if (!a.isLoopbackAddress() && h.indexOf(':') < 0) return h;
                }
            }
        } catch (Throwable t) { }
        return "(no network)";
    }

    private void autoEnable() {
        log.setText("");
        boolean ok = false;
        if (hasSecure()) { ok = viaSecureSettings(); }
        if (!ok) { ok = viaRoot(); }
        refresh();
        if (g("adb_enabled") == 1) {
            say("\nDONE: USB debugging is on. Plug in USB or use: adb connect " + ip() + ":" + PORT);
        } else {
            say("\nCould not set it directly (no privilege). Opening Developer options instead; "
                    + "toggle USB debugging there. If it is missing, use 'About' and tap Build number 7 times.");
            openDeveloper();
        }
    }

    private boolean viaSecureSettings() {
        if (!hasSecure()) {
            say("No WRITE_SECURE_SETTINGS. Grant once from any PC with adb:\n"
                    + "adb shell pm grant ca.sufyan.adbenabler android.permission.WRITE_SECURE_SETTINGS");
            return false;
        }
        try {
            Settings.Global.putInt(getContentResolver(), "development_settings_enabled", 1);
            Settings.Global.putInt(getContentResolver(), "adb_enabled", 1);
            if (Build.VERSION.SDK_INT >= 30) Settings.Global.putInt(getContentResolver(), "adb_wifi_enabled", 1);
            say("Secure settings written.");
            return g("adb_enabled") == 1;
        } catch (Throwable t) {
            say("Secure settings failed: " + t);
            return false;
        }
    }

    private boolean viaRoot() {
        String[] cmds = {
            "settings put global development_settings_enabled 1",
            "settings put global adb_enabled 1",
            "setprop persist.service.adb.enable 1",
            "setprop persist.sys.usb.config adb",
            "setprop service.adb.tcp.port " + PORT,
            "setprop persist.adb.tcp.port " + PORT,
            Build.VERSION.SDK_INT >= 30 ? "settings put global adb_wifi_enabled 1" : "true",
            "stop adbd",
            "start adbd"
        };
        try {
            Process p = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            for (String c : cmds) os.writeBytes(c + "\n");
            os.writeBytes("exit\n");
            os.flush();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            String line;
            while ((line = r.readLine()) != null) say("su: " + line);
            int code = p.waitFor();
            say("Root script exit code " + code);
            return code == 0;
        } catch (Throwable t) {
            say("Root not available: " + t.getMessage());
            return false;
        }
    }

    private boolean tryStart(Intent i) {
        try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); return true; }
        catch (Throwable t) { return false; }
    }

    private void openDeveloper() {
        String[][] comps = {
            {"com.android.settings", "com.android.settings.DevelopmentSettings"},
            {"com.android.settings", "com.android.settings.Settings$DevelopmentSettingsActivity"},
            {"com.android.settings", "com.android.settings.Settings$DevelopmentSettingsDashboardActivity"},
            {"com.android.settings", "com.android.settings.development.DevelopmentSettingsActivity"},
            {"com.android.settings", "com.android.settings.DevelopmentSettingsActivity"},
        };
        if (tryStart(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) { say("Opened developer options."); return; }
        for (String[] c : comps) {
            Intent i = new Intent();
            i.setComponent(new ComponentName(c[0], c[1]));
            if (tryStart(i)) { say("Opened " + c[1]); return; }
        }
        say("Developer options screen is hidden on this unit. Use the About button and tap Build number 7 times.");
    }

    private void openAbout() {
        Intent[] tries = {
            new Intent("android.settings.DEVICE_INFO_SETTINGS"),
            new Intent("android.settings.DEVICE_INFO_SETTINGS").setComponent(new ComponentName("com.android.settings", "com.android.settings.DeviceInfoSettings")),
            new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent i : tries) if (tryStart(i)) { say("Opened settings: tap 'Build number' 7 times, then come back."); return; }
        say("Could not open Settings.");
    }
}
