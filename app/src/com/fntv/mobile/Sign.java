package com.fntv.mobile;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public final class Sign {
    private static final String API_KEY = "NDzZTVxnRKP8Z0jXg1VAMonaG8akvh";
    private static final String API_SECRET = "16CCEB3D-AB42-077D-36A1-F355324E4237";
    private static final Random RND = new Random();

    private Sign() {
    }

    public static String md5(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest((text == null ? "" : text).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                int v = b & 0xFF;
                if (v < 16) {
                    sb.append('0');
                }
                sb.append(Integer.toHexString(v));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static String authx(String path, String signatureData) {
        return authx(path, signatureData,
                String.valueOf(100000 + RND.nextInt(900000)),
                System.currentTimeMillis());
    }

    public static String authx(String path, String signatureData, String nonce, long timestamp) {
        String dataMd5 = md5(signatureData == null ? "" : signatureData);
        String raw = API_KEY + "_" + path + "_" + nonce + "_" + timestamp + "_" + dataMd5 + "_" + API_SECRET;
        return "nonce=" + nonce + "&timestamp=" + timestamp + "&sign=" + md5(raw);
    }

    public static String authxWithSecret(String path, String signatureData, String secret) {
        String nonce = String.valueOf(100000 + RND.nextInt(900000));
        long timestamp = System.currentTimeMillis();
        String dataMd5 = md5(signatureData == null ? "" : signatureData);
        String raw = API_KEY + "_" + path + "_" + nonce + "_" + timestamp + "_" + dataMd5 + "_" + secret;
        return "nonce=" + nonce + "&timestamp=" + timestamp + "&sign=" + md5(raw);
    }

    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((text == null ? "" : text).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                int v = b & 0xFF;
                if (v < 16) {
                    sb.append('0');
                }
                sb.append(Integer.toHexString(v));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static String signData(String method, String query, String bodyStr) {
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            return uriDecode(bodyStr == null ? "" : bodyStr);
        }
        if (query == null || query.length() == 0) {
            return "";
        }

        TreeMap<String, String> map = new TreeMap<String, String>();
        String[] parts = query.split("&");
        for (String part : parts) {
            if (part.length() == 0) {
                continue;
            }
            int i = part.indexOf('=');
            String k = i >= 0 ? part.substring(0, i) : part;
            String v = i >= 0 ? part.substring(i + 1) : "";
            if ("undefined".equals(v) || "null".equals(v)) {
                continue;
            }
            map.put(uriDecode(k), uriDecode(v));
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    public static String uriDecode(String s) {
        if (s == null || s.length() == 0) {
            return "";
        }
        byte[] raw;
        try {
            raw = s.getBytes("UTF-8");
        } catch (Exception e) {
            return s;
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream(raw.length);
        int i = 0;
        while (i < raw.length) {
            byte b = raw[i];
            if (b == '%' && i + 2 < raw.length && isHex(raw[i + 1]) && isHex(raw[i + 2])) {
                bos.write((hexVal(raw[i + 1]) << 4) | hexVal(raw[i + 2]));
                i += 3;
            } else {
                bos.write(b);
                i++;
            }
        }
        try {
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private static boolean isHex(byte b) {
        return (b >= '0' && b <= '9') || (b >= 'a' && b <= 'f') || (b >= 'A' && b <= 'F');
    }

    private static int hexVal(byte b) {
        if (b >= '0' && b <= '9') {
            return b - '0';
        }
        if (b >= 'a' && b <= 'f') {
            return b - 'a' + 10;
        }
        return b - 'A' + 10;
    }
}
