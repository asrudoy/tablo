package ru.ttscore.tablo;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Настройки. Всё управляется и с пульта (стрелки + OK), и пальцем. */
public class SettingsActivity extends Activity {

    private static final int[] TARGETS = {11, 21};
    private static final int[] SERVES = {2, 5};
    private static final int[] BEST_OF = {1, 3, 5, 7};

    private Prefs prefs;
    private EditText name1, name2;
    private Button bTarget, bServe, bBest, bSwap, bSound, bKeys;
    private TextView keysInfo;

    private int learnStep; // 0 — нет, 1 — ждём левую, 2 — ждём правую
    private int learnedLeft;

    private float dp;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        dp = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(11, 15, 20));
        scroll.setFillViewport(true);

        LinearLayout outer = new LinearLayout(this);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(outer, new ViewGroup.LayoutParams(-1, -2));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = px(24);
        col.setPadding(p, p, p, p);
        int maxW = getResources().getDisplayMetrics().widthPixels;
        outer.addView(col, new LinearLayout.LayoutParams(Math.min(px(600), maxW), -2));

        TextView title = label("Настройки табло", 26, Color.WHITE);
        col.addView(title);

        col.addView(label("Игрок 1 (слева в первой партии)", 15, Color.rgb(140, 152, 166)));
        name1 = edit(prefs.name(0));
        col.addView(name1);
        col.addView(label("Игрок 2", 15, Color.rgb(140, 152, 166)));
        name2 = edit(prefs.name(1));
        col.addView(name2);

        col.addView(label("Формат (применится к новому матчу)", 15, Color.rgb(140, 152, 166)));
        bTarget = button(v -> {
            prefs.setTarget(next(TARGETS, prefs.target()));
            refresh();
        });
        bServe = button(v -> {
            prefs.setServeEvery(next(SERVES, prefs.serveEvery()));
            refresh();
        });
        bBest = button(v -> {
            prefs.setBestOf(next(BEST_OF, prefs.bestOf()));
            refresh();
        });
        bSwap = button(v -> {
            prefs.setSwapEnds(!prefs.swapEnds());
            refresh();
        });
        col.addView(bTarget);
        col.addView(bServe);
        col.addView(bBest);
        col.addView(bSwap);

        col.addView(label("Кнопки", 15, Color.rgb(140, 152, 166)));
        bKeys = button(v -> startLearning());
        col.addView(bKeys);
        keysInfo = label("", 15, Color.rgb(200, 210, 220));
        col.addView(keysInfo);
        col.addView(button("Сбросить свои кнопки", v -> {
            prefs.setCustomKeys(KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_UNKNOWN);
            refresh();
        }));

        bSound = button(v -> {
            prefs.setSound(!prefs.sound());
            refresh();
        });
        col.addView(bSound);

        col.addView(label(" ", 8, Color.BLACK));
        col.addView(button("Начать новый матч", v -> {
            saveNames();
            prefs.requestNewMatch();
            finish();
        }));
        col.addView(button("Готово", v -> finish()));

        col.addView(label(
                "Управление:\n"
                        + "• левая / правая кнопка — очко игроку на этой стороне\n"
                        + "• удержание кнопки (0,7 с) — отменить последнее действие\n"
                        + "• стрелки ← → на пульте ТВ, громкость −/+, ⏮ ⏭ — работают сразу\n"
                        + "• ↓ — отмена, ↑ / OK / Меню — эти настройки, «Назад» дважды — выход\n"
                        + "• на телефоне: тап по левой/правой половине, долгий тап — отмена, тап по верху — настройки",
                14, Color.rgb(120, 133, 148)));

        setContentView(scroll);
        refresh();
        bTarget.requestFocus();
    }

    @Override
    protected void onPause() {
        saveNames();
        super.onPause();
    }

    private void saveNames() {
        prefs.setName(0, name1.getText().toString());
        prefs.setName(1, name2.getText().toString());
    }

    private void refresh() {
        bTarget.setText("Очков в партии: " + prefs.target());
        bServe.setText("Смена подачи: каждые " + prefs.serveEvery() + (prefs.serveEvery() < 5 ? " очка" : " очков"));
        int b = prefs.bestOf();
        bBest.setText(b == 1 ? "Матч: одна партия" : "Матч: до " + (b / 2 + 1) + " побед (из " + b + ")");
        bSwap.setText("Смена сторон после партии: " + (prefs.swapEnds() ? "да" : "нет"));
        bSound.setText("Звук: " + (prefs.sound() ? "вкл" : "выкл"));
        if (learnStep == 1) {
            bKeys.setText("Нажмите кнопку для ЛЕВОЙ стороны…");
        } else if (learnStep == 2) {
            bKeys.setText("Теперь кнопку для ПРАВОЙ стороны…");
        } else {
            bKeys.setText("Назначить свои кнопки (пульт / Bluetooth-кнопки)");
        }
        int l = prefs.customKey(0);
        int r = prefs.customKey(1);
        if (l == KeyEvent.KEYCODE_UNKNOWN && r == KeyEvent.KEYCODE_UNKNOWN) {
            keysInfo.setText("Свои кнопки не назначены — работают стандартные.");
        } else {
            keysInfo.setText("Слева: " + keyName(l) + "     Справа: " + keyName(r));
        }
    }

    private void startLearning() {
        learnStep = 1;
        refresh();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (learnStep == 0) return super.dispatchKeyEvent(e);
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_HOME) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_UP) return true;
        if (code == KeyEvent.KEYCODE_BACK) {
            learnStep = 0;
            refresh();
            return true;
        }
        if (learnStep == 1) {
            learnedLeft = code;
            learnStep = 2;
        } else {
            if (code == learnedLeft) {
                bKeys.setText("Это та же кнопка. Нажмите ДРУГУЮ для правой стороны…");
                return true;
            }
            prefs.setCustomKeys(learnedLeft, code);
            learnStep = 0;
        }
        refresh();
        return true;
    }

    // ---------- Вспомогательное ----------

    private static String keyName(int code) {
        if (code == KeyEvent.KEYCODE_UNKNOWN) return "—";
        return KeyEvent.keyCodeToString(code).replace("KEYCODE_", "");
    }

    private static int next(int[] values, int current) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) return values[(i + 1) % values.length];
        }
        return values[0];
    }

    private int px(int v) {
        return Math.round(v * dp);
    }

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setPadding(px(4), px(14), px(4), px(4));
        return t;
    }

    private EditText edit(String value) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setTextColor(Color.WHITE);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        e.setBackground(bg(Color.rgb(30, 38, 48), Color.rgb(47, 129, 247)));
        e.setPadding(px(14), px(10), px(14), px(10));
        e.setLayoutParams(margins());
        return e;
    }

    private Button button(View.OnClickListener l) {
        return button("", l);
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setPadding(px(16), px(12), px(16), px(12));
        b.setBackground(bg(Color.rgb(30, 38, 48), Color.rgb(47, 129, 247)));
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        b.setLayoutParams(margins());
        return b;
    }

    private LinearLayout.LayoutParams margins() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, px(4), 0, px(4));
        return lp;
    }

    /** Фон с хорошо заметным фокусом — важно для управления пультом. */
    private StateListDrawable bg(int normal, int focused) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, shape(focused));
        s.addState(new int[]{android.R.attr.state_pressed}, shape(focused));
        s.addState(new int[]{}, shape(normal));
        return s;
    }

    private GradientDrawable shape(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(10));
        return g;
    }
}
