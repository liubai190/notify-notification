package mark.notification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 取件码的纯文本规则：长什么样、怎么变得好读、怎么判断两个码是同一个。
 *
 * 刻意不 import android.*。原来这三件事都长在 SmsReader 里，而 SmsReader 的静态字段
 * 要 Uri.parse，纯 JVM 一加载就撞 android.jar 的 stub，单测只能复制粘贴一份正则去测
 * ——改真代码的规则，副本的用例照样全绿。抽出来之后测试直接 import 这个类。
 */
public final class CodePattern {

    /**
     * 关键词后面紧跟的号码。
     * 分段格式必须排在纯数字前面：7080-9268 这种，纯数字分支会先吃掉 7080 就收工。
     * 分隔符认半角/全角横线、破折号和波浪号，快递短信这几种写法都见过。
     * 关键词里刻意不含"运单""尾号""单号"，免得把运单号当成取件码。
     */
    private static final Pattern CODE = Pattern.compile(
            "(?:提货码|取件码|取货码|领取码|提件码|取件号|提货号)"
                    + "[\\s:：=是为]*"
                    + "([0-9]{1,4}(?:[-－—–~～][0-9]{1,4}){1,3}(?![0-9])"
                    + "|[0-9]{4,12}(?![0-9]))");

    private CodePattern() {
    }

    /**
     * 纯 8 位数字中间插一个 ~，念和看都省事：12345678 → 1234~5678。
     * 本来带分隔符的不动，那种已经好读了。
     */
    public static String readable(String code) {
        if (code.length() != 8) return code;
        for (int i = 0; i < 8; i++) {
            if (code.charAt(i) < '0' || code.charAt(i) > '9') return code;
        }
        return code.substring(0, 4) + "~" + code.substring(4);
    }

    /**
     * 只留字母数字，抹掉 ~ 横线 空格 汉字，用来判断两个码是不是同一个。
     *
     * 与 readable() 互为逆运算：那边给 8 位码插 ~，这边把它抹掉。
     * 两条规则必须放在同一个文件里——分开之后改归一化规则很容易只改一边，判重就失效了。
     */
    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 一条短信正文里所有取件码，转成好读的样子并按出现顺序去重。
     * 只做文本处理，不碰短信库、不判已读。
     */
    public static List<String> extractCodes(String body) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (body == null) return new ArrayList<String>();
        Matcher m = CODE.matcher(body);
        while (m.find()) {
            String code = m.group(1);
            if (code != null && code.length() > 0) out.add(readable(code));
        }
        return new ArrayList<String>(out);
    }
}
