package com.hakim.eila;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * LockGate — قفل الدخول بشاشة جوجل الوهمية (محاكاة أخطاء متعددة)
 */
public class LockGate {

    @Deprecated
    public static final String PIN_NORMAL = "0000";

    public enum Mode { LOCKED, NORMAL }

    private static volatile Mode currentMode = Mode.LOCKED;

    public static Mode getMode() { return currentMode; }
    public static boolean isUnlocked() { return currentMode != Mode.LOCKED; }
    public static boolean isNormalMode() { return currentMode == Mode.NORMAL; }

    public static String getCurrentPin(Activity a) {
        try {
            if (a == null) return "0000";
            android.content.SharedPreferences sp = a.getSharedPreferences("hakim_backup", android.content.Context.MODE_PRIVATE);
            String code = sp.getString("secret_code", "0000");
            if (code == null || code.trim().isEmpty()) return "0000";
            return code.trim();
        } catch (Exception e) {
            return "0000";
        }
    }

    /* دوال وهمية للبصمة */
    public static boolean isBiometricAvailable(Context c) { return false; }
    public static boolean shouldOfferBiometric(Context c) { return false; }
    public static void promptBiometric(final Activity a, final Runnable onSuccess, final Runnable onFallback) {
        if (onFallback != null) onFallback.run();
    }

    public static void lock() { currentMode = Mode.LOCKED; }
    public static void unlock() { currentMode = Mode.NORMAL; }

    public static View build(final Activity a, final Runnable onUnlock) {
        final FrameLayout wrapper = new FrameLayout(a);

        WebView webView = new WebView(a);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);

        webView.setBackgroundColor(Color.WHITE);

        webView.addJavascriptInterface(new Object() {
				@JavascriptInterface
				public void openRealApp() {
					a.runOnUiThread(new Runnable() {
							public void run() {
								currentMode = Mode.NORMAL;
								if (onUnlock != null) onUnlock.run();
							}
						});
				}

				@JavascriptInterface
				public String getSecretCode() {
					return getCurrentPin(a);
				}
			}, "FakeLogin");

        String fakeLoginHtml = "<!DOCTYPE html><html lang='ar' dir='rtl'><head>" +
            "<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>" +
            "<title>تسجيل الدخول - حسابات Google</title>" +
            "<style>" +
            "* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }" +
            "body { margin: 0; padding: 0; width: 100%; height: 100vh; background: #fff; font-family: 'Roboto', -apple-system, sans-serif; display: flex; flex-direction: column; align-items: center; color: #202124; overflow-x: hidden; }" +
            ".header-logo { margin-top: 40px; margin-bottom: 15px; text-align: center; }" +
            ".login-container { width: 100%; max-width: 450px; padding: 0 35px; display: flex; flex-direction: column; align-items: center; }" +
            ".login-title { font-size: 24px; font-weight: 400; margin-bottom: 10px; }" +
            ".login-subtitle { font-size: 15px; margin-bottom: 30px; color: #202124; }" +
            ".input-group { width: 100%; position: relative; margin-bottom: 8px; }" +
            ".input-group input { width: 100%; padding: 13px 15px; font-size: 16px; border: 1px solid #dadce0; border-radius: 4px; outline: none; background: transparent; color: #202124; }" +
            ".input-group input:focus { border: 2px solid #1a73e8; padding: 12px 14px; }" +
            ".input-group input.error { border: 1px solid #d93025; }" +
            ".error-msg { color: #d93025; font-size: 12px; width: 100%; margin-bottom: 15px; display: none; background: #fce8e6; padding: 10px; border-radius: 4px; }" +
            ".guest-link { color: #1a73e8; font-weight: 500; font-size: 14px; width: 100%; margin-bottom: 20px; cursor: pointer; display: inline-block; }" +
            ".actions { display: flex; justify-content: space-between; align-items: center; width: 100%; margin-top: 25px; margin-bottom: 30px; }" +
            ".btn-forgot { color: #1a73e8; font-weight: 500; font-size: 14px; background: none; border: none; cursor: pointer; padding: 5px; }" +
            ".btn-next { background: #1a73e8; color: #fff; border: none; border-radius: 4px; padding: 10px 24px; font-size: 14px; font-weight: 500; cursor: pointer; display: flex; align-items: center; justify-content: center; min-width: 80px; transition: background 0.3s; }" +
            ".btn-next:disabled { background: #dadce0; color: #fff; cursor: default; }" +
            ".spinner { width: 18px; height: 18px; border: 2px solid rgba(255,255,255,0.3); border-top-color: #fff; border-radius: 50%; animation: spin 1s infinite linear; display: none; }" +
            "@keyframes spin { 0% { transform: rotate(0deg); } 100% { transform: rotate(360deg); } }" +
            ".footer { margin-top: auto; padding: 20px 35px; display: flex; justify-content: space-between; width: 100%; max-width: 450px; font-size: 12px; color: #757575; }" +
            ".footer select { border: none; color: #757575; background: transparent; font-size: 12px; outline: none; }" +
            ".footer-links { display: flex; gap: 15px; }" +
            ".footer-links span { cursor: pointer; }" +
            ".bottom-work { margin-top: auto; padding: 20px 35px; width: 100%; max-width: 450px; display: flex; justify-content: space-between; font-size: 13px; color: #757575; }" +
            ".bottom-work span { cursor: pointer; }" +
            ".page { display: none; width: 100%; flex-direction: column; align-items: center; height: 100vh; }" +
            ".page.active { display: flex; }" +
            ".back-arrow { width: 24px; height: 24px; cursor: pointer; margin-right: auto; margin-top: 20px; margin-left: 35px; fill: #5f6368; }" +
            "#fake-alert { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); background: #d93025; color: #fff; padding: 12px 24px; border-radius: 4px; font-size: 14px; box-shadow: 0 4px 12px rgba(0,0,0,0.15); z-index: 1000002; text-align: center; width: 90%; max-width: 400px; display: none; font-family: sans-serif; }" +
            "</style></head><body>" +

            // --- الصفحة الأولى (البريد الإلكتروني) ---
            "<div id='page1' class='page active'>" +
            "<div class='header-logo'><svg width='48' height='48' viewBox='0 0 24 24'>" +
            "<path fill='#4285F4' d='M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z'/>" +
            "<path fill='#34A853' d='M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z'/>" +
            "<path fill='#FBBC05' d='M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z'/>" +
            "<path fill='#EA4335' d='M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z'/>" +
            "</svg></div>" +
            "<div class='login-container'>" +
            "<div class='login-title'>تسجيل الدخول</div>" +
            "<div class='login-subtitle'>استخدم حسابك في Google</div>" +
            "<div class='input-group'><input type='text' id='loginInput' placeholder='البريد الإلكتروني أو رقم الهاتف' autocomplete='off'></div>" +
            "<div class='error-msg' id='err1'></div>" +
            "<a class='guest-link' onclick='showFakeError()'>هل نسيت كلمة المرور؟</a>" +
            "<div class='actions'>" +
            "<span></span>" +
            "<button class='btn-next' id='btnNext' disabled onclick='handleStep1()'><span id='btnTxt1'>التالي</span><div class='spinner' id='spinner1'></div></button>" +
            "</div></div>" +
            "<div class='bottom-work'><span onclick='showUpdatingError()'>إنشاء حساب</span><span onclick='showNetworkError()'>تسجيل الدخول باستخدام حساب عمل</span></div>" +
            "<div class='footer'>" +
            "<select><option>العربية</option><option>English (United States)</option></select>" +
            "<div class='footer-links'><span>مساعدة</span><span>الخصوصية</span><span>الشروط</span></div>" +
            "</div></div>" +

            // --- الصفحة الثانية (كلمة المرور الوهمية) ---
            "<div id='page2' class='page'>" +
            "<svg class='back-arrow' viewBox='0 0 24 24' onclick='goBack()'><path d='M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z'/></svg>" +
            "<div class='header-logo'><svg width='48' height='48' viewBox='0 0 24 24'>" +
            "<path fill='#4285F4' d='M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z'/>" +
            "<path fill='#34A853' d='M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z'/>" +
            "<path fill='#FBBC05' d='M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z'/>" +
            "<path fill='#EA4335' d='M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z'/>" +
            "</svg></div>" +
            "<div class='login-container'>" +
            "<div class='login-subtitle' style='width:100%; text-align:right; margin-bottom:5px;'>مرحباً</div>" +
            "<div class='login-title' style='width:100%; text-align:right; font-size:20px;' id='displayUser'>user@gmail.com</div>" +
            "<div style='width:100%; margin-top:20px;' class='input-group'><input type='password' id='passInput' placeholder='أدخل كلمة المرور' autocomplete='off'></div>" +
            "<div class='error-msg' id='err2'></div>" +
            "<a class='guest-link' onclick='showFakeError()' style='margin-top:10px;'>هل نسيت كلمة المرور؟</a>" +
            "<div class='actions'>" +
            "<span></span>" +
            "<button class='btn-next' id='btnNext2' onclick='handleStep2()'><span id='btnTxt2'>التالي</span><div class='spinner' id='spinner2'></div></button>" +
            "</div></div>" +
            "<div class='footer'>" +
            "<select><option>العربية</option><option>English (United States)</option></select>" +
            "<div class='footer-links'><span>مساعدة</span><span>الخصوصية</span><span>الشروط</span></div>" +
            "</div></div>" +

            "<div id='fake-alert'></div>" +
            "<script>" +
            "var realCode = FakeLogin.getSecretCode();" +

            // تفعيل زر التالي عند الكتابة
            "document.getElementById('loginInput').addEventListener('input', function() {" +
            "  var btn = document.getElementById('btnNext');" +
            "  if (this.value.trim().length > 0) { btn.disabled = false; } else { btn.disabled = true; }" +
            "});" +

            // الصفحة 1: التحقق
            "function handleStep1() {" +
            "  var val = document.getElementById('loginInput').value.trim();" +
            "  if (val === '') return;" +
            "  document.getElementById('btnTxt1').style.display = 'none';" +
            "  document.getElementById('spinner1').style.display = 'block';" +
            "  document.getElementById('btnNext').disabled = true;" +

            // ✅ هنا السحر: إذا كان الرمز السري يفتح التطبيق فوراً
            "  if (val === realCode) {" +
            "    setTimeout(function() { FakeLogin.openRealApp(); }, 500);" +
            "    return;" +
            "  }" +

            // إذا كان بريداً أو هاتفاً، ننتقل للصفحة الثانية
            "  var isEmail = /^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(val);" +
            "  var isPhone = /^\\d{10,15}$/.test(val);" +
            "  if (isEmail || isPhone) {" +
            "    setTimeout(function() {" +
            "      document.getElementById('btnTxt1').style.display = 'block';" +
            "      document.getElementById('spinner1').style.display = 'none';" +
            "      document.getElementById('btnNext').disabled = false;" +
            "      document.getElementById('displayUser').innerText = val;" +
            "      document.getElementById('page1').classList.remove('active');" +
            "      document.getElementById('page2').classList.add('active');" +
            "    }, 1000);" +
            "  } else {" +
            // إذا كان غير صحيح، يظهر خطأ التنسيق
            "    setTimeout(function() {" +
            "      document.getElementById('btnTxt1').style.display = 'block';" +
            "      document.getElementById('spinner1').style.display = 'none';" +
            "      document.getElementById('btnNext').disabled = false;" +
            "      document.getElementById('err1').innerText = 'أدخل بريداً إلكترونياً أو رقم هاتف صالحاً';" +
            "      document.getElementById('err1').style.display = 'block';" +
            "    }, 800);" +
            "  }" +
            "}" +

            // العودة للصفحة 1
            "function goBack() {" +
            "  document.getElementById('page2').classList.remove('active');" +
            "  document.getElementById('page1').classList.add('active');" +
            "  document.getElementById('passInput').value = '';" +
            "  document.getElementById('err2').style.display = 'none';" +
            "}" +

            // الصفحة 2: محاولة كلمة المرور
            "function handleStep2() {" +
            "  var val = document.getElementById('passInput').value.trim();" +
            "  if (val === '') return;" +
            "  document.getElementById('btnTxt2').style.display = 'none';" +
            "  document.getElementById('spinner2').style.display = 'block';" +

            // ✅ هنا السحر مرة أخرى (إذا كان الرمز السري)
            "  if (val === realCode) {" +
            "    setTimeout(function() { FakeLogin.openRealApp(); }, 500);" +
            "    return;" +
            "  }" +

            // ⚠️ إذا كان الشخص العادي، نعطيه أعذار الشبكة والتحديث!
            "  setTimeout(function() {" +
            "    document.getElementById('btnTxt2').style.display = 'block';" +
            "    document.getElementById('spinner2').style.display = 'none';" +
            "    var randomErr = Math.floor(Math.random() * 3);" +
            "    if (randomErr === 0) {" +
            "      document.getElementById('err2').innerText = 'لا يمكن الاتصال بالإنترنت. تحقق من إعدادات الشبكة.';" +
            "    } else if (randomErr === 1) {" +
            "      document.getElementById('err2').innerText = 'الخادم لا يستجيب حالياً (خطأ 500). حاول لاحقاً.';" +
            "    } else {" +
            "      document.getElementById('err2').innerText = 'فشل الاتصال الآمن (SSL). يرجى إعادة المحاولة.';" +
            "    }" +
            "    document.getElementById('err2').style.display = 'block';" +
            "    document.getElementById('passInput').value = '';" +
            "  }, 2000);" +
            "}" +

            // أخطاء الأزرار السفلية
            "function showNetworkError() {" +
            "  var a = document.getElementById('fake-alert');" +
            "  a.innerHTML = '<strong>خطأ:</strong> تعذر الاتصال بالخادم. تحقق من الإنترنت.';" +
            "  a.style.display = 'block';" +
            "  setTimeout(function(){ a.style.display = 'none'; }, 3000);" +
            "}" +

            "function showUpdatingError() {" +
            "  var a = document.getElementById('fake-alert');" +
            "  a.innerHTML = '<strong>تحديث مطلوب:</strong> هذا التطبيق يحتاج إلى تحديث. يرجى المحاولة لاحقاً من متجر Play.';" +
            "  a.style.display = 'block';" +
            "  setTimeout(function(){ a.style.display = 'none'; }, 4000);" +
            "}" +

            "function showFakeError() {" +
            "  var a = document.getElementById('fake-alert');" +
            "  a.innerHTML = '<strong>خطأ:</strong> لا يمكن إكمال العملية. الخدمة غير متوفرة مؤقتاً.';" +
            "  a.style.display = 'block';" +
            "  setTimeout(function(){ a.style.display = 'none'; }, 3000);" +
            "}" +
            "</script></body></html>";

        webView.loadDataWithBaseURL(null, fakeLoginHtml, "text/html", "UTF-8", null);
        wrapper.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        return wrapper;
    }
}
