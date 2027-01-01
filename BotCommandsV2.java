package com.hakim.eila;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * BotCommandsV2 — Long Polling + معالجة الرسائل.
 */
public class BotCommandsV2 {

    private static final long POLL_INTERVAL_MS = 500L;
    private static final long POLL_BACKOFF_MS = 15000L;
    private static final int POLL_TIMEOUT_MS = 15000;
    private static final int LONG_POLL_TIMEOUT = 25;
    private static final int MAX_UPDATES_PER_CYCLE = 5;
    private static final String PREFS = "hakim_bot_commands";

    private static volatile boolean polling = false;
    private static volatile Thread pollerThread = null;
    private static volatile long lastUpdateId = 0L;
    private static volatile String currentToken = "";
    private static volatile Context appRef = null;

    private static final Object START_LOCK = new Object();
    private static final Object STOP_LOCK = new Object();

    private static final Set<String> processedCallbacks = ConcurrentHashMap.newKeySet();
    private static final Set<String> recentTexts = ConcurrentHashMap.newKeySet();
    private static final Set<String> dispatchKeys = ConcurrentHashMap.newKeySet();

    private static volatile long lastNetworkErrorLog = 0L;
    private static final long NETWORK_ERROR_LOG_WINDOW = 60_000L;

    private static volatile long lastNewDeviceAt = 0L;
    private static final long NEW_DEVICE_DEBOUNCE_MS = 60_000L;

    private static boolean hasInternet(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;

            if (android.os.Build.VERSION.SDK_INT >= 23) {
                android.net.Network net = cm.getActiveNetwork();
                if (net == null) return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps == null) return false;
                return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }

            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    public static void start(final Context c) {
        if (c == null) return;

        final Store checkStore = new Store(c);
        String token = checkStore.token();
        if (token == null || token.length() < 20) {
            try { Telegram.journal(c, "BotCommands: لا يوجد توكن - انتظار التفعيل"); }
            catch (Exception ignored) {}
            return;
        }

        synchronized (START_LOCK) {
            if (polling) {
                try { Telegram.journal(c, "polling شغال - تجاهل"); }
                catch (Exception ignored) {}
                return;
            }
            Thread existing = pollerThread;
            if (existing != null && existing.isAlive()) {
                try { Telegram.journal(c, "thread قديم حي - انتظار"); }
                catch (Exception ignored) {}
                try { existing.join(3000); } catch (Exception ignored) {}
                if (existing.isAlive()) {
                    try { Telegram.journal(c, "thread لم يتوقف - إلغاء start"); }
                    catch (Exception ignored) {}
                    return;
                }
            }
            polling = true;
        }

        try { Telegram.journal(c, "BotCommandsV8.1.start بدأ"); } catch (Exception ignored) {}

        final Context app = c.getApplicationContext();
        appRef = app;

        try {
            android.content.SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            lastUpdateId = sp.getLong("last_update_id", 0L);
            long lastTime = sp.getLong("last_update_time", 0L);
            if (System.currentTimeMillis() - lastTime > 24 * 60 * 60 * 1000L) {
                lastUpdateId = 0L;
                sp.edit().putLong("last_update_id", 0L).apply();
            }
        } catch (Exception ignored) {}

        try {
            currentToken = checkStore.token();
        } catch (Exception ignored) {
            currentToken = "";
        }

        pollerThread = new Thread(new Runnable() {
				public void run() {
					try {
						Store st = new Store(app);
						String tk = st.token();
						String ch = st.chat();
						if (tk != null && tk.length() > 20 && ch != null && !ch.isEmpty()) {
							ensureNoWebhook(app, tk);
						}
					} catch (Exception e) {
						try { Telegram.journal(app, "خطأ deleteWebhook: " + e.getMessage()); }
						catch (Exception ignored) {}
					}
					loop(app);
				}
			}, "bot-commands-v8");
        pollerThread.setDaemon(true);
        pollerThread.start();

        try { Telegram.journal(app, "بدأ Long Polling V8.1"); } catch (Exception ignored) {}
    }

    public static boolean isRunning() {
        return polling;
    }

    public static void stopAndWait() {
        Context app = appRef;

        synchronized (STOP_LOCK) {
            try { if (app != null) Telegram.journal(app, "stopAndWait بدأ"); }
            catch (Exception ignored) {}

            polling = false;

            try {
                if (app != null) {
                    android.content.SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                    long saved = sp.getLong("last_update_id", 0L);
                    if (saved > lastUpdateId) lastUpdateId = saved;
                }
            } catch (Exception ignored) {}

            Thread t = pollerThread;
            pollerThread = null;

            if (t != null) {
                t.interrupt();
                long startWait = System.currentTimeMillis();
                long maxWait = 30_000L;

                while (t.isAlive() && (System.currentTimeMillis() - startWait) < maxWait) {
                    try { Thread.sleep(200); } catch (Exception ignored) {}
                }

                long elapsed = System.currentTimeMillis() - startWait;
                if (t.isAlive()) {
                    try { Telegram.journal(app, "thread لسه حي بعد " + elapsed + "ms"); }
                    catch (Exception ignored) {}
                } else {
                    try { Telegram.journal(app, "thread توقف بعد " + elapsed + "ms"); }
                    catch (Exception ignored) {}
                }
            }

            polling = false;
            currentToken = "";

            try { processedCallbacks.clear(); } catch (Exception ignored) {}
            try { recentTexts.clear(); } catch (Exception ignored) {}
            try { dispatchKeys.clear(); } catch (Exception ignored) {}

            try { if (app != null) Telegram.journal(app, "stopAndWait خلص"); }
            catch (Exception ignored) {}
        }
    }

    public static void stop() {
        stopAndWait();
    }

    public static void drainUpdates(Context app, String token) {
        if (app == null || token == null || token.length() < 20) return;

        if (!hasInternet(app)) {
            try { Telegram.journal(app, "⏭️ drainUpdates: لا إنترنت — تخطي"); }
            catch (Exception ignored) {}
            return;
        }

        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            String url = "https://api.telegram.org/bot" + token
                + "/getUpdates?offset=-1&timeout=0&limit=1";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            int code = conn.getResponseCode();
            if (code != 200) {
                Telegram.journal(app, "drainUpdates: HTTP " + code);
                return;
            }

            br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            JSONObject root = new JSONObject(sb.toString());
            if (!root.optBoolean("ok", false)) {
                Telegram.journal(app, "drainUpdates: " + root.optString("description"));
                return;
            }

            JSONArray arr = root.optJSONArray("result");
            if (arr == null || arr.length() == 0) {
                Telegram.journal(app, "drainUpdates: لا توجد تحديثات قديمة");
                return;
            }

            JSONObject last = arr.optJSONObject(arr.length() - 1);
            if (last != null) {
                long lastId = last.optLong("update_id", 0L);
                if (lastId > 0) {
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putLong("last_update_id", lastId)
                        .putLong("last_update_time", System.currentTimeMillis())
                        .commit();

                    lastUpdateId = lastId;
                    Telegram.journal(app, "drainUpdates: تجاهل حتى update_id=" + lastId);
                }
            }
        } catch (java.net.UnknownHostException uhe) {
            try { Telegram.journal(app, "⏭️ drainUpdates: DNS فشل"); }
            catch (Exception ignored) {}
        } catch (Exception e) {
            Telegram.journal(app, "drainUpdates: " + e.getMessage());
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static void ensureNoWebhook(final Context app, final String token) {
        if (!hasInternet(app)) {
            try { Telegram.journal(app, "⏭️ deleteWebhook: لا إنترنت — تخطي"); }
            catch (Exception ignored) {}
            return;
        }

        try {
            String url = "https://api.telegram.org/bot" + token + "/deleteWebhook?drop_pending_updates=false";
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            int code = conn.getResponseCode();
            conn.disconnect();
            Telegram.journal(app, "✅ deleteWebhook: " + code);
        } catch (java.net.UnknownHostException uhe) {
            try { Telegram.journal(app, "⏭️ deleteWebhook: DNS فشل (لا إنترنت)"); }
            catch (Exception ignored) {}
        } catch (Exception e) {
            try { Telegram.journal(app, "⚠️ deleteWebhook: " + e.getMessage()); }
            catch (Exception ignored) {}
        }
    }

    private static void loop(final Context app) {
        int consecutiveErrors = 0;
        String myToken = "";
        try {
            String t = new Store(app).token();
            myToken = t == null ? "" : t;
        } catch (Exception ignored) {}
        currentToken = myToken;

        while (polling) {
            try {
                if (!polling) break;

                String liveToken = "";
                try {
                    String t = new Store(app).token();
                    liveToken = t == null ? "" : t;
                } catch (Exception ignored) {}

                if (!liveToken.equals(myToken)) {
                    Telegram.journal(app, "loop: التوكن اتغير - إيقاف");
                    polling = false;
                    return;
                }

                Store st = new Store(app);
                String token = st.token();
                String chatId = st.chat();

                if (token == null || token.length() < 20
                    || chatId == null || chatId.isEmpty()) {
                    Telegram.journal(app, "BotCommands: التوكن اختفى - إيقاف");
                    polling = false;
                    return;
                }

                long newest = poll(app, token, chatId, lastUpdateId);
                if (newest > lastUpdateId) {
                    lastUpdateId = newest;
                    try {
                        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                            .putLong("last_update_id", newest)
                            .putLong("last_update_time", System.currentTimeMillis())
                            .commit();
                    } catch (Exception ignored) {}
                }
                consecutiveErrors = 0;
                sleep(POLL_INTERVAL_MS);
            } catch (Exception e) {
                consecutiveErrors++;
                try { Telegram.journal(app, "loop خطأ: " + e.getMessage()); }
                catch (Exception ignored) {}
                sleep(Math.min(POLL_BACKOFF_MS, 2000L * consecutiveErrors));
            }
        }

        Telegram.journal(app, "loop خلص");
    }

    private static long poll(final Context app, final String token,
                             final String chatId, long offset) {
        try {
            String t = new Store(app).token();
            String liveToken = t == null ? "" : t;
            if (!token.equals(liveToken)) {
                Telegram.journal(app, "poll: التوكن اتغير - إيقاف");
                polling = false;
                return offset;
            }
        } catch (Exception ignored) {}

        if (!polling) return offset;

        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            String url = "https://api.telegram.org/bot" + token + "/getUpdates"
                + "?offset=" + (offset + 1) + "&timeout=" + LONG_POLL_TIMEOUT;
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(POLL_TIMEOUT_MS);
            conn.setReadTimeout((LONG_POLL_TIMEOUT + 10) * 1000);
            conn.setRequestProperty("Connection", "keep-alive");
            conn.setRequestProperty("Accept-Encoding", "gzip");

            if (!polling) return offset;

            int code = conn.getResponseCode();
            if (code != 200) {
                if (code == 409) {
                    Telegram.journal(app, "409 - webhook شغال");
                    ensureNoWebhook(app, token);
                    sleep(5000);
                }
                return offset;
            }

            java.io.InputStream is = conn.getInputStream();
            if ("gzip".equalsIgnoreCase(conn.getContentEncoding())) {
                is = new java.util.zip.GZIPInputStream(is);
            }
            br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));

            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            JSONObject root = new JSONObject(sb.toString());
            if (!root.optBoolean("ok", false)) {
                return offset;
            }

            JSONArray arr = root.optJSONArray("result");
            if (arr == null || arr.length() == 0) return offset;

            int totalUpdates = arr.length();
            int toProcess = Math.min(totalUpdates, MAX_UPDATES_PER_CYCLE);

            long newest = offset;

            for (int i = 0; i < toProcess; i++) {
                if (!polling) return newest;

                try {
                    String t2 = new Store(app).token();
                    String liveToken = t2 == null ? "" : t2;
                    if (!token.equals(liveToken)) {
                        polling = false;
                        return newest;
                    }
                } catch (Exception ignored) {}

                JSONObject upd = arr.optJSONObject(i);
                if (upd == null) continue;

                long updId = upd.optLong("update_id", 0L);
                if (updId > newest) newest = updId;

                processUpdate(app, upd, token, chatId);
            }

            if (totalUpdates > toProcess) {
                for (int i = toProcess; i < totalUpdates; i++) {
                    JSONObject upd = arr.optJSONObject(i);
                    if (upd == null) continue;
                    long updId = upd.optLong("update_id", 0L);
                    if (updId > newest) newest = updId;
                }
                Telegram.journal(app, "تجاهل " + (totalUpdates - toProcess) + " تحديث قديم");
            }

            return newest;
        } catch (java.net.SocketTimeoutException ste) {
            return offset;
        } catch (java.net.UnknownHostException uhe) {
            long now = System.currentTimeMillis();
            if (now - lastNetworkErrorLog > NETWORK_ERROR_LOG_WINDOW) {
                lastNetworkErrorLog = now;
                try { Telegram.journal(app, "📡 poll: لا إنترنت — retry"); }
                catch (Exception ignored) {}
            }
            return offset;
        } catch (Exception e) {
            return offset;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
	private static void processUpdate(final Context app, final JSONObject upd,
                                      final String token, final String chatId) {
        try {
            final JSONObject cb = upd.optJSONObject("callback_query");
            if (cb != null) {
                new Thread(new Runnable() {
						public void run() {
							try { handleCallback(app, cb, token); }
							catch (Exception e) {
								Telegram.journal(app, "handleCallback: " + e.getMessage());
							}
						}
					}, "cb-handler").start();
                return;
            }

            JSONObject msg = upd.optJSONObject("message");
            if (msg == null) return;

            JSONObject chat = msg.optJSONObject("chat");
            JSONObject from = msg.optJSONObject("from");
            String msgChatId = chat != null ? chat.optString("id", "") : "";
            String msgFromId = from != null ? from.optString("id", "") : "";
            String text = msg.optString("text", "");
            if (text.isEmpty()) return;

            if (text.contains(DeviceRegistry.ANNOUNCE_PREFIX)) {
                try { if (DeviceRegistry.parseAnnounce(app, text.trim())) return; }
                catch (Exception ignored) {}
            }

            boolean configCmd = text.startsWith("توكن") || text.startsWith("دردشة");

            if (!msgChatId.equals(chatId) && !msgFromId.equals(chatId)) {
                if (configCmd) {
                    Telegram.journal(app, "أمر إعداد من دردشة غير مربوطة");
                }
                return;
            }

            if (isDuplicateText(text)) {
                return;
            }

            Telegram.journal(app, "رسالة نصية: " + text);

            final String fText = text;
            new Thread(new Runnable() {
					public void run() {
						try { handleCommand(app, fText); }
						catch (Exception e) {
							Telegram.journal(app, "handleCommand: " + e.getMessage());
						}
					}
				}, "cmd-handler").start();
        } catch (Exception ignored) {}
    }

    private static void handleCallback(final Context app, final JSONObject cb, final String token) {
        try {
            String cbId = cb.optString("id", "");
            String data = cb.optString("data", "");

            try {
                Telegram.journal(app, "CB وارد: data=" + data +
                                 " | cbId=" + (cbId.isEmpty() ? "?" : cbId.substring(0, Math.min(8, cbId.length()))));
            } catch (Exception ignored) {}

            if (cbId != null && !cbId.isEmpty()) {
                answerCallback(token, cbId);
            }

            if (cbId != null && !cbId.isEmpty()) {
                if (processedCallbacks.contains(cbId)) {
                    try { Telegram.journal(app, "CB مكرر - تجاهل"); } catch (Exception ignored) {}
                    return;
                }
                processedCallbacks.add(cbId);

                if (processedCallbacks.size() > 2000) {
                    try {
                        Iterator<String> it = processedCallbacks.iterator();
                        int toRemove = processedCallbacks.size() - 1800;
                        for (int i = 0; i < toRemove && it.hasNext(); i++) {
                            it.next();
                            it.remove();
                        }
                    } catch (Exception ignored) {}
                }
            }

            JSONObject from = cb.optJSONObject("from");
            JSONObject msg = cb.optJSONObject("message");
            JSONObject chat = msg != null ? msg.optJSONObject("chat") : null;
            String chatId = chat != null ? chat.optString("id", "") : "";
            String fromId = from != null ? from.optString("id", "") : "";

            Store st = new Store(app);
            String allowed = st.chat();

            if (allowed == null || (!chatId.equals(allowed) && !fromId.equals(allowed))) {
                try {
                    Telegram.journal(app, "CB من دردشة غير مسموحة: chatId=" +
                                     maskId(chatId) + " fromId=" + maskId(fromId));
                } catch (Exception ignored) {}
                return;
            }

            try {
                Telegram.journal(app, "CB -> dispatch: " + data);
            } catch (Exception ignored) {}

            dispatchCallback(app, data);

        } catch (Exception e) {
            try {
                Telegram.journal(app, "handleCallback: " + e.getMessage());
            } catch (Exception ignored) {}
        }
    }

    private static void dispatchCallback(final Context app, final String data) {
        if (data == null || data.isEmpty()) return;

        long bucket = System.currentTimeMillis() / 3000;
        String dispatchKey = data + "|" + bucket;

        if (dispatchKeys.contains(dispatchKey)) return;
        dispatchKeys.add(dispatchKey);

        if (dispatchKeys.size() > 500) {
            try {
                Iterator<String> it = dispatchKeys.iterator();
                for (int i = 0; i < 200 && it.hasNext(); i++) {
                    it.next();
                    it.remove();
                }
            } catch (Exception ignored) {}
        }

        if (data.startsWith("dev:")) {
            BotActions.handleDevCallback(app, data.substring(4));
            return;
        }

        if (data.startsWith("notif:")) {
            BotActions.handleNotifCallback(app, data.substring(6));
            return;
        }

        if (data.startsWith("cmd:")) {
            BotActions.handleCommandButton(app, data.substring(4));
            return;
        }
    }

    private static boolean isDuplicateText(String text) {
        if (text == null || text.isEmpty()) return true;

        long bucket = System.currentTimeMillis() / 5000;
        String key = text.trim() + "|" + bucket;

        if (recentTexts.contains(key)) return true;
        recentTexts.add(key);

        if (recentTexts.size() > 500) {
            try {
                Iterator<String> it = recentTexts.iterator();
                for (int i = 0; i < 200 && it.hasNext(); i++) {
                    it.next();
                    it.remove();
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private static void handleCommand(final Context app, final String cmd) {
        final String clean = BotActions.stripEmoji(cmd);
        final String raw = cmd == null ? "" : cmd;

        try {
            if (raw.trim().startsWith("new")) {
                if (handleNewDevice(app, raw)) return;
            }

            if (BotActions.handlePending(app, raw)) {
                Telegram.journal(app, "State Machine: عالج النص");
                return;
            }

            String routed = CommandRouter.extractDevicePrefix(clean);
            if (routed != null) {
                if (!routed.equalsIgnoreCase("all") && !routed.equalsIgnoreCase("الكل")
                    && !DeviceIdentity.matches(app, routed)) {
                    return;
                }
                String clean2 = CommandRouter.removeDevicePrefix(clean);
                if (!CommandRouter.isForMe(app, clean2)) return;
                BotActions.runCommand(app, CommandRouter.stripTarget(clean2));
                return;
            }

            if (!CommandRouter.isForMe(app, clean)) return;

            BotActions.runCommand(app, CommandRouter.stripTarget(clean));
        } catch (Exception e) {
            try { Sync.plain(app, "خطأ: " + e.getMessage()); }
            catch (Exception ignored) {}
        }
    }

    private static boolean handleNewDevice(final Context app, final String text) {
        try {
            String trimmed = text.trim();
            if (!trimmed.startsWith("new")) return false;

            long now = System.currentTimeMillis();
            if (now - lastNewDeviceAt < NEW_DEVICE_DEBOUNCE_MS) {
                Telegram.journal(app, "new - debounce");
                return true;
            }
            lastNewDeviceAt = now;

            String[] lines = trimmed.split("\n");
            if (lines.length < 3) {
                Sync.plainForce(app, "الاستخدام:\n<code>new</code>\n<code>hkm_xxx</code>\n<code>123:AAA...</code>");
                return true;
            }

            if (!lines[0].trim().equalsIgnoreCase("new")) return false;

            String targetId = lines[1].trim();
            String token = lines[2].trim();

            if (!targetId.startsWith("hkm_")) {
                Sync.plainForce(app, "المعرف يجب أن يبدأ بـ <code>hkm_</code>");
                return true;
            }

            if (!token.matches("\\d+:[A-Za-z0-9_-]{30,}")) {
                Sync.plainForce(app, "التوكن غير صحيح");
                return true;
            }

            if (targetId.equals(DeviceIdentity.shortId(app)) || targetId.equals(DeviceIdentity.id(app))) {
                applyNewToken(app, token);
                return true;
            }

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String maskTokenSmall(String token) {
        if (token == null) return "-";
        int c = token.indexOf(':');
        if (c < 0) return token;
        String head = token.substring(0, c);
        String tail = token.length() > 4 ? token.substring(token.length() - 4) : token;
        return head + ":xxxxx" + tail;
    }

    public static void applyNewToken(final Context app, final String token) {
        try {
            Telegram.journal(app, "applyNewToken بدأ");

            try { Telegram.purge(app); } catch (Exception ignored) {}

            try { BotCommandsV2.stopAndWait(); } catch (Exception ignored) {}

            try { BotCommandsV2.drainUpdates(app, token); } catch (Exception ignored) {}

            try { Thread.sleep(3000); } catch (Exception ignored) {}

            Store st = new Store(app);
            st.setTarget(token, st.chat(), st.device());

            StringBuilder sb = new StringBuilder();
            sb.append("تم استقبال الإعداد بنجاح\n");
            sb.append("━━━━━━━━━━━━━━━\n\n");
            sb.append(Sync.esc(DeviceIdentity.display(app))).append("\n");
            sb.append("<code>").append(DeviceIdentity.shortId(app)).append("</code>\n");
            sb.append("<code>").append(Sync.esc(maskTokenSmall(token))).append("</code>\n");
            sb.append(Telegram.now()).append("\n\n");
            sb.append("جاري التشغيل بالتوكن الجديد...");

            Sync.plainForce(app, sb.toString());

            BotCommandsV2.start(app);

            Telegram.journal(app, "applyNewToken خلص");
        } catch (Exception e) {
            Telegram.journal(app, "applyNewToken: " + e.getMessage());
        }
    }

    private static String maskId(String id) {
        if (id == null || id.length() < 4) return "***";
        return id.substring(0, 2) + "***" + id.substring(id.length() - 2);
    }

    private static void answerCallback(final String token, final String cbId) {
        if (cbId == null || cbId.isEmpty()) return;
        new Thread(new Runnable() {
				public void run() {
					try {
						String url = "https://api.telegram.org/bot" + token
							+ "/answerCallbackQuery?callback_query_id=" + cbId;
						HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
						c.setRequestMethod("GET");
						c.setConnectTimeout(5000);
						c.setReadTimeout(5000);
						c.getResponseCode();
						c.disconnect();
					} catch (Exception ignored) {}
				}
			}, "answer-cb").start();
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
