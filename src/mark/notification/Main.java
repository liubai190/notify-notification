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

public class Main extends Activity implements View.OnClickListener {

    public static final int MAX_LINES = 7;
    public static final int MIN_LINES = 2;
    public static final String PREFS = "settings";
    private static final int REQ_SMS = 1001;

    private final EditText[] mEdits = new EditText[MAX_LINES];
    private ImageView mBtnExpand;
    private ImageView mBtnCollapse;
    private SharedPreferences mPrefs;
    private int mVisible = MIN_LINES;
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

        mPrefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        for (int i = 0; i < MAX_LINES; i++) {
            mEdits[i].setText(mPrefs.getString(key(i), ""));
        }

        // 打开时如果后面几行有内容，自动展开到最后一个有内容的行
        mVisible = MIN_LINES;
        for (int i = MAX_LINES - 1; i >= MIN_LINES; i--) {
            if (mEdits[i].getText().toString().trim().length() > 0) {
                mVisible = i + 1;
                break;
            }
        }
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

    private static String key(int index) {
        return "line" + (index + 1);
    }

    private void applyVisibility() {
        for (int i = 0; i < MAX_LINES; i++) {
            mEdits[i].setVisibility(i < mVisible ? View.VISIBLE : View.GONE);
        }
        mBtnCollapse.setVisibility(mVisible > MIN_LINES ? View.VISIBLE : View.INVISIBLE);
        mBtnExpand.setVisibility(mVisible < MAX_LINES ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btn_submit) {
            submit();
        } else if (id == R.id.btn_clear) {
            clearAll();
        } else if (id == R.id.btn_expand) {
            if (mVisible < MAX_LINES) {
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

        // 已经在框里的码跳过，重复点不会加两遍
        List<String> fresh = new ArrayList<String>();
        for (String code : codes) {
            if (fresh.size() >= MAX_LINES) break;
            boolean dup = false;
            for (int i = 0; i < MAX_LINES; i++) {
                if (mEdits[i].getText().toString().contains(code)) {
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
            appendLine(code);
        }
        expandToContent();
        saveAll();

        Notify.post(this,
                mEdits[0].getText().toString().trim(),
                Notify.joinBody(currentValues()));
        Toast.makeText(this, getString(R.string.toast_sms_added, fresh.size()),
                Toast.LENGTH_SHORT).show();
        finish();
    }

    /** 落行规则与选字入口一致：没内容进第 1 行，有内容接在最后一个有内容行的下一行，满 7 行则追加到第 1 行末尾。 */
    private void appendLine(String text) {
        int last = -1;
        for (int i = 0; i < MAX_LINES; i++) {
            if (mEdits[i].getText().toString().trim().length() > 0) last = i;
        }
        if (last < 0) {
            mEdits[0].setText(text);
        } else if (last < MAX_LINES - 1) {
            mEdits[last + 1].setText(text);
        } else {
            mEdits[0].setText(mEdits[0].getText().toString() + "  " + text);
        }
    }

    /** 填完之后把界面展开到最后一个有内容的行，免得内容落在看不见的地方。 */
    private void expandToContent() {
        int need = MIN_LINES;
        for (int i = MAX_LINES - 1; i >= MIN_LINES; i--) {
            if (mEdits[i].getText().toString().trim().length() > 0) {
                need = i + 1;
                break;
            }
        }
        if (need > mVisible) {
            mVisible = need;
            applyVisibility();
        }
    }

    /** 收起所有空白行：非空内容向前压紧，只留有内容的行。 */
    private void collapseBlank() {
        ArrayList<String> vals = new ArrayList<String>();
        for (int i = 0; i < MAX_LINES; i++) {
            String s = mEdits[i].getText().toString();
            if (s.trim().length() > 0) vals.add(s);
        }
        for (int i = 0; i < MAX_LINES; i++) {
            mEdits[i].setText(i < vals.size() ? vals.get(i) : "");
        }
        mVisible = Math.max(1, Math.min(MAX_LINES, vals.size()));
        applyVisibility();
        saveAll();
    }

    private void submit() {
        String title = mEdits[0].getText().toString().trim();
        String body = Notify.joinBody(currentValues());
        saveAll();
        Notify.post(this, title, body);
        finish();
    }

    private void clearAll() {
        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancelAll();
        for (int i = 0; i < MAX_LINES; i++) {
            mEdits[i].setText("");
        }
        SharedPreferences.Editor e = mPrefs.edit();
        for (int i = 0; i < MAX_LINES; i++) {
            e.putString(key(i), "");
        }
        e.commit();
        finish();
    }

    private String[] currentValues() {
        String[] v = new String[MAX_LINES];
        for (int i = 0; i < MAX_LINES; i++) {
            v[i] = mEdits[i].getText().toString();
        }
        return v;
    }

    private void saveAll() {
        SharedPreferences.Editor e = mPrefs.edit();
        String[] v = currentValues();
        for (int i = 0; i < MAX_LINES; i++) {
            e.putString(key(i), v[i]);
        }
        e.commit();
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
