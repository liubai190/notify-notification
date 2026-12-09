package mark.notification;

import android.content.SharedPreferences;

/**
 * 七行内容的唯一读写口。
 *
 * 主界面、选字入口、短信导入都走这里，所以「落哪一行」「怎么压紧」「打开显示几行」
 * 只有这一份实现。之前这三条规则分别在 Main 和 ProcessText 里各写了一遍，
 * 靠注释「与选字入口一致」维系，改一处必漏另一处。
 *
 * 不依赖 Context，也不依赖 EditText：只认 SharedPreferences 和 String[]，
 * 界面那边自己负责把值刷进控件。
 */
public final class Lines {

    /** 总共七行。 */
    public static final int MAX = 7;

    /** 打开界面时至少显示几行。注意不是「最少几行」——收起可以到 1 行（见 collapseBlank）。 */
    public static final int INITIAL = 2;

    /** SharedPreferences 文件名，主界面和选字入口共用。 */
    public static final String PREFS = "settings";

    private final String[] mValues;

    private Lines(String[] values) {
        mValues = values;
    }

    /** 全空。 */
    public static Lines blank() {
        return new Lines(new String[MAX]);
    }

    /** 从任意数组拷一份，短了补空、长了截断、null 当空串。 */
    public static Lines of(String[] values) {
        String[] v = new String[MAX];
        for (int i = 0; i < MAX; i++) {
            v[i] = (values != null && i < values.length && values[i] != null) ? values[i] : "";
        }
        return new Lines(v);
    }

    public static Lines load(SharedPreferences prefs) {
        String[] v = new String[MAX];
        for (int i = 0; i < MAX; i++) {
            v[i] = prefs.getString(key(i), "");
        }
        return new Lines(v);
    }

    /** 键名的唯一出处，别在别处再拼一次 "line" + (i + 1)。 */
    private static String key(int index) {
        return "line" + (index + 1);
    }

    public void save(SharedPreferences prefs) {
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < MAX; i++) {
            e.putString(key(i), mValues[i] == null ? "" : mValues[i]);
        }
        e.commit();
    }

    public String get(int index) {
        if (index < 0 || index >= MAX) return "";
        String s = mValues[index];
        return s == null ? "" : s;
    }

    /** 拷一份出去，给 Notify.joinBody 用。 */
    public String[] values() {
        return mValues.clone();
    }

    /** 第 index 行有没有内容（去空格后非空）。 */
    public boolean has(int index) {
        return get(index).trim().length() > 0;
    }

    /** 最后一个有内容的行下标；全空返回 -1。 */
    public int lastContent() {
        for (int i = MAX - 1; i >= 0; i--) {
            if (has(i)) return i;
        }
        return -1;
    }

    /** 有内容的行数。压紧之后它就等于实际用了几行。 */
    public int contentCount() {
        int n = 0;
        for (int i = 0; i < MAX; i++) {
            if (has(i)) n++;
        }
        return n;
    }

    /** 打开界面时该显示几行：至少 INITIAL，最远到最后一个有内容的行。 */
    public int visibleCount() {
        int last = lastContent();
        int need = last < 0 ? 0 : last + 1;
        return Math.max(INITIAL, Math.min(MAX, need));
    }

    /**
     * 落一行，返回落在第几行（1 起）。
     *
     * 规则：一行都没有进第 1 行；否则接在最后一个有内容行的下一行；
     * 已经满 7 行就追加到第 1 行末尾，两个空格隔开。
     * 原来 Main.appendLine 和 ProcessText 各写一份，现在只有这里。
     */
    public int append(String text) {
        int last = lastContent();
        if (last < 0) {
            mValues[0] = text;
            return 1;
        }
        if (last < MAX - 1) {
            mValues[last + 1] = text;
            return last + 2;
        }
        mValues[0] = get(0) + "  " + text;
        return 1;
    }

    /** 非空内容向前压紧，空行全部清掉。 */
    public void compact() {
        String[] keep = new String[MAX];
        int n = 0;
        for (int i = 0; i < MAX; i++) {
            if (has(i)) keep[n++] = get(i);
        }
        for (int i = 0; i < MAX; i++) {
            mValues[i] = keep[i] == null ? "" : keep[i];
        }
    }

    /** 通知标题取第 1 行，去空格。 */
    public String title() {
        return get(0).trim();
    }
}
