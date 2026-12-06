package com.opb.player;

import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Localhost HTTP relay for MediaPlayer. Adds headers and supports Range requests. */
public class LocalProxy {
    private static final String TAG = "LocalProxy";

    private final ServerSocket server;
    private final String token;
    private final List<String> upstreams;
    private volatile boolean running = true;
    private Thread acceptThread;

    public LocalProxy(List<String> urls) throws IOException {
        ArrayList<String> clean = new ArrayList<String>();
        for (String u : urls) {
            if (u != null && u.length() > 0 && !clean.contains(u)) {
                clean.add(u);
            }
        }
        if (clean.isEmpty()) {
            throw new IOException("no upstream");
        }
        upstreams = clean;
        token = Long.toHexString(new Random().nextLong());
        server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop();
            }
        }, "bili-proxy");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    public String getUrl() {
        return "http://127.0.0.1:" + server.getLocalPort() + "/v/" + token;
    }

    public void stop() {
        running = false;
        try {
            server.close();
        } catch (Exception ignored) {
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                final Socket socket = server.accept();
                Thread t = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        handle(socket);
                    }
                }, "bili-proxy-conn");
                t.setDaemon(true);
                t.start();
            } catch (Exception e) {
                if (running) {
                    Log.w(TAG, "accept failed", e);
                }
                break;
            }
        }
    }

    private void handle(Socket socket) {
        InputStream rawIn = null;
        OutputStream out = null;
        HttpURLConnection conn = null;
        try {
            socket.setSoTimeout(20000);
            rawIn = new BufferedInputStream(socket.getInputStream());
            String request = readLine(rawIn);
            if (request == null) {
                return;
            }
            String[] parts = request.split(" ");
            if (parts.length < 2) {
                return;
            }
            String method = parts[0];
            String path = parts[1];
            Map<String, String> headers = new HashMap<String, String>();
            String line;
            while ((line = readLine(rawIn)) != null && line.length() > 0) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).trim().toLowerCase(Locale.US),
                            line.substring(colon + 1).trim());
                }
            }
            if (!path.startsWith("/v/" + token)) {
                sendError(socket, 404, "not found");
                return;
            }
            String range = headers.get("range");
            int code = 0;
            IOException last = null;
            for (String upstream : upstreams) {
                try {
                    conn = (HttpURLConnection) new URL(upstream).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent",
                            "Mozilla/5.0 (Linux; U; Android 2.3.7; zh-cn) AppleWebKit/533.1");
                    conn.setRequestProperty("Referer", "https://www.bilibili.com/");
                    conn.setRequestProperty("Accept", "*/*");
                    conn.setRequestProperty("Connection", "close");
                    if (range != null) {
                        conn.setRequestProperty("Range", range);
                    }
                    code = conn.getResponseCode();
                    if (code >= 400) {
                        last = new IOException("HTTP " + code);
                        conn.disconnect();
                        conn = null;
                        continue;
                    }
                    break;
                } catch (IOException e) {
                    last = e;
                    if (conn != null) {
                        conn.disconnect();
                        conn = null;
                    }
                }
            }
            if (conn == null) {
                sendError(socket, 502, last == null ? "bad gateway" : last.getMessage());
                return;
            }
            socket.setSoTimeout(0);
            out = new BufferedOutputStream(socket.getOutputStream(), 16384);
            StringBuilder head = new StringBuilder();
            head.append("HTTP/1.1 ").append(code).append(' ')
                    .append(code == 206 ? "Partial Content" : code == 200 ? "OK" : "OK")
                    .append("\r\n");
            String contentType = conn.getHeaderField("Content-Type");
            if (contentType == null || contentType.toLowerCase(Locale.US).contains("octet-stream")) {
                contentType = "video/mp4";
            }
            head.append("Content-Type: ").append(contentType).append("\r\n");
            copyHeader(conn, head, "Content-Length", null);
            copyHeader(conn, head, "Content-Range", null);
            copyHeader(conn, head, "ETag", null);
            copyHeader(conn, head, "Last-Modified", null);
            String accept = conn.getHeaderField("Accept-Ranges");
            head.append("Accept-Ranges: ").append(accept == null ? "bytes" : accept).append("\r\n");
            head.append("Connection: close\r\n\r\n");
            out.write(head.toString().getBytes("ISO-8859-1"));
            if ("HEAD".equalsIgnoreCase(method)) {
                out.flush();
                return;
            }
            InputStream in = conn.getInputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                out.flush();
            }
        } catch (Exception e) {
            Log.w(TAG, "handle failed", e);
            try {
                if (out == null) {
                    sendError(socket, 502, "proxy error");
                }
            } catch (Exception ignored) {
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
            try {
                if (out != null) {
                    out.close();
                }
            } catch (Exception ignored) {
            }
            try {
                if (rawIn != null) {
                    rawIn.close();
                }
            } catch (Exception ignored) {
            }
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void copyHeader(HttpURLConnection conn, StringBuilder out, String name, String def) {
        String v = conn.getHeaderField(name);
        if (v == null) {
            v = def;
        }
        if (v != null) {
            out.append(name).append(": ").append(v).append("\r\n");
        }
    }

    private void sendError(Socket socket, int code, String message) throws IOException {
        OutputStream out = socket.getOutputStream();
        byte[] body = ("proxy error: " + message).getBytes("UTF-8");
        String head = "HTTP/1.1 " + code + " Error\r\nContent-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes("ISO-8859-1"));
        out.write(body);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
        int c;
        int last = -1;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                buf.write(c);
            }
            if (buf.size() > 8192) {
                break;
            }
            last = c;
        }
        if (c == -1 && buf.size() == 0) {
            return null;
        }
        if (last == -1 && buf.size() == 0) {
            return null;
        }
        return buf.toString("ISO-8859-1");
    }
}