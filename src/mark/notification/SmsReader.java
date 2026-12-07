package mark.notification;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从收件箱读未读短信，抽出快递取件码。
 * 只做查询，不改短信的已读状态。
 */
public final class SmsReader {

    /** 带 limit 参数，少读一点；provider 不认这个参数时会自己忽略。 */
    private static final Uri INBOX = Uri.parse("content://sms/inbox?limit=50");

    /**
     * 关键词后面紧跟的号码。
     * 先试纯数字 4-12 位，再试带横线的分段格式（菜鸟那种 8-2-3021）。
     * 关键词里刻意不含"运单""尾号""单号"，免得把运单号当成取件码。
     */
    private static final Pattern CODE = Pattern.compile(
            "(?:提货码|取件码|取货码|领取码|提件码|取件号|提货号)"
                    + "[\\s:：=是为]*"
                    + "([0-9]{4,12}(?![0-9])|[0-9]{1,3}(?:-[0-9]{1,4}){1,3}(?![0-9]))");

    private SmsReader() {
    }

    /**
     * 按短信时间倒序扫未读短信，返回去重后的取件码。
     * 没权限或 provider 出错时返回空表，由调用方提示。
     */
    public static List<String> unreadCodes(Context ctx) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    INBOX,
                    new String[]{"body"},
                    "read = 0",
                    null,
                    "date DESC");
            if (c == null) return new ArrayList<String>();
            while (c.moveToNext()) {
                String body = c.getString(0);
                if (body == null) continue;
                Matcher m = CODE.matcher(body);
                while (m.find()) {
                    String code = m.group(1);
                    if (code != null && code.length() > 0) out.add(code);
                }
            }
        } catch (Exception e) {
            // SecurityException：没给短信权限；其它异常：provider 不可用
        } finally {
            if (c != null) c.close();
        }
        return new ArrayList<String>(out);
    }
}
