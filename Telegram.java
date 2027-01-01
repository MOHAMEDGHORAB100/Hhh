package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Telegram — المسؤول عن كل الإرسال.
 *
 * ✅ V5.4 — الإصلاحات:
 *  - 🆕 startWorker: لا يخرج إذا فيه رسائل معلقة
 *  - 🆕 انتظار 30ث بدل خروج عند 4 فشل
 *  - 🆕 clearJournalBuffer() — مسح buffer
 *  - 🆕 journal() يكتب في DiagLog
 *  - 🆕 keep-alive + timeout 30s
 *  - 🆕 sendPanelWithTracking: retry 3 مرات
 *  - كل الوظائف السابقة محفوظة
 */
public class Telegram {

    private static final Object LOCK = new Object();
    private static final Object JLOCK = new Object();
    private static final Object RLOCK = new Object();
    private static final Object DLOCK = new Object();

    private static volatile boolean workerRunning = false;
    private static volatile String lastResult = "لسه مفيش إرسال";
    private static volatile JSONObject lastMarkup = null;
    private static final JSONObject REMOVE_KB = createRemoveKb();

    private static final String STATS_PREF = "hakim_tg_stats";
    private static volatile long statSentTotal = 0L;
    private static volatile long statFailedTotal = 0L;
    private static volatile long statRateLimited = 0L;
    private static volatile long statLastResetAt = 0L;

    private static final int RATE_MAX = 30;
    private static final long RATE_WIN = 60_000L;
    private static final long RATE_GAP = 1000L;
    private static volatile long lastSendAt = 0L;
    private static final ArrayDeque<Long> recentSends = new ArrayDeque<Long>();
    private static volatile long rateLimitedUntil = 0L;

    private static final int JOURNAL_MAX_LINES = 200;
    private static final int FAILED_MAX_LINES = 200;
    private static final long SLEEP_BETWEEN_MS = 50L;
    private static final int JOURNAL_BUFFER_SIZE = 20;
    private static final List<String> journalBuffer = new ArrayList<String>();
    private static volatile long lastJournalFlush = 0L;
    private static final long JOURNAL_FLUSH_INTERVAL = 5000L;

    private static final String META_SEPARATOR = "\u0001HKMSEP\u0001";

    private static JSONObject createRemoveKb() {
        try { JSONObject o = new JSONObject(); o.put("remove_keyboard", true); return o; }
        catch (Exception e) { return null; }
    }

    private static File queueFile(Context c) { return new File(c.getApplicationContext().getFilesDir(), "outbox.txt"); }
    private static File failedFile(Context c) { return new File(c.getApplicationContext().getFilesDir(), "outbox.failed.txt"); }
    private static File journalFile(Context c) { return new File(c.getApplicationContext().getFilesDir(), "journal.txt"); }

    public static String lastResult() { return lastResult; }

    public static void lastSentNote(Context c, int n) {
        lastResult = "تم رصد " + n + " رسالة صادرة ووضعها في الطابور ✅ " + now();
    }

    public static int queuedCount(Context c) { return readQueue(c).size(); }
    public static int failedCount(Context c) { return readLinesMigrated(c, failedFile(c)).size(); }

    /* ══════════════════════════════════════════════
     * دوال الأولويات
     * ══════════════════════════════════════════════ */

    public static boolean hasPending(Context c) {
        try { return queuedCount(c) > 0; }
        catch (Exception e) { return false; }
    }

    public static int queuedCountForPriority(Context c) {
        try {
            File qf = queueFile(c);
            if (!qf.exists()) return 0;
            List<String> lines = SecureStore.readLines(c, qf);
            if (lines == null) return 0;
            int count = 0;
            for (String s : lines) {
                if (s != null && !s.isEmpty()) count++;
            }
            return count;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String label(Context c) {
        try {
            String d = DeviceIdentity.display(c);
            if (d != null && !d.trim().isEmpty()) return d.trim();
            String man = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
            String mod = Build.MODEL == null ? "" : Build.MODEL.trim();
            String full = (man + " " + mod).trim();
            return full.isEmpty() ? "جهاز غير معروف" : full;
        } catch (Exception e) { return "جهاز غير معروف"; }
    }

    public static String deviceTag(Context c) {
        try {
            String d = DeviceIdentity.display(c), s = DeviceIdentity.shortId(c);
            if (d == null || d.isEmpty()) d = "جهاز";
            if (s == null || s.isEmpty()) s = "?";
            return "📱 <b>" + Sync.esc(d) + "</b> [<code>" + Sync.esc(s) + "</code>]";
        } catch (Exception e) { return "📱 جهاز"; }
    }

    public static String deviceTagPlain(Context c) {
        try { return "📱 " + DeviceIdentity.display(c) + " [" + DeviceIdentity.shortId(c) + "]"; }
        catch (Exception e) { return "📱 جهاز"; }
    }

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    /* ══════════════════════════════════════════════
     * journal — يكتب في DiagLog تلقائياً
     * ══════════════════════════════════════════════ */

    public static void journal(Context c, String line) {
        if (c == null || line == null) return;

        /* تنظيف HTML */
        String cleanLine = stripHtmlForLog(line);

        /* تسجيل تلقائي في DiagLog */
        try {
            String category = detectCategory(cleanLine);
            DiagLog.add(c, category, cleanLine);
        } catch (Exception ignored) {}

        synchronized (JLOCK) {
            try {
                String tag;
                try { tag = "[" + DeviceIdentity.shortId(c) + "] "; } catch (Exception e) { tag = ""; }
                journalBuffer.add(now() + " • " + tag + cleanLine);

                long nowMs = System.currentTimeMillis();
                boolean shouldFlush = journalBuffer.size() >= JOURNAL_BUFFER_SIZE
                    || (nowMs - lastJournalFlush) > JOURNAL_FLUSH_INTERVAL;

                if (shouldFlush) {
                    flushJournal(c);
                }
            } catch (Exception ignored) {}
        }
    }

    /**
     * ✅ V5.3: مسح journal buffer من الذاكرة
     */
    public static void clearJournalBuffer() {
        synchronized (JLOCK) {
            try {
                journalBuffer.clear();
                lastJournalFlush = 0L;
            } catch (Exception ignored) {}
        }
    }

    /**
     * ✅ V5.3: تنظيف HTML من السجل
     */
    private static String stripHtmlForLog(String line) {
        if (line == null) return "";
        try {
            return line
                .replace("<b>", "").replace("</b>", "")
                .replace("<i>", "").replace("</i>", "")
                .replace("<u>", "").replace("</u>", "")
                .replace("<s>", "").replace("</s>", "")
                .replace("<code>", "").replace("</code>", "")
                .replace("<pre>", "").replace("</pre>", "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("<a\\s+[^>]*>", "")
                .replace("</a>", "")
                .trim();
        } catch (Exception e) {
            return line;
        }
    }

    /**
     * ✅ V5.3: تصنيف ذكي للفئات
     */
    private static String detectCategory(String line) {
        try {
            String lower = line.toLowerCase(Locale.US);

            /* استثناء: إحصائيات وليست أخطاء */
            if (lower.matches(".*فشلت:\\s*0.*") || lower.matches(".*failed:\\s*0.*")) {
                return "system";
            }

            /* استثناء: "لا إنترنت" = طبيعي */
            if (lower.contains("لا إنترنت") || lower.contains("no internet")
                || lower.contains("unable to resolve") || lower.contains("no address")) {
                return "system";
            }

            /* استثناء: النجاح */
            if (lower.contains("✅") && !lower.contains("❌")) {
                if (lower.contains("telegram") || lower.contains("لوحة") || lower.contains("رسالة")) {
                    return "telegram";
                }
                return "system";
            }

            /* أخطاء حقيقية */
            if (lower.contains("❌ فشل") || lower.contains("❌ exception")
                || lower.contains("❌ error") || lower.contains("failed to")
                || lower.contains("exception:") || lower.contains("خطأ:")) {
                return "error";
            }
            if (lower.contains("❌") && !lower.contains("فشلت:")) {
                return "error";
            }
            if (lower.contains("error") && !lower.contains("no error")) {
                return "error";
            }
            if (lower.contains("فشل:") && !lower.contains("فشلت: 0")) {
                return "error";
            }

            /* Telegram */
            if (lower.contains("📤") || lower.contains("telegram") || lower.contains("send")
                || lower.contains("طابور") || lower.contains("queue")) {
                return "telegram";
            }

            /* Inbox/SMS */
            if (lower.contains("📨") || lower.contains("inbox") || lower.contains("sms")
                || lower.contains("رسالة نصية")) {
                return "inbox";
            }

            /* Sync */
            if (lower.contains("🔄") || lower.contains("sync") || lower.contains("مزامنة")
                || lower.contains("supabase")) {
                return "sync";
            }

            /* Broadcast */
            if (lower.contains("📡") || lower.contains("broadcast") || lower.contains("بث")) {
                return "broadcast";
            }

            /* WhatsApp */
            if (lower.contains("💬") || lower.contains("whatsapp") || lower.contains("واتساب")
                || lower.contains("keywordlog") || lower.contains("شات")) {
                return "wa";
            }

            return "system";
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * ✅ V5.3: فحص إذا كان الخطأ من الشبكة
     */
    public static boolean isNetworkError(Exception e) {
        if (e == null) return false;
        String msg = e.getMessage();
        if (msg == null) return false;
        String lower = msg.toLowerCase(Locale.US);
        return lower.contains("unable to resolve")
            || lower.contains("no address")
            || lower.contains("unknownhost")
            || lower.contains("connection reset")
            || lower.contains("timeout")
            || lower.contains("econnrefused")
            || lower.contains("network is unreachable");
    }

    public static void flushJournal(Context c) {
        synchronized (JLOCK) {
            if (journalBuffer.isEmpty()) return;
            try {
                File f = journalFile(c);
                List<String> lines = readLinesMigrated(c, f);
                lines.addAll(journalBuffer);
                journalBuffer.clear();
                while (lines.size() > JOURNAL_MAX_LINES) lines.remove(0);
                SecureStore.writeLines(c, f, lines);
                lastJournalFlush = System.currentTimeMillis();
            } catch (Exception ignored) {}
        }
    }

    public static String journalText(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            synchronized (JLOCK) {
                for (int i = journalBuffer.size() - 1; i >= 0; i--) {
                    sb.append(journalBuffer.get(i)).append("\n");
                }
            }
            List<String> lines = readLinesMigrated(c, journalFile(c));
            int from = Math.max(0, lines.size() - 40);
            for (int i = lines.size() - 1; i >= from; i--) {
                sb.append(lines.get(i)).append("\n");
            }
        } catch (Exception ignored) {}
        return sb.toString().trim();
    }

    /* ══════════════════════════════════════════════
     * sendPanelWithTracking — retry 3 مرات
     * ══════════════════════════════════════════════ */

    public static long sendPanelWithTracking(final Context c, final String html,
											 final JSONObject markup) {
        if (c == null || markup == null) return 0L;

        final Context app = c.getApplicationContext();
        final Store st = new Store(app);
        final String token = st.token();
        final String chat = st.chat();

        if (token == null || token.length() < 20 || chat == null || chat.isEmpty()) {
            return 0L;
        }

        /* Rate limit */
        long waitMs = waitTimeMs();
        if (waitMs > 0 && waitMs < 5000) sleep(waitMs);

        if (System.currentTimeMillis() < rateLimitedUntil) {
            try { journal(app, "🚦 Rate limited — لا يمكن إرسال اللوحة"); }
            catch (Exception ignored) {}
            return 0L;
        }

        /* 3 محاولات retry */
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection conn = null;
            try {
                JSONObject payload = new JSONObject();
                payload.put("chat_id", chat);
                if (html != null && !html.isEmpty()) {
                    payload.put("text", html);
                    payload.put("parse_mode", "HTML");
                } else {
                    payload.put("text", " ");
                }
                payload.put("disable_web_page_preview", true);
                payload.put("reply_markup", markup);

                byte[] data = payload.toString().getBytes(StandardCharsets.UTF_8);
                conn = (HttpURLConnection) new URL(
                    "https://api.telegram.org/bot" + token + "/sendMessage").openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Connection", "keep-alive");

                OutputStream os = conn.getOutputStream();
                os.write(data);
                os.flush();
                os.close();

                int code = conn.getResponseCode();

                if (code == 429) {
                    long retryAfter = 60L;
                    try {
                        InputStream errStream = conn.getErrorStream();
                        if (errStream != null) {
                            BufferedReader br = new BufferedReader(
                                new InputStreamReader(errStream, StandardCharsets.UTF_8));
                            StringBuilder sb = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) sb.append(line);
                            br.close();
                            JSONObject err = new JSONObject(sb.toString());
                            JSONObject params = err.optJSONObject("parameters");
                            if (params != null) retryAfter = params.optLong("retry_after", 60L);
                        }
                    } catch (Exception ignored) {}

                    rateLimitedUntil = System.currentTimeMillis() + (retryAfter * 1000L);
                    saveRateLimit(app, rateLimitedUntil);
                    statRateLimited++;
                    saveStats(app);
                    try { journal(app, "🚦 429 — انتظار " + retryAfter + "ث"); }
                    catch (Exception ignored) {}
                    return 0L;
                }

                if (code < 200 || code >= 300) {
                    try { journal(app, "❌ sendPanel: HTTP " + code + " (محاولة " + (attempt + 1) + ")"); }
                    catch (Exception ignored) {}

                    if (attempt < 2) {
                        sleep(1000L * (attempt + 1));
                        continue;
                    }
                    return 0L;
                }

                InputStream is = conn.getInputStream();
                BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject response = new JSONObject(sb.toString());
                if (!response.optBoolean("ok", false)) {
                    if (attempt < 2) {
                        sleep(1000L * (attempt + 1));
                        continue;
                    }
                    return 0L;
                }

                JSONObject result = response.optJSONObject("result");
                if (result == null) return 0L;

                long messageId = result.optLong("message_id", 0L);
                if (messageId > 0) {
                    st.setLastPanelMessageId(messageId);
                    recordSend();
                    saveStats(app);
                    try { journal(app, "✅ اللوحة أُرسلت — ID " + messageId); }
                    catch (Exception ignored) {}
                }
                return messageId;

            } catch (Exception e) {
                try {
                    if (isNetworkError(e)) {
                        journal(app, "📡 sendPanel: لا إنترنت (محاولة " + (attempt + 1) + ")");
                    } else {
                        journal(app, "⚠️ sendPanel محاولة " + (attempt + 1) + " فشلت: " + e.getMessage());
                    }
                } catch (Exception ignored) {}

                if (attempt < 2) {
                    sleep(1000L * (attempt + 1));
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        try { journal(app, "❌ sendPanel: فشلت 3 محاولات"); }
        catch (Exception ignored) {}
        return 0L;
    }

    /* ══════════════════════════════════════════════
     * editKeyboard
     * ══════════════════════════════════════════════ */

    private static volatile long lastEditAt = 0L;
    private static final long EDIT_DEBOUNCE_MS = 500L;

    public static boolean editKeyboard(final Context c, final JSONObject markup) {
        if (c == null || markup == null) return false;

        long now = System.currentTimeMillis();
        if (now - lastEditAt < EDIT_DEBOUNCE_MS) {
            return false;
        }
        lastEditAt = now;

        final Context app = c.getApplicationContext();
        final Store st = new Store(app);
        final String token = st.token();
        final String chat = st.chat();
        final long messageId = st.getLastPanelMessageId();

        if (token == null || token.length() < 20 || chat == null || chat.isEmpty()) {
            return false;
        }
        if (messageId <= 0) {
            try { journal(app, "⚠️ editKeyboard: لا يوجد message_id"); }
            catch (Exception ignored) {}
            return false;
        }

        HttpURLConnection conn = null;
        try {
            JSONObject payload = new JSONObject();
            payload.put("chat_id", chat);
            payload.put("message_id", messageId);
            payload.put("reply_markup", markup);

            byte[] data = payload.toString().getBytes(StandardCharsets.UTF_8);
            conn = (HttpURLConnection) new URL(
                "https://api.telegram.org/bot" + token + "/editMessageReplyMarkup").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Connection", "keep-alive");

            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                return true;
            }

            if (code == 400) {
                st.clearLastPanelMessageId();
            }
            try { journal(app, "⚠️ editKeyboard: HTTP " + code); }
            catch (Exception ignored) {}
            return false;

        } catch (Exception e) {
            try {
                if (isNetworkError(e)) {
                    journal(app, "📡 editKeyboard: لا إنترنت");
                } else {
                    journal(app, "❌ editKeyboard: " + e.getMessage());
                }
            } catch (Exception ignored) {}
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean editKeyboardAndText(final Context c, final String html,
											  final JSONObject markup) {
        if (c == null || markup == null) return false;

        final Context app = c.getApplicationContext();
        final Store st = new Store(app);
        final String token = st.token();
        final String chat = st.chat();
        final long messageId = st.getLastPanelMessageId();

        if (token == null || token.length() < 20 || chat == null || chat.isEmpty()) {
            return false;
        }
        if (messageId <= 0) {
            return false;
        }

        HttpURLConnection conn = null;
        try {
            JSONObject payload = new JSONObject();
            payload.put("chat_id", chat);
            payload.put("message_id", messageId);
            payload.put("text", html == null ? " " : html);
            payload.put("parse_mode", "HTML");
            payload.put("disable_web_page_preview", true);
            payload.put("reply_markup", markup);

            byte[] data = payload.toString().getBytes(StandardCharsets.UTF_8);
            conn = (HttpURLConnection) new URL(
                "https://api.telegram.org/bot" + token + "/editMessageText").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Connection", "keep-alive");

            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) return true;

            if (code == 400) st.clearLastPanelMessageId();
            try { journal(app, "⚠️ editKeyboardAndText: HTTP " + code); }
            catch (Exception ignored) {}
            return false;

        } catch (Exception e) {
            try {
                if (isNetworkError(e)) {
                    journal(app, "📡 editKeyboardAndText: لا إنترنت");
                } else {
                    journal(app, "❌ editKeyboardAndText: " + e.getMessage());
                }
            } catch (Exception ignored) {}
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
	/* ══════════════════════════════════════════════
	 * الإحصائيات
	 * ══════════════════════════════════════════════ */

	public static void loadStats(Context c) {
		try {
			SharedPreferences sp = c.getApplicationContext()
				.getSharedPreferences(STATS_PREF, Context.MODE_PRIVATE);
			statSentTotal = sp.getLong("sent_total", 0L);
			statFailedTotal = sp.getLong("failed_total", 0L);
			statRateLimited = sp.getLong("rate_limited", 0L);
			statLastResetAt = sp.getLong("last_reset", 0L);
		} catch (Exception ignored) {}
	}

	private static void saveStats(Context c) {
		try {
			c.getApplicationContext().getSharedPreferences(STATS_PREF, Context.MODE_PRIVATE)
				.edit()
				.putLong("sent_total", statSentTotal)
				.putLong("failed_total", statFailedTotal)
				.putLong("rate_limited", statRateLimited)
				.putLong("last_reset", statLastResetAt)
				.apply();
		} catch (Exception ignored) {}
	}

	public static String stats(Context c) {
		try {
			return "📊 <b>إحصائيات الإرسال</b>\n\n"
				+ "✅ إجمالي المُرسل: <b>" + statSentTotal + "</b>\n"
				+ "❌ إجمالي الفشل: <b>" + statFailedTotal + "</b>\n"
				+ "🚦 مرات Rate Limit: <b>" + statRateLimited + "</b>\n"
				+ "📬 في الطابور الآن: <b>" + queuedCount(c) + "</b>\n"
				+ "💾 المرفوض: <b>" + failedCount(c) + "</b>\n"
				+ "🎯 الحد المتبقي: <b>" + rateRemaining() + "/" + RATE_MAX + "</b>";
		} catch (Exception e) { return "❌ فشل الإحصائيات"; }
	}

	private static final String RATELIMIT_PREF = "hakim_tg_ratelimit";

	private static void loadRateLimit(Context c) {
		try {
			SharedPreferences sp = c.getApplicationContext()
				.getSharedPreferences(RATELIMIT_PREF, Context.MODE_PRIVATE);
			long until = sp.getLong("until", 0L);
			long now = System.currentTimeMillis();
			if (until > now) {
				rateLimitedUntil = until;
				Telegram.journal(c, "🚦 استُعيد Rate Limit — متبقي " + ((until - now) / 1000) + "ث");
			}
		} catch (Exception ignored) {}
	}

	private static void saveRateLimit(Context c, long until) {
		try {
			c.getApplicationContext().getSharedPreferences(RATELIMIT_PREF, Context.MODE_PRIVATE)
				.edit().putLong("until", until).apply();
		} catch (Exception ignored) {}
	}

	public static void autoResume(Context c) {
		try {
			final Context app = c.getApplicationContext();
			loadStats(app);
			loadRateLimit(app);
			int q = queuedCount(app);
			if (q > 0) {
				Telegram.journal(app, "🔄 استئناف تلقائي — فاضل " + q + " رسالة في الطابور");
				flush(app);
			}
		} catch (Exception ignored) {}
	}

	/* ══════════════════════════════════════════════
	 * الإرسال العام
	 * ══════════════════════════════════════════════ */

	public static void send(Context c, String html) {
		lastMarkup = null;
		sendInternal(c, html, null, null);
	}

	public static void sendForce(Context c, String html) {
		lastMarkup = null;
		if (html == null || html.trim().isEmpty()) return;
		Context app = c.getApplicationContext();
		Store s = new Store(app);
		String tk = s.token();
		String ch = s.chat();
		if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
			lastResult = "التوكن أو آيدي المحادثة مش مضبوط";
			return;
		}
		enqueue(app, html, null, null);
		CaptureService.start(app);
		startWorker(app);
	}

	public static void sendWithMeta(Context c, String html, String meta) {
		lastMarkup = null;
		sendInternal(c, html, meta, null);
	}

	public static void sendForceWithMeta(Context c, String html, String meta) {
		lastMarkup = null;
		if (html == null || html.trim().isEmpty()) return;
		Context app = c.getApplicationContext();
		Store s = new Store(app);
		String tk = s.token();
		String ch = s.chat();
		if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
			lastResult = "التوكن أو آيدي المحادثة مش مضبوط";
			return;
		}
		enqueue(app, html, meta, null);
		CaptureService.start(app);
		startWorker(app);
	}

	public static void sendWithKeyboard(Context c, String html, JSONObject markup) {
		lastMarkup = markup;
		sendInternal(c, html, null, markup);
	}

	public static void sendWithKeyboardForce(Context c, String html, JSONObject markup) {
		lastMarkup = markup;
		if (html == null || html.trim().isEmpty()) return;
		Context app = c.getApplicationContext();
		Store s = new Store(app);
		String tk = s.token();
		String ch = s.chat();
		if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
			lastResult = "التوكن أو آيدي المحادثة مش مضبوط";
			return;
		}
		enqueue(app, html, null, markup);
		CaptureService.start(app);
		startWorker(app);
	}

	public static void sendWithPersistent(Context c, String html) {
		lastMarkup = null;
		sendInternal(c, html, null, null);
	}

	public static void hidePersistentKeyboard(Context c) {
		JSONObject markup = BotKeyboardV2.removePersistent();
		sendInternal(c, "🙈 تم إخفاء اللوحة", null, markup);
	}

	private static void sendInternal(Context c, String html, String meta, JSONObject markup) {
		if (html == null || html.trim().isEmpty()) return;
		Context app = c.getApplicationContext();
		Store s = new Store(app);
		if (!s.enabled()) {
			lastResult = "النسخ الاحتياطي متوقف 🔒";
			journal(app, "⏸️ النسخ الاحتياطي متوقف — لم تُرسل رسالة");
			return;
		}
		String tk = s.token();
		String ch = s.chat();
		if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
			lastResult = "التوكن أو آيدي المحادثة مش مضبوط";
			return;
		}
		enqueue(app, html, meta, markup);
		CaptureService.start(app);
		startWorker(app);
	}

	public static void flush(Context c) {
		try { startWorker(c.getApplicationContext()); } catch (Exception ignored) {}
	}

	/* ══════════════════════════════════════════════
	 * Rate Limiting
	 * ══════════════════════════════════════════════ */

	private static long waitTimeMs() {
		synchronized (RLOCK) {
			long n = System.currentTimeMillis();
			if (rateLimitedUntil > n) return rateLimitedUntil - n;
			while (!recentSends.isEmpty() && (n - recentSends.peekFirst()) > RATE_WIN) {
				recentSends.pollFirst();
			}
			if (recentSends.size() < RATE_MAX) {
				long g = RATE_GAP - (n - lastSendAt);
				return g > 0 ? g : 0;
			}
			long w = (recentSends.peekFirst() + RATE_WIN) - n;
			return w > 0 ? w : 0;
		}
	}

	private static void recordSend() {
		synchronized (RLOCK) {
			long n = System.currentTimeMillis();
			recentSends.addLast(n);
			lastSendAt = n;
			statSentTotal++;
		}
	}

	public static int rateRemaining() {
		synchronized (RLOCK) {
			long n = System.currentTimeMillis();
			while (!recentSends.isEmpty() && (n - recentSends.peekFirst()) > RATE_WIN) {
				recentSends.pollFirst();
			}
			return Math.max(0, RATE_MAX - recentSends.size());
		}
	}

	/* ══════════════════════════════════════════════
	 * sendDirectNow — keep-alive + تصنيف أخطاء
	 * ══════════════════════════════════════════════ */

	public static boolean sendDirectNow(Context c, String html) {
		if (c == null || html == null || html.trim().isEmpty()) return false;

		HttpURLConnection conn = null;
		try {
			Context app = c.getApplicationContext();
			Store s = new Store(app);
			String tk = s.token();
			String ch = s.chat();

			if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
				return false;
			}

			JSONObject o = new JSONObject();
			o.put("chat_id", ch);
			o.put("text", html);
			o.put("parse_mode", "HTML");
			o.put("disable_web_page_preview", true);

			byte[] data = o.toString().getBytes(StandardCharsets.UTF_8);
			conn = (HttpURLConnection) new URL(
				"https://api.telegram.org/bot" + tk + "/sendMessage").openConnection();
			conn.setRequestMethod("POST");
			conn.setConnectTimeout(20000);
			conn.setReadTimeout(20000);
			conn.setDoOutput(true);
			conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
			conn.setRequestProperty("Connection", "keep-alive");

			OutputStream os = conn.getOutputStream();
			os.write(data);
			os.flush();
			os.close();

			int code = conn.getResponseCode();
			boolean ok = (code >= 200 && code < 300);

			if (ok) {
				statSentTotal++;
				saveStats(app);
				lastResult = "✅ رسالة مباشرة " + now();
				journal(app, "📤 رسالة مباشرة (بدون طابور)");
			} else {
				lastResult = "❌ فشل مباشر — كود " + code;
				journal(app, "❌ sendDirectNow: HTTP " + code);
			}

			return ok;

		} catch (Exception e) {
			lastResult = "❌ استثناء مباشر: " + e.getMessage();
			try {
				if (isNetworkError(e)) {
					journal(c, "📡 sendDirectNow: لا إنترنت — تحويل للطابور");
				} else {
					journal(c, "❌ sendDirectNow: " + e.getMessage());
				}
			} catch (Exception ignored) {}
			return false;
		} finally {
			if (conn != null) conn.disconnect();
		}
	}

	/* ══════════════════════════════════════════════
	 * قراءة/كتابة الملفات
	 * ══════════════════════════════════════════════ */

	private static List<String> readLinesMigrated(Context c, File f) {
		if (f == null || !f.exists()) return new ArrayList<String>();
		if (SecureStore.isEncrypted(f)) {
			List<String> lines = SecureStore.readLines(c, f);
			return lines != null ? lines : new ArrayList<String>();
		}
		List<String> old = readLinesOld(f);
		if (old == null) old = new ArrayList<String>();
		SecureStore.writeLines(c, f, old);
		return old;
	}

	private static List<String> readLinesOld(File f) {
		List<String> out = new ArrayList<String>();
		if (f == null || !f.exists()) return out;
		BufferedReader br = null;
		try {
			br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
			String line;
			while ((line = br.readLine()) != null) {
				line = line.trim();
				if (!line.isEmpty()) out.add(line);
			}
		} catch (Exception ignored) {}
		finally { try { if (br != null) br.close(); } catch (Exception ignored) {} }
		return out;
	}

	/* ══════════════════════════════════════════════
	 * enqueue
	 * ══════════════════════════════════════════════ */

	private static void enqueue(Context c, String html, String meta, JSONObject markup) {
		synchronized (LOCK) {
			try {
				try { QueueManager.ensureCapacity(c); } catch (Exception ignored) {}

				JSONObject wrapper = new JSONObject();
				wrapper.put("html", html);
				if (meta != null && !meta.isEmpty()) wrapper.put("meta", meta);
				if (markup != null) wrapper.put("markup", markup);

				String payload = wrapper.toString();
				String enc = SecureStore.encrypt(c, payload);
				if (enc == null) {
					lastResult = "تعذّر تشفير الرسالة";
					journal(c, "❌ تعذّر تشفير رسالة");
					return;
				}

				File qf = queueFile(c);
				List<String> existing = readLinesMigrated(c, qf);
				existing.add(enc);
				SecureStore.writeLines(c, qf, existing);
			} catch (Exception e) {
				lastResult = "تعذّر حفظ الرسالة في الطابور";
				journal(c, "❌ تعذّر حفظ رسالة في الطابور");
			}
		}
	}

	private static class QueueItem {
		String html;
		String meta;
		JSONObject markup;
	}

	private static List<QueueItem> readQueueItems(Context c) {
		List<QueueItem> out = new ArrayList<QueueItem>();
		for (String enc : readLinesMigrated(c, queueFile(c))) {
			String dec = SecureStore.decrypt(c, enc);
			if (dec == null) {
				try { dec = new String(Base64.decode(enc, Base64.NO_WRAP), StandardCharsets.UTF_8); }
				catch (Exception ignored) {}
			}
			if (dec == null) continue;

			QueueItem item = new QueueItem();
			try {
				if (dec.trim().startsWith("{")) {
					JSONObject wrapper = new JSONObject(dec);
					item.html = wrapper.optString("html", "");
					item.meta = wrapper.optString("meta", null);
					item.markup = wrapper.optJSONObject("markup");
				} else {
					int sepIdx = dec.indexOf(META_SEPARATOR);
					if (sepIdx >= 0) {
						item.html = dec.substring(0, sepIdx);
						item.meta = dec.substring(sepIdx + META_SEPARATOR.length());
					} else {
						item.html = dec;
						item.meta = null;
					}
					item.markup = null;
				}
			} catch (Exception e) {
				item.html = dec;
				item.meta = null;
				item.markup = null;
			}
			if (item.html != null && !item.html.isEmpty()) out.add(item);
		}
		return out;
	}

	private static List<String> readQueue(Context c) {
		List<String> out = new ArrayList<String>();
		for (QueueItem item : readQueueItems(c)) out.add(item.html);
		return out;
	}

	private static QueueItem peekItem(Context c) {
		synchronized (LOCK) {
			List<QueueItem> q = readQueueItems(c);
			return q.isEmpty() ? null : q.get(0);
		}
	}

	private static void dropFirst(Context c) {
		synchronized (LOCK) {
			File qf = queueFile(c);
			List<String> lines = readLinesMigrated(c, qf);
			if (lines.isEmpty()) return;
			lines.remove(0);
			if (lines.isEmpty()) { if (qf.exists()) qf.delete(); }
			else SecureStore.writeLines(c, qf, lines);
		}
	}

	private static void deadLetter(Context c, String html) {
		synchronized (DLOCK) {
			try {
				try { QueueManager.ensureFailedCapacity(c); } catch (Exception ignored) {}
				File ff = failedFile(c);
				List<String> existing = readLinesMigrated(c, ff);
				if (existing.size() >= FAILED_MAX_LINES) {
					int toRemove = existing.size() - FAILED_MAX_LINES + 1;
					for (int i = 0; i < toRemove && !existing.isEmpty(); i++) existing.remove(0);
				}
				String enc = SecureStore.encrypt(c, html);
				if (enc != null) existing.add(enc);
				SecureStore.writeLines(c, ff, existing);
				statFailedTotal++;
			} catch (Exception ignored) {}
		}
		dropFirst(c);
	}

	public static void purge(Context c) {
		synchronized (LOCK) {
			File f = queueFile(c);
			if (f.exists()) f.delete();
			lastResult = "تم حذف الرسائل المعلّقة";
			journal(c, "🗑️ تم حذف الرسائل المعلّقة يدويًا");
		}
	}

	public static void purgeFailed(Context c) {
		synchronized (LOCK) {
			File f = failedFile(c);
			if (f.exists()) f.delete();
			journal(c, "🗑️ تم حذف ملف الرسائل المرفوضة");
		}
	}

	public static void cleanupFiles(Context c) {
		try {
			Context app = c.getApplicationContext();
			File qf = queueFile(app);
			if (qf.exists() && qf.length() == 0) qf.delete();
			File ff = failedFile(app);
			if (ff.exists() && ff.length() == 0) ff.delete();
			File qTmp = new File(app.getFilesDir(), "outbox.txt.tmp");
			if (qTmp.exists()) qTmp.delete();
			File jTmp = new File(app.getFilesDir(), "journal.txt.tmp");
			if (jTmp.exists()) jTmp.delete();
			File cacheDir = app.getCacheDir();
			if (cacheDir != null && cacheDir.isDirectory()) {
				long weekAgo = System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000);
				File[] files = cacheDir.listFiles();
				if (files != null) for (File f : files) if (f.isFile() && f.lastModified() < weekAgo) f.delete();
			}
		} catch (Exception ignored) {}
	}
	/* ══════════════════════════════════════════════
     * ✅ V5.4: startWorker — لا يخرج إذا فيه رسائل
     * ══════════════════════════════════════════════ */

    private static void startWorker(final Context c) {
        synchronized (LOCK) {
            if (workerRunning) return;
            workerRunning = true;
        }

        final Context app = c.getApplicationContext();

        loadRateLimit(app);
        loadStats(app);

        Thread t = new Thread(new Runnable() {
                public void run() {
                    int consecutiveFail = 0;
                    try {
                        while (true) {
                            Store s = new Store(app);
                            String tk = s.token();
                            String ch = s.chat();
                            if (tk == null || tk.length() < 20 || ch == null || ch.isEmpty()) {
                                lastResult = "التوكن أو آيدي المحادثة مش مضبوط";
                                break;
                            }

                            long now = System.currentTimeMillis();

                            /* Rate limit نشط */
                            if (rateLimitedUntil > now) {
                                long wait = rateLimitedUntil - now;
                                int left = queuedCount(app);
                                lastResult = "⏳ انتظار تيليجرام (" + (wait / 1000) + "ث) — فاضل " + left + " رسالة";
                                sleep(Math.min(wait, 30_000L));
                                continue;
                            }

                            /* rate gap */
                            long waitMs = waitTimeMs();
                            if (waitMs > 0) {
                                sleep(Math.min(waitMs, 5_000L));
                                continue;
                            }

                            /* جلب الرسالة */
                            QueueItem item = peekItem(app);
                            if (item == null) break;

                            String msg = item.html;
                            JSONObject markup = item.markup;

                            /* إرسال */
                            PostResult pr = post(app, msg, tk, ch, markup);
                            int code = pr.code;

                            /* نجاح */
                            if (code >= 200 && code < 300) {
                                recordSend();
                                dropFirst(app);
                                consecutiveFail = 0;
                                int left = queuedCount(app);
                                lastResult = left == 0 ? "تم الإرسال ✅ " + now() : "تم الإرسال ✅ — فاضل " + left + " في الطابور";
                                journal(app, "✅ تم إرسال رسالة للبوت" + (left == 0 ? "" : " — فاضل " + left));
                                saveStats(app);
                                if (left == 0) cleanupFiles(app);
                                sleep(SLEEP_BETWEEN_MS);
                                continue;
                            }

                            /* 429 — Rate limited */
                            if (code == 429) {
                                long retryAfter = pr.retryAfterSec > 0 ? pr.retryAfterSec * 1000L : 60_000L;
                                rateLimitedUntil = System.currentTimeMillis() + retryAfter;
                                saveRateLimit(app, rateLimitedUntil);
                                statRateLimited++;
                                saveStats(app);
                                lastResult = "🚦 تيليجرام طلب انتظار " + (retryAfter / 1000) + "ث — الرسائل محفوظة";
                                journal(app, "🚦 429 من تيليجرام — انتظار " + (retryAfter / 1000) + "ث");
                                continue;
                            }

                            /* 400 — رسالة مرفوضة */
                            if (code == 400) {
                                deadLetter(app, msg);
                                lastResult = "رسالة رفضها تيليجرام (400)";
                                journal(app, "⚠️ رسالة مرفوضة (400) اتنقلت لملف الفشل");
                                saveStats(app);
                                continue;
                            }

                            /* 401/403/404 — توكن/آيدي غلط */
                            if (code == 401 || code == 403 || code == 404) {
                                lastResult = "التوكن أو آيدي المحادثة غلط (كود " + code + ")";
                                journal(app, "⛔ التوكن/الآيدي غلط (كود " + code + ")");
                                break;
                            }

                            /* فشل مؤقت (500+) */
                            consecutiveFail++;
                            int waitSec = Math.min(60, 3 * consecutiveFail);
                            lastResult = "مفيش نت أو تيليجرام مشغول — الرسائل محفوظة (" + queuedCount(app) + " في الطابور)";

                            if (consecutiveFail == 1) {
                                journal(app, "⏳ تعذّر الإرسال — الرسائل محفوظة");
                            }

                            saveStats(app);
                            sleep(waitSec * 1000L);

                            /* ✅ V5.4: لا يخرج Worker إذا فيه رسائل معلقة */
                            if (consecutiveFail >= 4) {
                                int pending = queuedCount(app);
                                if (pending > 0) {
                                    /* فيه رسائل → استمر */
                                    journal(app, "⏸️ Worker: " + pending 
											+ " رسالة معلقة — انتظار 30ث");
                                    sleep(30_000L);
                                    consecutiveFail = 0;  /* إعادة تعيين */
                                    continue;  /* إعادة المحاولة */
                                }
                                /* لا رسائل → اخرج */
                                CaptureService.retry(app, 60000L);
                                break;
                            }
                        }
                    } catch (Exception e) {
                        try { journal(app, "❌ Worker خطأ: " + e.getMessage()); }
                        catch (Exception ignored) {}
                    } finally {
                        try { flushJournal(app); } catch (Exception ignored) {}
                        synchronized (LOCK) { workerRunning = false; }
                    }
                }
            }, "tg-worker");
        t.setDaemon(true);
        t.start();
    }

    /* ══════════════════════════════════════════════
     * POST
     * ══════════════════════════════════════════════ */

    private static class PostResult {
        int code = -1;
        long retryAfterSec = 0L;
    }

    private static PostResult post(Context app, String html, String token, String chatId, JSONObject markup) {
        PostResult r = postInternal(html, token, chatId, true, markup);
        if (r.code == 400) {
            try { journal(app, "⚠️ HTML مرفوض — تجربة بدون HTML"); }
            catch (Exception ignored) {}
            r = postInternal(stripHtml(html), token, chatId, false, markup);
        }
        return r;
    }

    private static PostResult postInternal(String html, String token, String chatId,
										   boolean useHtml, JSONObject markup) {
        PostResult r = new PostResult();
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpURLConnection conn = null;
            try {
                JSONObject o = new JSONObject();
                o.put("chat_id", chatId);
                o.put("text", html);
                if (useHtml) o.put("parse_mode", "HTML");
                o.put("disable_web_page_preview", true);
                if (markup != null) o.put("reply_markup", markup);
                else if (REMOVE_KB != null) o.put("reply_markup", REMOVE_KB);

                byte[] data = o.toString().getBytes(StandardCharsets.UTF_8);
                conn = (HttpURLConnection) new URL("https://api.telegram.org/bot" + token + "/sendMessage").openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Connection", "keep-alive");

                OutputStream os = conn.getOutputStream();
                os.write(data);
                os.flush();
                os.close();

                int code = conn.getResponseCode();
                r.code = code;
                if (code >= 200 && code < 300) return r;
                if (code == 400) return r;

                /* 429 — Rate limit */
                if (code == 429) {
                    try {
                        InputStream errStream = conn.getErrorStream();
                        if (errStream != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(errStream, StandardCharsets.UTF_8));
                            StringBuilder sb = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) sb.append(line);
                            br.close();
                            JSONObject err = new JSONObject(sb.toString());
                            JSONObject params = err.optJSONObject("parameters");
                            if (params != null) r.retryAfterSec = params.optLong("retry_after", 0L);
                        }
                    } catch (Exception ignored) {}
                    if (r.retryAfterSec <= 0) r.retryAfterSec = 60L;
                    return r;
                }

                /* 5xx — إعادة محاولة */
                if (code >= 500) {
                    sleep(1500);
                    continue;
                }

                return r;

            } catch (Exception e) {
                lastResult = "مفيش نت دلوقتي — الرسائل محفوظة";
                sleep(1200);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return r;
    }

    /* ══════════════════════════════════════════════
     * أدوات
     * ══════════════════════════════════════════════ */

    private static String stripHtml(String html) {
        if (html == null) return "";
        try {
            return html.replaceAll("<[^>]*>", "")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&");
        } catch (Exception e) { return html; }
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
