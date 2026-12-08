package ru.ttscore.tablo;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Табло: рисуется целиком на Canvas, поэтому одинаково выглядит на телевизоре и на телефоне. */
public class ScoreboardView extends View {

    private static final int BG = Color.rgb(11, 15, 20);
    private static final int PANEL = Color.rgb(22, 28, 36);
    private static final int TEXT = Color.rgb(230, 237, 243);
    private static final int MUTED = Color.rgb(120, 133, 148);
    private static final int ACCENT = Color.rgb(255, 213, 74);   // подсветка очка
    private static final int SERVE = Color.rgb(255, 152, 0);    // подача
    private static final int ALERT = Color.rgb(255, 82, 82);    // геймбол / матчбол
    private static final int WON = Color.rgb(76, 175, 80);

    private Match match;
    private final String[] names = {"Игрок 1", "Игрок 2"};
    private final float[] flash = new float[2]; // по игрокам, 1 → 0
    private final ValueAnimator[] anim = new ValueAnimator[2];

    private String message;
    private long messageUntil;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digits = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public ScoreboardView(Context c) {
        super(c);
        setFocusable(true);
        setKeepScreenOn(true);
        stroke.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        digits.setTextAlign(Paint.Align.CENTER);
        digits.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        digits.setFontFeatureSettings("tnum");
    }

    public void setMatch(Match m) {
        match = m;
        invalidate();
    }

    public void setNames(String a, String b) {
        names[0] = a;
        names[1] = b;
        invalidate();
    }

    /** Короткая вспышка числа игрока, которому только что добавили очко. */
    public void flashPlayer(final int p) {
        if (anim[p] != null) anim[p].cancel();
        ValueAnimator a = ValueAnimator.ofFloat(1f, 0f);
        a.setDuration(1400);
        a.addUpdateListener(v -> {
            flash[p] = (float) v.getAnimatedValue();
            invalidate();
        });
        anim[p] = a;
        a.start();
    }

    public void showMessage(String s, long ms) {
        message = s;
        messageUntil = SystemClock.uptimeMillis() + ms;
        invalidate();
        postDelayed(this::invalidate, ms + 30);
    }

    // ---------- Рисование ----------

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawColor(BG);
        if (match == null || w == 0 || h == 0) return;

        float pad = h * 0.04f;
        float gap = w * 0.05f;
        float panelW = (w - 2 * pad - gap) / 2f;
        float top = h * 0.12f;
        float bottom = h - h * 0.10f;
        boolean playing = match.phase == Match.PLAYING;
        int server = match.server();

        // Заголовок
        text.setColor(MUTED);
        text.setTextSize(h * 0.045f);
        String head;
        if (match.bestOf == 1) head = "Одна партия до " + match.target;
        else head = "Партия " + match.gameNo + "   ·   матч до " + match.gamesToWin() + " побед";
        if (playing && match.isDecidingGame() && match.bestOf > 1) head = "Партия " + match.gameNo + "   ·   РЕШАЮЩАЯ";
        drawCentered(c, text, head, w / 2f, top / 2f + pad / 3f);

        for (int side = 0; side < 2; side++) {
            int p = match.playerOnSide(side);
            float left = pad + side * (panelW + gap);
            r.set(left, top, left + panelW, bottom);
            float rad = h * 0.03f;

            fill.setColor(PANEL);
            c.drawRoundRect(r, rad, rad, fill);
            if (playing && server == p) {
                stroke.setColor(SERVE);
                stroke.setStrokeWidth(h * 0.008f);
                c.drawRoundRect(r, rad, rad, stroke);
            }

            float cx = left + panelW / 2f;

            // Имя
            float nameY = top + h * 0.085f;
            text.setColor(TEXT);
            fitText(text, names[p], panelW * 0.72f, h * 0.068f);
            drawCentered(c, text, names[p], cx, nameY);

            // Мячик подачи
            if (playing && server == p) {
                float nameW = text.measureText(names[p]);
                float br = h * 0.024f;
                float bx = Math.max(left + br * 2.2f, cx - nameW / 2f - br * 2.2f);
                fill.setColor(SERVE);
                c.drawCircle(bx, nameY, br, fill);
                fill.setColor(Color.argb(90, 255, 255, 255));
                c.drawCircle(bx - br * 0.3f, nameY - br * 0.3f, br * 0.35f, fill);
            }

            // Геймбол / матчбол
            if (match.isGamePoint(p)) {
                String label = match.isMatchPoint(p) ? "МАТЧБОЛ" : "ГЕЙМБОЛ";
                text.setTextSize(h * 0.042f);
                float tw = text.measureText(label);
                float ly = top + h * 0.165f;
                r.set(cx - tw / 2f - h * 0.025f, ly - h * 0.035f, cx + tw / 2f + h * 0.025f, ly + h * 0.035f);
                fill.setColor(ALERT);
                c.drawRoundRect(r, h * 0.035f, h * 0.035f, fill);
                text.setColor(Color.WHITE);
                drawCentered(c, text, label, cx, ly);
            }

            // Счёт
            float f = flash[p];
            digits.setTextSize(h * 0.50f * (1f + 0.12f * f));
            digits.setColor(lerpColor(TEXT, ACCENT, f));
            float scoreY = (top + bottom) / 2f + h * 0.045f;
            if (f > 0.01f) {
                // мягкое свечение позади числа
                fill.setColor(Color.argb((int) (70 * f), 255, 213, 74));
                c.drawCircle(cx, scoreY, h * 0.27f * (0.8f + 0.2f * f), fill);
            }
            drawCentered(c, digits, String.valueOf(match.points[p]), cx, scoreY);

            // Выигранные партии
            float gy = bottom - h * 0.065f;
            if (match.bestOf > 1) {
                int n = match.gamesToWin();
                float dr = h * 0.018f;
                float step = dr * 3.2f;
                text.setColor(MUTED);
                text.setTextSize(h * 0.04f);
                String gl = "партии  " + match.games[p];
                float glw = text.measureText(gl);
                float total = glw + h * 0.03f + (n - 1) * step + 2 * dr;
                float x0 = cx - total / 2f;
                text.setTextAlign(Paint.Align.LEFT);
                c.drawText(gl, x0, gy - (text.descent() + text.ascent()) / 2f, text);
                text.setTextAlign(Paint.Align.CENTER);
                float dx = x0 + glw + h * 0.03f + dr;
                stroke.setStrokeWidth(h * 0.005f);
                for (int i = 0; i < n; i++) {
                    if (i < match.games[p]) {
                        fill.setColor(WON);
                        c.drawCircle(dx + i * step, gy, dr, fill);
                    } else {
                        stroke.setColor(MUTED);
                        c.drawCircle(dx + i * step, gy, dr, stroke);
                    }
                }
            }
        }

        // Двоеточие
        digits.setTextSize(h * 0.22f);
        digits.setColor(MUTED);
        drawCentered(c, digits, ":", w / 2f, (top + bottom) / 2f + h * 0.03f);

        // Подсказка внизу
        text.setColor(Color.rgb(85, 96, 110));
        text.setTextSize(h * 0.032f);
        drawCentered(c, text, "долгое нажатие — отменить   ·   ↑ / OK / Меню — настройки",
                w / 2f, h - h * 0.05f);

        drawOverlay(c, w, h);
        drawMessage(c, w, h);
    }

    private void drawOverlay(Canvas c, int w, int h) {
        List<String> lines = new ArrayList<>();
        String hint;
        if (match.phase == Match.CHOOSE_SERVER) {
            lines.add("Кто подаёт первым?");
            lines.add("Нажмите кнопку своей стороны");
            hint = "← слева   ·   справа →";
        } else if (match.phase == Match.GAME_OVER) {
            int win = match.lastGameWinner();
            int[] g = match.finished.get(match.finished.size() - 1);
            lines.add("Партию выиграл(а): " + names[win]);
            lines.add(g[win] + " : " + g[1 - win]);
            lines.add("По партиям  " + match.games[0] + " : " + match.games[1]);
            hint = match.swapEnds ? "Смена сторон.  Нажмите кнопку — следующая партия"
                    : "Нажмите кнопку — следующая партия";
        } else if (match.phase == Match.MATCH_OVER) {
            int win = match.games[0] > match.games[1] ? 0 : 1;
            lines.add("Победа: " + names[win]);
            lines.add(match.games[win] + " : " + match.games[1 - win]);
            StringBuilder sb = new StringBuilder();
            for (int[] g : match.finished) {
                if (sb.length() > 0) sb.append("   ");
                sb.append(g[win]).append(':').append(g[1 - win]);
            }
            lines.add(sb.toString());
            hint = "Нажмите кнопку — новый матч";
        } else {
            return;
        }

        fill.setColor(Color.argb(175, 0, 0, 0));
        c.drawRect(0, 0, w, h, fill);

        float big = h * 0.075f;
        float mid = h * 0.10f;
        float small = h * 0.05f;
        float hintSize = h * 0.036f;
        float cardH = big * 1.6f + mid * 1.4f + (lines.size() > 2 ? small * 1.6f : 0) + hintSize * 2.6f + h * 0.06f;
        float cardW = w * 0.62f;
        r.set((w - cardW) / 2f, (h - cardH) / 2f, (w + cardW) / 2f, (h + cardH) / 2f);
        fill.setColor(Color.rgb(30, 38, 48));
        c.drawRoundRect(r, h * 0.03f, h * 0.03f, fill);

        float y = r.top + h * 0.03f + big * 0.8f;
        text.setColor(ACCENT);
        fitText(text, lines.get(0), cardW * 0.9f, big);
        drawCentered(c, text, lines.get(0), w / 2f, y);
        y += big * 0.8f + mid * 0.7f;
        text.setColor(TEXT);
        boolean isScore = match.phase != Match.CHOOSE_SERVER;
        fitText(text, lines.get(1), cardW * 0.9f, isScore ? mid : small * 1.1f);
        drawCentered(c, text, lines.get(1), w / 2f, y);
        y += mid * 0.7f;
        if (lines.size() > 2) {
            y += small * 0.8f;
            text.setColor(MUTED);
            fitText(text, lines.get(2), cardW * 0.9f, small);
            drawCentered(c, text, lines.get(2), w / 2f, y);
            y += small * 0.8f;
        }
        y += hintSize * 1.3f;
        text.setColor(Color.rgb(160, 172, 186));
        fitText(text, hint, cardW * 0.92f, hintSize);
        drawCentered(c, text, hint, w / 2f, y);
    }

    private void drawMessage(Canvas c, int w, int h) {
        if (message == null || SystemClock.uptimeMillis() > messageUntil) return;
        text.setTextSize(h * 0.05f);
        float tw = text.measureText(message);
        float y = h * 0.80f;
        r.set(w / 2f - tw / 2f - h * 0.04f, y - h * 0.05f, w / 2f + tw / 2f + h * 0.04f, y + h * 0.05f);
        fill.setColor(Color.argb(235, 47, 129, 247));
        c.drawRoundRect(r, h * 0.05f, h * 0.05f, fill);
        text.setColor(Color.WHITE);
        drawCentered(c, text, message, w / 2f, y);
    }

    private static void drawCentered(Canvas c, Paint p, String s, float cx, float cy) {
        c.drawText(s, cx, cy - (p.descent() + p.ascent()) / 2f, p);
    }

    private static void fitText(Paint p, String s, float maxW, float size) {
        p.setTextSize(size);
        float tw = p.measureText(s);
        if (tw > maxW) p.setTextSize(size * maxW / tw);
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
