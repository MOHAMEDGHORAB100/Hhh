package com.hakim.eila;

import android.content.Context;
import android.provider.Settings;
import android.util.Base64;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * SecureStore — تشفير + ضغط موحّد.
 *
 * ✅ V1.1 — التحسينات:
 *  - 🆕 حماية من ملفات null
 *  - 🆕 ترحيل تلقائي محسّن
 *  - كل الوظائف السابقة كما هي
 */
public class SecureStore {

    private static final byte[] MAGIC = {'H', 'S', 'E', 'C'};
    private static final byte VERSION = 1;
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final String SALT = "hakim_eila_secure_v1_2026";
    private static final int KEY_LEN = 32;

    private static volatile byte[] cachedKey = null;

    private static byte[] key(Context c) {
        if (cachedKey != null) return cachedKey;
        synchronized (SecureStore.class) {
            if (cachedKey != null) return cachedKey;
            try {
                String androidId = Settings.Secure.getString(
                    c.getContentResolver(), Settings.Secure.ANDROID_ID);
                if (androidId == null) androidId = "default_hakim_device";
                String seed = SALT + "|" + androidId;
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] full = md.digest(seed.getBytes(StandardCharsets.UTF_8));
                byte[] key = new byte[KEY_LEN];
                System.arraycopy(full, 0, key, 0, KEY_LEN);
                cachedKey = key;
                return key;
            } catch (Exception e) {
                byte[] fb = new byte[KEY_LEN];
                for (int i = 0; i < KEY_LEN; i++) fb[i] = (byte) (0xA5 + i);
                cachedKey = fb;
                return fb;
            }
        }
    }

    private static SecretKey secretKey(Context c) {
        return new SecretKeySpec(key(c), "AES");
    }

    public static String encrypt(Context c, String plain) {
        if (plain == null) return null;
        try {
            byte[] iv = new byte[IV_LEN];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec spec = new GCMParameterSpec(TAG_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(c), spec);
            byte[] enc = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

            byte[] out = new byte[MAGIC.length + 1 + IV_LEN + enc.length];
            int p = 0;
            System.arraycopy(MAGIC, 0, out, p, MAGIC.length); p += MAGIC.length;
            out[p++] = VERSION;
            System.arraycopy(iv, 0, out, p, IV_LEN); p += IV_LEN;
            System.arraycopy(enc, 0, out, p, enc.length);

            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    public static String decrypt(Context c, String cipherB64) {
        if (cipherB64 == null) return null;
        try {
            byte[] data = Base64.decode(cipherB64, Base64.NO_WRAP);
            if (data.length < MAGIC.length + 1 + IV_LEN) return null;

            for (int i = 0; i < MAGIC.length; i++) {
                if (data[i] != MAGIC[i]) return null;
            }
            int p = MAGIC.length;
            byte ver = data[p++];
            if (ver != VERSION) return null;

            byte[] iv = new byte[IV_LEN];
            System.arraycopy(data, p, iv, 0, IV_LEN); p += IV_LEN;

            byte[] enc = new byte[data.length - p];
            System.arraycopy(data, p, enc, 0, enc.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec spec = new GCMParameterSpec(TAG_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(c), spec);
            byte[] plain = cipher.doFinal(enc);

            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static void writeLines(Context c, File f, List<String> lines) {
        if (f == null) return;
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();

        File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
        FileOutputStream raw = null;
        CipherOutputStream cos = null;
        GZIPOutputStream gz = null;
        try {
            raw = new FileOutputStream(tmp, false);

            byte[] iv = new byte[IV_LEN];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec spec = new GCMParameterSpec(TAG_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(c), spec);

            raw.write(MAGIC);
            raw.write(VERSION);
            raw.write(iv);

            cos = new CipherOutputStream(raw, cipher);
            gz = new GZIPOutputStream(cos);

            StringBuilder sb = new StringBuilder();
            if (lines != null) {
                for (String ln : lines) {
                    if (ln == null) continue;
                    sb.append(ln).append('\n');
                }
            }
            gz.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            gz.finish();
            gz.flush();
            gz.close();
            gz = null;
            cos.close();
            cos = null;
            raw.close();
            raw = null;

            if (f.exists()) f.delete();
            if (!tmp.renameTo(f)) {
                FileInputStream in = new FileInputStream(tmp);
                FileOutputStream out = new FileOutputStream(f);
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
                out.close();
                in.close();
                tmp.delete();
            }
        } catch (Exception e) {
            try { if (gz != null) gz.close(); } catch (Exception ignored) {}
            try { if (cos != null) cos.close(); } catch (Exception ignored) {}
            try { if (raw != null) raw.close(); } catch (Exception ignored) {}
            try { tmp.delete(); } catch (Exception ignored) {}
        }
    }

    public static List<String> readLines(Context c, File f) {
        List<String> out = new ArrayList<String>();
        if (f == null || !f.exists()) return out;

        FileInputStream raw = null;
        CipherInputStream cis = null;
        GZIPInputStream gz = null;
        BufferedReader br = null;
        try {
            raw = new FileInputStream(f);

            byte[] magic = new byte[MAGIC.length];
            int r = raw.read(magic);
            if (r != MAGIC.length) return out;
            for (int i = 0; i < MAGIC.length; i++) {
                if (magic[i] != MAGIC[i]) return null;
            }

            int ver = raw.read();
            if (ver != VERSION) return null;

            byte[] iv = new byte[IV_LEN];
            int ivRead = raw.read(iv);
            if (ivRead != IV_LEN) return out;

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec spec = new GCMParameterSpec(TAG_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(c), spec);

            cis = new CipherInputStream(raw, cipher);
            gz = new GZIPInputStream(cis);
            br = new BufferedReader(new InputStreamReader(gz, StandardCharsets.UTF_8));

            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) out.add(line);
            }
            return out;
        } catch (Exception e) {
            return null;
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignored) {}
            try { if (gz != null) gz.close(); } catch (Exception ignored) {}
            try { if (cis != null) cis.close(); } catch (Exception ignored) {}
            try { if (raw != null) raw.close(); } catch (Exception ignored) {}
        }
    }

    public static void writeText(Context c, File f, String text) {
        List<String> lines = new ArrayList<String>();
        if (text != null) {
            lines.add(text.replace("\n", "\\n"));
        }
        writeLines(c, f, lines);
    }

    public static String readText(Context c, File f) {
        List<String> lines = readLines(c, f);
        if (lines == null || lines.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (String s : lines) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(s);
        }
        return sb.toString().replace("\\n", "\n");
    }

    public static boolean isEncrypted(File f) {
        if (f == null || !f.exists()) return false;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] magic = new byte[MAGIC.length];
            if (in.read(magic) != MAGIC.length) return false;
            for (int i = 0; i < MAGIC.length; i++) {
                if (magic[i] != MAGIC[i]) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    public static void resetKey() {
        cachedKey = null;
    }
}
