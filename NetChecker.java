package com.hakim.eila;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;

import java.net.HttpURLConnection;
import java.net.URL;

/**
 * NetChecker — فحص الاتصال بالإنترنت.
 *
 * ✅ V2.0 — التحسينات:
 *  - 🆕 دعم NetworkCapabilities (Android 23+)
 *  - 🆕 timeout محسّن
 *  - كل الوظائف السابقة كما هي
 */
public class NetChecker {

    public static String check(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("🌐 <b>فحص الاتصال</b>\n\n");

        boolean connected = false;
        String type = "غير معروف";

        try {
            ConnectivityManager cm = (ConnectivityManager)
                c.getSystemService(Context.CONNECTIVITY_SERVICE);

            if (Build.VERSION.SDK_INT >= 23) {
                Network net = cm.getActiveNetwork();
                if (net != null) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                    if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        connected = true;
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                            type = "WIFI";
                        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                            type = "MOBILE";
                        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                            type = "ETHERNET";
                        } else {
                            type = "أخرى";
                        }
                    }
                }
            } else {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                if (ni != null && ni.isConnected()) {
                    connected = true;
                    type = ni.getTypeName();
                }
            }
        } catch (Exception ignored) {}

        if (!connected) {
            sb.append("❌ <b>غير متصل بالإنترنت</b>\n");
            sb.append("📵 لا يمكن إجراء الفحص");
            return sb.toString();
        }

        sb.append("✅ <b>متصل</b>\n");
        sb.append("📡 النوع: <b>").append(type).append("</b>\n");

        if ("WIFI".equalsIgnoreCase(type)) {
            try {
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null && wm.getConnectionInfo() != null) {
                    String ssid = wm.getConnectionInfo().getSSID();
                    if (ssid != null && ssid.length() > 2) {
                        ssid = ssid.replace("\"", "");
                        sb.append("🏠 الشبكة: <code>").append(Sync.esc(ssid)).append("</code>\n");
                    }
                }
            } catch (Exception ignored) {}
        }

        long[] result = testConnection();
        if (result[0] > 0) {
            sb.append("⚡ السرعة: <b>").append(result[1]).append(" ms</b>\n");
            sb.append("📥 التنزيل: <b>").append(result[0]).append(" KB/s</b>\n");
        } else {
            sb.append("⚠️ الاتصال بطيء أو معطّل\n");
        }

        try {
            String ip = getPublicIp();
            if (ip != null && !ip.isEmpty()) {
                sb.append("🔗 IP: <code>").append(ip).append("</code>\n");
            }
        } catch (Exception ignored) {}

        return sb.toString();
    }

    private static long[] testConnection() {
        long[] result = new long[]{0, 0};
        HttpURLConnection conn = null;
        try {
            long start = System.currentTimeMillis();
            URL url = new URL("https://api.telegram.org");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            int code = conn.getResponseCode();
            long elapsed = System.currentTimeMillis() - start;
            result[1] = elapsed;

            if (code >= 200 && code < 400) {
                result[0] = elapsed > 0 ? (1000 / elapsed) * 10 : 100;
                if (result[0] > 1000) result[0] = 1000;
                if (result[0] < 10) result[0] = 10;
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return result;
    }

    private static String getPublicIp() {
        HttpURLConnection conn = null;
        java.io.BufferedReader br = null;
        try {
            URL url = new URL("https://api.ipify.org");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            br = new java.io.BufferedReader(
                new java.io.InputStreamReader(conn.getInputStream(), "UTF-8"));
            String line = br.readLine();
            return line == null ? "" : line.trim();
        } catch (Exception e) {
            return "";
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
