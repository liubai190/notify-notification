package mark.notification;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 主界面：七行输入、展开收起、提交、清空、读短信取件码。
 *
 * 行的读写全交给 Lines，通知投递全交给 Notify，短信解析全交给 SmsReader。
 * 这个类只负责把控件和这三块连起来。
 */
public class Main extends Activity implements View.OnClickListener {

    private static final int REQ_SMS = 1001;

    private final EditText[] mEdits = new EditText[Lines.MAX];
    private ImageView mBtnExpand;
    private ImageView mBtnCollapse;
    private SharedPreferences mPrefs;
    private int mVisible = Lines.INITIAL;
    private long mExitTime = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        applyWindowWidth();

        mEdits[0] = (EditText) findViewById(R.id.et1);
        mEdits[1] = (EditText) findViewById(R.id.et2);
        mEdits[2] = (EditText) findViewById(R.id.et3);
        mEdits[3] = (EditText) findViewById(R.id.et4);
        mEdits[4] = (EditText) findViewById(R.id.et5);
        mEdits[5] = (EditText) findViewById(R.id.et6);
        mEdits[6] = (EditText) findViewById(R.id.et7);

        mBtnExpand = (ImageView) findViewById(R.id.btn_expand);
        mBtnCollapse = (ImageView) findViewById(R.id.btn_collapse);

        findViewById(R.id.btn_submit).setOnClickListener(this);
        findViewById(R.id.btn_clear).setOnClickListener(this);
        findViewById(R.id.btn_sms).setOnClickListener(this);
        mBtnExpand.setOnClickListener(this);
        mBtnCollapse.setOnClickListener(this);

        mPrefs = getSharedPreferences(Lines.PREFS, Context.MODE_PRIVATE);
        Lines lines = Lines.load(mPrefs);
        writeBack(lines);

        // 打开时后面几行有内容就展开到那儿，不让人以为内容丢了
        mVisible = lines.visibleCount();
        applyVisibility();
    }

    // 窗口宽度沿用原版观感：左右各留 20dp，不让浮窗撑满整屏
    private void applyWindowWidth() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int side = (int) (20 * dm.density + 0.5f);
        int winW = dm.widthPixels - side * 2;
        if (winW > 0) {
            getWindow().setLayout(winW, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void applyVisibility() {
        for (int i = 0; i < Lines.MAX; i++) {
            mEdits[i].setVisibility(i < mVisible ? View.VISIBLE : View.GONE);
        }
        mBtnCollapse.setVisibility(mVisible > Lines.INITIAL ? View.VISIBLE : View.INVISIBLE);
        mBtnExpand.setVisibility(mVisible < Lines.MAX ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btn_submit) {
            submit();
        } else if (id == R.id.btn_clear) {
            clearAll();
        } else if (id == R.id.btn_expand) {
            if (mVisible < Lines.MAX) {
                mVisible++;
                applyVisibility();
                mEdits[mVisible - 1].requestFocus();
            }
        } else if (id == R.id.btn_collapse) {
            collapseBlank();
        } else if (id == R.id.btn_sms) {
            readSmsCodes();
        }
    }

    /** 点 💬：先确认有短信权限，再去读未读短信。 */
    private void readSmsCodes() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.READ_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_SMS}, REQ_SMS);
            return;
        }
        doReadSms();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_SMS) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            doReadSms();
        } else {
            Toast.makeText(this, R.string.toast_sms_denied, Toast.LENGTH_LONG).show();
        }
    }

    private void doReadSms() {
        List<String> codes = SmsReader.unreadCodes(this);
        if (codes.isEmpty()) {
            Toast.makeText(this, R.string.toast_sms_none, Toast.LENGTH_SHORT).show();
            return;
        }

        // 已经在框里的码跳过，重复点不会加两遍。
        // 比较前把 ~ 和各种横线抹掉，免得 12345678 和 1234~5678 被当成两个码。
        Lines lines = Lines.of(currentValues());
        List<String> fresh = new ArrayList<String>();
        for (String code : codes) {
            if (fresh.size() >= Lines.MAX) break;
            String target = CodePattern.normalize(code);
            boolean dup = false;
            for (int i = 0; i < Lines.MAX; i++) {
                if (CodePattern.normalize(lines.get(i)).contains(target)) {
                    dup = true;
                    break;
                }
            }
            if (!dup) fresh.add(code);
        }

        if (fresh.isEmpty()) {
            Toast.makeText(this, R.string.toast_sms_none, Toast.LENGTH_SHORT).show();
            return;
        }

        for (String code : fresh) {
            lines.append(code);
        }
        writeBack(lines);
        expandToContent(lines);
        lines.save(mPrefs);

        Notify.post(this, lines.title(), Notify.joinBody(lines.values()));
        Toast.makeText(this, getString(R.string.toast_sms_added, fresh.size()),
                Toast.LENGTH_SHORT).show();
        finish();
    }

    /** 填完之后把界面展开到最后一个有内容的行，免得内容落在看不见的地方。 */
    private void expandToContent(Lines lines) {
        int need = lines.visibleCount();
        if (need > mVisible) {
            mVisible = need;
            applyVisibility();
        }
    }

    /** 收起所有空白行：非空内容向前压紧，只留有内容的行。 */
    private void collapseBlank() {
        Lines lines = Lines.of(currentValues());
        lines.compact();
        writeBack(lines);
        mVisible = Math.max(1, Math.min(Lines.MAX, lines.contentCount()));
        applyVisibility();
        lines.save(mPrefs);
    }

    private void submit() {
        Lines lines = Lines.of(currentValues());
        lines.save(mPrefs);
        Notify.post(this, lines.title(), Notify.joinBody(lines.values()));
        finish();
    }

    private void clearAll() {
        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancelAll();
        Lines.blank().save(mPrefs);
        for (int i = 0; i < Lines.MAX; i++) {
            mEdits[i].setText("");
        }
        finish();
    }

    /** 从七行控件里读一份值：编辑中的真实状态在控件里。 */
    private String[] currentValues() {
        String[] v = new String[Lines.MAX];
        for (int i = 0; i < Lines.MAX; i++) {
            v[i] = mEdits[i].getText().toString();
        }
        return v;
    }

    /** 把一份值刷回七行控件。 */
    private void writeBack(Lines lines) {
        for (int i = 0; i < Lines.MAX; i++) {
            mEdits[i].setText(lines.get(i));
        }
    }

    private void saveAll() {
        Lines.of(currentValues()).save(mPrefs);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveAll();
    }

    @Override
    public void onBackPressed() {
        if (System.currentTimeMillis() - mExitTime > 2000L) {
            Toast.makeText(this, R.string.toast_exit, Toast.LENGTH_SHORT).show();
            mExitTime = System.currentTimeMillis();
        } else {
            finish();
        }
    }
}
