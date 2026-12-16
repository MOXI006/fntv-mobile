package com.fntv.mobile;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.util.Log;

import org.json.JSONObject;

public final class Codec {
    private static final String TAG = "FntvCodec";

    private static final int HEVC_MAIN10 = 2;
    private static final int HEVC_MAIN10_HDR10 = 0x1000;
    private static final int HEVC_MAIN10_HDR10PLUS = 0x2000;

    private Codec() {
    }

    public static String probe(String json) {
        try {
            JSONObject o = new JSONObject(json == null ? "{}" : json);
            String vMime = o.optString("video", "");
            int profile = o.optInt("profile", 0);
            int bitDepth = o.optInt("bitdepth", 0);
            int width = o.optInt("width", 0);
            int height = o.optInt("height", 0);
            String aMime = o.optString("audio", "");
            int channels = o.optInt("channels", 0);

            String why = null;
            if (vMime.length() > 0 && !hasVideoDecoder(vMime, profile, bitDepth, width, height)) {
                why = "没有能解 " + describeVideo(vMime, bitDepth) + " 的解码器";
            } else if (aMime.length() > 0 && !hasAudioDecoder(aMime, channels)) {
                why = "没有能解 " + describeAudio(aMime) + " 的音频解码器";
            }
            Log.i(TAG, "probe " + json + " -> " + (why == null ? "ok" : why));
            JSONObject out = new JSONObject();
            out.put("ok", why == null);
            out.put("why", why == null ? "" : why);
            return out.toString();
        } catch (Throwable t) {
            Log.w(TAG, "probe failed: " + t);
            return "{\"ok\":true,\"why\":\"probe failed\"}";
        }
    }

    private static String describeVideo(String mime, int bitDepth) {
        String name = mime;
        if ("video/hevc".equals(mime)) {
            name = "HEVC";
        } else if ("video/avc".equals(mime)) {
            name = "H.264";
        } else if ("video/av01".equals(mime)) {
            name = "AV1";
        } else if ("video/dolby-vision".equals(mime)) {
            name = "杜比视界";
        }
        return bitDepth >= 10 ? name + " " + bitDepth + "bit" : name;
    }

    private static String describeAudio(String mime) {
        if ("audio/truehd".equals(mime)) {
            return "TrueHD";
        }
        if ("audio/vnd.dts".equals(mime)) {
            return "DTS";
        }
        if ("audio/eac3".equals(mime)) {
            return "E-AC3";
        }
        if ("audio/ac3".equals(mime)) {
            return "AC3";
        }
        return mime;
    }

    private static boolean hasVideoDecoder(String mime, int profile, int bitDepth, int w, int h) {
        int width = w > 0 ? w : 1920;
        int height = h > 0 ? h : 1080;
        for (MediaCodecInfo info : decoders(mime)) {
            MediaCodecInfo.CodecCapabilities caps;
            try {
                caps = info.getCapabilitiesForType(mime);
            } catch (Exception e) {
                continue;
            }

            if (bitDepth >= 10 && "video/hevc".equals(mime)
                    && !declaresProfile(caps, HEVC_MAIN10)
                    && !declaresProfile(caps, HEVC_MAIN10_HDR10)
                    && !declaresProfile(caps, HEVC_MAIN10_HDR10PLUS)) {
                continue;
            }
            if (profile > 0 && !declaresProfile(caps, profile)) {
                continue;
            }
            try {
                MediaFormat fmt = MediaFormat.createVideoFormat(mime, Math.max(2, width), Math.max(2, height));
                if (profile > 0) {
                    fmt.setInteger(MediaFormat.KEY_PROFILE, profile);
                }
                if (bitDepth > 8) {
                    fmt.setInteger("bit-depth", bitDepth);
                }
                if (caps.isFormatSupported(fmt)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private static boolean hasAudioDecoder(String mime, int channels) {
        for (MediaCodecInfo info : decoders(mime)) {
            try {
                MediaFormat fmt = MediaFormat.createAudioFormat(mime, 48000, Math.max(1, channels));
                if (info.getCapabilitiesForType(mime).isFormatSupported(fmt)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private static boolean declaresProfile(MediaCodecInfo.CodecCapabilities caps, int profile) {
        if (caps.profileLevels == null) {
            return false;
        }
        for (MediaCodecInfo.CodecProfileLevel pl : caps.profileLevels) {
            if (pl.profile == profile) {
                return true;
            }
        }
        return false;
    }

    private static java.util.List<MediaCodecInfo> decoders(String mime) {
        java.util.List<MediaCodecInfo> out = new java.util.ArrayList<MediaCodecInfo>();
        MediaCodecInfo[] all;
        try {
            all = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
        } catch (Throwable t) {
            Log.w(TAG, "getCodecInfos: " + t);
            return out;
        }
        for (MediaCodecInfo info : all) {
            if (info.isEncoder()) {
                continue;
            }
            for (String t : info.getSupportedTypes()) {
                if (t.equalsIgnoreCase(mime)) {
                    out.add(info);
                    break;
                }
            }
        }
        return out;
    }
}
