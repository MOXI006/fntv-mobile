import com.fntv.mobile.Subtitle;

import java.util.List;

public class SubCheck {
    private static int pass;
    private static int fail;

    public static void main(String[] args) {
        testSrt();
        testSrtCrlf();
        testAss();
        testAssBilingual();
        testVtt();
        testEmpty();

        System.out.println();
        System.out.println("通过 " + pass + " / " + (pass + fail));
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void testSrt() {
        String srt = "1\n"
                + "00:00:01,000 --> 00:00:04,500\n"
                + "第一条字幕\n"
                + "\n"
                + "2\n"
                + "00:00:05,000 --> 00:00:08,000\n"
                + "第二条\n"
                + "换行第二行\n"
                + "\n"
                + "3\n"
                + "00:01:10,250 --> 00:01:12,000\n"
                + "<i>带标签的字幕</i>\n";
        List<Subtitle.Cue> cues = Subtitle.parse(srt, "srt");
        check("SRT 条数", cues.size() == 3, "实际 " + cues.size());
        if (cues.size() == 3) {
            check("SRT 首条开始", cues.get(0).startMs == 1000, "" + cues.get(0).startMs);
            check("SRT 首条结束", cues.get(0).endMs == 4500, "" + cues.get(0).endMs);
            check("SRT 首条文本", cues.get(0).text.equals("第一条字幕"), cues.get(0).text);
            check("SRT 多行", cues.get(1).text.equals("第二条\n换行第二行"), cues.get(1).text);
            check("SRT 去标签", cues.get(2).text.equals("带标签的字幕"), cues.get(2).text);
            check("SRT 末条时间", cues.get(2).startMs == 70250, "" + cues.get(2).startMs);
        }
    }

    private static void testSrtCrlf() {
        String srt = "1\r\n00:00:02,000 --> 00:00:03,000\r\nWindows 换行\r\n\r\n";
        List<Subtitle.Cue> cues = Subtitle.parse(srt, "");
        check("CRLF 条数", cues.size() == 1, "实际 " + cues.size());
        if (!cues.isEmpty()) {
            check("CRLF 文本", cues.get(0).text.equals("Windows 换行"), cues.get(0).text);
            check("CRLF 时间", cues.get(0).startMs == 2000, "" + cues.get(0).startMs);
        }
    }

    private static void testAss() {
        String ass = "[Script Info]\n"
                + "Title: test\n"
                + "ScriptType: v4.00+\n"
                + "\n"
                + "[V4+ Styles]\n"
                + "Format: Name, Fontname, Fontsize, PrimaryColour\n"
                + "Style: Default,Arial,20,&H00FFFFFF\n"
                + "\n"
                + "[Events]\n"
                + "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n"
                + "Dialogue: 0,0:00:01.50,0:00:04.00,Default,,0,0,0,,{\\an8}这是 ASS 字幕\n"
                + "Dialogue: 0,0:00:05.00,0:00:07.00,Default,,0,0,0,,含逗号, 也要完整\n";
        List<Subtitle.Cue> cues = Subtitle.parse(ass, "ass");
        check("ASS 条数", cues.size() == 2, "实际 " + cues.size());
        if (cues.size() == 2) {
            check("ASS 首条开始", cues.get(0).startMs == 1500, "" + cues.get(0).startMs);
            check("ASS 首条结束", cues.get(0).endMs == 4000, "" + cues.get(0).endMs);
            check("ASS 去特效标签", cues.get(0).text.equals("这是 ASS 字幕"), cues.get(0).text);
            check("ASS 保留逗号", cues.get(1).text.equals("含逗号, 也要完整"), cues.get(1).text);
        }
    }

    private static void testAssBilingual() {
        String ass = "[Events]\n"
                + "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n"
                + "Dialogue: 0,0:00:10.00,0:00:12.00,Default,,0,0,0,,日本語のセリフ\n"
                + "Dialogue: 0,0:00:10.00,0:00:12.00,Default,,0,0,0,,中文字幕\\N第二行\n";
        List<Subtitle.Cue> cues = Subtitle.parse(ass, "ass");
        check("双语 ASS 条数", cues.size() == 2, "实际 " + cues.size());
        if (cues.size() == 2) {
            check("双语重叠同时间", cues.get(0).startMs == cues.get(1).startMs,
                    cues.get(0).startMs + " vs " + cues.get(1).startMs);
            check("ASS \\N 转换行", cues.get(1).text.equals("中文字幕\n第二行"), cues.get(1).text);
        }
    }

    private static void testVtt() {
        String vtt = "WEBVTT\n"
                + "\n"
                + "00:00:01.000 --> 00:00:03.000\n"
                + "WebVTT 第一条\n"
                + "\n"
                + "00:01:00.500 --> 00:01:02.000\n"
                + "<c.yellow>着色</c>\n";
        List<Subtitle.Cue> cues = Subtitle.parse(vtt, "vtt");
        check("VTT 条数", cues.size() == 2, "实际 " + cues.size());
        if (cues.size() == 2) {
            check("VTT 时间", cues.get(1).startMs == 60500, "" + cues.get(1).startMs);
            check("VTT 去标签", cues.get(1).text.equals("着色"), cues.get(1).text);
        }
    }

    private static void testEmpty() {
        check("空内容", Subtitle.parse("", "srt").isEmpty(), "非空");
        check("null 内容", Subtitle.parse(null, null).isEmpty(), "非空");
        check("乱码内容", Subtitle.parse("这不是字幕", "srt").isEmpty(), "非空");
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + name);
        } else {
            fail++;
            System.out.println("  FAIL " + name + "  → " + detail);
        }
    }
}
