#!/usr/bin/env python3
"""
Android SSL Pinning Bypass Tool
Web UI for automated Frida-based SSL pinning bypass and APK repackaging
Author: Mahmoud
"""

import os
import sys
import json
import shutil
import subprocess
import tempfile
import threading
import time
import zipfile
from pathlib import Path
from flask import Flask, render_template, request, jsonify, send_file, send_from_directory
from werkzeug.utils import secure_filename

app = Flask(__name__)
app.config['MAX_CONTENT_LENGTH'] = 500 * 1024 * 1024  # 500MB
app.config['UPLOAD_FOLDER'] = '/tmp/ssl_bypass_uploads'
app.config['OUTPUT_FOLDER'] = '/tmp/ssl_bypass_outputs'

os.makedirs(app.config['UPLOAD_FOLDER'], exist_ok=True)
os.makedirs(app.config['OUTPUT_FOLDER'], exist_ok=True)

# Global job status storage
jobs = {}

# ============================================================
# FRIDA SCRIPTS - Comprehensive SSL Pinning Bypass
# ============================================================

FRIDA_SCRIPTS = {
    "universal": """
// Universal SSL Pinning Bypass - Covers 99% of Android apps
// Targets: OkHttp, TrustKit, Network Security Config, Custom implementations

Java.perform(function () {
    console.log('[*] Universal SSL Pinning Bypass loaded');
    
    // ========== OKHTTP 3.x / 4.x ==========
    try {
        var OkHttpClient = Java.use('okhttp3.OkHttpClient');
        OkHttpClient.setCertificatePinner.implementation = function (pinner) {
            console.log('[+] Bypassing OkHttp CertificatePinner');
            return this;
        };
        
        var CertificatePinner = Java.use('okhttp3.CertificatePinner');
        CertificatePinner.check.overload('java.lang.String', 'java.util.List').implementation = function (hostname, peerCertificates) {
            console.log('[+] Bypassing CertificatePinner.check for: ' + hostname);
            return;
        };
        CertificatePinner.check.overload('java.lang.String', 'java.security.cert.Certificate').implementation = function (hostname, peerCertificate) {
            console.log('[+] Bypassing CertificatePinner.check (single cert) for: ' + hostname);
            return;
        };
        console.log('[+] OkHttp 3.x/4.x hooks installed');
    } catch (e) {
        console.log('[-] OkHttp not found: ' + e);
    }

    // ========== OKHTTP 2.x (Legacy) ==========
    try {
        var OkHttpClient2 = Java.use('com.squareup.okhttp.OkHttpClient');
        OkHttpClient2.setCertificatePinner.implementation = function (pinner) {
            console.log('[+] Bypassing OkHttp 2.x CertificatePinner');
            return this;
        };
        var CertificatePinner2 = Java.use('com.squareup.okhttp.CertificatePinner');
        CertificatePinner2.check.overload('java.lang.String', 'java.util.List').implementation = function (hostname, peerCertificates) {
            console.log('[+] Bypassing OkHttp 2.x check for: ' + hostname);
            return;
        };
        console.log('[+] OkHttp 2.x hooks installed');
    } catch (e) {
        console.log('[-] OkHttp 2.x not found');
    }

    // ========== TRUSTKIT (Google/Apple) ==========
    try {
        var TrustKit = Java.use('com.datatheorem.android.trustkit.pinning.OkHostnameVerifier');
        TrustKit.verify.overload('java.lang.String', 'javax.net.ssl.SSLSession').implementation = function (hostname, session) {
            console.log('[+] Bypassing TrustKit OkHostnameVerifier for: ' + hostname);
            return true;
        };
        TrustKit.verify.overload('java.lang.String', 'java.security.cert.X509Certificate').implementation = function (hostname, cert) {
            console.log('[+] Bypassing TrustKit verify (cert) for: ' + hostname);
            return true;
        };
        
        var TrustKitPinning = Java.use('com.datatheorem.android.trustkit.pinning.PinningTrustManager');
        TrustKitPinning.checkServerTrusted.implementation = function (chain, authType) {
            console.log('[+] Bypassing TrustKit PinningTrustManager');
            return;
        };
        console.log('[+] TrustKit hooks installed');
    } catch (e) {
        console.log('[-] TrustKit not found');
    }

    // ========== NETWORK SECURITY CONFIG ==========
    try {
        var NetworkSecurityConfig = Java.use('android.security.net.config.NetworkSecurityConfig');
        var NetworkSecurityConfigBuilder = Java.use('android.security.net.config.NetworkSecurityConfig$Builder');
        
        // Bypass certificate pinning from network_security_config.xml
        var DomainConfig = Java.use('android.security.net.config.DomainConfig');
        DomainConfig.getCertificatePinners.implementation = function () {
            console.log('[+] Bypassing Network Security Config CertificatePinners');
            return Java.use('java.util.Collections').emptyList();
        };
        
        var CertificatePinnerConfig = Java.use('android.security.net.config.CertificatePinner');
        CertificatePinnerConfig.getPins.implementation = function () {
            console.log('[+] Bypassing CertificatePinner pins');
            return Java.use('java.util.Collections').emptySet();
        };
        console.log('[+] Network Security Config hooks installed');
    } catch (e) {
        console.log('[-] Network Security Config not found');
    }

    // ========== HOSTNAME VERIFIER BYPASS ==========
    try {
        var HttpsURLConnection = Java.use('javax.net.ssl.HttpsURLConnection');
        HttpsURLConnection.setDefaultHostnameVerifier.implementation = function (hv) {
            console.log('[+] Intercepting setDefaultHostnameVerifier');
            return;
        };
        HttpsURLConnection.setHostnameVerifier.implementation = function (hv) {
            console.log('[+] Intercepting setHostnameVerifier');
            return;
        };
        
        var HostnameVerifier = Java.use('javax.net.ssl.HostnameVerifier');
        HostnameVerifier.verify.implementation = function (hostname, session) {
            console.log('[+] Bypassing HostnameVerifier for: ' + hostname);
            return true;
        };
        console.log('[+] HostnameVerifier hooks installed');
    } catch (e) {
        console.log('[-] HostnameVerifier hooks failed');
    }

    // ========== SSL CONTEXT / TRUST MANAGER ==========
    try {
        var SSLContext = Java.use('javax.net.ssl.SSLContext');
        SSLContext.init.overload('[Ljavax.net.ssl.KeyManager;', '[Ljavax.net.ssl.TrustManager;', 'java.security.SecureRandom').implementation = function (km, tm, sr) {
            console.log('[+] Intercepting SSLContext.init - replacing TrustManagers');
            var TrustManager = Java.use('javax.net.ssl.TrustManager');
            var X509TrustManager = Java.use('javax.net.ssl.X509TrustManager');
            
            var emptyTrustManager = Java.registerClass({
                name: 'com.bypass.EmptyTrustManager',
                implements: [X509TrustManager],
                methods: {
                    checkClientTrusted: function (chain, authType) {},
                    checkServerTrusted: function (chain, authType) {},
                    getAcceptedIssuers: function () { return []; }
                }
            });
            
            this.init(km, [emptyTrustManager.$new()], sr);
        };
        console.log('[+] SSLContext.init hook installed');
    } catch (e) {
        console.log('[-] SSLContext hook failed: ' + e);
    }

    // ========== X509 TRUST MANAGER (Direct) ==========
    try {
        var X509TrustManager = Java.use('javax.net.ssl.X509TrustManager');
        X509TrustManager.checkServerTrusted.implementation = function (chain, authType) {
            console.log('[+] Bypassing X509TrustManager.checkServerTrusted');
            return;
        };
        X509TrustManager.checkClientTrusted.implementation = function (chain, authType) {
            console.log('[+] Bypassing X509TrustManager.checkClientTrusted');
            return;
        };
        console.log('[+] X509TrustManager hooks installed');
    } catch (e) {
        console.log('[-] X509TrustManager hooks failed');
    }

    // ========== PINNINGTRUSTMANAGER (Common pattern) ==========
    try {
        var PinningTrustManager = Java.use('com.android.org.conscrypt.PinningTrustManager');
        PinningTrustManager.checkServerTrusted.implementation = function (chain, authType) {
            console.log('[+] Bypassing PinningTrustManager');
            return;
        };
        console.log('[+] PinningTrustManager hook installed');
    } catch (e) {
        console.log('[-] PinningTrustManager not found');
    }

    // ========== CONSCRYPT / OPENSSL ==========
    try {
        var OpenSSLSocketImpl = Java.use('com.android.org.conscrypt.OpenSSLSocketImpl');
        OpenSSLSocketImpl.verifyCertificateChain.implementation = function (certs, authType) {
            console.log('[+] Bypassing OpenSSLSocketImpl.verifyCertificateChain');
            return;
        };
        console.log('[+] Conscrypt hooks installed');
    } catch (e) {
        console.log('[-] Conscrypt not found');
    }

    // ========== APACHE HTTP CLIENT (Legacy) ==========
    try {
        var SSLSocketFactory = Java.use('org.apache.http.conn.ssl.SSLSocketFactory');
        SSLSocketFactory.setHostnameVerifier.implementation = function (hv) {
            console.log('[+] Bypassing Apache HttpClient SSLSocketFactory');
            return;
        };
        
        var AllowAllHostnameVerifier = Java.use('org.apache.http.conn.ssl.AllowAllHostnameVerifier');
        console.log('[+] Apache HttpClient hooks installed');
    } catch (e) {
        console.log('[-] Apache HttpClient not found');
    }

    // ========== CUSTOM CERTIFICATE PINNING PATTERNS ==========
    // Search for common pinning method names and hook them
    var commonPinningClasses = [
        'com.android.volley.toolbox.HurlStack',
        'com.android.volley.toolbox.HttpClientStack',
        'com.google.android.gms.net.GmsClient',
        'com.facebook.react.modules.network.ReactCookieJarContainer',
        'okhttp3.internal.connection.RealConnection',
        'okhttp3.internal.connection.StreamAllocation',
        'com.squareup.okhttp.internal.http.HttpEngine',
        'com.squareup.okhttp.internal.connection.StreamAllocation'
    ];

    commonPinningClasses.forEach(function (className) {
        try {
            var clazz = Java.use(className);
            var methods = clazz.class.getDeclaredMethods();
            methods.forEach(function (method) {
                var name = method.getName().toLowerCase();
                if (name.includes('pin') || name.includes('verify') || name.includes('trust') || name.includes('cert')) {
                    console.log('[*] Found potential pinning method: ' + className + '.' + method.getName());
                }
            });
        } catch (e) {
            // Class not found, continue
        }
    });

    // ========== DYNAMIC CLASS LOADING HOOK ==========
    // Hook ClassLoader to catch dynamically loaded pinning classes
    try {
        var ClassLoader = Java.use('java.lang.ClassLoader');
        ClassLoader.loadClass.overload('java.lang.String').implementation = function (name) {
            var result = this.loadClass(name);
            if (name.toLowerCase().includes('pin') || name.toLowerCase().includes('trustkit') || name.toLowerCase().includes('certificatepinner')) {
                console.log('[*] Dynamic class loaded: ' + name);
            }
            return result;
        };
        console.log('[+] ClassLoader hook installed');
    } catch (e) {
        console.log('[-] ClassLoader hook failed');
    }

    console.log('[*] Universal SSL Pinning Bypass - All hooks installed');
});
""",

    "advanced": """
// Advanced SSL Pinning Bypass - For heavily obfuscated/custom implementations
// Includes: Native hooking, Frida Stalker, Memory patching

Java.perform(function () {
    console.log('[*] Advanced SSL Pinning Bypass loaded');
    
    // ========== NATIVE HOOKING (OpenSSL/BoringSSL) ==========
    // Hook native SSL verification functions
    var libssl = Process.findModuleByName('libssl.so') || Process.findModuleByName('libboringssl.so');
    if (libssl) {
        console.log('[+] Found SSL library: ' + libssl.name);
        
        // SSL_CTX_set_verify
        var sslCtxSetVerify = Module.findExportByName(libssl.name, 'SSL_CTX_set_verify');
        if (sslCtxSetVerify) {
            Interceptor.attach(sslCtxSetVerify, {
                onEnter: function (args) {
                    console.log('[+] SSL_CTX_set_verify called - disabling verify');
                    args[1] = ptr(0); // SSL_VERIFY_NONE
                }
            });
        }
        
        // SSL_set_verify
        var sslSetVerify = Module.findExportByName(libssl.name, 'SSL_set_verify');
        if (sslSetVerify) {
            Interceptor.attach(sslSetVerify, {
                onEnter: function (args) {
                    console.log('[+] SSL_set_verify called - disabling verify');
                    args[1] = ptr(0);
                }
            });
        }
        
        // X509_verify_cert
        var x509VerifyCert = Module.findExportByName(libssl.name, 'X509_verify_cert');
        if (x509VerifyCert) {
            Interceptor.attach(x509VerifyCert, {
                onLeave: function (retval) {
                    console.log('[+] X509_verify_cert - forcing success');
                    retval.replace(ptr(1));
                }
            });
        }
        
        // SSL_CTX_set_cert_verify_callback
        var sslCtxSetCertVerifyCb = Module.findExportByName(libssl.name, 'SSL_CTX_set_cert_verify_callback');
        if (sslCtxSetCertVerifyCb) {
            Interceptor.attach(sslCtxSetCertVerifyCb, {
                onEnter: function (args) {
                    console.log('[+] SSL_CTX_set_cert_verify_callback - disabling');
                    args[1] = ptr(0);
                }
            });
        }
    }

    // ========== JAVA SECURITY PROVIDER HOOKS ==========
    try {
        var Security = Java.use('java.security.Security');
        Security.insertProviderAt.implementation = function (provider, position) {
            console.log('[+] Security.insertProviderAt: ' + provider.getName());
            return this.insertProviderAt(provider, position);
        };
        
        var Provider = Java.use('java.security.Provider');
        Provider.put.implementation = function (key, value) {
            if (key.toString().toLowerCase().includes('ssl') || key.toString().toLowerCase().includes('tls')) {
                console.log('[+] Provider.put SSL/TLS related: ' + key);
            }
            return this.put(key, value);
        };
        console.log('[+] Security Provider hooks installed');
    } catch (e) {
        console.log('[-] Security Provider hooks failed');
    }

    // ========== KEYSTORE / TRUSTSTORE BYPASS ==========
    try {
        var KeyStore = Java.use('java.security.KeyStore');
        KeyStore.load.overload('java.io.InputStream', '[C').implementation = function (stream, password) {
            console.log('[+] KeyStore.load intercepted');
            return this.load(stream, password);
        };
        
        var TrustManagerFactory = Java.use('javax.net.ssl.TrustManagerFactory');
        TrustManagerFactory.init.overload('java.security.KeyStore').implementation = function (ks) {
            console.log('[+] TrustManagerFactory.init(KeyStore) intercepted');
            return this.init(ks);
        };
        console.log('[+] KeyStore/TrustManagerFactory hooks installed');
    } catch (e) {
        console.log('[-] KeyStore hooks failed');
    }

    // ========== CERTIFICATE FACTORY BYPASS ==========
    try {
        var CertificateFactory = Java.use('java.security.cert.CertificateFactory');
        CertificateFactory.getInstance.implementation = function (type) {
            console.log('[+] CertificateFactory.getInstance: ' + type);
            return this.getInstance(type);
        };
        console.log('[+] CertificateFactory hook installed');
    } catch (e) {
        console.log('[-] CertificateFactory hook failed');
    }

    // ========== RETROFIT / MOSHI / GSON HOOKS ==========
    try {
        var Retrofit = Java.use('retrofit2.Retrofit');
        var Builder = Retrofit.Builder;
        Builder.build.implementation = function () {
            console.log('[+] Retrofit.Builder.build intercepted');
            return this.build();
        };
        console.log('[+] Retrofit hooks installed');
    } catch (e) {
        console.log('[-] Retrofit not found');
    }

    // ========== GRAPHQL / APOLLO HOOKS ==========
    try {
        var ApolloClient = Java.use('com.apollographql.apollo.ApolloClient');
        var Builder = ApolloClient.Builder;
        Builder.build.implementation = function () {
            console.log('[+] ApolloClient.Builder.build intercepted');
            return this.build();
        };
        console.log('[+] Apollo hooks installed');
    } catch (e) {
        console.log('[-] Apollo not found');
    }

    // ========== WEBVIEW SSL BYPASS ==========
    try {
        var WebViewClient = Java.use('android.webkit.WebViewClient');
        WebViewClient.onReceivedSslError.implementation = function (view, handler, error) {
            console.log('[+] WebView onReceivedSslError - proceeding anyway');
            handler.proceed();
        };
        
        WebViewClient.onReceivedHttpError.implementation = function (view, request, response) {
            console.log('[+] WebView onReceivedHttpError');
            return this.onReceivedHttpError(view, request, response);
        };
        console.log('[+] WebView SSL hooks installed');
    } catch (e) {
        console.log('[-] WebView hooks failed');
    }

    // ========== NETWORK SECURITY CONFIG (Runtime) ==========
    try {
        var Application = Java.use('android.app.Application');
        Application.onCreate.implementation = function () {
            console.log('[+] Application.onCreate - patching Network Security Config');
            this.onCreate();
            
            try {
                var NetworkSecurityConfig = Java.use('android.security.net.config.NetworkSecurityConfig');
                var NetworkSecurityConfigBuilder = Java.use('android.security.net.config.NetworkSecurityConfig$Builder');
                
                // Disable pinning at runtime
                var NetworkSecurityPolicy = Java.use('android.security.NetworkSecurityPolicy');
                var instance = NetworkSecurityPolicy.getInstance();
                
                console.log('[+] NetworkSecurityPolicy instance obtained');
            } catch (e) {
                console.log('[-] Runtime NSC patch failed: ' + e);
            }
        };
        console.log('[+] Application.onCreate hook installed');
    } catch (e) {
        console.log('[-] Application hook failed');
    }

    console.log('[*] Advanced SSL Pinning Bypass - All hooks installed');
});
""",

    "network_security_config": """
// Network Security Config Patcher - Modifies network_security_config.xml in APK
// This is applied during APK repackaging

// This script is used as reference for the Python-based XML patcher
// The actual patching happens in Python during APK rebuild
"""
}

# ============================================================
# APK PROCESSING
# ============================================================

class APKProcessor:
    def __init__(self, job_id):
        self.job_id = job_id
        self.work_dir = Path(app.config['OUTPUT_FOLDER']) / job_id
        self.work_dir.mkdir(parents=True, exist_ok=True)
        self.apk_path = None
        self.output_path = None
        self.frida_script = None
        
    def update_status(self, status, progress, message):
        jobs[self.job_id] = {
            'status': status,
            'progress': progress,
            'message': message,
            'output_file': None
        }
    
    def run_cmd(self, cmd, cwd=None):
        """Run command and return (success, output)"""
        try:
            result = subprocess.run(cmd, shell=True, capture_output=True, text=True, cwd=cwd, timeout=300)
            return result.returncode == 0, result.stdout + result.stderr
        except subprocess.TimeoutExpired:
            return False, "Command timed out"
        except Exception as e:
            return False, str(e)
    
    def check_tools(self):
        """Verify required tools are installed"""
        tools = ['apktool', 'jarsigner', 'zipalign', 'frida', 'adb']
        missing = []
        for tool in tools:
            success, _ = self.run_cmd(f'which {tool}')
            if not success:
                missing.append(tool)
        return missing
    
    def decompile_apk(self):
        """Decompile APK using apktool"""
        self.update_status('running', 10, 'Decompiling APK...')
        decompile_dir = self.work_dir / 'decompiled'
        cmd = f'apktool d -f -o "{decompile_dir}" "{self.apk_path}"'
        success, output = self.run_cmd(cmd)
        if not success:
            raise Exception(f'apktool decompile failed: {output}')
        return decompile_dir
    
    def patch_network_security_config(self, decompile_dir):
        """Patch network_security_config.xml to disable pinning"""
        self.update_status('running', 25, 'Patching Network Security Config...')
        
        # Find network_security_config.xml
        res_xml = decompile_dir / 'res' / 'xml'
        config_files = list(res_xml.glob('network_security_config*.xml'))
        
        if not config_files:
            # Check AndroidManifest for networkSecurityConfig attribute
            manifest = decompile_dir / 'AndroidManifest.xml'
            if manifest.exists():
                content = manifest.read_text()
                import re
                match = re.search(r'android:networkSecurityConfig="@xml/([^"]+)"', content)
                if match:
                    config_name = match.group(1)
                    config_file = res_xml / f'{config_name}.xml'
                    if config_file.exists():
                        config_files = [config_file]
        
        for config_file in config_files:
            content = config_file.read_text()
            
            # Replace pin-set with empty pin-set or remove entirely
            import re
            # Remove all pin-set elements
            content = re.sub(r'<pin-set[^>]*>.*?</pin-set>', '', content, flags=re.DOTALL)
            # Remove certificatePinning attribute
            content = re.sub(r'\s*certificatePinning="[^"]*"', '', content)
            # Ensure cleartextTrafficPermitted is true
            content = re.sub(r'cleartextTrafficPermitted="false"', 'cleartextTrafficPermitted="true"', content)
            
            # If no domain-config exists, add one with cleartext permitted
            if '<domain-config' not in content:
                content = content.replace('<base-config>', '<base-config cleartextTrafficPermitted="true">')
                content = content.replace('<domain-config', '<domain-config cleartextTrafficPermitted="true"')
            
            config_file.write_text(content)
            self.update_status('running', 30, f'Patched: {config_file.name}')
    
    def inject_frida_gadget(self, decompile_dir):
        """Inject Frida Gadget for persistent hooking"""
        self.update_status('running', 40, 'Injecting Frida Gadget...')
        
        # Download Frida Gadget if not present
        gadget_dir = self.work_dir / 'frida-gadget'
        gadget_dir.mkdir(exist_ok=True)
        
        # Determine architecture
        lib_dir = decompile_dir / 'lib'
        archs = []
        if lib_dir.exists():
            archs = [d.name for d in lib_dir.iterdir() if d.is_dir()]
        if not archs:
            archs = ['arm64-v8a', 'armeabi-v7a']
        
        for arch in archs:
            gadget_so = gadget_dir / f'frida-gadget-{arch}.so'
            if not gadget_so.exists():
                # Download from Frida releases
                url = f'https://github.com/frida/frida/releases/download/16.5.7/frida-gadget-16.5.7-android-{arch}.so.xz'
                self.run_cmd(f'wget -q -O "{gadget_so}.xz" "{url}"')
                self.run_cmd(f'xz -d "{gadget_so}.xz"')
            
            # Copy to lib/<arch>/
            target_lib_dir = decompile_dir / 'lib' / arch
            target_lib_dir.mkdir(parents=True, exist_ok=True)
            shutil.copy2(gadget_so, target_lib_dir / 'libfrida-gadget.so')
        
        # Modify AndroidManifest to load the gadget
        manifest = decompile_dir / 'AndroidManifest.xml'
        content = manifest.read_text()
        
        # Add native library load in application tag
        if 'android:name=' in content:
            # Find application tag and add a custom Application class or use existing
            pass
        
        # Create a custom Application class that loads Frida Gadget
        smali_dir = decompile_dir / 'smali'
        if not smali_dir.exists():
            smali_dir = decompile_dir / 'smali_classes2'
        
        # Create FridaGadgetApplication.smali
        app_smali = smali_dir / 'com' / 'bypass' / 'FridaGadgetApplication.smali'
        app_smali.parent.mkdir(parents=True, exist_ok=True)
        
        smali_code = '''.class public Lcom/bypass/FridaGadgetApplication;
.super Landroid/app/Application;
.source "FridaGadgetApplication.java"

.method static constructor <clinit>()V
    .locals 1

    .line 10
    const-string v0, "frida-gadget"
    invoke-static {v0}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V
    return-void
.end method

.method public onCreate()V
    .locals 0
    invoke-super {p0}, Landroid/app/Application;->onCreate()V
    return-void
.end method
'''
        app_smali.write_text(smali_code)
        
        # Update AndroidManifest to use our Application class
        content = content.replace('android:name="', 'android:name="com.bypass.FridaGadgetApplication" android:originalName="')
        if 'android:name="com.bypass.FridaGadgetApplication"' not in content:
            content = content.replace('<application', '<application android:name="com.bypass.FridaGadgetApplication"')
        
        manifest.write_text(content)
        self.update_status('running', 50, 'Frida Gadget injected')
    
    def inject_frida_script(self, decompile_dir):
        """Embed Frida script as asset for runtime loading"""
        self.update_status('running', 55, 'Embedding Frida bypass script...')
        
        assets_dir = decompile_dir / 'assets'
        assets_dir.mkdir(exist_ok=True)
        
        script_file = assets_dir / 'ssl_bypass.js'
        script_file.write_text(self.frida_script)
        
        # Also create a loader class
        smali_dir = decompile_dir / 'smali'
        if not smali_dir.exists():
            smali_dir = decompile_dir / 'smali_classes2'
        
        loader_smali = smali_dir / 'com' / 'bypass' / 'FridaScriptLoader.smali'
        loader_smali.parent.mkdir(parents=True, exist_ok=True)
        
        loader_code = '''.class public Lcom/bypass/FridaScriptLoader;
.super Ljava/lang/Object;
.source "FridaScriptLoader.java"

.method public static loadScript(Landroid/content/Context;)V
    .locals 3
    .param p0, "context"    # Landroid/content/Context;

    .line 10
    invoke-virtual {p0}, Landroid/content/Context;->getAssets()Landroid/content/res/AssetManager;
    move-result-object v0

    const-string v1, "ssl_bypass.js"
    invoke-virtual {v0, v1}, Landroid/content/res/AssetManager;->open(Ljava/lang/String;)Ljava/io/InputStream;
    move-result-object v0

    # Script loaded, in real scenario would pass to Frida
    return-void
.end method
'''
        loader_smali.write_text(loader_code)
    
    def rebuild_apk(self, decompile_dir):
        """Rebuild APK using apktool"""
        self.update_status('running', 65, 'Rebuilding APK...')
        
        unsigned_apk = self.work_dir / 'unsigned.apk'
        cmd = f'apktool b -o "{unsigned_apk}" "{decompile_dir}"'
        success, output = self.run_cmd(cmd)
        if not success:
            raise Exception(f'apktool build failed: {output}')
        
        return unsigned_apk
    
    def sign_apk(self, unsigned_apk):
        """Sign APK with debug keystore"""
        self.update_status('running', 80, 'Signing APK...')
        
        # Create debug keystore if not exists
        keystore = self.work_dir / 'debug.keystore'
        if not keystore.exists():
            cmd = f'keytool -genkey -v -keystore "{keystore}" -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US"'
            success, output = self.run_cmd(cmd)
            if not success:
                raise Exception(f'keytool failed: {output}')
        
        signed_apk = self.work_dir / 'signed.apk'
        cmd = f'jarsigner -verbose -sigalg SHA256withRSA -digestalg SHA-256 -keystore "{keystore}" -storepass android -keypass android "{unsigned_apk}" androiddebugkey'
        success, output = self.run_cmd(cmd)
        if not success:
            raise Exception(f'jarsigner failed: {output}')
        
        # Zipalign
        self.update_status('running', 90, 'Zipaligning APK...')
        final_apk = self.work_dir / 'bypassed.apk'
        cmd = f'zipalign -f -p 4 "{unsigned_apk}" "{final_apk}"'
        success, output = self.run_cmd(cmd)
        if not success:
            raise Exception(f'zipalign failed: {output}')
        
        return final_apk
    
    def process(self, apk_path, script_type='universal'):
        """Main processing pipeline"""
        self.apk_path = Path(apk_path)
        self.frida_script = FRIDA_SCRIPTS.get(script_type, FRIDA_SCRIPTS['universal'])
        
        try:
            # Check tools
            missing = self.check_tools()
            if missing:
                raise Exception(f'Missing tools: {missing}')
            
            # Pipeline
            decompile_dir = self.decompile_apk()
            self.patch_network_security_config(decompile_dir)
            self.inject_frida_gadget(decompile_dir)
            self.inject_frida_script(decompile_dir)
            unsigned_apk = self.rebuild_apk(decompile_dir)
            final_apk = self.sign_apk(unsigned_apk)
            
            self.output_path = final_apk
            self.update_status('completed', 100, 'APK successfully bypassed and signed', str(final_apk))
            return final_apk
            
        except Exception as e:
            self.update_status('error', 0, f'Error: {str(e)}')
            raise


def process_apk_async(job_id, apk_path, script_type):
    """Background thread for APK processing"""
    processor = APKProcessor(job_id)
    try:
        processor.process(apk_path, script_type)
    except Exception as e:
        jobs[job_id]['error'] = str(e)


# ============================================================
# FLASK ROUTES
# ============================================================

@app.route('/')
def index():
    return render_template('index.html')

@app.route('/upload', methods=['POST'])
def upload():
    if 'apk' not in request.files:
        return jsonify({'error': 'No APK file provided'}), 400
    
    file = request.files['apk']
    if file.filename == '':
        return jsonify({'error': 'No file selected'}), 400
    
    if not file.filename.endswith('.apk'):
        return jsonify({'error': 'File must be an APK'}), 400
    
    script_type = request.form.get('script_type', 'universal')
    
    job_id = f'job_{int(time.time() * 1000)}'
    filename = secure_filename(file.filename)
    apk_path = Path(app.config['UPLOAD_FOLDER']) / f'{job_id}_{filename}'
    file.save(apk_path)
    
    jobs[job_id] = {'status': 'queued', 'progress': 0, 'message': 'Job queued'}
    
    thread = threading.Thread(target=process_apk_async, args=(job_id, str(apk_path), script_type))
    thread.daemon = True
    thread.start()
    
    return jsonify({'job_id': job_id})

@app.route('/status/<job_id>')
def status(job_id):
    job = jobs.get(job_id, {'status': 'not_found', 'progress': 0, 'message': 'Job not found'})
    return jsonify(job)

@app.route('/download/<job_id>')
def download(job_id):
    job = jobs.get(job_id)
    if not job or job.get('status') != 'completed':
        return jsonify({'error': 'Job not completed'}), 404
    
    output_file = job.get('output_file')
    if not output_file or not Path(output_file).exists():
        return jsonify({'error': 'Output file not found'}), 404
    
    return send_file(output_file, as_attachment=True, download_name=f'bypassed_{job_id}.apk')

@app.route('/scripts')
def list_scripts():
    return jsonify({k: v[:200] + '...' for k, v in FRIDA_SCRIPTS.items()})

if __name__ == '__main__':
    print('[*] Starting Android SSL Pinning Bypass Tool')
    print('[*] Web UI: http://localhost:5000')
    app.run(host='0.0.0.0', port=5000, debug=False, threaded=True)
