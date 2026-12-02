package mark.notification;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

/**
 * 选中文字后的系统菜单入口（ACTION_PROCESS_TEXT）。
 * 不进界面，直接把文字塞进下一个空行并刷新通知，然后退回原来的应用。
 */
public class ProcessText extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent src = getIntent();
        CharSequence cs = src.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (cs == null) {
            finish();
            return;
        }

        // 多段文字压成一行
        String text = cs.toString().replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
        if (text.length() == 0) {
            finish();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(Main.PREFS, Context.MODE_PRIVATE);
        String[] lines = new String[Main.MAX_LINES];
        for (int i = 0; i < Main.MAX_LINES; i++) {
            lines[i] = prefs.getString("line" + (i + 1), "");
        }

        int last = -1;
        for (int i = 0; i < Main.MAX_LINES; i++) {
            if (lines[i] != null && lines[i].trim().length() > 0) last = i;
        }

        int placedLine;
        if (last < 0) {
            // 一行都没有，放第一行
            lines[0] = text;
            placedLine = 1;
        } else if (last < Main.MAX_LINES - 1) {
            // 接着最后一个有内容行的下一行
            lines[last + 1] = text;
            placedLine = last + 2;
        } else {
            // 全满了，追加到第一行末尾，两个空格隔开
            lines[0] = (lines[0] == null ? "" : lines[0]) + "  " + text;
            placedLine = 1;
        }

        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < Main.MAX_LINES; i++) {
            e.putString("line" + (i + 1), lines[i] == null ? "" : lines[i]);
        }
        e.commit();

        String title = lines[0] == null ? "" : lines[0].trim();
        Notify.post(this, title, Notify.joinBody(lines));

        Toast.makeText(this, getString(R.string.toast_added, placedLine), Toast.LENGTH_SHORT).show();

        if (src.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)) {
            Intent result = new Intent();
            result.putExtra(Intent.EXTRA_PROCESS_TEXT, cs);
            setResult(RESULT_OK, result);
        }
        finish();
    }
}
