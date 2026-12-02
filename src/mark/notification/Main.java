package mark.notification;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import java.util.ArrayList;

public class Main extends Activity implements View.OnClickListener {

    public static final int MAX_LINES = 7;
    public static final int MIN_LINES = 2;
    public static final String PREFS = "settings";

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
