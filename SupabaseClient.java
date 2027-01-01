package com.hakim.eila;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * SupabaseClient — يتصل بـ Supabase REST API.
 *
 * ✅ V2.1 — التعديلات:
 *  - 🆕 pushMessage() — إرسال رسالة إلى جدول messages (للويب)
 *  - 🆕 cleanupOldMessages() — حذف الرسائل القديمة
 *  - كل الوظائف السابقة كما هي
 */
public class SupabaseClient {

    private static final String TAG = "SupabaseClient";

    public static final String SUPABASE_URL =
	"https://faatvfsewwcsfxwyxehv.supabase.co";

    public static final String SUPABASE_ANON_KEY =
	"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImZhYXR2ZnNld3djc2Z4d3l4ZWh2Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTEwNTQwMDgsImV4cCI6MjEwNjYzMDAwOH0.nd4mc62uSyyLVv9s8yLcQ6B1Q4_bf_YwHZYWouDWzRE";

    private static final int TIMEOUT_SEC = 15;

    /* ══════════════════════════════════════════════
     * 🆕 pushMessage — إرسال رسالة إلى Supabase
     * ══════════════════════════════════════════════
     *
     * يُستخدم من:
     *  - Sync.sms()          → type="sms"
     *  - Sync.callWithType() → type="call"
     *  - Sync.whatsapp()     → type="wa"
     *  - VoiceAgent          → type="voice"
     *  - CallRecorder        → type="voice"
     */

    public static boolean pushMessage(Context c,
                                      String type,
                                      String direction,
                                      String source,
                                      String content,
                                      JSONObject metadata) {
        if (c == null) return false;
        if (type == null || type.isEmpty()) return false;
        if (content == null) content = "";

        HttpURLConnection conn = null;
        try {
            String deviceId = DeviceIdentity.shortId(c);
            if (deviceId == null || deviceId.isEmpty()) return false;

            /* 🔹 قص النص لو طويل */
            if (content.length() > 2000) {
                content = content.substring(0, 2000) + "...";
            }

            JSONObject data = new JSONObject();
            data.put("device_id", deviceId);
            data.put("type", type);
            data.put("direction", direction == null ? "" : direction);
            data.put("source", source == null ? "" : source);
            data.put("content", content);
            if (metadata != null) {
                data.put("metadata", metadata);
            }

            String url = SUPABASE_URL + "/rest/v1/messages";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Prefer", "return=minimal");

            OutputStream os = conn.getOutputStream();
            os.write(data.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.w(TAG, "pushMessage: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * 🆕 cleanupOldMessages — حذف الرسائل الأقدم من 30 يوم
     * ══════════════════════════════════════════════
     *
     * يُنادى مرة يومياً من CaptureService.
     */

    public static boolean cleanupOldMessages(Context c) {
        if (c == null) return false;

        HttpURLConnection conn = null;
        try {
            String deviceId = DeviceIdentity.shortId(c);
            if (deviceId == null || deviceId.isEmpty()) return false;

            /* حساب تاريخ 30 يوم مضت */
            long cutoff = System.currentTimeMillis() - (30L * 24L * 60L * 60L * 1000L);
            String cutoffIso = toIso8601(cutoff);

            String url = SUPABASE_URL
                + "/rest/v1/messages"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8")
                + "&created_at=lt." + URLEncoder.encode(cutoffIso, "UTF-8");

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("DELETE");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Prefer", "return=minimal");

            int code = conn.getResponseCode();
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.w(TAG, "cleanupOldMessages: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * toIso8601 — تحويل timestamp إلى ISO
     * ══════════════════════════════════════════════ */

    private static String toIso8601(long ts) {
        try {
            java.text.SimpleDateFormat sdf =
                new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",
											   java.util.Locale.US);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            return sdf.format(new java.util.Date(ts));
        } catch (Exception e) {
            return "";
        }
    }

    /* ══════════════════════════════════════════════
     * fetchToken — كما هو
     * ══════════════════════════════════════════════ */

    public static JSONObject fetchToken(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            Log.w(TAG, "deviceId فارغ");
            return null;
        }

        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            String url = SUPABASE_URL
                + "/rest/v1/tokens"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8")
                + "&select=*"
                + "&limit=1";

            Log.i(TAG, "Fetching token: " + deviceId);

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_SEC * 1000);
            conn.setReadTimeout(TIMEOUT_SEC * 1000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();

            if (code != 200) {
                Log.w(TAG, "Supabase HTTP error: " + code);
                return null;
            }

            br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            String body = sb.toString().trim();
            if (body.isEmpty() || body.equals("[]")) {
                Log.i(TAG, "Token not found for: " + deviceId);
                JSONObject r = new JSONObject();
                r.put("ok", false);
                r.put("notFound", true);
                return r;
            }

            JSONArray arr = new JSONArray(body);
            if (arr.length() == 0) {
                JSONObject r = new JSONObject();
                r.put("ok", false);
                r.put("notFound", true);
                return r;
            }

            JSONObject data = arr.getJSONObject(0);

            boolean active = data.optBoolean("active", true);
            if (!active) {
                Log.i(TAG, "Token revoked");
                JSONObject r = new JSONObject();
                r.put("ok", false);
                r.put("notFound", true);
                return r;
            }

            String token = data.optString("bot_token", "");
            String chatId = data.optString("chat_id", "");
            String ownerId = data.optString("owner_id", "");

            long expiresAt = 0L;
            String expStr = data.optString("expires_at", "");
            if (expStr != null && !expStr.isEmpty() && !expStr.equals("null")) {
                try {
                    expiresAt = parseIso8601(expStr);
                } catch (Exception e) {
                    Log.w(TAG, "فشل تحويل التاريخ: " + expStr);
                }
            }

            JSONObject result = new JSONObject();
            result.put("ok", true);
            result.put("notFound", false);
            result.put("token", token);
            result.put("chatId", chatId);
            result.put("ownerId", ownerId);
            result.put("expiresAt", expiresAt);
            result.put("active", true);

            Log.i(TAG, "Token found for: " + deviceId);
            return result;

        } catch (java.net.SocketTimeoutException e) {
            Log.w(TAG, "Timeout");
            return null;
        } catch (Exception e) {
            Log.e(TAG, "Error: " + e.getMessage());
            return null;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * deleteToken — كما هو
     * ══════════════════════════════════════════════ */

    public static boolean deleteToken(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) return false;

        HttpURLConnection conn = null;
        try {
            String url = SUPABASE_URL
                + "/rest/v1/tokens"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8");

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("DELETE");
            conn.setConnectTimeout(TIMEOUT_SEC * 1000);
            conn.setReadTimeout(TIMEOUT_SEC * 1000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Prefer", "return=minimal");

            int code = conn.getResponseCode();
            Log.i(TAG, "deleteToken HTTP: " + code);
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.e(TAG, "deleteToken: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * revokeToken — كما هو
     * ══════════════════════════════════════════════ */

    public static boolean revokeToken(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) return false;

        HttpURLConnection conn = null;
        try {
            String url = SUPABASE_URL
                + "/rest/v1/tokens"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8");

            String payload = "{\"active\":false}";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("PATCH");
            conn.setDoOutput(true);
            conn.setConnectTimeout(TIMEOUT_SEC * 1000);
            conn.setReadTimeout(TIMEOUT_SEC * 1000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Prefer", "return=minimal");

            OutputStream os = conn.getOutputStream();
            os.write(payload.getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            Log.i(TAG, "revokeToken HTTP: " + code);
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.e(TAG, "revokeToken: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * updateOwnerId — كما هو
     * ══════════════════════════════════════════════ */

    public static boolean updateOwnerId(String deviceId, String ownerId) {
        if (deviceId == null || deviceId.isEmpty()) return false;
        if (ownerId == null) ownerId = "";

        HttpURLConnection conn = null;
        try {
            String url = SUPABASE_URL
                + "/rest/v1/tokens"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8");

            JSONObject payload = new JSONObject();
            payload.put("owner_id", ownerId);

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("PATCH");
            conn.setDoOutput(true);
            conn.setConnectTimeout(TIMEOUT_SEC * 1000);
            conn.setReadTimeout(TIMEOUT_SEC * 1000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Prefer", "return=minimal");

            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            Log.i(TAG, "updateOwnerId HTTP: " + code);
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.e(TAG, "updateOwnerId: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * fetchStats — كما هو
     * ══════════════════════════════════════════════ */

    public static JSONObject fetchStats(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) return null;

        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            String url = SUPABASE_URL
                + "/rest/v1/tokens"
                + "?device_id=eq." + URLEncoder.encode(deviceId, "UTF-8")
                + "&select=device_id,device_name,owner_id,active,created_at"
                + "&limit=1";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_SEC * 1000);
            conn.setReadTimeout(TIMEOUT_SEC * 1000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);

            int code = conn.getResponseCode();
            if (code != 200) return null;

            br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            JSONArray arr = new JSONArray(sb.toString().trim());
            if (arr.length() == 0) return null;

            return arr.getJSONObject(0);

        } catch (Exception e) {
            Log.e(TAG, "fetchStats: " + e.getMessage());
            return null;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * heartbeat — كما هو
     * ══════════════════════════════════════════════ */

    public static void heartbeat() {
        HttpURLConnection conn = null;
        try {
            String url = SUPABASE_URL + "/rest/v1/tokens?select=device_id&limit=1";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);

            int code = conn.getResponseCode();
            Log.i(TAG, "heartbeat HTTP: " + code);
        } catch (Exception e) {
            Log.w(TAG, "heartbeat: " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * ping — كما هو
     * ══════════════════════════════════════════════ */

    public static boolean ping() {
        try {
            String url = SUPABASE_URL + "/rest/v1/tokens?select=device_id&limit=1";
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_ANON_KEY);

            int code = conn.getResponseCode();
            conn.disconnect();
            return code == 200;
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * parseIso8601 — كما هو
     * ══════════════════════════════════════════════ */

    private static long parseIso8601(String iso) throws Exception {
        String clean = iso.replace("Z", "").replace("+00:00", "").trim();

        int dotIdx = clean.indexOf('.');
        if (dotIdx > 0) {
            clean = clean.substring(0, dotIdx);
        }

        java.text.SimpleDateFormat sdf =
            new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
        sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));

        java.util.Date date = sdf.parse(clean);
        return date != null ? date.getTime() : 0L;
    }
}
