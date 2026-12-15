# Android SSL Pinning Bypass Tool

A comprehensive web-based tool for bypassing SSL certificate pinning in Android applications. Uses Frida for runtime hooking and apktool for APK repackaging.

## Features

### SSL Pinning Bypass Coverage
- **OkHttp 3.x/4.x** - CertificatePinner.check() hooks
- **OkHttp 2.x (Legacy)** - Full support for older apps
- **TrustKit** (Google/Apple) - PinningTrustManager & OkHostnameVerifier
- **Network Security Config** - XML patching + runtime hooks
- **HostnameVerifier** - All implementations (HttpsURLConnection, OkHttp, etc.)
- **SSLContext / TrustManager** - X509TrustManager, PinningTrustManager
- **Conscrypt/OpenSSL** - Native OpenSSLSocketImpl hooks
- **Apache HttpClient** - Legacy SSLSocketFactory
- **WebView** - onReceivedSslError bypass
- **Native Layer** - OpenSSL/BoringSSL function hooking (SSL_CTX_set_verify, X509_verify_cert)

### APK Processing Pipeline
1. **Decompile** - apktool decode
2. **Patch Network Security Config** - Remove pin-sets, enable cleartext
3. **Inject Frida Gadget** - Architecture-specific .so libraries
4. **Embed Frida Script** - Persistent bypass script as asset
5. **Rebuild** - apktool build
6. **Sign & Zipalign** - Debug keystore + zipalign -p 4

## Quick Start

### Docker (Recommended)
```bash
# Build
cd android-ssl-pinning-bypass
docker build -t ssl-bypass .

# Run
docker run -d -p 5000:5000 --name ssl-bypass \
    -v /tmp/ssl_bypass_uploads:/tmp/ssl_bypass_uploads \
    -v /tmp/ssl_bypass_outputs:/tmp/ssl_bypass_outputs \
    ssl-bypass

# Access: http://localhost:5000
```

### Native Installation
```bash
# Requirements: Ubuntu/Debian
sudo apt update && sudo apt install -y openjdk-17-jdk python3-pip wget unzip

# Install apktool
sudo wget https://raw.githubusercontent.com/iBotPeaches/Apktool/master/scripts/linux/apktool -O /usr/local/bin/apktool
sudo wget https://github.com/iBotPeaches/Apktool/releases/download/v2.11.0/apktool_2.11.0.jar -O /usr/local/bin/apktool.jar
sudo chmod +x /usr/local/bin/apktool

# Install Frida
pip3 install frida-tools==16.5.7

# Run
pip3 install -r requirements.txt
python3 app.py
```

## Usage

1. Open web UI at `http://localhost:5000`
2. Select bypass script type:
   - **UNIVERSAL** - Covers 99% of apps (OkHttp, TrustKit, NSC, etc.)
   - **ADVANCED** - Adds native hooks, Stalker, memory patching
3. Drag & drop or select APK file (max 500MB)
4. Click **Start Bypass Process**
5. Monitor real-time progress with step indicators and terminal log
6. Download the bypassed APK when complete

## Architecture Support

- arm64-v8a (64-bit ARM)
- armeabi-v7a (32-bit ARM)
- x86
- x86_64

Frida Gadget is automatically downloaded for each architecture present in the APK.

## Output

The resulting APK:
- Has all SSL pinning bypasses applied
- Includes Frida Gadget for runtime hooking
- Is signed with debug keystore
- Is zipaligned for Play Store compatibility
- Can be installed directly: `adb install bypassed.apk`

## Frida Scripts

### Universal (`universal`)
Java-layer hooks for all major pinning implementations. Lightweight, fast, covers most apps.

### Advanced (`advanced`)
Adds native OpenSSL/BoringSSL hooking via Frida's Interceptor, Security Provider manipulation, KeyStore/TrustStore bypass, and runtime Network Security Config patching.

## Security Notice

This tool is for **authorized security testing only**. Only use on applications you own or have explicit permission to test. Unauthorized testing of applications is illegal in most jurisdictions.

## License

MIT License - See LICENSE file for details.

---
Built by **Mahmoud** • Web Exploitation & Reverse Engineering
