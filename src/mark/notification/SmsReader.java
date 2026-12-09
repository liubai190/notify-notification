package mark.notification;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 从收件箱读未读短信，抽出快递取件码。
 * 只做查询，不改短信的已读状态。
 *
 * 取件码长什么样、怎么好读、怎么判重，全在 CodePattern，这里只剩 Android 那一半
 * （ContentResolver + Cursor）。规则改动不需要连真机验证也能测。
 */
public final class SmsReader {

    /** 带 limit 参数，少读一点；provider 不认这个参数时会自己忽略。 */
    private static final Uri INBOX = Uri.parse("content://sms/inbox?limit=50");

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
                // 每条短信各自解析完再并进来，跨短信仍按出现顺序去重
                out.addAll(CodePattern.extractCodes(c.getString(0)));
            }
        } catch (Exception e) {
            // SecurityException：没给短信权限；其它异常：provider 不可用
        } finally {
            if (c != null) c.close();
        }
        return new ArrayList<String>(out);
    }
}
