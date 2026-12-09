import mark.notification.CodePattern;

import java.util.List;

/**
 * 取件码规则的正经单测：直接 import 仓库里的 CodePattern，测的就是跑在手机上的那份代码。
 *
 * 对比 _test_regex/TestCode.java（已作废）：那份把正则和 readable 复制粘贴了一遍，
 * 改正则它照样全绿，测不出任何东西。
 *
 * 编译：
 *   bash test/run.sh
 * 或手动：
 *   javac -encoding UTF-8 -d out src/mark/notification/CodePattern.java \
 *         test/CodePatternTest.java
 *   java -Dfile.encoding=UTF-8 -cp out CodePatternTest
 */
public class CodePatternTest {

    static int pass = 0, fail = 0;

    static void t(String body, String expect) {
        List<String> got = CodePattern.extractCodes(body);
        String flat = String.join(" | ", got);
        boolean ok = flat.equals(expect);
        if (ok) pass++; else fail++;
        System.out.println((ok ? "  OK   " : "  FAIL ") + body);
        if (!ok) System.out.println("         得到 [" + flat + "]  期望 [" + expect + "]");
    }

    static void n(String a, String b, boolean same) {
        String na = CodePattern.normalize(a), nb = CodePattern.normalize(b);
        boolean ok = na.equals(nb) == same;
        if (ok) pass++; else fail++;
        System.out.println((ok ? "  OK   " : "  FAIL ") + "normalize(" + a + ") 与 (" + b
                + (same ? ") 应相同" : ") 应不同"));
        if (!ok) System.out.println("         [" + na + "] vs [" + nb + "]");
    }

    public static void main(String[] a) {
        System.out.println("== 提取 ==");
        // 用户报的那条：2.1 只出 7080
        t("【递管家】请凭取件码7080-9268到同贯路公租房快递柜取运单尾号为86538的包裹", "7080-9268");
        t("取件码12345678", "1234~5678");
        t("您的取件码是70809268，请到柜子取", "7080~9268");
        t("提货码 8-2-3021", "8-2-3021");
        t("取件码：7080－9268", "7080－9268");
        t("取件码 7080～9268", "7080～9268");
        t("验证码123456，请勿泄露", "");
        t("运单尾号86538已签收", "");
        t("取件码为 5678", "5678");
        t("取件码7080，请及时取", "7080");
        t("取件码1111-2222 另一件取件码3333", "1111-2222 | 3333");
        // 边界
        t("", "");
        t(null, "");
        t("取件码 123456789012345", "");                       // 超 12 位不吃
        t("取件码 123456789012", "123456789012");              // 12 位整取，只有 8 位才插 ~（既有行为）
        t("取件码：　7080　9268", "");                          // 全角空格 U+3000 不被 [\s:：=是为] 吃，匹配不到（既有行为，见下方备注）
        t("取货码为88888888。", "8888~8888");

        System.out.println("\n== 归一化 / 判重 ==");
        n("1234~5678", "12345678", true);
        n("1234~5678", "1234-5678", true);
        n("7080－9268", "70809268", true);
        n("7080~9268", "7080-9268", true);
        n("取件码 1234", "1234", true);
        n("1234~5678", "1234~5679", false);
        n(null, "", true);

        System.out.println("\n通过 " + pass + " / 失败 " + fail);
        if (fail > 0) System.exit(1);
    }
}
