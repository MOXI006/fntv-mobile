import com.fntv.mobile.Sign;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class SigCheck {
    static final String NONCE = "123456";
    static final long TS = 1700000000000L;

    static final String[][] CASES = {
            {"GET", "/v/api/v1/sys/config", "", ""},
            {"GET", "/v/api/v1/play/list", "", ""},
            {"GET", "/v/api/v1/stream/list/abc-123", "before_play=1", ""},
            {"GET", "/v/api/v1/stream/list/abc-123", "", ""},
            {"GET", "/v/api/v1/item/xyz-guid", "", ""},
            {"POST", "/v/api/v1/login", "", "{\"app_name\":\"trimemedia-web\",\"username\":\"admin\",\"password\":\"p@ss%word&x=1\"}"},
            {"POST", "/v/api/v1/item/list", "", "{\"ancestor_guid\":\"lib-1\",\"page\":1,\"page_size\":30}"},
            {"POST", "/v/api/v1/play/play", "", "{\"media_guid\":\"m1\",\"play_type\":0}"},
            {"GET", "/v/api/v1/sys/img/92/17/poster.jpg", "w=200", ""},
            {"GET", "/v/api/v1/item/list", "page=2&page_size=30&ancestor_guid=x", ""},
            {"POST", "/v/api/v1/play/record", "", "{\"media_guid\":\"m1\",\"position\":120,\"duration\":1440,\"state\":1}"},
            {"GET", "/v/api/v1/episode/list/guid-1", "season_guid=undefined&page=1", ""},
    };

    static final String[] URI_CASES = {
            "before_play=1",
            "w=200",
            "a%20b",
            "a+b",
            "100%25",
            "stray%zz",
            "%E5%8D%83%E4%B8%8E%E5%8D%83%E5%AF%BB",
            "%E4%B8%AD%E6%96%87%20mix+plus",
            "",
            "plain",
    };

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "java_out.txt";
        PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(out), "UTF-8"));
        for (int i = 0; i < CASES.length; i++) {
            String method = CASES[i][0];
            String path = CASES[i][1];
            String query = CASES[i][2];
            String body = CASES[i][3];
            String data = Sign.signData(method, query, body);
            String authx = Sign.authx(path, data, NONCE, TS);
            String sign = authx.substring(authx.indexOf("sign=") + 5);
            w.println("CASE " + i + " " + method + " " + path + " data=[" + data + "] sign=" + sign);
        }
        for (int i = 0; i < URI_CASES.length; i++) {
            w.println("UDEC " + i + " [" + Sign.uriDecode(URI_CASES[i]) + "]");
        }
        w.close();
        System.out.println("written " + out);
    }
}
