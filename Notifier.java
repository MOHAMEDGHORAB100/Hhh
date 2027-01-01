package com.hakim.eila;

import android.content.Context;

public class Notifier {
    public static void ongoing(Context c) {}
    public static void status(Context c) {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancelAll();
        } catch (Exception ignored) {}
    }
    public static void sms(Context c, String from, String body) {}
    public static boolean allowed(Context c) { return false; }
    public static void openSettings(Context c) {}
}
