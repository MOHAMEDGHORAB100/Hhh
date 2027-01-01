package com.hakim.eila;

import android.content.Context;

import java.util.Timer;
import java.util.TimerTask;

/**
 * نبضة دورية — كل ساعة.
 *
 * ✅ V2.0 — التحسينات:
 *  - استخدام DeviceRegistry.heartbeat(c, true) → تقرير منظّم.
 *  - وقت مخصص: كل ساعة (كان من قبل).
 */
public class DeviceHeartbeat {

    private static Timer timer = null;

    public static void start(Context c) {
        if (timer != null) return;
        final Context app = c.getApplicationContext();

        timer = new Timer("device-heartbeat", true);
        timer.schedule(new TimerTask() {
                @Override
                public void run() {
                    try {
                        // ✅ V2: force=true → تقرير منظّم
                        DeviceRegistry.heartbeat(app, true);
                    } catch (Exception ignored) {}
                }
            }, 60_000L, 60L * 60L * 1000L);  // أول نبضة بعد دقيقة، بعدين كل ساعة
    }

    public static void stop() {
        if (timer != null) {
            try { timer.cancel(); } catch (Exception ignored) {}
            timer = null;
        }
    }

    /**
     * نبضة فورية (من الزر أو الأمر).
     */
    public static void ping(Context c) {
        DeviceRegistry.heartbeat(c.getApplicationContext(), true);
    }
}
