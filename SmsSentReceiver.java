package com.hakim.eila;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * SmsSentReceiver — استقبال تقرير إرسال SMS.
 *
 * ✅ V2.0 — التحسينات:
 *  - 🆕 حماية من null
 *  - 🆕 debounce بسيط
 */
public class SmsSentReceiver extends BroadcastReceiver {

    private static volatile long lastScanAt = 0L;
    private static final long SCAN_DEBOUNCE_MS = 2000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (context == null || intent == null) return;
            if (!"com.hakim.eila.SMS_SENT".equals(intent.getAction())) return;
            if (!new Store(context).ready()) return;

            /* ✅ V2.0: debounce */
            long now = System.currentTimeMillis();
            if (now - lastScanAt < SCAN_DEBOUNCE_MS) return;
            lastScanAt = now;

            SmsOutboxObserver.scan(context);
        } catch (Exception ignored) {
        }
    }
}
