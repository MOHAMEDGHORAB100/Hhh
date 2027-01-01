package com.hakim.eila;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * إدارة ذكية للطابور.
 *
 * ✅ V2.1 — التحسينات:
 *  - 🆕 support لـ SecureStore.isEncrypted
 *  - 🆕 describe محسّن
 *  - كل الوظائف السابقة كما هي
 */
public class QueueManager {

    public static final int MAX_MESSAGES = 1000;
    public static final long MAX_SIZE_BYTES = 5L * 1024L * 1024L;
    public static final int MAX_FAILED = 200;
    public static final int KEEP_ON_CLEANUP = 800;
    public static final int WARN_THRESHOLD = 500;

    public static File queueFile(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), "outbox.txt");
    }

    public static File failedFile(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), "outbox.failed.txt");
    }

    public static class Stats {
        public int count = 0;
        public long bytes = 0;
        public int failedCount = 0;
        public long failedBytes = 0;
    }

    public static Stats stats(Context c) {
        Stats s = new Stats();
        try {
            File qf = queueFile(c);
            if (qf.exists()) {
                s.bytes = qf.length();
                s.count = readLines(c, qf).size();
            }
            File ff = failedFile(c);
            if (ff.exists()) {
                s.failedBytes = ff.length();
                s.failedCount = readLines(c, ff).size();
            }
        } catch (Exception ignored) {}
        return s;
    }

    public static String describe(Context c) {
        Stats s = stats(c);
        StringBuilder sb = new StringBuilder();

        sb.append("📊 <b>حالة الطابور</b>\n\n");
        sb.append("📬 في الانتظار: ").append(s.count).append(" رسالة\n");
        sb.append("💾 الحجم: ").append(formatSize(s.bytes)).append("\n");
        sb.append("❌ فشل: ").append(s.failedCount).append(" رسالة\n");
        sb.append("💾 حجم الفشل: ").append(formatSize(s.failedBytes)).append("\n\n");

        if (s.count == 0) {
            sb.append("✅ الطابور فاضي — كل شيء تم إرساله");
        } else if (s.count < WARN_THRESHOLD) {
            sb.append("🟢 الوضع طبيعي");
        } else if (s.count < MAX_MESSAGES) {
            sb.append("🟡 اقترب من الحد (").append(MAX_MESSAGES).append(")");
        } else {
            sb.append("🔴 وصل الحد الأقصى — سيتم تنظيف تلقائي");
        }

        return sb.toString();
    }

    public static String shortStatus(Context c) {
        Stats s = stats(c);
        if (s.count == 0) return "📬 فاضي";
        return "📬 " + s.count + " (" + formatSize(s.bytes) + ")";
    }

    public static void ensureCapacity(Context c) {
        try {
            File qf = queueFile(c);
            if (!qf.exists()) return;

            long size = qf.length();
            List<String> lines = readLines(c, qf);
            int count = lines.size();

            boolean tooMany = count > MAX_MESSAGES;
            boolean tooBig = size > MAX_SIZE_BYTES;

            if (!tooMany && !tooBig) return;

            int keepCount = Math.min(KEEP_ON_CLEANUP, count);
            int removeCount = count - keepCount;

            List<String> newLines = new ArrayList<String>(
                lines.subList(removeCount, lines.size()));

            SecureStore.writeLines(c, qf, newLines);

            Telegram.journal(c,
							 "🧹 تنظيف الطابور — أُزيل " + removeCount + " رسالة قديمة");
        } catch (Exception e) {
            Telegram.journal(c, "⚠️ فشل تنظيف الطابور: " + e.getMessage());
        }
    }

    public static void ensureFailedCapacity(Context c) {
        try {
            File ff = failedFile(c);
            if (!ff.exists()) return;
            List<String> lines = readLines(c, ff);
            if (lines.size() <= MAX_FAILED) return;

            List<String> newLines = new ArrayList<String>(
                lines.subList(lines.size() - MAX_FAILED, lines.size()));

            SecureStore.writeLines(c, ff, newLines);

            Telegram.journal(c, "🧹 تنظيف ملف الفشل");
        } catch (Exception ignored) {}
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " بايت";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static List<String> readLines(Context c, File f) {
        if (f == null || !f.exists()) return new ArrayList<String>();

        if (SecureStore.isEncrypted(f)) {
            List<String> lines = SecureStore.readLines(c, f);
            return lines != null ? lines : new ArrayList<String>();
        }

        List<String> old = readLinesOld(f);
        if (!old.isEmpty()) {
            SecureStore.writeLines(c, f, old);
        }
        return old;
    }

    private static List<String> readLinesOld(File f) {
        List<String> out = new ArrayList<String>();
        if (f == null || !f.exists()) return out;
        java.io.BufferedReader br = null;
        try {
            br = new java.io.BufferedReader(
                new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) out.add(line);
            }
        } catch (Exception ignored) {
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
        }
        return out;
    }
}
