package com.opb.api;

import android.content.Context;
import android.util.Log;

import com.opb.Prefs;
import com.opb.R;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManagerFactory;

/** Tiny HTTP client with a Bilibili-specific trust store (Android 2.3 lacks the 2025 CA). */
public final class Http {
    private static final String TAG = "BiliHttp";
    public static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static Context app;
    private static volatile long serverOffsetMs;

    private Http() {
    }

    public static void init(Context context) {
        app = context.getApplicationContext();
        Prefs.init(app);
        setupTls();
    }

    private static void setupTls() {
        InputStream in = null;
        try {
            in = app.getResources().openRawResource(R.raw.bili_ca);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            Collection<? extends Certificate> certs = cf.generateCertificates(in);
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            int i = 0;
            for (Certificate c : certs) {
                ks.setCertificateEntry("bili" + (i++), c);
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, tmf.getTrustManagers(), null);
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier(new BiliHostnameVerifier());
        } catch (Throwable e) {
            Log.w(TAG, "TLS init failed; using system trust", e);
        } finally {
            closeQuietly(in);
        }
    }

    /** Checks the certificate SAN/CN itself; some Android 2.3 builds are weak with wildcards. */
    private static final class BiliHostnameVerifier implements HostnameVerifier {
        @Override
        public boolean verify(String host, SSLSession session) {
            try {
                Certificate[] certs = session.getPeerCertificates();
                if (certs == null || certs.length == 0
                        || !(certs[0] instanceof X509Certificate)) {
                    return false;
                }
                X509Certificate cert = (X509Certificate) certs[0];
                Collection<List<?>> sans = cert.getSubjectAlternativeNames();
                if (sans != null) {
                    for (List<?> item : sans) {
                        if (item == null || item.size() < 2) {
                            continue;
                        }
                        Object type = item.get(0);
                        Object value = item.get(1);
                        if (type instanceof Integer && ((Integer) type) == 2
                                && value instanceof String
                                && matches(host, (String) value)) {
                            return true;
                        }
                    }
                }
                String dn = cert.getSubjectX500Principal().getName();
                int cn = dn.indexOf("CN=");
                if (cn >= 0) {
                    int end = dn.indexOf(',', cn);
                    String name = end < 0 ? dn.substring(cn + 3) : dn.substring(cn + 3, end);
                    return matches(host, name);
                }
            } catch (Throwable ignored) {
            }
            return false;
        }

        private boolean matches(String host, String pattern) {
            if (host == null || pattern == null) {
                return false;
            }
            host = host.toLowerCase();
            pattern = pattern.toLowerCase();
            if (pattern.startsWith("*.")) {
                String suffix = pattern.substring(1);
                if (!host.endsWith(suffix) || host.length() <= suffix.length()) {
                    return false;
                }
                String prefix = host.substring(0, host.length() - suffix.length());
                return prefix.length() > 0 && prefix.indexOf('.') < 0;
            }
            return host.equals(pattern);
        }
    }

    /** Server-corrected Unix time in seconds (guards against a wrong device clock). */
    public static long nowSeconds() {
        return (System.currentTimeMillis() + serverOffsetMs) / 1000L;
    }

    public static long serverOffsetMs() {
        return serverOffsetMs;
    }

    public static final class Result {
        public int code;
        public byte[] data = new byte[0];
        public Map<String, List<String>> headers;

        public String text() {
            try {
                return new String(data, "UTF-8");
            } catch (Exception e) {
                return "";
            }
        }
    }

    public static Result get(String url) throws IOException {
        return get(url, null);
    }

    public static Result get(String url, String referer) throws IOException {
        return get(url, referer, null);
    }

    public static Result get(String url, String referer, Map<String, String> extraHeaders)
            throws IOException {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Referer", referer == null ? "https://www.bilibili.com/" : referer);
            conn.setRequestProperty("Accept", "application/json, text/plain, */*");
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.5");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Origin", "https://www.bilibili.com");
            conn.setRequestProperty("Sec-Fetch-Site", "same-site");
            conn.setRequestProperty("Sec-Fetch-Mode", "cors");
            conn.setRequestProperty("Sec-Fetch-Dest", "empty");
            conn.setRequestProperty("x-bili-locale-json",
                    "{\"c_locale\":{\"language\":\"zh\",\"script\":\"Hans\"},\"always_translate\":false}");
            conn.setRequestProperty("x-bili-device-req-json",
                    "{\"platform\":\"web\",\"device\":\"pc\",\"spmid\":\"333.1387\",\"mobi_app\":\"web_cn\"}");
            conn.setRequestProperty("Connection", "keep-alive");
            if (extraHeaders != null) {
                for (Map.Entry<String, String> e : extraHeaders.entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            String cookie = Prefs.getCookieHeader();
            if (cookie.length() > 0) {
                conn.setRequestProperty("Cookie", cookie);
            }
            int code = conn.getResponseCode();
            String date = conn.getHeaderField("Date");
            if (date != null) {
                try {
                    SimpleDateFormat f = new SimpleDateFormat(
                            "EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
                    Date d = f.parse(date);
                    serverOffsetMs = d.getTime() - System.currentTimeMillis();
                } catch (Exception ignored) {
                }
            }
            Result r = new Result();
            r.code = code;
            r.headers = conn.getHeaderFields();
            InputStream raw = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (raw != null) {
                String enc = conn.getContentEncoding();
                if (enc != null && enc.toLowerCase().contains("gzip")) {
                    in = new GZIPInputStream(raw);
                } else {
                    in = raw;
                }
                r.data = readAll(in);
            }
            if (code >= 400) {
                String msg = new String(r.data, "UTF-8");
                if (msg.length() > 200) {
                    msg = msg.substring(0, 200);
                }
                throw new IOException("HTTP " + code + " " + msg);
            }
            return r;
        } finally {
            closeQuietly(in);
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** application/x-www-form-urlencoded POST for history reporting. */
    public static Result postForm(String url, Map<String, String> params, String referer)
            throws IOException {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            StringBuilder body = new StringBuilder();
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (body.length() > 0) {
                    body.append('&');
                }
                body.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=')
                        .append(URLEncoder.encode(e.getValue() == null ? "" : e.getValue(),
                                "UTF-8"));
            }
            byte[] data = body.toString().getBytes("UTF-8");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(data.length);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Referer", referer == null ? "https://www.bilibili.com/" : referer);
            conn.setRequestProperty("Origin", "https://www.bilibili.com");
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json, text/plain, */*");
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
            conn.setRequestProperty("Accept-Encoding", "identity");
            String cookie = Prefs.getCookieHeader();
            if (cookie.length() > 0) {
                conn.setRequestProperty("Cookie", cookie);
            }
            OutputStream out = conn.getOutputStream();
            out.write(data);
            out.flush();
            out.close();
            int code = conn.getResponseCode();
            Result r = new Result();
            r.code = code;
            r.headers = conn.getHeaderFields();
            InputStream raw = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (raw != null) {
                in = raw;
                r.data = readAll(in);
            }
            if (code >= 400) {
                throw new IOException("HTTP " + code + " " + new String(r.data, "UTF-8"));
            }
            return r;
        } finally {
            closeQuietly(in);
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static String getText(String url, String referer) throws IOException {
        return get(url, referer).text();
    }

    public static byte[] getBytes(String url, String referer) throws IOException {
        return get(url, referer).data;
    }

    /** Streaming GET for images. Caller must close the returned stream. */
    public static InputStream openStream(final String url, final String referer) throws IOException {
        final HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Referer", referer == null ? "https://www.bilibili.com/" : referer);
        conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");
        conn.setRequestProperty("Accept-Encoding", "identity");
        int code = conn.getResponseCode();
        if (code >= 400) {
            conn.disconnect();
            throw new IOException("HTTP " + code);
        }
        InputStream in = conn.getInputStream();
        return new FilterInputStream(in) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    conn.disconnect();
                }
            }
        };
    }

    /** Public host GET (GitHub) using the system trust store, not the Bili-only trust store. */
    public static Result getExternal(String url) throws IOException {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            if (conn instanceof HttpsURLConnection) {
                HttpsURLConnection https = (HttpsURLConnection) conn;
                try {
                    SSLContext context = SSLContext.getInstance("TLS");
                    context.init(null, null, null);
                    https.setSSLSocketFactory(new Tls12SocketFactory(
                            context.getSocketFactory()));
                    https.setHostnameVerifier(HttpsURLConnection.getDefaultHostnameVerifier());
                } catch (Exception ignored) {
                }
            }
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/vnd.github+json, application/json, */*");
            conn.setRequestProperty("Referer", "https://github.com/");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            int code = conn.getResponseCode();
            in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            Result r = new Result();
            r.code = code;
            r.headers = conn.getHeaderFields();
            r.data = in == null ? new byte[0] : readAll(in);
            if (code >= 400) {
                throw new IOException("HTTP " + code);
            }
            return r;
        } finally {
            closeQuietly(in);
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static final class Tls12SocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;

        Tls12SocketFactory(SSLSocketFactory delegate) {
            this.delegate = delegate;
        }

        private Socket enable(Socket socket) {
            if (socket instanceof SSLSocket) {
                try {
                    ((SSLSocket) socket).setEnabledProtocols(
                            new String[]{"TLSv1.2", "TLSv1.1", "TLSv1"});
                } catch (Exception ignored) {
                }
            }
            return socket;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose)
                throws IOException {
            return enable(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return enable(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, java.net.InetAddress localHost,
                                   int localPort) throws IOException {
            return enable(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(java.net.InetAddress host, int port) throws IOException {
            return enable(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(java.net.InetAddress address, int port,
                                   java.net.InetAddress localAddress, int localPort)
                throws IOException {
            return enable(delegate.createSocket(address, port, localAddress, localPort));
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (Exception ignored) {
            }
        }
    }
}