package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.security.MessageDigest;
import java.util.*;

/**
 * WaMessageDB — V10.1
 * ✅ التعديلات:
 *  - 🆕 markQueued() — معلنة (public)
 *  - 🆕 TIME_BUCKET_MS: 2 ساعة → 10 دقائق
 *  - ✅ الحفظ قبل الإرسال (addPending) — يضمن عدم الفقدان
 */
public class WaMessageDB {

    public static final int STATUS_PENDING   = 0;
    public static final int STATUS_SENDING   = 1;
    public static final int STATUS_SENT      = 2;
    public static final int STATUS_FAILED    = 3;
    public static final int STATUS_QUEUED    = 4;

    private static final String FILE_NAME = "wa_engine.dat";
    private static final String POSITIONS_PREF = "wa_positions";
    private static final String POSITIONS_KEY = "positions_json";

    private static final long RETENTION_MS = 365L * 24L * 60L * 60L * 1000L;
    private static final int MAX_RECORDS_IN_MEMORY = 5000;
    private static final int MAX_RECORDS_ON_DISK = 50000;

    private static final long TIME_BUCKET_MS = 10L * 60L * 1000L;

    public static class Record {
        public String voicePrint = "";
        public String chatName = "";
        public String chatNumber = "";
        public boolean isGroup = false;
        public String text = "";
        public String kind = "text";
        public boolean outgoing = false;
        public String statusMark = "";
        public long createdAt = 0L;
        public long sentAt = 0L;
        public int countAtRead = 0;
        public String bubbleTimestamp = "";
        public int status = STATUS_PENDING;
        public int retries = 0;
        public long nextRetryAt = 0L;

        public JSONObject toJson() {
            try {
                JSONObject o = new JSONObject();
                o.put("vp", voicePrint); o.put("ch", chatName); o.put("cn", chatNumber);
                o.put("g", isGroup); o.put("tx", text); o.put("k", kind);
                o.put("out", outgoing); o.put("sm", statusMark);
                o.put("ca", createdAt); o.put("sa", sentAt); o.put("cr", countAtRead);
                o.put("bt", bubbleTimestamp); o.put("st", status); o.put("rt", retries);
                o.put("nr", nextRetryAt);
                return o;
            } catch (Exception e) { return new JSONObject(); }
        }

        public static Record fromJson(JSONObject o) {
            Record r = new Record();
            r.voicePrint = o.optString("vp", ""); r.chatName = o.optString("ch", "");
            r.chatNumber = o.optString("cn", ""); r.isGroup = o.optBoolean("g", false);
            r.text = o.optString("tx", ""); r.kind = o.optString("k", "text");
            r.outgoing = o.optBoolean("out", false); r.statusMark = o.optString("sm", "");
            r.createdAt = o.optLong("ca", 0L); r.sentAt = o.optLong("sa", 0L);
            r.countAtRead = o.optInt("cr", 0); r.bubbleTimestamp = o.optString("bt", "");
            r.status = o.optInt("st", STATUS_PENDING); r.retries = o.optInt("rt", 0);
            r.nextRetryAt = o.optLong("nr", 0L);
            return r;
        }
    }

    private final Context app;
    private final Map<String, Record> records = new LinkedHashMap<String, Record>();
    private final Map<String, Integer> lastPositions = new HashMap<String, Integer>();
    private final Object lock = new Object();
    private volatile boolean dirty = false;

    private final Handler saveHandler = new Handler(Looper.getMainLooper());
    private final Runnable saveRunnable = new Runnable() {
        public void run() { try { save(); } catch (Exception ignored) {} }
    };

    private static WaMessageDB instance = null;

    public static WaMessageDB get(Context c) {
        if (instance == null) {
            synchronized (WaMessageDB.class) {
                if (instance == null) {
                    instance = new WaMessageDB(c.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private WaMessageDB(Context c) {
        this.app = c;
        load();
        loadPositions();
    }

    public static String makeVoicePrint(String chatName, String text, boolean outgoing,
                                        long createdAt, int countAtRead, String kind,
                                        String statusMark, String bubbleTimestamp, Context c) {
        try {
            String deviceId = "";
            try { deviceId = DeviceIdentity.shortId(c); } catch (Exception ignored) {}
            String chat = (chatName == null ? "" : chatName.trim());
            String body = normalizeText(text);
            String ts = (bubbleTimestamp == null ? "" : bubbleTimestamp.trim());
            String kindSafe = (kind == null ? "text" : kind);
            String data;
            if (!ts.isEmpty()) {
                data = chat + "|" + body + "|" + ts + "|" + kindSafe + "|" + deviceId;
            } else {
                long timeBucket = createdAt / TIME_BUCKET_MS;
                data = chat + "|" + body + "|" + deviceId + "|" + kindSafe + "|" + timeBucket;
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return "fallback_" + System.nanoTime(); }
    }

    public static String normalizeText(String text) {
        if (text == null) return "";
        String t = text;
        try {
            t = t.replaceAll("[\\u200B-\\u200F\\uFEFF\\u00A0]", "");
            t = t.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "");
            t = t.replaceAll("^[\\p{P}\\s]+|[\\p{P}\\s]+$", "");
            t = t.replaceAll("\\s+", " ").trim();
            t = t.toLowerCase(Locale.US);
        } catch (Exception ignored) {}
        return t;
    }

    public boolean contains(String voicePrint) {
        if (voicePrint == null) return false;
        synchronized (lock) { return records.containsKey(voicePrint); }
    }

    public boolean containsSimilar(String chatName, String text, long withinMs) {
        if (chatName == null || text == null) return false;
        try {
            long cutoff = System.currentTimeMillis() - withinMs;
            String targetNorm = normalizeText(text);
            if (targetNorm.isEmpty()) return false;
            synchronized (lock) {
                for (Record r : records.values()) {
                    if (r == null || r.chatName == null || !r.chatName.equals(chatName)) continue;
                    if (r.createdAt < cutoff) continue;
                    if (targetNorm.equals(normalizeText(r.text))) return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public boolean isSent(String voicePrint) {
        if (voicePrint == null) return false;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            return r != null && r.status == STATUS_SENT;
        }
    }

    public boolean isSending(String voicePrint) {
        if (voicePrint == null) return false;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            return r != null && r.status == STATUS_SENDING;
        }
    }

    public Record addPending(String chatName, String chatNumber, boolean isGroup,
                             String text, String kind, boolean outgoing,
                             String statusMark, long createdAt, int countAtRead,
                             String bubbleTimestamp) {
        try {
            String vp = makeVoicePrint(chatName, text, outgoing, createdAt, countAtRead, kind, statusMark, bubbleTimestamp, app);
            synchronized (lock) {
                if (records.containsKey(vp)) return records.get(vp);
                Record r = new Record();
                r.voicePrint = vp; r.chatName = chatName; r.chatNumber = chatNumber;
                r.isGroup = isGroup; r.text = text; r.kind = kind;
                r.outgoing = outgoing; r.statusMark = statusMark; r.createdAt = createdAt;
                r.countAtRead = countAtRead; r.bubbleTimestamp = bubbleTimestamp == null ? "" : bubbleTimestamp;
                r.status = STATUS_PENDING; r.retries = 0; r.nextRetryAt = System.currentTimeMillis();
                records.put(vp, r);
                dirty = true;
                scheduleSave();
                return r;
            }
        } catch (Exception e) { return null; }
    }

    public void markSending(String voicePrint) {
        if (voicePrint == null) return;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            if (r == null) return;
            r.status = STATUS_SENDING; r.sentAt = System.currentTimeMillis();
            dirty = true;
        }
    }

    public void markSent(String voicePrint) {
        if (voicePrint == null) return;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            if (r == null) return;
            r.status = STATUS_SENT; r.sentAt = System.currentTimeMillis();
            r.nextRetryAt = 0L; dirty = true; save();
        }
    }

    /* ✅ V10.1 — معلنة (public) */
    public void markQueued(String voicePrint) {
        if (voicePrint == null) return;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            if (r == null) return;
            r.status = STATUS_QUEUED; r.sentAt = System.currentTimeMillis();
            dirty = true; save();
        }
    }

    public void markFailed(String voicePrint) {
        if (voicePrint == null) return;
        synchronized (lock) {
            Record r = records.get(voicePrint);
            if (r == null) return;
            r.retries++;
            r.status = STATUS_PENDING;
            long delay = 2000L * r.retries;
            r.nextRetryAt = System.currentTimeMillis() + delay;
            dirty = true;
            scheduleSave();
        }
    }

    public List<Record> getReadyToSend() {
        List<Record> out = new ArrayList<Record>();
        long now = System.currentTimeMillis();
        synchronized (lock) {
            for (Record r : records.values()) {
                if (r.status == STATUS_PENDING && r.nextRetryAt <= now) {
                    out.add(r);
                }
            }
        }

        Collections.sort(out, new Comparator<Record>() {
                public int compare(Record a, Record b) {
                    return Long.compare(a.createdAt, b.createdAt);
                }
            });

        return out;
    }

    public void cleanup() {
        synchronized (lock) {
            long cutoff = System.currentTimeMillis() - RETENTION_MS;
            List<String> toRemove = new ArrayList<String>();
            for (Map.Entry<String, Record> en : records.entrySet()) {
                Record r = en.getValue();
                if ((r.status == STATUS_SENT && r.sentAt > 0 && r.sentAt < cutoff) ||
                    (r.status == STATUS_FAILED && r.createdAt < cutoff)) {
                    toRemove.add(en.getKey());
                }
            }
            for (String k : toRemove) records.remove(k);

            if (records.size() > MAX_RECORDS_IN_MEMORY) {
                int toRemoveCount = records.size() - MAX_RECORDS_IN_MEMORY;
                List<String> keys = new ArrayList<String>(records.keySet());
                List<String> sentKeys = new ArrayList<String>();
                for (String k : keys) {
                    Record r = records.get(k);
                    if (r != null && r.status == STATUS_SENT) sentKeys.add(k);
                }
                int removed = 0;
                for (String k : sentKeys) {
                    if (removed >= toRemoveCount) break;
                    records.remove(k);
                    removed++;
                }
            }
            if (!toRemove.isEmpty()) { dirty = true; save(); }
        }
    }

    private File file() { return new File(app.getFilesDir(), FILE_NAME); }

    private void load() {
        try {
            File f = file(); if (!f.exists()) return;
            String json = SecureStore.isEncrypted(f) ? SecureStore.readText(app, f) : readOldJson(f);
            if (json == null || json.isEmpty()) return;
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("records");
            if (arr == null) return;
            long cutoff = System.currentTimeMillis() - RETENTION_MS;
            synchronized (lock) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Record r = Record.fromJson(o);
                    if (r.voicePrint == null || r.voicePrint.isEmpty()) continue;
                    if (r.status == STATUS_SENT && r.sentAt > 0 && r.sentAt < cutoff) continue;
                    records.put(r.voicePrint, r);
                }
            }
        } catch (Exception ignored) {}
    }

    private void save() {
        try {
            JSONObject root = new JSONObject();
            JSONArray arr = new JSONArray();
            synchronized (lock) {
                for (Record r : records.values()) arr.put(r.toJson());
            }
            root.put("records", arr);
            root.put("savedAt", System.currentTimeMillis());
            SecureStore.writeText(app, file(), root.toString());
            dirty = false;
        } catch (Exception ignored) {}
    }

    private void scheduleSave() {
        try { saveHandler.removeCallbacks(saveRunnable); saveHandler.postDelayed(saveRunnable, 1000L); } catch (Exception ignored) {}
    }

    public void flush() {
        try { saveHandler.removeCallbacks(saveRunnable); } catch (Exception ignored) {}
        if (dirty) save();
        savePositions();
    }

    private static String readOldJson(File f) {
        if (f == null || !f.exists()) return null;
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int r = in.read(buf);
            return r > 0 ? new String(buf, 0, r, "UTF-8") : null;
        } catch (Exception e) { return null; }
        finally { try { if (in != null) in.close(); } catch (Exception ignored) {} }
    }

    public int getLastPosition(String chatName) {
        if (chatName == null) return 0;
        Integer p = lastPositions.get(chatName);
        return p == null ? 0 : p;
    }

    public void setLastPosition(String chatName, int position) {
        if (chatName == null) return;
        lastPositions.put(chatName, position);
        scheduleSavePositions();
    }

    private final Handler posHandler = new Handler(Looper.getMainLooper());
    private final Runnable posRunnable = new Runnable() {
        public void run() { savePositions(); }
    };

    private void scheduleSavePositions() {
        try { posHandler.removeCallbacks(posRunnable); posHandler.postDelayed(posRunnable, 2000L); } catch (Exception ignored) {}
    }

    public void savePositions() {
        try {
            JSONObject o = new JSONObject();
            synchronized (lock) {
                for (Map.Entry<String, Integer> e : lastPositions.entrySet()) {
                    try { o.put(e.getKey(), e.getValue()); } catch (Exception ignored) {}
                }
            }
            SharedPreferences sp = app.getSharedPreferences(POSITIONS_PREF, Context.MODE_PRIVATE);
            sp.edit().putString(POSITIONS_KEY, o.toString()).apply();
        } catch (Exception ignored) {}
    }

    public void loadPositions() {
        try {
            SharedPreferences sp = app.getSharedPreferences(POSITIONS_PREF, Context.MODE_PRIVATE);
            String json = sp.getString(POSITIONS_KEY, "");
            if (json == null || json.isEmpty()) return;
            JSONObject o = new JSONObject(json);
            Iterator<String> keys = o.keys();
            synchronized (lock) {
                while (keys.hasNext()) {
                    String k = keys.next();
                    try { lastPositions.put(k, o.optInt(k, 0)); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }

    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 <b>WaMessageDB V10.1</b>\n\n");
        synchronized (lock) {
            int pending = 0, sending = 0, sent = 0, failed = 0, queued = 0;
            for (Record r : records.values()) {
                switch (r.status) {
                    case STATUS_PENDING: pending++; break;
                    case STATUS_SENDING: sending++; break;
                    case STATUS_SENT: sent++; break;
                    case STATUS_FAILED: failed++; break;
                    case STATUS_QUEUED: queued++; break;
                }
            }
            sb.append("📦 الإجمالي: ").append(records.size()).append("\n");
            sb.append("⏳ منتظرة: ").append(pending).append("\n");
            sb.append("📤 قيد الإرسال: ").append(sending).append("\n");
            sb.append("✅ أُرسلت: ").append(sent).append("\n");
            sb.append("📬 في الطابور: ").append(queued).append("\n");
            sb.append("❌ فشلت: ").append(failed).append("\n");
        }
        return sb.toString();
    }

    public void clear() {
        synchronized (lock) {
            records.clear(); lastPositions.clear();
            save(); savePositions();
        }
    }
}
