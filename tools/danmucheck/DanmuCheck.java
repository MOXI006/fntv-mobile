import com.fntv.mobile.DanmuManager;
import com.fntv.mobile.DanmuView;

import java.util.List;

public class DanmuCheck {
    private static int pass;
    private static int fail;

    public static void main(String[] args) throws Exception {
        testNormal();
        testFlatFormat();
        testArrayRoot();
        testEmptyAndBad();
        testEpisodeNumber();

        System.out.println();
        System.out.println("通过 " + pass + " / " + (pass + fail));
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void testNormal() throws Exception {
        String json = "{\"count\":3,\"comments\":["
                + "{\"cid\":1,\"m\":\"前方高能\",\"p\":\"12.5,1,16777215,abc\"},"
                + "{\"cid\":2,\"m\":\"底部弹幕\",\"p\":\"30.25,4,16711680,def\"},"
                + "{\"cid\":3,\"m\":\"顶部弹幕\",\"p\":\"45,5,255,ghi\"}"
                + "]}";
        List<DanmuView.DanmuComment> list = DanmuManager.parseComments(json, 50000);
        check("标准格式 条数", list.size() == 3, "实际 " + list.size());
        if (list.size() == 3) {
            check("时间解析", Math.abs(list.get(0).time - 12.5f) < 0.001f, "" + list.get(0).time);
            check("文本解析", list.get(0).text.equals("前方高能"), list.get(0).text);
            check("白色", list.get(0).color == 0xFFFFFFFF, hex(list.get(0).color));
            check("滚动模式", list.get(0).type == 1, "" + list.get(0).type);
            check("底部模式", list.get(1).type == 4, "" + list.get(1).type);
            check("红色", list.get(1).color == 0xFFFF0000, hex(list.get(1).color));
            check("顶部模式", list.get(2).type == 5, "" + list.get(2).type);
            check("蓝色", list.get(2).color == 0xFF0000FF, hex(list.get(2).color));
        }
    }

    private static void testFlatFormat() throws Exception {
        String json = "[{\"m\":\"扁平格式\",\"t\":\"8.5\",\"c\":65280}]";
        List<DanmuView.DanmuComment> list = DanmuManager.parseComments(json, 50000);
        check("扁平格式 条数", list.size() == 1, "实际 " + list.size());
        if (list.size() == 1) {
            check("扁平格式 时间", Math.abs(list.get(0).time - 8.5f) < 0.001f, "" + list.get(0).time);
            check("扁平格式 颜色", list.get(0).color == 0xFF00FF00, hex(list.get(0).color));
            check("扁平格式 模式", list.get(0).type == 1, "" + list.get(0).type);
        }
    }

    private static void testArrayRoot() throws Exception {
        String json = "[{\"m\":\"数组根\",\"p\":\"1,1,16777215\"}]";
        List<DanmuView.DanmuComment> list = DanmuManager.parseComments(json, 50000);
        check("数组根 条数", list.size() == 1, "实际 " + list.size());
    }

    private static void testEmptyAndBad() throws Exception {
        check("空字符串", DanmuManager.parseComments("", 100).isEmpty(), "非空");
        check("null", DanmuManager.parseComments(null, 100).isEmpty(), "非空");
        check("无 comments 字段", DanmuManager.parseComments("{\"count\":0}", 100).isEmpty(), "非空");
        check("空数组", DanmuManager.parseComments("{\"comments\":[]}", 100).isEmpty(), "非空");

        List<DanmuView.DanmuComment> list = DanmuManager.parseComments(
                "{\"comments\":[{\"m\":\"\",\"p\":\"1,1,0\"},{\"m\":\"有内容\",\"p\":\"2,1,0\"}]}", 100);
        check("丢弃空文本", list.size() == 1, "实际 " + list.size());

        List<DanmuView.DanmuComment> l2 = DanmuManager.parseComments(
                "{\"comments\":[{\"m\":\"x\",\"p\":\"1,7,0\"}]}", 100);
        check("未知模式归一", l2.get(0).type == 1, "" + l2.get(0).type);

        StringBuilder sb = new StringBuilder("{\"comments\":[");
        for (int i = 0; i < 500; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"m\":\"弹幕").append(i).append("\",\"p\":\"").append(i).append(",1,0\"}");
        }
        sb.append("]}");
        List<DanmuView.DanmuComment> l3 = DanmuManager.parseComments(sb.toString(), 50);
        check("上限稀疏", l3.size() <= 60 && l3.size() >= 30, "实际 " + l3.size());
    }

    private static void testEpisodeNumber() {
        check("E03 提取", DanmuManager.epNumberOf("Show.E03.1080p.mkv") == 3,
                "" + DanmuManager.epNumberOf("Show.E03.1080p.mkv"));
        check("e12 提取", DanmuManager.epNumberOf("show e12") == 12,
                "" + DanmuManager.epNumberOf("show e12"));
        check("第5集 提取", DanmuManager.epNumberOf("第5集 决战") == 5,
                "" + DanmuManager.epNumberOf("第5集 决战"));
        check("无集号", DanmuManager.epNumberOf("进击的巨人") == 0,
                "" + DanmuManager.epNumberOf("进击的巨人"));
        check("null 安全", DanmuManager.epNumberOf(null) == 0, "非 0");
        check("第 12 话", DanmuManager.epNumberOf("第 12 话") == 12,
                "" + DanmuManager.epNumberOf("第 12 话"));
    }

    private static String hex(int v) {
        return String.format("0x%08X", v);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + name);
        } else {
            fail++;
            System.out.println("  FAIL " + name + "  -> " + detail);
        }
    }
}
