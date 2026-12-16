package com.fntv.mobile;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Cast {
    private static final String TAG = "FntvCast";

    private static final android.os.Handler MAIN =
            new android.os.Handler(android.os.Looper.getMainLooper());

    private static final String SSDP_ADDR = "239.255.255.250";
    private static final int SSDP_PORT = 1900;
    private static final String ST_RENDERER = "urn:schemas-upnp-org:device:MediaRenderer:1";
    private static final String AVT = "urn:schemas-upnp-org:service:AVTransport:1";

    public static class Device {
        public String name = "";
        public String model = "";
        public String location = "";
        public String controlUrl = "";

        @Override
        public String toString() {
            String n = name.length() > 0 ? name : "未知设备";
            return model.length() > 0 ? n + "（" + model + "）" : n;
        }
    }

    public interface DiscoverCallback {
        void onResult(List<Device> devices, String error);
    }

    private Cast() {
    }

    public static void discover(final Context ctx, final DiscoverCallback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Device> out = new ArrayList<Device>();
                String error = null;
                WifiManager.MulticastLock lock = null;
                DatagramSocket sock = null;
                try {
                    WifiManager wm = (WifiManager) ctx.getApplicationContext()
                            .getSystemService(Context.WIFI_SERVICE);
                    if (wm != null) {
                        lock = wm.createMulticastLock("fntv-cast");
                        lock.setReferenceCounted(false);
                        lock.acquire();
                    }

                    sock = new DatagramSocket();
                    sock.setSoTimeout(900);

                    String msg = "M-SEARCH * HTTP/1.1\r\n"
                            + "HOST: " + SSDP_ADDR + ":" + SSDP_PORT + "\r\n"
                            + "MAN: \"ssdp:discover\"\r\n"
                            + "MX: 2\r\n"
                            + "ST: " + ST_RENDERER + "\r\n"
                            + "\r\n";
                    byte[] buf = msg.getBytes("UTF-8");
                    InetAddress group = InetAddress.getByName(SSDP_ADDR);

                    for (int i = 0; i < 2; i++) {
                        sock.send(new DatagramPacket(buf, buf.length, group, SSDP_PORT));
                    }

                    Map<String, String> locations = new LinkedHashMap<String, String>();
                    long deadline = System.currentTimeMillis() + 3000;
                    byte[] in = new byte[4096];
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            DatagramPacket p = new DatagramPacket(in, in.length);
                            sock.receive(p);
                            String resp = new String(p.getData(), 0, p.getLength(), "UTF-8");
                            String loc = header(resp, "location");
                            if (loc != null && loc.length() > 0 && !locations.containsKey(loc)) {
                                locations.put(loc, resp);
                            }
                        } catch (java.net.SocketTimeoutException te) {
                        }
                    }

                    for (String loc : locations.keySet()) {
                        Device d = describe(loc);
                        if (d != null && d.controlUrl.length() > 0) {
                            out.add(d);
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "discover: " + e);
                    error = e.getMessage();
                } finally {
                    if (sock != null) {
                        sock.close();
                    }
                    if (lock != null && lock.isHeld()) {
                        lock.release();
                    }
                }
                final List<Device> done = out;
                final String err = error;
                if (cb != null) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(done, err);
                        }
                    });
                }
            }
        }, "fntv-cast-discover").start();
    }

    private static String header(String resp, String key) {
        String[] lines = resp.split("\r?\n");
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase(key)) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }

    private static Device describe(String location) {
        try {
            String xml = httpGet(location);
            XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
            p.setInput(new ByteArrayInputStream(xml.getBytes("UTF-8")), "UTF-8");

            Device d = new Device();
            d.location = location;
            String base = baseOf(location);

            String inService = "";
            String serviceType = "";
            String controlUrl = "";
            String lastTag = "";

            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    lastTag = p.getName();
                    if ("service".equalsIgnoreCase(lastTag)) {
                        serviceType = "";
                        controlUrl = "";
                        inService = "service";
                    }
                } else if (ev == XmlPullParser.TEXT) {
                    String t = p.getText() == null ? "" : p.getText().trim();
                    if (t.length() > 0) {
                        if ("friendlyName".equalsIgnoreCase(lastTag) && d.name.length() == 0) {
                            d.name = t;
                        } else if ("modelName".equalsIgnoreCase(lastTag) && d.model.length() == 0) {
                            d.model = t;
                        } else if ("service".equals(inService)) {
                            if ("serviceType".equalsIgnoreCase(lastTag)) {
                                serviceType = t;
                            } else if ("controlURL".equalsIgnoreCase(lastTag)) {
                                controlUrl = t;
                            }
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    if ("service".equalsIgnoreCase(p.getName())) {
                        if (serviceType.contains("AVTransport") && controlUrl.length() > 0
                                && d.controlUrl.length() == 0) {
                            d.controlUrl = absolute(base, controlUrl);
                        }
                        inService = "";
                    }
                    lastTag = "";
                }
                ev = p.next();
            }
            return d;
        } catch (Exception e) {
            Log.d(TAG, "describe fail " + location + ": " + e);
            return null;
        }
    }

    private static String baseOf(String url) {
        try {
            URL u = new URL(url);
            String path = u.getPath();
            int slash = path == null ? -1 : path.lastIndexOf('/');
            String dir = slash >= 0 ? path.substring(0, slash + 1) : "/";
            return u.getProtocol() + "://" + u.getHost()
                    + (u.getPort() > 0 ? ":" + u.getPort() : "") + dir;
        } catch (Exception e) {
            return url;
        }
    }

    private static String absolute(String base, String rel) {
        if (rel.startsWith("http://") || rel.startsWith("https://")) {
            return rel;
        }
        if (rel.startsWith("/")) {
            try {
                URL u = new URL(base);
                return u.getProtocol() + "://" + u.getHost()
                        + (u.getPort() > 0 ? ":" + u.getPort() : "") + rel;
            } catch (Exception e) {
                return base + rel;
            }
        }
        return base + rel;
    }

    public static void play(Device d, String mediaUrl, String title) throws Exception {
        String didl = didl(title, mediaUrl);
        soap(d.controlUrl, "SetAVTransportURI",
                "<InstanceID>0</InstanceID>"
                        + "<CurrentURI>" + escape(mediaUrl) + "</CurrentURI>"
                        + "<CurrentURIMetaData>" + escape(didl) + "</CurrentURIMetaData>");
        soap(d.controlUrl, "Play",
                "<InstanceID>0</InstanceID><Speed>1</Speed>");
    }

    public static void pause(Device d) throws Exception {
        soap(d.controlUrl, "Pause", "<InstanceID>0</InstanceID>");
    }

    public static void stop(Device d) throws Exception {
        soap(d.controlUrl, "Stop", "<InstanceID>0</InstanceID>");
    }

    private static String didl(String title, String url) {
        String t = escape(title == null ? "" : title);
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\""
                + " xmlns:dc=\"http://purl.org/dc/elements/1.1/\""
                + " xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">"
                + "<item id=\"0\" parentID=\"-1\" restricted=\"1\">"
                + "<dc:title>" + t + "</dc:title>"
                + "<upnp:class>object.item.videoItem</upnp:class>"
                + "<res protocolInfo=\"http-get:*:video/mp4:*\">" + escape(url) + "</res>"
                + "</item></DIDL-Lite>";
    }

    private static void soap(String controlUrl, String action, String body) throws Exception {
        String envelope = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\""
                + " s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:" + action + " xmlns:u=\"" + AVT + "\">"
                + body
                + "</u:" + action + "></s:Body></s:Envelope>";

        HttpURLConnection c = (HttpURLConnection) new URL(controlUrl).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        c.setRequestProperty("SOAPACTION", "\"" + AVT + "#" + action + "\"");
        OutputStream os = c.getOutputStream();
        os.write(envelope.getBytes("UTF-8"));
        os.flush();
        os.close();
        int code = c.getResponseCode();
        if (code >= 400) {
            InputStream err = c.getErrorStream();
            String detail = err == null ? "" : readAll(err);
            throw new Exception("电视拒绝了指令（HTTP " + code + "）" + firstLine(detail));
        }
    }

    private static String firstLine(String s) {
        if (s == null || s.length() == 0) {
            return "";
        }
        int idx = s.indexOf('\n');
        String line = idx > 0 ? s.substring(0, idx) : s;
        return line.length() > 80 ? line.substring(0, 80) : line;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        InputStream in = c.getInputStream();
        String s = readAll(in);
        in.close();
        c.disconnect();
        return s;
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            sb.append(line).append('\n');
        }
        r.close();
        return sb.toString();
    }

    public static String lanIp() {
        try {
            List<String> candidates = new ArrayList<String>();
            Enumeration<NetworkInterface> nifs = NetworkInterface.getNetworkInterfaces();
            while (nifs != null && nifs.hasMoreElements()) {
                NetworkInterface nif = nifs.nextElement();
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a.isLoopbackAddress() || a.getAddress().length != 4) {
                        continue;
                    }
                    String ip = a.getHostAddress();
                    if (ip.startsWith("169.254.")) {
                        continue;
                    }

                    if (ip.startsWith("192.168.") || ip.startsWith("10.")
                            || ip.startsWith("172.16.") || ip.startsWith("172.17.")
                            || ip.startsWith("172.18.") || ip.startsWith("172.19.")
                            || ip.startsWith("172.2") || ip.startsWith("172.3")) {
                        candidates.add(0, ip);
                    } else {
                        candidates.add(ip);
                    }
                }
            }
            if (!candidates.isEmpty()) {
                return candidates.get(0);
            }
        } catch (Exception e) {
            Log.w(TAG, "lanIp: " + e);
        }
        return "";
    }

    public static List<Device> emptyList() {
        return Collections.emptyList();
    }
}
