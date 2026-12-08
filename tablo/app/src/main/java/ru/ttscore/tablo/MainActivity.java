package ru.ttscore.tablo;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class MainActivity extends Activity {

    private static final long LONG_PRESS_MS = 700;   // удержание = отмена
    private static final long GAME_LOCK_MS = 1200;   // защита от случайного двойного нажатия после конца партии

    private Prefs prefs;
    private Match match;
    private ScoreboardView board;
    private ToneGenerator tone;
    private GestureDetector gestures;

    private final boolean[] longDone = new boolean[2];
    private long phaseChangedAt;
    private long lastBackAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = new Prefs(this);
        match = prefs.loadMatch();
        if (match == null) {
            match = new Match(prefs.target(), prefs.serveEvery(), prefs.bestOf(), prefs.swapEnds());
        }
        board = new ScoreboardView(this);
        board.setMatch(match);
        setContentView(board);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (e.getY() < board.getHeight() * 0.12f) {
                    openSettings();
                } else {
                    onSide(e.getX() < board.getWidth() / 2f ? 0 : 1);
                }
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                undo();
            }
        });
        board.setOnTouchListener((v, e) -> gestures.onTouchEvent(e));
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        board.setNames(prefs.name(0), prefs.name(1));
        if (prefs.consumeNewMatchRequest()) {
            startNewMatch();
        } else if (match.isPristine() && prefs.formatDiffers(match)) {
            match.newMatch(prefs.target(), prefs.serveEvery(), prefs.bestOf(), prefs.swapEnds());
            save();
        }
        if (prefs.sound()) {
            try {
                tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
            } catch (RuntimeException e) {
                tone = null;
            }
        }
        board.requestFocus();
        board.invalidate();
    }

    @Override
    protected void onPause() {
        save();
        if (tone != null) {
            tone.release();
            tone = null;
        }
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ---------- Кнопки ----------

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean up = e.getAction() == KeyEvent.ACTION_UP;

        int side = prefs.sideForKey(code);
        if (side >= 0) {
            onSideKey(side, e);
            return true;
        }

        switch (code) {
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                if (up) onBackKey();
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_SETTINGS:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (up) openSettings();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (up) undo();
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }

    /** Короткое нажатие — очко/действие, удержание — отмена. */
    private void onSideKey(int side, KeyEvent e) {
        if ((e.getFlags() & KeyEvent.FLAG_CANCELED) != 0) return;
        long held = e.getEventTime() - e.getDownTime();
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount() == 0) {
                longDone[side] = false;
            } else if (!longDone[side] && held >= LONG_PRESS_MS) {
                longDone[side] = true; // кнопка с автоповтором — отменяем, не дожидаясь отпускания
                undo();
            }
        } else if (e.getAction() == KeyEvent.ACTION_UP) {
            if (longDone[side]) {
                longDone[side] = false;
            } else if (held >= LONG_PRESS_MS) {
                undo();
            } else {
                onSide(side);
            }
        }
    }

    private void onBackKey() {
        long now = SystemClock.uptimeMillis();
        if (now - lastBackAt < 2000) {
            finish();
        } else {
            lastBackAt = now;
            board.showMessage("Нажмите «Назад» ещё раз для выхода", 2000);
        }
    }

    // ---------- Действия ----------

    private void onSide(int side) {
        long now = SystemClock.uptimeMillis();
        switch (match.phase) {
            case Match.CHOOSE_SERVER:
                match.chooseServer(match.playerOnSide(side));
                beep(ToneGenerator.TONE_PROP_BEEP, 120);
                break;
            case Match.PLAYING: {
                int p = match.playerOnSide(side);
                int ev = match.point(p);
                board.flashPlayer(p);
                if (ev == Match.EV_GAME || ev == Match.EV_MATCH) {
                    phaseChangedAt = now;
                    beep(ToneGenerator.TONE_PROP_ACK, 400);
                } else {
                    beep(ToneGenerator.TONE_PROP_BEEP, 100);
                }
                if (ev == Match.EV_SWAP) board.showMessage("Смена сторон!", 3000);
                break;
            }
            case Match.GAME_OVER:
                if (now - phaseChangedAt < GAME_LOCK_MS) return;
                match.nextGame();
                beep(ToneGenerator.TONE_PROP_BEEP, 120);
                break;
            case Match.MATCH_OVER:
                if (now - phaseChangedAt < GAME_LOCK_MS * 2) return;
                startNewMatch();
                break;
            default:
                break;
        }
        save();
        board.invalidate();
    }

    private void undo() {
        if (match.undo()) {
            board.showMessage("Отменено", 1200);
            beep(ToneGenerator.TONE_PROP_NACK, 200);
        } else {
            board.showMessage("Нечего отменять", 1200);
        }
        save();
        board.invalidate();
    }

    private void startNewMatch() {
        match.newMatch(prefs.target(), prefs.serveEvery(), prefs.bestOf(), prefs.swapEnds());
        save();
        board.invalidate();
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void save() {
        prefs.saveMatch(match);
    }

    private void beep(int toneType, int ms) {
        if (tone == null) return;
        try {
            tone.startTone(toneType, ms);
        } catch (RuntimeException ignored) {
        }
    }
}
