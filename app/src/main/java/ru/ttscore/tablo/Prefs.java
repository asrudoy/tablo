package ru.ttscore.tablo;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

/** Настройки и сохранённое состояние матча. */
public final class Prefs {

    /** Кнопки левой стороны по умолчанию: пульт ТВ, громкость, медиа-кнопки, клавиатура, геймпад. */
    private static final int[] DEF_LEFT = {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1, KeyEvent.KEYCODE_BUTTON_L1
    };
    private static final int[] DEF_RIGHT = {
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2, KeyEvent.KEYCODE_BUTTON_R1
    };

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("tablo", Context.MODE_PRIVATE);
    }

    public String name(int player) {
        return sp.getString("name" + player, player == 0 ? "Игрок 1" : "Игрок 2");
    }

    public void setName(int player, String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) n = player == 0 ? "Игрок 1" : "Игрок 2";
        sp.edit().putString("name" + player, n).apply();
    }

    public int target() { return sp.getInt("target", 11); }
    public int serveEvery() { return sp.getInt("serveEvery", 2); }
    public int bestOf() { return sp.getInt("bestOf", 5); }
    public boolean swapEnds() { return sp.getBoolean("swapEnds", true); }
    public boolean sound() { return sp.getBoolean("sound", true); }

    public void setTarget(int v) { sp.edit().putInt("target", v).apply(); }
    public void setServeEvery(int v) { sp.edit().putInt("serveEvery", v).apply(); }
    public void setBestOf(int v) { sp.edit().putInt("bestOf", v).apply(); }
    public void setSwapEnds(boolean v) { sp.edit().putBoolean("swapEnds", v).apply(); }
    public void setSound(boolean v) { sp.edit().putBoolean("sound", v).apply(); }

    public int customKey(int side) {
        return sp.getInt(side == 0 ? "keyLeft" : "keyRight", KeyEvent.KEYCODE_UNKNOWN);
    }

    public void setCustomKeys(int left, int right) {
        sp.edit().putInt("keyLeft", left).putInt("keyRight", right).apply();
    }

    /** 0 — левая сторона, 1 — правая, -1 — кнопка не назначена. Назначенные вручную важнее стандартных. */
    public int sideForKey(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return -1;
        if (keyCode == customKey(0)) return 0;
        if (keyCode == customKey(1)) return 1;
        for (int k : DEF_LEFT) if (k == keyCode) return 0;
        for (int k : DEF_RIGHT) if (k == keyCode) return 1;
        return -1;
    }

    public boolean formatDiffers(Match m) {
        return m.target != target() || m.serveEvery != serveEvery() || m.bestOf != bestOf()
                || m.swapEnds != swapEnds();
    }

    public void requestNewMatch() { sp.edit().putBoolean("newMatch", true).apply(); }

    public boolean consumeNewMatchRequest() {
        boolean r = sp.getBoolean("newMatch", false);
        if (r) sp.edit().putBoolean("newMatch", false).apply();
        return r;
    }

    public void saveMatch(Match m) { sp.edit().putString("match", m.serializeAll()).apply(); }

    public Match loadMatch() { return Match.fromString(sp.getString("match", null)); }
}
