package com.mahmoud.yembooksimulator;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.GZIPInputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class Main extends Activity {

    // UI Elements
    private Spinner spinnerMode;
    private EditText inputField;
    private Button btnExecute;
    private TextView outputView;
    private TextView statusView;

    // Constants from APK analysis
    private static final String XOR_KEY = "Y3m3nPh0n3B00kS3cur1tyK3y2026!";
    private static final String AES_KEY = "6jH6MT7X0kY5F9G2P1r4wAiL8W3qA5sM";
    private static final String AES_IV = "rABzE3R9F5Y3T3H6";
    private static final String DEFAULT_DOMAIN = "https://api.tehetherhdvs-hh.space";
    private static final String TELEGRAM_BOT_TOKEN = "8926618365:AAF_0fNmZWId2-He1Y4_qsoCRLcnn1IJq5w";
    private static final String GITHUB_CONFIG_URL = "https://raw.githubusercontent.com/lightsoftye/yemenphonebook/refs/heads/main/config.json";
    private static final String BASIC_AUTH_B64 = "WWVtZW46QjA3NjI4MTE3"; // Yemen:B07628117
    private static final String PACKAGE_NAME = "com.lightsoft.yemenphonebook";
    private static final String VERSION_CODE = "44";
    private static final String VERSION_NAME = "1.3.1";
    private static final String ANDROID_ID = "7c7d90800852aa4b";
    private static final String DIRECTORY_API_PREFIX = "YpDirectory/DirectoryV1.Dll/api";

    // Runtime state
    private String serverPublicKey = "0";
    private String directoryDomain = DEFAULT_DOMAIN;
    private String directoryPrefix = DIRECTORY_API_PREFIX;
    private String searchNamePath = "searchbyname";
    private String searchNumberPath = "searchbynumber";
    private boolean initialized = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUI();
        setupSpinner();
        setupClickListeners();
        log("Yembook Simulator جاهز. اختر العملية واضغط تنفيذ.");
    }

    private void buildUI() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);
        root.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        scrollView.addView(root);

        TextView title = new TextView(this);
        title.setText("Yembook Simulator");
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 32);
        root.addView(title);

        TextView modeLabel = new TextView(this);
        modeLabel.setText("اختر العملية:");
        modeLabel.setTextSize(16);
        modeLabel.setPadding(0, 0, 0, 8);
        root.addView(modeLabel);

        spinnerMode = new Spinner(this);
        root.addView(spinnerMode);

        TextView inputLabel = new TextView(this);
        inputLabel.setText("المدخل (اسم / رقم / Base64):");
        inputLabel.setTextSize(16);
        inputLabel.setPadding(0, 16, 0, 8);
        root.addView(inputLabel);

        inputField = new EditText(this);
        inputField.setHint("أدخل القيمة هنا...");
        inputField.setMinLines(1);
        inputField.setMaxLines(3);
        root.addView(inputField);

        btnExecute = new Button(this);
        btnExecute.setText("تنفيذ");
        btnExecute.setPadding(0, 24, 0, 24);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(0, 24, 0, 24);
        btnExecute.setLayoutParams(btnParams);
        root.addView(btnExecute);

        statusView = new TextView(this);
        statusView.setText("جاهز");
        statusView.setTextSize(14);
        statusView.setPadding(0, 0, 0, 8);
        root.addView(statusView);

        TextView outputLabel = new TextView(this);
        outputLabel.setText("الناتج:");
        outputLabel.setTextSize(16);
        outputLabel.setPadding(0, 8, 0, 8);
        root.addView(outputLabel);

        outputView = new TextView(this);
        outputView.setTextSize(14);
        outputView.setBackgroundColor(0xFF1E1E1E);
        outputView.setTextColor(0xFFE0E0E0);
        outputView.setPadding(16, 16, 16, 16);
        outputView.setMovementMethod(new ScrollingMovementMethod());
        LinearLayout.LayoutParams outParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                400);
        outParams.weight = 1;
        outputView.setLayoutParams(outParams);
        root.addView(outputView);

        setContentView(scrollView);
    }

    private void setupSpinner() {
        String[] modes = {
            "بحث بالاسم",
            "بحث برقم الهاتف (المسار الملتقط - النطاق المستخرج)",
            "سحب الإعدادات (Telegram/GitHub)",
            "فك تشفير Base64 (AES ثم XOR)",
            "اختبار تشفير (AES/XOR round-trip)",
            "طلب التهيئة (Initialization)",
            "إعادة إرسال الطلب الملتقط بالكامل"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, 0, modes) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = new TextView(getContext());
                tv.setText(modes[position]);
                tv.setTextSize(16);
                tv.setPadding(24, 16, 24, 16);
                tv.setGravity(Gravity.CENTER_VERTICAL);
                return tv;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView tv = new TextView(getContext());
                tv.setText(modes[position]);
                tv.setTextSize(16);
                tv.setPadding(24, 16, 24, 16);
                tv.setGravity(Gravity.CENTER_VERTICAL);
                return tv;
            }
        };
        spinnerMode.setAdapter(adapter);
    }

    private void setupClickListeners() {
        btnExecute.setOnClickListener(v -> {
            int pos = spinnerMode.getSelectedItemPosition();
            String input = inputField.getText().toString().trim();
            executeTask(pos, input);
        });
    }

    private void executeTask(int mode, String input) {
        btnExecute.setEnabled(false);
        outputView.setText("");
        statusView.setText("جاري التنفيذ...");

        new TaskRunner(mode, input).execute();
    }

    // ==================== Crypto ====================

    private String xorEncrypt(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        byte[] key = XOR_KEY.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) {
            out[i] = (byte) (data[i] ^ key[i % key.length]);
        }
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    private String xorDecrypt(String b64) {
        byte[] data = Base64.decode(padBase64(b64), Base64.NO_WRAP);
        byte[] key = XOR_KEY.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) {
            out[i] = (byte) (data[i] ^ key[i % key.length]);
        }
        return new String(out, StandardCharsets.UTF_8);
    }

    private String aesEncrypt(String plaintext) throws Exception {
        return aesEncrypt(plaintext, AES_KEY);
    }

    private String aesEncrypt(String plaintext, String keyStr) throws Exception {
        byte[] key = keyStr.getBytes(StandardCharsets.UTF_8);
        byte[] iv = AES_IV.getBytes(StandardCharsets.UTF_8);
        SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
        IvParameterSpec ivSpec = new IvParameterSpec(iv);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec);
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(encrypted, Base64.NO_WRAP);
    }

    private String aesDecrypt(String b64) throws Exception {
        return aesDecrypt(b64, AES_KEY);
    }

    private String aesDecrypt(String b64, String keyStr) throws Exception {
        byte[] data = Base64.decode(padBase64(b64), Base64.NO_WRAP);
        byte[] key = keyStr.getBytes(StandardCharsets.UTF_8);
        byte[] iv = AES_IV.getBytes(StandardCharsets.UTF_8);
        SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
        IvParameterSpec ivSpec = new IvParameterSpec(iv);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);
        byte[] decrypted = cipher.doFinal(data);
        return new String(decrypted, StandardCharsets.UTF_8);
    }

    private String padBase64(String s) {
        int mod = s.length() % 4;
        if (mod == 0) return s;
        return s + "====".substring(0, 4 - mod);
    }

    // ==================== Network ====================

    private String httpPost(String urlStr, String body, String authType, String bearerToken) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(40000);
        conn.setReadTimeout(40000);
        conn.setDoOutput(true);

        conn.setRequestProperty("Accept-Encoding", "gzip");
        conn.setRequestProperty("User-Agent", "okhttp/5.4.0");
        conn.setRequestProperty("client-type", "android");
        conn.setRequestProperty("client-version", VERSION_CODE);
        conn.setRequestProperty("Package-Name", PACKAGE_NAME);
        conn.setRequestProperty("Content-Type", "application/json;charset=utf-8");

        if ("bearer".equals(authType)) {
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
        } else if ("basic".equals(authType)) {
            conn.setRequestProperty("Authorization", "Basic " + BASIC_AUTH_B64);
        } else if ("dual".equals(authType)) {
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            conn.addRequestProperty("Authorization", "Basic " + BASIC_AUTH_B64);
        }

        if (bearerToken != null && !bearerToken.isEmpty() && !"bearer".equals(authType)) {
            conn.setRequestProperty("user-id", "ad-" + ANDROID_ID);
        }

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }

        int code = conn.getResponseCode();
        String encoding = conn.getContentEncoding();
        java.io.InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String resp = readStream(is, encoding);
        conn.disconnect();
        return resp;
    }

    private String readStream(java.io.InputStream is, String encoding) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int len;
        while ((len = is.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        byte[] data = baos.toByteArray();
        is.close();

        if (encoding != null && encoding.contains("gzip")) {
            data = gunzip(data);
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    private byte[] gunzip(byte[] compressed) throws Exception {
        ByteArrayInputStream bis = new ByteArrayInputStream(compressed);
        GZIPInputStream gis = new GZIPInputStream(bis);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int len;
        while ((len = gis.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        gis.close();
        return baos.toByteArray();
    }

    private String tryDecryptResponse(String text) {
        if (text == null || text.isEmpty()) return null;
        try {
            return aesDecrypt(text);
        } catch (Exception e1) {
            try {
                return aesDecrypt(text, serverPublicKey);
            } catch (Exception e2) {
                return null;
            }
        }
    }

    // ==================== Operations ====================

    private String searchByName(String name) throws Exception {
        if (name.isEmpty()) return "أدخل اسماً للبحث";
        ensureInitialized();
        return performSearch("name", name);
    }

    private String searchByNumberCaptured(String number) throws Exception {
        if (number.isEmpty()) return "أدخل رقم هاتف للبحث";
        ensureInitialized();

        StringBuilder json = new StringBuilder();
        json.append("{");
        appendJson(json, "Account_Token", "");
        appendJson(json, "Advertising_ID", "");
        appendJson(json, "Android_ID", ANDROID_ID);
        appendJson(json, "Api_Public_Key_Enc", "0");
        appendJson(json, "Api_Version_Code", "1");
        appendJson(json, "App_ID", "2");
        appendJson(json, "App_Install_Date", "1797547532519");
        appendJson(json, "App_Internal_Version_Code", "4");
        appendJson(json, "App_Is_Clone", "false");
        appendJson(json, "App_Name", "يمن فون بوك");
        appendJson(json, "App_PackageName", PACKAGE_NAME);
        appendJson(json, "App_Token", "YEWRTjH6MT7X0kY5F9");
        appendJson(json, "App_VersionCode", VERSION_CODE);
        appendJson(json, "App_VersionName", VERSION_NAME);
        appendJson(json, "BASE_OS", "");
        appendJson(json, "BOARD", "msmnile");
        appendJson(json, "BOOTLOADER", "N976VVRU7HVG4");
        appendJson(json, "BRAND", "samsung");
        appendJson(json, "BuildID", "SP1A.210812.016");
        appendJson(json, "BuildTYPE", "user");
        appendJson(json, "Client_Access_Token", "");
        appendJson(json, "Client_Public_Key_Enc", "0");
        appendJson(json, "DEVICE", "d2xq");
        appendJson(json, "DISPLAY", "SP1A.210812.016.N976VVRU7HVG4");
        appendJson(json, "Date", "2026-12-18 11:27:53");
        appendJson(json, "DevcieUSER", "dpi");
        appendJson(json, "Device_Battery_Level", "88");
        appendJson(json, "Device_ID", ANDROID_ID);
        appendJson(json, "Device_Manufacturer", "samsung");
        appendJson(json, "Device_Model", "SM-N976V");
        appendJson(json, "Device_Name", "d2xq");
        appendJson(json, "Device_Token", "66");
        appendJson(json, "Device_Unique_ID", "SE40A38BD8ECA7133E553FE7C42BF932818A4714FD8FDE66D949EDF44BF094F7CY");
        appendJson(json, "FINGERPRINT", "samsung/d2xqvzw/d2xq:12/SP1A.210812.016/N976VVRU7HVG4:user/release-keys");
        appendJson(json, "First_Open_App_Date", "2026-12-18 11:27:53");
        appendJson(json, "HARDWARE", "qcom");
        appendJson(json, "HOST", "SWDK3804");
        appendJson(json, "LanguageInfo", languageInfoJson());
        appendJson(json, "NumberOf_Openings_App", "1");
        appendJson(json, "PREVIEW_SDK_INT", "31");
        appendJson(json, "PRODUCT", "d2xqvzw");
        appendJson(json, "Request_Token", "500ca663-a61a-416b-ba23-8027f22de808");
        appendJson(json, "SDK_NUMBER", "31");
        appendJson(json, "SECURITY_PATCH", "2022-07-01");
        appendJson(json, "SUPPORTED_ABIS", "");
        appendJson(json, "S_User_Phone_KeyNumber", "");
        appendJson(json, "S_User_Phone_Number", "");
        appendJson(json, "Screen_Height", "2400");
        appendJson(json, "Screen_Width", "1080");
        appendJson(json, "Server_Access_Token", "");
        appendJson(json, "Server_Client_Access_Token", "");
        appendJson(json, "Session_Date", "2026-12-18 11:27:53");
        appendJson(json, "Session_Last_Date", "2026-12-18 06:27:45");
        appendJson(json, "Session_Token", "9fe41e5a-311f-4fd4-a197-65896d7413e7");
        appendJson(json, "TAGS", "release-keys");
        appendJson(json, "UNKNOWN", "unknown");
        appendJson(json, "User_Country_Name", "");
        appendJson(json, "User_Email", "");
        appendJson(json, "User_ID", "0");
        appendJson(json, "User_Pass", "");
        appendJson(json, "User_Phone_KeyNumber", "");
        appendJson(json, "User_Phone_Number", "");
        appendJson(json, "VERSIONCODENAME", "REL");
        appendJson(json, "VERSIONINCREMENTAL", "N976VVRU7HVG4");
        appendJson(json, "VERSION_RELEASE", "12");
        appendJson(json, "Contact_KeyNumber", "967");
        appendJson(json, "Contact_Number", number, false);
        json.append("}");

        String plain = json.toString();
        log("طلب البحث الملتقط: " + plain.substring(0, Math.min(200, plain.length())) + "...");

        String bodyKey = serverPublicKey.equals("0") ? AES_KEY : serverPublicKey;
        String encrypted = aesEncrypt(plain, bodyKey);

        // Use EXTRACTED domain and path from initialization
        String base = directoryDomain.endsWith("/") ? directoryDomain.substring(0, directoryDomain.length() - 1) : directoryDomain;
        String prefix = directoryPrefix;
        if (!prefix.endsWith("/")) prefix += "/";
        String url = base + "/" + prefix + searchNumberPath;

        log("استخدام النطاق المستخرج: " + url);

        String[] auths = {
            "bearer:YEWRTjH6MT7X0kY5F9",
            "bearer:" + serverPublicKey,
            "basic"
        };

        for (String auth : auths) {
            String authType = auth.split(":")[0];
            String token = auth.contains(":") ? auth.split(":", 2)[1] : "";
            try {
                log("محاولة: " + url + " | auth=" + auth + " | key=" + bodyKey);
                String resp = httpPost(url, encrypted, authType, token);
                String decrypted = tryDecryptResponse(resp);
                if (decrypted != null) {
                    return "نجح!\nالعنوان: " + url + "\nauth: " + auth + "\nالمفتاح: " + bodyKey + "\nالرد: " + decrypted;
                }
                if (resp != null && !resp.isEmpty() && !resp.startsWith("<")) {
                    return "رد غير مشفر:\nالعنوان: " + url + "\nauth: " + auth + "\nالكود: 200\nالرد: " + resp.substring(0, Math.min(500, resp.length()));
                }
            } catch (Exception e) {
                log("فشل: " + e.getMessage());
            }
            Thread.sleep(1000);
        }
        return "فشلت جميع المحاولات للمسار الملتقط";
    }

    private String performSearch(String kind, String value) throws Exception {
        String now = DateFormat.getDateTimeInstance().format(new java.util.Date());
        String sessionToken = UUID.randomUUID().toString();
        String requestToken = UUID.randomUUID().toString();

        StringBuilder json = new StringBuilder();
        json.append("{");
        appendJson(json, "Account_Token", "");
        appendJson(json, "Advertising_ID", "");
        appendJson(json, "Android_ID", ANDROID_ID);
        appendJson(json, "Api_Public_Key_Enc", "0");
        appendJson(json, "Api_Version_Code", "1");
        appendJson(json, "App_ID", "2");
        appendJson(json, "App_Install_Date", "1797547532519");
        appendJson(json, "App_Internal_Version_Code", "4");
        appendJson(json, "App_Is_Clone", "false");
        appendJson(json, "App_Name", "يمن فون بوك");
        appendJson(json, "App_PackageName", PACKAGE_NAME);
        appendJson(json, "App_Token", "YEWRTjH6MT7X0kY5F9");
        appendJson(json, "App_VersionCode", VERSION_CODE);
        appendJson(json, "App_VersionName", VERSION_NAME);
        appendJson(json, "BASE_OS", "");
        appendJson(json, "BOARD", "msmnile");
        appendJson(json, "BOOTLOADER", "N976VVRU7HVG4");
        appendJson(json, "BRAND", "samsung");
        appendJson(json, "BuildID", "SP1A.210812.016");
        appendJson(json, "BuildTYPE", "user");
        appendJson(json, "Client_Access_Token", "");
        appendJson(json, "Client_Public_Key_Enc", "0");
        appendJson(json, "DEVICE", "d2xq");
        appendJson(json, "DISPLAY", "SP1A.210812.016.N976VVRU7HVG4");
        appendJson(json, "Date", now);
        appendJson(json, "DevcieUSER", "dpi");
        appendJson(json, "Device_Battery_Level", "88");
        appendJson(json, "Device_ID", ANDROID_ID);
        appendJson(json, "Device_Manufacturer", "samsung");
        appendJson(json, "Device_Model", "SM-N976V");
        appendJson(json, "Device_Name", "d2xq");
        appendJson(json, "Device_Token", "66");
        appendJson(json, "Device_Unique_ID", "SE40A38BD8ECA7133E553FE7C42BF932818A4714FD8FDE66D949EDF44BF094F7CY");
        appendJson(json, "FINGERPRINT", "samsung/d2xqvzw/d2xq:12/SP1A.210812.016/N976VVRU7HVG4:user/release-keys");
        appendJson(json, "First_Open_App_Date", now);
        appendJson(json, "HARDWARE", "qcom");
        appendJson(json, "HOST", "SWDK3804");
        appendJson(json, "LanguageInfo", languageInfoJson());
        appendJson(json, "NumberOf_Openings_App", "1");
        appendJson(json, "PREVIEW_SDK_INT", "31");
        appendJson(json, "PRODUCT", "d2xqvzw");
        appendJson(json, "Request_Token", requestToken);
        appendJson(json, "SDK_NUMBER", "31");
        appendJson(json, "SECURITY_PATCH", "2022-07-01");
        appendJson(json, "SUPPORTED_ABIS", "");
        appendJson(json, "S_User_Phone_KeyNumber", "");
        appendJson(json, "S_User_Phone_Number", "");
        appendJson(json, "Screen_Height", "2400");
        appendJson(json, "Screen_Width", "1080");
        appendJson(json, "Server_Access_Token", "");
        appendJson(json, "Server_Client_Access_Token", "");
        appendJson(json, "Session_Date", now);
        appendJson(json, "Session_Last_Date", "2026-12-18 06:27:45");
        appendJson(json, "Session_Token", sessionToken);
        appendJson(json, "TAGS", "release-keys");
        appendJson(json, "UNKNOWN", "unknown");
        appendJson(json, "User_Country_Name", "");
        appendJson(json, "User_Email", "");
        appendJson(json, "User_ID", "0");
        appendJson(json, "User_Pass", "");
        appendJson(json, "User_Phone_KeyNumber", "");
        appendJson(json, "User_Phone_Number", "");
        appendJson(json, "VERSIONCODENAME", "REL");
        appendJson(json, "VERSIONINCREMENTAL", "N976VVRU7HVG4");
        appendJson(json, "VERSION_RELEASE", "12");
        appendJson(json, "Contact_KeyNumber", "967");

        if ("name".equals(kind)) {
            appendJson(json, "Contact_Name", value, false);
        } else {
            appendJson(json, "Contact_Number", value, false);
        }
        json.append("}");

        String plain = json.toString();
        log("طلب " + kind + " (مبني): " + plain.substring(0, Math.min(200, plain.length())) + "...");

        String bodyKey = serverPublicKey.equals("0") ? AES_KEY : serverPublicKey;
        String encrypted = aesEncrypt(plain, bodyKey);

        List<String> urls = buildTargetUrls(kind);
        String[] auths = {"basic", "bearer:YEWRTjH6MT7X0kY5F9", "bearer:" + serverPublicKey};

        for (String url : urls) {
            for (String auth : auths) {
                String authType = auth.split(":")[0];
                String token = auth.contains(":") ? auth.split(":", 2)[1] : "";
                try {
                    log("محاولة: " + url + " | auth=" + auth + " | key=" + bodyKey);
                    String resp = httpPost(url, encrypted, authType, token);
                    String decrypted = tryDecryptResponse(resp);
                    if (decrypted != null) {
                        return "نجح!\nالعنوان: " + url + "\nauth: " + auth + "\nالمفتاح: " + bodyKey + "\nالرد: " + decrypted;
                    }
                    if (resp != null && !resp.isEmpty() && !resp.startsWith("<")) {
                        return "رد غير مشفر:\nالعنوان: " + url + "\nauth: " + auth + "\nالكود: 200\nالرد: " + resp.substring(0, Math.min(500, resp.length()));
                    }
                } catch (Exception e) {
                    log("فشل: " + e.getMessage());
                }
                Thread.sleep(1000);
            }
        }
        return "فشلت جميع المحاولات للمسار المبني";
    }

    private List<String> buildTargetUrls(String kind) {
        List<String> urls = new ArrayList<>();
        String path = "name".equals(kind) ? searchNamePath : searchNumberPath;
        String base = directoryDomain.endsWith("/") ? directoryDomain.substring(0, directoryDomain.length() - 1) : directoryDomain;
        String prefix = directoryPrefix;
        if (!prefix.endsWith("/")) prefix += "/";
        String fullPath = base + "/" + prefix + path;
        urls.add(fullPath);

        urls.add("https://api.tehetherhdvs-hh.space/YpDirectory/DirectoryV1.Dll/api/" + path);
        urls.add("http://api.tehetherhdvs-hh.space/YpDirectory/DirectoryV1.Dll/api/" + path);
        urls.add("https://www.lightsoftapps.xyz/YpDirectory/DirectoryV1.Dll/api/" + path);
        return urls;
    }

    private String languageInfoJson() {
        return "{\"Devcie_Language\":\"ar\",\"Devcie_DisplayLanguage\":\"العربية\",\"Devcie_isO3Language\":\"ara\",\"Devcie_DisplayName\":\"العربية\",\"Devcie_Country\":\"YE\",\"Devcie_isO3Country\":\"YEM\"}";
    }

    private void appendJson(StringBuilder sb, String key, String value) {
        appendJson(sb, key, value, true);
    }

    private void appendJson(StringBuilder sb, String key, String value, boolean addComma) {
        sb.append("\"").append(key).append("\":\"").append(escapeJson(value)).append("\"");
        if (addComma) sb.append(",");
    }

    private String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }

    private void ensureInitialized() throws Exception {
        if (initialized) return;
        String result = runInitialization();
        log("نتيجة التهيئة: " + result);
        initialized = true;
    }

    private String fetchConfig() throws Exception {
        log("جلب إعدادات Telegram...");
        String telegramUrl = "https://api.telegram.org/bot" + TELEGRAM_BOT_TOKEN + "/getMe";
        String resp = httpGet(telegramUrl);
        String domain = null;
        String source = "none";

        try {
            org.json.JSONObject jo = new org.json.JSONObject(resp);
            if (jo.getBoolean("ok")) {
                org.json.JSONObject bot = jo.getJSONObject("result");
                String firstName = bot.optString("first_name", "");
                source = "telegram";
                domain = parseBotConfig(firstName);
                log("Telegram first_name: " + firstName);
            }
        } catch (Exception e) {
            log("فشل تحليل Telegram: " + e.getMessage());
        }

        if (domain == null) {
            log("العودة إلى GitHub...");
            String ghResp = httpGet(GITHUB_CONFIG_URL);
            try {
                org.json.JSONObject cfg = new org.json.JSONObject(ghResp);
                domain = cfg.optString("domain", cfg.optString("api_domain", cfg.optString("apiDomain", "")));
                if (domain != null && !domain.isEmpty()) {
                    source = "github";
                    if (!domain.startsWith("http")) domain = "https://" + domain;
                    if (!domain.endsWith("/")) domain += "/";
                }
            } catch (Exception e) {
                log("فشل تحليل GitHub: " + e.getMessage());
            }
        }

        return "المصدر: " + source + "\nالنطاق: " + (domain != null ? domain : "غير متاح") + "\n\nTelegram Response:\n" + resp;
    }

    private String parseBotConfig(String firstName) {
        if (firstName == null || firstName.isEmpty()) return null;
        String[] parts = firstName.split("\\|");
        if (parts.length == 0 || !parts[0].contains("_")) return null;
        String domain = "https://" + parts[0].replace("_", ".") + "/";
        return domain;
    }

    private String httpGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept-Encoding", "gzip");
        String encoding = conn.getContentEncoding();
        java.io.InputStream is = conn.getInputStream();
        String resp = readStream(is, encoding);
        conn.disconnect();
        return resp;
    }

    private String decryptBlob(String blob) throws Exception {
        if (blob.isEmpty()) return "أدخل نص Base64";
        try {
            return "AES: " + aesDecrypt(blob);
        } catch (Exception e1) {
            try {
                return "XOR: " + xorDecrypt(blob);
            } catch (Exception e2) {
                return "فشل كلاهما: AES=" + e1.getMessage() + " | XOR=" + e2.getMessage();
            }
        }
    }

    private String cryptoSelfTest() {
        String test = "hello yembook";
        try {
            String aesEnc = aesEncrypt(test);
            String aesDec = aesDecrypt(aesEnc);
            String xorEnc = xorEncrypt(test);
            String xorDec = xorDecrypt(xorEnc);
            return "النص الأصلي: " + test +
                    "\nAES تشفير: " + aesEnc +
                    "\nAES فك: " + aesDec + " (مطابق: " + test.equals(aesDec) + ")" +
                    "\nXOR تشفير: " + xorEnc +
                    "\nXOR فك: " + xorDec + " (مطابق: " + test.equals(xorDec) + ")";
        } catch (Exception e) {
            return "خطأ في الاختبار: " + e.getMessage();
        }
    }

    private String runInitialization() throws Exception {
        log("=== بدء التهيئة ===");

        StringBuilder json = new StringBuilder();
        json.append("{");
        appendJson(json, "PackageName", PACKAGE_NAME);
        appendJson(json, "Version_Code", VERSION_CODE);
        appendJson(json, "Version_Name", VERSION_NAME);
        appendJson(json, "Last_BlockWords_Record_ID", "0");
        appendJson(json, "Last_BlackNumberList_Record_ID", "0");
        appendJson(json, "Last_Notification_ID", "0");
        appendJson(json, "Last_Notification_Public_ID", "0");
        appendJson(json, "User_Phone_Number_Record_Count", "0");

        appendJson(json, "Android_ID", ANDROID_ID);
        appendJson(json, "Device_ID", ANDROID_ID);
        appendJson(json, "Device_Unique_ID", ANDROID_ID);
        appendJson(json, "App_PackageName", PACKAGE_NAME);
        appendJson(json, "App_VersionCode", VERSION_CODE);
        appendJson(json, "App_VersionName", VERSION_NAME);
        appendJson(json, "App_Name", "Yemen Phonebook");
        appendJson(json, "App_Internal_Version_Code", "4");
        appendJson(json, "App_Token", "YEWRTjH6MT7X0kY5F9");
        appendJson(json, "App_ID", "2");
        appendJson(json, "Request_Token", UUID.randomUUID().toString());
        appendJson(json, "Api_Version_Code", "1");
        appendJson(json, "Api_Public_Key_Enc", "0");
        appendJson(json, "Device_Model", "SM-N976V");
        appendJson(json, "Device_Manufacturer", "samsung");
        appendJson(json, "Device_Name", "SM-N976V");
        appendJson(json, "BRAND", "samsung");
        appendJson(json, "BuildTYPE", "user");
        appendJson(json, "Screen_Width", "1080");
        appendJson(json, "Screen_Height", "2400");
        appendJson(json, "NumberOf_Openings_App", "0");
        appendJson(json, "LanguageInfo", languageInfoJson(), false);
        json.append("}");

        String plain = json.toString();
        log("طلب التهيئة: " + plain);

        String encrypted = aesEncrypt(plain);

        String url = directoryDomain + "/YpGateway/GatewayV1.Dll/api/initialization";
        log("عنوان التهيئة: " + url);

        String resp = httpPost(url, encrypted, "basic", "");
        log("رد التهيئة الخام (طول " + resp.length() + "): " + resp.substring(0, Math.min(500, resp.length())));

        String decrypted = tryDecryptResponse(resp);

        if (decrypted != null) {
            log("رد التهيئة مفكوك: " + decrypted);
            parseInitResponse(decrypted);
            return "تهيئة ناجحة!\nالمفتاح العام: " + serverPublicKey +
                    "\nنطاق الدليل: " + directoryDomain +
                    "\nمسار البحث بالاسم: " + searchNamePath +
                    "\nمسار البحث بالرقم: " + searchNumberPath +
                    "\n\nالرد الكامل:\n" + decrypted;
        } else {
            log("فشل فك تشفير رد التهيئة، محاولة التحليل ك JSON مباشر...");
            try {
                parseInitResponse(resp);
                return "تهيئة (رد غير مشفر):\nالمفتاح العام: " + serverPublicKey +
                        "\nنطاق الدليل: " + directoryDomain +
                        "\nالرد الخام:\n" + resp;
            } catch (Exception e) {
                return "فشلت التهيئة تماماً. الرد الخام:\n" + resp;
            }
        }
    }

    private void parseInitResponse(String jsonStr) {
        try {
            org.json.JSONObject jo = new org.json.JSONObject(jsonStr);
            org.json.JSONObject api = jo.optJSONObject("Api_Setting");
            org.json.JSONObject link = jo.optJSONObject("Api_Link_Info");
            if (api != null && api.has("Server_Public_Key_Enc")) {
                serverPublicKey = api.getString("Server_Public_Key_Enc");
                log("تم استخراج Server_Public_Key_Enc: " + serverPublicKey);
            }
            if (link != null) {
                if (link.has("Directory_Domain")) {
                    directoryDomain = link.getString("Directory_Domain");
                    log("تم استخراج Directory_Domain: " + directoryDomain);
                }
                if (link.has("Directory_Caller_Path")) {
                    String p = link.getString("Directory_Caller_Path");
                    // Keep the path as-is (with slashes), ensure it ends with /
                    directoryPrefix = p;
                    if (!directoryPrefix.endsWith("/")) directoryPrefix += "/";
                    log("تم استخراج Directory_Caller_Path: " + directoryPrefix);
                }
                if (link.has("SearchByName_Path")) {
                    searchNamePath = link.getString("SearchByName_Path");
                    log("تم استخراج SearchByName_Path: " + searchNamePath);
                }
                if (link.has("SearchByNumber_Path")) {
                    searchNumberPath = link.getString("SearchByNumber_Path");
                    log("تم استخراج SearchByNumber_Path: " + searchNumberPath);
                }
            }
        } catch (Exception e) {
            log("فشل تحليل رد التهيئة: " + e.getMessage());
        }
    }

    private String replayCapturedRequest() throws Exception {
        ensureInitialized();

        StringBuilder json = new StringBuilder();
        json.append("{");
        appendJson(json, "Account_Token", "");
        appendJson(json, "Advertising_ID", "");
        appendJson(json, "Android_ID", ANDROID_ID);
        appendJson(json, "Api_Public_Key_Enc", "0");
        appendJson(json, "Api_Version_Code", "1");
        appendJson(json, "App_ID", "2");
        appendJson(json, "App_Install_Date", "1797547532519");
        appendJson(json, "App_Internal_Version_Code", "4");
        appendJson(json, "App_Is_Clone", "false");
        appendJson(json, "App_Name", "يمن فون بوك");
        appendJson(json, "App_PackageName", PACKAGE_NAME);
        appendJson(json, "App_Token", "YEWRTjH6MT7X0kY5F9");
        appendJson(json, "App_VersionCode", VERSION_CODE);
        appendJson(json, "App_VersionName", VERSION_NAME);
        appendJson(json, "BASE_OS", "");
        appendJson(json, "BOARD", "msmnile");
        appendJson(json, "BOOTLOADER", "N976VVRU7HVG4");
        appendJson(json, "BRAND", "samsung");
        appendJson(json, "BuildID", "SP1A.210812.016");
        appendJson(json, "BuildTYPE", "user");
        appendJson(json, "Client_Access_Token", "");
        appendJson(json, "Client_Public_Key_Enc", "0");
        appendJson(json, "DEVICE", "d2xq");
        appendJson(json, "DISPLAY", "SP1A.210812.016.N976VVRU7HVG4");
        appendJson(json, "Date", "2026-12-18 11:27:53");
        appendJson(json, "DevcieUSER", "dpi");
        appendJson(json, "Device_Battery_Level", "88");
        appendJson(json, "Device_ID", ANDROID_ID);
        appendJson(json, "Device_Manufacturer", "samsung");
        appendJson(json, "Device_Model", "SM-N976V");
        appendJson(json, "Device_Name", "d2xq");
        appendJson(json, "Device_Token", "66");
        appendJson(json, "Device_Unique_ID", "SE40A38BD8ECA7133E553FE7C42BF932818A4714FD8FDE66D949EDF44BF094F7CY");
        appendJson(json, "FINGERPRINT", "samsung/d2xqvzw/d2xq:12/SP1A.210812.016/N976VVRU7HVG4:user/release-keys");
        appendJson(json, "First_Open_App_Date", "2026-12-18 11:27:53");
        appendJson(json, "HARDWARE", "qcom");
        appendJson(json, "HOST", "SWDK3804");
        appendJson(json, "LanguageInfo", languageInfoJson());
        appendJson(json, "NumberOf_Openings_App", "1");
        appendJson(json, "PREVIEW_SDK_INT", "31");
        appendJson(json, "PRODUCT", "d2xqvzw");
        appendJson(json, "Request_Token", "500ca663-a61a-416b-ba23-8027f22de808");
        appendJson(json, "SDK_NUMBER", "31");
        appendJson(json, "SECURITY_PATCH", "2022-07-01");
        appendJson(json, "SUPPORTED_ABIS", "");
        appendJson(json, "S_User_Phone_KeyNumber", "");
        appendJson(json, "S_User_Phone_Number", "");
        appendJson(json, "Screen_Height", "2400");
        appendJson(json, "Screen_Width", "1080");
        appendJson(json, "Server_Access_Token", "");
        appendJson(json, "Server_Client_Access_Token", "");
        appendJson(json, "Session_Date", "2026-12-18 11:27:53");
        appendJson(json, "Session_Last_Date", "2026-12-18 06:27:45");
        appendJson(json, "Session_Token", "9fe41e5a-311f-4fd4-a197-65896d7413e7");
        appendJson(json, "TAGS", "release-keys");
        appendJson(json, "UNKNOWN", "unknown");
        appendJson(json, "User_Country_Name", "");
        appendJson(json, "User_Email", "");
        appendJson(json, "User_ID", "0");
        appendJson(json, "User_Pass", "");
        appendJson(json, "User_Phone_KeyNumber", "");
        appendJson(json, "User_Phone_Number", "");
        appendJson(json, "VERSIONCODENAME", "REL");
        appendJson(json, "VERSIONINCREMENTAL", "N976VVRU7HVG4");
        appendJson(json, "VERSION_RELEASE", "12");
        appendJson(json, "Contact_KeyNumber", "967");
        appendJson(json, "Contact_Number", "776217108", false);
        json.append("}");

        String plain = json.toString();
        String encrypted = aesEncrypt(plain, serverPublicKey);
        
        // Use extracted domain and path
        String base = directoryDomain.endsWith("/") ? directoryDomain.substring(0, directoryDomain.length() - 1) : directoryDomain;
        String prefix = directoryPrefix;
        if (!prefix.endsWith("/")) prefix += "/";
        String url = base + "/" + prefix + searchNumberPath;

        String resp = httpPost(url, encrypted, "bearer", "YEWRTjH6MT7X0kY5F9");
        String decrypted = tryDecryptResponse(resp);

        return "كود الاستجابة: 200\nالعنوان: " + url +
                "\nالمفتاح المستخدم: server_public_key (" + serverPublicKey + ")\n" +
                (decrypted != null ? "\nالرد مفكوك:\n" + decrypted : "\nالرد الخام:\n" + resp);
    }

    // ==================== UI Helpers ====================

    private void log(String msg) {
        runOnUiThread(() -> appendOutput(msg));
    }

    private void appendOutput(String text) {
        outputView.append(text + "\n");
        outputView.post(() -> {
            int scrollAmount = outputView.getLayout().getLineTop(outputView.getLineCount()) - outputView.getHeight();
            if (scrollAmount > 0) outputView.scrollTo(0, scrollAmount);
        });
    }

    // ==================== AsyncTask Runner ====================

    private class TaskRunner extends AsyncTask<Void, String, String> {
        private final int mode;
        private final String input;

        TaskRunner(int mode, String input) {
            this.mode = mode;
            this.input = input;
        }

        @Override
        protected String doInBackground(Void... voids) {
            try {
                switch (mode) {
                    case 0: return searchByName(input);
                    case 1: return searchByNumberCaptured(input);
                    case 2: return fetchConfig();
                    case 3: return decryptBlob(input);
                    case 4: return cryptoSelfTest();
                    case 5: return runInitialization();
                    case 6: return replayCapturedRequest();
                    default: return "وضع غير معروف";
                }
            } catch (Exception e) {
                return "خطأ: " + e.getMessage();
            }
        }

        @Override
        protected void onProgressUpdate(String... values) {
            appendOutput(values[0]);
        }

        @Override
        protected void onPostExecute(String result) {
            btnExecute.setEnabled(true);
            statusView.setText("اكتمل");
            appendOutput("\n=== نتيجة ===\n" + result);
        }
    }
}