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
 *
 * 落行规则不在这里，在 Lines.append。原来这段自己实现了一遍三分支，
 * 改规则要同时改两处，现在只剩一份。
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

        SharedPreferences prefs = getSharedPreferences(Lines.PREFS, Context.MODE_PRIVATE);
        Lines lines = Lines.load(prefs);
        int placedLine = lines.append(text);
        lines.save(prefs);

        Notify.post(this, lines.title(), Notify.joinBody(lines.values()));

        Toast.makeText(this, getString(R.string.toast_added, placedLine), Toast.LENGTH_SHORT).show();

        if (src.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)) {
            Intent result = new Intent();
            result.putExtra(Intent.EXTRA_PROCESS_TEXT, cs);
            setResult(RESULT_OK, result);
        }
        finish();
    }
}
