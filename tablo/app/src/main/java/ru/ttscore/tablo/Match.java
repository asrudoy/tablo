package ru.ttscore.tablo;

import java.util.ArrayList;
import java.util.List;

/**
 * Логика матча по настольному теннису. Не зависит от Android, поэтому её можно тестировать отдельно.
 * Игроки: 0 и 1. Стороны экрана: 0 — левая, 1 — правая.
 */
public final class Match {

    public static final int CHOOSE_SERVER = 0;
    public static final int PLAYING = 1;
    public static final int GAME_OVER = 2;
    public static final int MATCH_OVER = 3;

    /** Что произошло после нажатия. */
    public static final int EV_NONE = 0;
    public static final int EV_POINT = 1;
    public static final int EV_GAME = 2;
    public static final int EV_MATCH = 3;
    public static final int EV_SWAP = 4;

    private static final int MAX_HISTORY = 300;

    // Формат
    public int target = 11;      // очков в партии
    public int serveEvery = 2;   // смена подачи каждые N очков
    public int bestOf = 5;       // партий в матче (до bestOf/2+1 побед)
    public boolean swapEnds = true;

    // Состояние
    public final int[] points = new int[2];
    public final int[] games = new int[2];
    public int gameNo = 1;
    public int firstServer = 0;      // кто подавал первым в 1-й партии
    public boolean p1OnLeft = true;  // игрок 0 слева
    public boolean midSwapDone = false;
    public int phase = CHOOSE_SERVER;
    public int lastScorer = -1;
    public final List<int[]> finished = new ArrayList<>(); // счёт сыгранных партий [игрок0, игрок1]

    private final ArrayList<String> history = new ArrayList<>();

    public Match() {
    }

    public Match(int target, int serveEvery, int bestOf, boolean swapEnds) {
        this.target = target;
        this.serveEvery = serveEvery;
        this.bestOf = bestOf;
        this.swapEnds = swapEnds;
    }

    // ---------- Вопросы к состоянию ----------

    public int gamesToWin() {
        return bestOf / 2 + 1;
    }

    public int playerOnSide(int side) {
        return (side == 0) == p1OnLeft ? 0 : 1;
    }

    public int sideOfPlayer(int player) {
        return (player == 0) == p1OnLeft ? 0 : 1;
    }

    public boolean isDecidingGame() {
        int n = gamesToWin() - 1;
        return games[0] == n && games[1] == n;
    }

    public int firstServerOfGame() {
        return (gameNo - 1) % 2 == 0 ? firstServer : 1 - firstServer;
    }

    /** Кто подаёт сейчас. При счёте 10:10 (для партии до 11) подача меняется после каждого очка. */
    public int server() {
        int total = points[0] + points[1];
        int deuce = 2 * (target - 1);
        int changes = total < deuce ? total / serveEvery : deuce / serveEvery + (total - deuce);
        int fs = firstServerOfGame();
        return changes % 2 == 0 ? fs : 1 - fs;
    }

    public boolean isGamePoint(int p) {
        if (phase != PLAYING) return false;
        int a = points[p] + 1;
        return a >= target && a - points[1 - p] >= 2;
    }

    public boolean isMatchPoint(int p) {
        return isGamePoint(p) && games[p] + 1 >= gamesToWin();
    }

    /** Матч ещё не начат по-настоящему (можно менять формат без потерь). */
    public boolean isPristine() {
        return gameNo == 1 && points[0] + points[1] == 0 && games[0] + games[1] == 0;
    }

    /** Победитель последней сыгранной партии или -1. */
    public int lastGameWinner() {
        if (finished.isEmpty()) return -1;
        int[] g = finished.get(finished.size() - 1);
        return g[0] > g[1] ? 0 : 1;
    }

    public boolean canUndo() {
        return !history.isEmpty();
    }

    // ---------- Действия ----------

    public int chooseServer(int player) {
        if (phase != CHOOSE_SERVER) return EV_NONE;
        save();
        firstServer = player;
        phase = PLAYING;
        return EV_NONE;
    }

    public int point(int p) {
        if (phase != PLAYING) return EV_NONE;
        save();
        points[p]++;
        lastScorer = p;
        int a = points[p];
        int b = points[1 - p];
        if (a >= target && a - b >= 2) {
            games[p]++;
            finished.add(new int[]{points[0], points[1]});
            phase = games[p] >= gamesToWin() ? MATCH_OVER : GAME_OVER;
            return phase == MATCH_OVER ? EV_MATCH : EV_GAME;
        }
        // В решающей партии игроки меняются сторонами, когда кто-то набирает 5 очков (10 — в партии до 21).
        if (swapEnds && isDecidingGame() && !midSwapDone && Math.max(points[0], points[1]) >= target / 2) {
            midSwapDone = true;
            p1OnLeft = !p1OnLeft;
            return EV_SWAP;
        }
        return EV_POINT;
    }

    public void nextGame() {
        if (phase != GAME_OVER) return;
        save();
        gameNo++;
        points[0] = 0;
        points[1] = 0;
        lastScorer = -1;
        midSwapDone = false;
        if (swapEnds) p1OnLeft = !p1OnLeft;
        phase = PLAYING;
    }

    public void newMatch(int target, int serveEvery, int bestOf, boolean swapEnds) {
        save();
        this.target = target;
        this.serveEvery = serveEvery;
        this.bestOf = bestOf;
        this.swapEnds = swapEnds;
        points[0] = points[1] = 0;
        games[0] = games[1] = 0;
        gameNo = 1;
        firstServer = 0;
        p1OnLeft = true;
        midSwapDone = false;
        phase = CHOOSE_SERVER;
        lastScorer = -1;
        finished.clear();
    }

    public boolean undo() {
        if (history.isEmpty()) return false;
        restore(history.remove(history.size() - 1));
        return true;
    }

    private void save() {
        history.add(serialize());
        if (history.size() > MAX_HISTORY) history.remove(0);
    }

    // ---------- Сохранение ----------

    public String serialize() {
        StringBuilder sb = new StringBuilder("v1");
        int[] v = {target, serveEvery, bestOf, swapEnds ? 1 : 0, points[0], points[1], games[0], games[1],
                gameNo, firstServer, p1OnLeft ? 1 : 0, midSwapDone ? 1 : 0, phase, lastScorer};
        for (int x : v) sb.append(',').append(x);
        sb.append(',');
        for (int i = 0; i < finished.size(); i++) {
            if (i > 0) sb.append('_');
            sb.append(finished.get(i)[0]).append('-').append(finished.get(i)[1]);
        }
        return sb.toString();
    }

    private void restore(String s) {
        String[] f = s.split(",", -1);
        int i = 1;
        target = Integer.parseInt(f[i++]);
        serveEvery = Integer.parseInt(f[i++]);
        bestOf = Integer.parseInt(f[i++]);
        swapEnds = Integer.parseInt(f[i++]) == 1;
        points[0] = Integer.parseInt(f[i++]);
        points[1] = Integer.parseInt(f[i++]);
        games[0] = Integer.parseInt(f[i++]);
        games[1] = Integer.parseInt(f[i++]);
        gameNo = Integer.parseInt(f[i++]);
        firstServer = Integer.parseInt(f[i++]);
        p1OnLeft = Integer.parseInt(f[i++]) == 1;
        midSwapDone = Integer.parseInt(f[i++]) == 1;
        phase = Integer.parseInt(f[i++]);
        lastScorer = Integer.parseInt(f[i++]);
        finished.clear();
        String g = f[i];
        if (!g.isEmpty()) {
            for (String part : g.split("_")) {
                String[] ab = part.split("-");
                finished.add(new int[]{Integer.parseInt(ab[0]), Integer.parseInt(ab[1])});
            }
        }
    }

    /** Состояние вместе с историей отмен — для сохранения между запусками. */
    public String serializeAll() {
        StringBuilder sb = new StringBuilder(serialize());
        for (String h : history) sb.append('\n').append(h);
        return sb.toString();
    }

    public static Match fromString(String all) {
        if (all == null || all.isEmpty()) return null;
        try {
            String[] lines = all.split("\n");
            Match m = new Match();
            m.restore(lines[0]);
            for (int i = 1; i < lines.length; i++) m.history.add(lines[i]);
            return m;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
