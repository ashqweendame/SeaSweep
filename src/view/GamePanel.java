package view;

import engine.BinSlot;
import engine.GameConfig;
import engine.GameEvent;
import engine.GameManager;
import engine.GameMode;
import engine.GamePhase;
import engine.GameState;
import engine.LevelData;
import engine.EcoFacts;
import engine.Playfield;
import engine.RunStats;
import engine.TutorialManager;
import io.SettingsManager;
import model.Achievement;
import model.BinType;
import model.ScoreEntry;
import model.Trash;
import model.TrashKind;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

public class GamePanel extends Canvas {

    private static final int WIDTH = GameConfig.WINDOW_WIDTH;
    private static final int HEIGHT = GameConfig.WINDOW_HEIGHT;

    private static final int TRANSITION_TICKS = 14;   // the quick fade when the screen changes
    private static final int TOAST_TICKS = 190;       // how long a trophy banner stays

    // the recap's mistake list
    private static final int LIST_TOP = 346;
    private static final int ROW_H = 40;
    private static final int OPEN_ROWS = 6;           // rows visible at once when the list is open

    // codes returned by settingsHit()
    public static final int SET_NONE = 0, SET_MUSIC_DOWN = 1, SET_MUSIC_UP = 2, SET_SFX_DOWN = 3,
            SET_SFX_UP = 4, SET_MUTE = 5, SET_SCANLINES = 6, SET_FONT = 7, SET_BACK = 8;

    private final GameManager gameManager;
    private final int width = WIDTH;
    private final int height = HEIGHT;
    private final int centerX = width / 2;

    // where the lives turtle is drawn (center x, center y, size of its box) - top-left sky
    private final int TURTLE_X = 125;
    private final int TURTLE_Y = 112;
    private final int TURTLE_SIZE = 200;

    // buttons: {x, y, width, height}
    private final int[] BTN_LEVELS = {centerX - 110, 262, 220, 56};
    private final int[] BTN_UNLIMITED = {centerX - 110, 330, 220, 56};
    private final int[] BTN_TUTORIAL = {centerX - 110, 398, 220, 56};
    private final int[] BTN_MENU_HELP = {centerX - 222, 472, 140, 40};
    private final int[] BTN_MENU_TROPHIES = {centerX - 70, 472, 140, 40};
    private final int[] BTN_MENU_SETTINGS = {centerX + 82, 472, 140, 40};
    private final int[] BTN_INTRO_START = {centerX - 70, 430, 140, 40};
    private final int[] BTN_COMPLETE_NEXT = {centerX - 165, 360, 160, 44};
    private final int[] BTN_COMPLETE_MENU = {centerX + 5, 360, 160, 44};
    private final int[] BTN_RESTART = {centerX - 138, 405, 128, 40};
    private final int[] BTN_GAMEOVER_MENU = {centerX + 10, 405, 128, 40};
    private final int[] BTN_BACK = {10, 10, 70, 32};
    private final int[] BTN_TUTORIAL_NEXT = {centerX - 75, 180, 150, 30};
    private final int[] BTN_INSTRUCTIONS_BACK = {centerX - 70, 628, 140, 36};
    private final int[] BTN_MUTE = {width - 44, 6, 34, 34};   // speaker icon, drawn on every screen

    // pause: a small button in the sky while playing, and the buttons on the pause card
    private final int[] BTN_PAUSE = {centerX - 45, 10, 90, 32};
    private final int[] BTN_PAUSE_RESUME = {centerX - 100, 275, 200, 44};
    private final int[] BTN_PAUSE_RESTART = {centerX - 100, 331, 200, 44};
    private final int[] BTN_PAUSE_MENU = {centerX - 100, 387, 200, 44};
    private final int[] BTN_PAUSE_SOUND = {centerX - 100, 443, 200, 36};

    // settings screen
    private final int[] BTN_SET_MUSIC_DOWN = {centerX - 30, 205, 44, 40};
    private final int[] BTN_SET_MUSIC_UP = {centerX + 190, 205, 44, 40};
    private final int[] BTN_SET_SFX_DOWN = {centerX - 30, 275, 44, 40};
    private final int[] BTN_SET_SFX_UP = {centerX + 190, 275, 44, 40};
    private final int[] BTN_SET_MUTE = {centerX - 30, 345, 120, 40};
    private final int[] BTN_SET_SCANLINES = {centerX - 30, 415, 120, 40};
    private final int[] BTN_SET_FONT = {centerX - 30, 485, 120, 40};

    // the recap screen's button (it only appears once the animation has finished)
    private final int[] BTN_RECAP_CONTINUE = {centerX - 100, 627, 200, 38};

    // level-select grid: levels 1-10 in 5 columns x 2 rows, the special level as one wide cell below
    private final int GRID_COLS = 5;
    private final int CELL_W = 130;
    private final int CELL_H = 110;
    private final int CELL_GAP = 24;
    private final int GRID_X = (WIDTH - (GRID_COLS * CELL_W + (GRID_COLS - 1) * CELL_GAP)) / 2;
    private final int GRID_Y = 190;

    private final Color COLOR_SKY = Color.web("#BFF0F7");
    private final Color COLOR_SEA = Color.web("#09c3db");
    private final Color COLOR_PLASTIC = Color.web("#2F5FDE");
    private final Color COLOR_TIN = Color.web("#E8383C");
    private final Color COLOR_PAPER = Color.web("#F5B400");
    private final Color COLOR_GLASS = Color.web("#2FB350");
    private final Color COLOR_METAL = Color.web("#8A97A6");
    private final Color COLOR_ORGANIC = Color.web("#8B5E34");
    private final Color COLOR_RECYCLABLE = Color.web("#19A7A0");
    private final Color COLOR_MISS = Color.web("#6F3198");
    private final Color COLOR_SCORE = Color.web("#123A52");
    private final Color COLOR_LIVES = Color.web("#E0447A");
    private final Color COLOR_GOLD = Color.web("#FFC83D");
    private final Color COLOR_SHADE = Color.rgb(0, 0, 0, 70 / 255.0);
    private final Color COLOR_GOOD = Color.web("#7CFC9A");
    private final Color COLOR_BAD = Color.web("#FF8A8A");
    private final Color COLOR_LOCKED = Color.web("#6B7C86");
    private final Color COLOR_LOCKED_TEXT = Color.web("#C9D3D9");

    private final Assets assets = new Assets(); // your drawn pictures (optional, per item)
    private final Effects effects = new Effects();

    // trophy banners waiting to be shown, and screen-change fade
    private final List<Achievement> toasts = new ArrayList<>();
    private int toastTicks = 0;
    private int lastScreenKey = -1;
    private int transitionTicks = 0;

    // the recap's lesson is word-wrapped once, not every frame
    private String lessonCacheText = "";
    private List<String> lessonCacheLines = new ArrayList<>();

    // whose mistake list is open (a new run has new stats, so it starts closed)
    private RunStats expandedStats;
    private double mistakeScroll;

    // the HOW TO PLAY text (heading, body) - wrapped once, on first use
    private final String[][] HOW_TO = {
        {"THE GOAL", "Trash washes in from both sides of the sea. Drag each piece onto the bin that matches its material before it floats away."},
        {"MIXED TRASH", "A purple badge means a piece is made of several materials. Double-click it to split it, then sort every part. Dropping it whole costs a life."},
        {"LIVES", "A wrong bin, an unsplit drop or a piece that floats away costs a life, and the turtle gets sicker. Lose all three and the run is over."},
        {"COMBOS", "Every 3 correct sorts in a row raises your score multiplier (up to x5). One mistake resets it. Sort 8 in a row to heal the turtle."},
        {"GOLDEN TRASH", "Shiny golden pieces are worth big bonus points - but they still have to go in the right bin!"},
        {"MODES", "LEVELS: clear each level to unlock the next, and finish with the special level. UNLIMITED: endless stages - how high can you score?"},
        {"CONTROLS", "Mouse: drag and drop, double-click to split.  ESC: pause.  R: restart.  M: menu.  F11: fullscreen.  Speaker icon: mute."}
    };
    private List<List<String>> howToLines = null;

    public GamePanel(GameManager gameManager) {
        super(WIDTH, HEIGHT);
        this.gameManager = gameManager;
    }

    // Called from outside every tick
    public void render() {
        GraphicsContext gc = getGraphicsContext2D();
        Fonts.setRetro(gameManager.getSettings().isRetroFont());

        GameState state = gameManager.getState();
        GamePhase phase = state == GameState.PLAYING ? gameManager.getPhase() : null;
        boolean frozen = phase == GamePhase.PAUSED;

        // a short fade whenever the screen changes (pausing and resuming don't count)
        int phaseKey = (phase == null || phase == GamePhase.PAUSED) ? GamePhase.RUNNING.ordinal() : phase.ordinal();
        int screenKey = state.ordinal() * 10 + phaseKey;
        if (screenKey != lastScreenKey) {
            lastScreenKey = screenKey;
            transitionTicks = TRANSITION_TICKS;
        }
        if (!frozen) {
            effects.update();
            if (transitionTicks > 0) {
                transitionTicks--;
            }
            tickToasts();
        }

        gc.setGlobalAlpha(1.0);
        gc.clearRect(0, 0, width, height);

        // Canvas keeps its state between frames, so reset what we rely on
        gc.setFont(bold(16));
        gc.setImageSmoothing(true);
        gc.setLineWidth(1);

        gc.save();
        gc.translate(effects.getShakeX(), effects.getShakeY());
        switch (state) {
            case MENU:
                drawMenu(gc);
                break;
            case LEVEL_SELECT:
                drawLevelSelect(gc);
                break;
            case TUTORIAL:
                drawTutorial(gc);
                break;
            case INSTRUCTIONS:
                drawInstructions(gc);
                break;
            case ACHIEVEMENTS:
                drawAchievements(gc);
                break;
            case SETTINGS:
                drawSettings(gc);
                break;
            default:
                drawGame(gc);
                break;
        }
        effects.draw(gc);
        gc.restore();

        if (gameManager.getSettings().isScanlines()) {
            drawScanlines(gc);
        }
        effects.drawFlash(gc, width, height);
        drawToast(gc);
        drawMuteButton(gc);

        if (transitionTicks > 0) {
            gc.setFill(Color.rgb(8, 20, 30, transitionTicks / (double) TRANSITION_TICKS));
            gc.fillRect(0, 0, width, height);
        }
    }

    // ================= events from the rules =================

    public void onEvent(GameEvent e) {
        double x = e.getX();
        double y = e.getY();

        switch (e.getType()) {
            case SORTED: {
                BinType bin = e.getBin();
                effects.burst(x, y, bin != null ? getBinColor(bin) : Color.WHITE, 16, 3.2);
                effects.burst(x, y, Color.WHITE, 6, 2.2);
                if (bin != null) effects.pulseBin(bin);
                if (e.getValue() > 0) {
                    effects.popup("+" + e.getValue(), x, y - 36, COLOR_GOOD, e.getExtra() >= GameManager.STREAK_PER_TIER ? 26 : 22);
                }
                break;
            }
            case GOLDEN:
                effects.burst(x, y, COLOR_GOLD, 36, 4.5);
                effects.popup("GOLDEN +" + e.getValue(), x, y - 70, COLOR_GOLD, 20);
                break;
            case WRONG:
                effects.burst(x, y, COLOR_BAD, 18, 3.5);
                effects.popup("WRONG BIN!", x, y - 36, COLOR_BAD, 20);
                effects.shake(7);
                effects.flash(Color.RED, 10);
                break;
            case UNSPLIT:
                effects.burst(x, y, COLOR_BAD, 14, 3);
                effects.popup("SPLIT IT FIRST!", x, y - 36, COLOR_BAD, 18);
                effects.shake(7);
                effects.flash(Color.RED, 10);
                break;
            case NEEDS_SPLIT:
                effects.popup("SPLIT IT FIRST!", x, y - 36, COLOR_BAD, 16);
                break;
            case MISSED:
                effects.burst(x, y, COLOR_MISS, 12, 2.5);
                effects.popup("MISSED!", x, y - 24, COLOR_BAD, 20);
                effects.shake(5);
                break;
            case SPLIT:
                effects.burst(x, y, Color.WHITE, 14, 3);
                effects.popup("SPLIT!", x, y - 30, Color.YELLOW, 18);
                break;
            case STREAK:
                effects.burst(centerX, 170, Color.YELLOW, 30, 4.5);
                effects.popup("COMBO x" + e.getValue() + "!", centerX, 170, Color.YELLOW, 34);
                break;
            case EXTRA_LIFE:
                effects.burst(TURTLE_X, TURTLE_Y, COLOR_GOOD, 30, 4);
                effects.popup("+1 LIFE", TURTLE_X, TURTLE_Y - 90, COLOR_GOOD, 24);
                break;
            case STAGE_UP:
                effects.popup("STAGE " + e.getValue(), centerX, 170, Color.WHITE, 30);
                break;
            case BONUS:
                // sits in the gap between the bin tiles and "WHAT WENT WRONG" on the recap card
                effects.popup(e.getText() + " +" + e.getValue(), centerX, 315, Color.YELLOW, 20, false);
                break;
            case LEVEL_COMPLETE:
                effects.confetti(width);
                break;
            case VICTORY:
                effects.confetti(width);
                effects.confetti(width);
                break;
            case GAME_OVER:
                effects.flash(Color.BLACK, 24);
                effects.shake(9);
                break;
            case RECORD:
                effects.confetti(width);
                break;
            case ACHIEVEMENT:
                try {
                    toasts.add(Achievement.valueOf(e.getText()));
                    if (toasts.size() == 1) {
                        toastTicks = TOAST_TICKS;
                    }
                } catch (IllegalArgumentException ex) {
                    // unknown trophy name: ignore
                }
                break;
            default:
                break;
        }
    }

    private void tickToasts() {
        if (!toasts.isEmpty()) {
            toastTicks--;
            if (toastTicks <= 0) {
                toasts.remove(0);
                toastTicks = TOAST_TICKS;
            }
        }
    }

    // ================= screens =================

    private void drawMenu(GraphicsContext gc) {
        drawBackground(gc);
        long now = System.currentTimeMillis();

        Font titleFont = bold(52);
        gc.setFill(COLOR_SHADE);
        drawCentered(gc, "SEA SWEEP", titleFont, centerX + 3, 113);
        gc.setFill(COLOR_SCORE);
        drawCentered(gc, "SEA SWEEP", titleFont, centerX, 110);
        drawCentered(gc, "Sort the trash. Save the sea.", bold(18), centerX, 145);

        // a few of the trash pieces, bobbing on the waves
        TrashKind[] showcase = {TrashKind.PAPER_TRASH, TrashKind.PLASTIC_TRASH, TrashKind.WINE_BOTTLE, TrashKind.CAN};
        for (int i = 0; i < showcase.length; i++) {
            double bob = Math.sin(now / 320.0 + i * 0.9) * 6;
            drawKindSprite(gc, showcase[i], centerX - 150 + i * 100, 200 + bob, 60);
        }

        Font btnFont = bold(26);
        drawButton(gc, BTN_LEVELS, COLOR_GLASS, "LEVELS", btnFont, Color.WHITE, true);
        drawButton(gc, BTN_UNLIMITED, COLOR_PAPER, "UNLIMITED", btnFont, COLOR_SCORE, true);
        drawButton(gc, BTN_TUTORIAL, COLOR_PLASTIC, "TUTORIAL", btnFont, Color.WHITE, true);

        Font small = bold(13);
        drawButton(gc, BTN_MENU_HELP, Color.WHITE, "HOW TO PLAY", small, COLOR_SCORE, true);
        drawButton(gc, BTN_MENU_TROPHIES, Color.WHITE, "TROPHIES " + gameManager.getUnlockedCount() + "/" + Achievement.values().length,
                small, COLOR_SCORE, true);
        drawButton(gc, BTN_MENU_SETTINGS, Color.WHITE, "SETTINGS", small, COLOR_SCORE, true);

        // personal bests
        gc.setFill(Color.WHITE);
        drawCentered(gc, "BEST   LEVELS " + gameManager.getBestScore(GameMode.LEVELS)
                + "   UNLIMITED " + gameManager.getBestScore(GameMode.UNLIMITED), bold(14), centerX, 548);
        int bestStreak = gameManager.getBestStreakEver();
        if (bestStreak > 0) {
            drawCentered(gc, "BEST COMBO " + bestStreak + " IN A ROW", bold(12), centerX, 572);
        }

        drawCentered(gc, "L: levels   U: unlimited   T: tutorial   H: help   A: trophies   S: settings",
                plain(13), centerX, 606);

        if ((now / 550) % 2 == 0) {
            gc.setFill(Color.YELLOW);
            drawCentered(gc, "PRESS ENTER TO PLAY", bold(20), centerX, 650);
        }
    }

    // ---- how to play ----

    private void drawInstructions(GraphicsContext gc) {
        drawBackground(gc);
        gc.setFill(Color.rgb(0, 0, 0, 110 / 255.0));
        gc.fillRect(0, 0, width, height);
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(50, 25, 800, 650, 28, 28);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, "HOW TO PLAY", bold(34), centerX, 78);

        List<List<String>> wrapped = howToLines();
        double y = 118;
        for (int i = 0; i < HOW_TO.length; i++) {
            gc.setFill(Color.YELLOW);
            gc.setFont(bold(18));
            gc.fillText(HOW_TO[i][0], 90, y);
            y += 22;

            gc.setFill(Color.WHITE);
            gc.setFont(plain(15));
            for (String line : wrapped.get(i)) {
                gc.fillText(line, 90, y);
                y += 20;
            }
            y += 12;
        }

        drawButton(gc, BTN_INSTRUCTIONS_BACK, COLOR_GLASS, "BACK", bold(16), Color.WHITE, false);
    }

    private List<List<String>> howToLines() {
        if (howToLines == null) {
            howToLines = new ArrayList<>();
            Font font = plain(15);
            for (String[] section : HOW_TO) {
                howToLines.add(wrapText(section[1], font, 720));
            }
        }
        return howToLines;
    }

    // ---- trophies ----

    private void drawAchievements(GraphicsContext gc) {
        drawBackground(gc);

        Font titleFont = bold(40);
        gc.setFill(COLOR_SHADE);
        drawCentered(gc, "TROPHIES", titleFont, centerX + 3, 103);
        gc.setFill(COLOR_SCORE);
        drawCentered(gc, "TROPHIES", titleFont, centerX, 100);
        drawCentered(gc, gameManager.getUnlockedCount() + " of " + Achievement.values().length + " unlocked",
                bold(16), centerX, 135);

        Achievement[] all = Achievement.values();
        int cellW = 410;
        int cellH = 62;
        int gap = 10;
        int startX = (width - (2 * cellW + gap)) / 2;
        int startY = 160;

        for (int i = 0; i < all.length; i++) {
            Achievement a = all[i];
            int x = startX + (i % 2) * (cellW + gap);
            int y = startY + (i / 2) * (cellH + gap);
            boolean got = gameManager.isAchievementUnlocked(a);
            boolean hidden = a.isSecret() && !got;

            gc.setFill(COLOR_SHADE);
            gc.fillRoundRect(x + 3, y + 4, cellW, cellH, 14, 14);
            gc.setFill(got ? COLOR_SCORE : COLOR_LOCKED);
            gc.fillRoundRect(x, y, cellW, cellH, 14, 14);
            if (got) {
                gc.setStroke(COLOR_GOLD);
                gc.setLineWidth(3);
                gc.strokeRoundRect(x, y, cellW, cellH, 14, 14);
                gc.setLineWidth(1);
                drawStar(gc, x + 34, y + 31, 19, COLOR_GOLD);
            } else {
                drawPadlock(gc, x + 34, y + 27);
            }

            gc.setFill(got ? Color.WHITE : COLOR_LOCKED_TEXT);
            gc.setFont(bold(15));
            gc.fillText(hidden ? "???" : a.getTitle(), x + 68, y + 27);
            gc.setFont(plain(13));
            gc.fillText(hidden ? "A secret. Keep sweeping to find it!" : a.getDescription(), x + 68, y + 48);
        }

        drawButton(gc, BTN_BACK, Color.WHITE, "BACK", bold(14), COLOR_MISS, false);
    }

    // ---- settings ----

    private void drawSettings(GraphicsContext gc) {
        drawBackground(gc);
        SettingsManager s = gameManager.getSettings();

        Font titleFont = bold(40);
        gc.setFill(COLOR_SHADE);
        drawCentered(gc, "SETTINGS", titleFont, centerX + 3, 103);
        gc.setFill(COLOR_SCORE);
        drawCentered(gc, "SETTINGS", titleFont, centerX, 100);

        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(centerX - 300, 170, 600, 400, 24, 24);

        gc.setFill(Color.WHITE);
        gc.setFont(bold(16));
        gc.fillText("MUSIC VOLUME", centerX - 270, 231);
        gc.fillText("EFFECTS VOLUME", centerX - 270, 301);
        gc.fillText("MUTE ALL", centerX - 270, 371);
        gc.fillText("SCANLINES", centerX - 270, 441);
        gc.fillText("PIXEL FONT", centerX - 270, 511);

        drawVolumeRow(gc, BTN_SET_MUSIC_DOWN, BTN_SET_MUSIC_UP, s.getMusicVolume());
        drawVolumeRow(gc, BTN_SET_SFX_DOWN, BTN_SET_SFX_UP, s.getSfxVolume());

        drawButton(gc, BTN_SET_MUTE, s.isMuted() ? COLOR_TIN : COLOR_GLASS, s.isMuted() ? "YES" : "NO", bold(16), Color.WHITE, false);
        drawButton(gc, BTN_SET_SCANLINES, s.isScanlines() ? COLOR_GLASS : COLOR_LOCKED, s.isScanlines() ? "ON" : "OFF", bold(16), Color.WHITE, false);
        String fontText = !Fonts.isRetroAvailable() ? "N/A" : (s.isRetroFont() ? "ON" : "OFF");
        drawButton(gc, BTN_SET_FONT, (Fonts.isRetroAvailable() && s.isRetroFont()) ? COLOR_GLASS : COLOR_LOCKED,
                fontText, bold(16), Color.WHITE, false);

        gc.setFill(COLOR_LOCKED_TEXT);
        drawCentered(gc, "Changes are saved automatically.   ESC: back", plain(13), centerX, 556);

        drawButton(gc, BTN_BACK, Color.WHITE, "BACK", bold(14), COLOR_MISS, false);
    }

    private void drawVolumeRow(GraphicsContext gc, int[] down, int[] up, double volume) {
        drawButton(gc, down, COLOR_PLASTIC, "-", bold(22), Color.WHITE, false);
        drawButton(gc, up, COLOR_PLASTIC, "+", bold(22), Color.WHITE, false);

        int filled = (int) Math.round(volume * 10);
        for (int k = 0; k < 10; k++) {
            gc.setFill(k < filled ? COLOR_GOOD : COLOR_LOCKED);
            gc.fillRect(centerX + 22 + k * 16, down[1] + 10, 14, 20);
        }
    }

    // which settings control is at this point (SET_NONE = none)
    public int settingsHit(double x, double y) {
        if (hit(BTN_SET_MUSIC_DOWN, x, y)) return SET_MUSIC_DOWN;
        if (hit(BTN_SET_MUSIC_UP, x, y)) return SET_MUSIC_UP;
        if (hit(BTN_SET_SFX_DOWN, x, y)) return SET_SFX_DOWN;
        if (hit(BTN_SET_SFX_UP, x, y)) return SET_SFX_UP;
        if (hit(BTN_SET_MUTE, x, y)) return SET_MUTE;
        if (hit(BTN_SET_SCANLINES, x, y)) return SET_SCANLINES;
        if (hit(BTN_SET_FONT, x, y)) return SET_FONT;
        if (hit(BTN_BACK, x, y)) return SET_BACK;
        return SET_NONE;
    }

    // ---- level select: a grid of locked / open / cleared levels ----

    private void drawLevelSelect(GraphicsContext gc) {
        drawBackground(gc);

        Font titleFont = bold(40);
        gc.setFill(COLOR_SHADE);
        drawCentered(gc, "SELECT LEVEL", titleFont, centerX + 3, 103);
        gc.setFill(COLOR_SCORE);
        drawCentered(gc, "SELECT LEVEL", titleFont, centerX, 100);
        drawCentered(gc, "Clear a level to unlock the next one.", bold(16), centerX, 135);

        for (int level = 1; level <= LevelData.TOTAL_LEVELS; level++) {
            drawLevelCell(gc, level);
        }

        drawButton(gc, BTN_BACK, Color.WHITE, "BACK", bold(14), COLOR_MISS, false);
    }

    private void drawLevelCell(GraphicsContext gc, int level) {
        int[] b = levelCell(level);
        boolean unlocked = gameManager.isUnlocked(level);
        boolean cleared = gameManager.isCleared(level);
        boolean special = level == LevelData.SPECIAL_LEVEL;
        boolean next = unlocked && !cleared;   // the level you are up to

        gc.setFill(COLOR_SHADE);
        gc.fillRoundRect(b[0] + 4, b[1] + 6, b[2], b[3], 16, 16);

        Color fill;
        if (!unlocked) {
            fill = COLOR_LOCKED;
        } else if (special) {
            fill = COLOR_MISS;
        } else if (cleared) {
            fill = COLOR_GLASS;
        } else {
            fill = COLOR_PLASTIC;
        }
        gc.setFill(fill);
        gc.fillRoundRect(b[0], b[1], b[2], b[3], 16, 16);

        if (next) {
            gc.setStroke(Color.YELLOW);
            gc.setLineWidth(4);
            gc.strokeRoundRect(b[0], b[1], b[2], b[3], 16, 16);
            gc.setLineWidth(1);
        }

        double cx = b[0] + b[2] / 2.0;
        double cy = b[1] + b[3] / 2.0;
        gc.setFill(unlocked ? Color.WHITE : COLOR_LOCKED_TEXT);
        if (special) {
            drawCentered(gc, "SPECIAL LEVEL", bold(24), cx, cy + 6);
        } else {
            drawCentered(gc, String.valueOf(level), bold(40), cx, cy + 10);
        }

        String status = !unlocked ? "LOCKED" : (cleared ? "CLEARED" : "PLAY");
        drawCentered(gc, status, bold(12), cx, b[1] + b[3] - 12);

        double badgeX = b[0] + b[2] - 20;
        double badgeY = b[1] + 22;
        if (!unlocked) {
            drawPadlock(gc, badgeX, badgeY);
        } else if (cleared) {
            drawCheck(gc, badgeX, badgeY);
        }
    }

    private void drawCheck(GraphicsContext gc, double cx, double cy) {
        gc.setFill(Color.WHITE);
        gc.fillOval(cx - 11, cy - 11, 22, 22);
        gc.setStroke(COLOR_GLASS);
        gc.setLineWidth(3);
        gc.strokeLine(cx - 5, cy, cx - 1, cy + 4);
        gc.strokeLine(cx - 1, cy + 4, cx + 6, cy - 4);
        gc.setLineWidth(1);
    }

    private void drawPadlock(GraphicsContext gc, double cx, double cy) {
        gc.setStroke(COLOR_LOCKED_TEXT);
        gc.setLineWidth(3);
        gc.strokeArc(cx - 6, cy - 14, 12, 20, 0, 180, ArcType.OPEN);   // shackle
        gc.setLineWidth(1);
        gc.setFill(COLOR_LOCKED_TEXT);
        gc.fillRoundRect(cx - 10, cy - 4, 20, 16, 4, 4);               // body
    }

    private void drawStar(GraphicsContext gc, double cx, double cy, double r, Color color) {
        double[] xs = new double[10];
        double[] ys = new double[10];
        for (int i = 0; i < 10; i++) {
            double rad = (i % 2 == 0) ? r : r * 0.45;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            xs[i] = cx + Math.cos(a) * rad;
            ys[i] = cy + Math.sin(a) * rad;
        }
        gc.setFill(color);
        gc.fillPolygon(xs, ys, 10);
    }

    private int[] levelCell(int level) {
        if (level == LevelData.SPECIAL_LEVEL) {
            int y = GRID_Y + 2 * (CELL_H + CELL_GAP);
            return new int[]{centerX - 150, y, 300, 90};
        }
        int index = level - 1;
        int col = index % GRID_COLS;
        int row = index / GRID_COLS;
        return new int[]{GRID_X + col * (CELL_W + CELL_GAP), GRID_Y + row * (CELL_H + CELL_GAP), CELL_W, CELL_H};
    }

    // which level's cell is at this point (0 = none)
    public int levelAt(double x, double y) {
        for (int level = 1; level <= LevelData.TOTAL_LEVELS; level++) {
            if (hit(levelCell(level), x, y)) {
                return level;
            }
        }
        return 0;
    }

    private void drawTutorial(GraphicsContext gc) {
        TutorialManager tutorial = gameManager.getTutorial();

        drawBackground(gc);
        drawPlayfield(gc, tutorial.getPlayfield(), true);

        // instruction panel over the sky
        int panelX = centerX - 230;
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(panelX, 15, 460, 210, 20, 20);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, tutorial.getTitle(), bold(22), centerX, 48);

        Font stepFont = plain(12);
        String stepText = tutorial.getStepNumber() + "/" + tutorial.getTotalSteps();
        gc.setFill(Color.WHITE);
        gc.setFont(stepFont);
        gc.fillText(stepText, panelX + 445 - textWidth(stepText, stepFont), 38);

        Font bodyFont = plain(15);
        String[] lines = tutorial.getBodyLines();
        for (int i = 0; i < lines.length; i++) {
            drawCentered(gc, lines[i], bodyFont, centerX, 80 + i * 22);
        }

        String feedback = tutorial.getFeedback();
        if (!feedback.isEmpty()) {
            gc.setFill(tutorial.isFeedbackGood() ? COLOR_GOOD : COLOR_BAD);
            drawCentered(gc, feedback, bold(15), centerX, 170);
        } else {
            gc.setFill(Color.YELLOW);
            drawCentered(gc, tutorial.getPrompt(), bold(15), centerX, 170);
        }

        String buttonLabel = tutorial.getButtonLabel();
        if (!buttonLabel.isEmpty()) {
            drawButton(gc, BTN_TUTORIAL_NEXT, COLOR_GLASS, buttonLabel, bold(15), Color.WHITE, false);
        }

        drawButton(gc, BTN_BACK, Color.WHITE, "MENU", bold(14), COLOR_MISS, false);
    }

    private void drawGame(GraphicsContext gc) {
        Playfield field = gameManager.getPlayfield();
        GamePhase phase = gameManager.getPhase();
        boolean over = phase == GamePhase.GAME_OVER;
        boolean paused = phase == GamePhase.PAUSED;
        boolean recap = phase == GamePhase.RECAP;

        drawBackground(gc);
        drawPlayfield(gc, field, !over && !paused && !recap);   // game over / pause / recap: the bins stay, the trash is hidden

        if (over) {
            drawGameOverScreen(gc);        // dims the scene first, so the HUD below stays bright
        }

        drawTurtle(gc);
        drawHud(gc);

        if (phase == GamePhase.RUNNING) {
            drawMessage(gc);
            drawButton(gc, BTN_PAUSE, Color.WHITE, "PAUSE", bold(14), COLOR_SCORE, false);
        } else if (phase == GamePhase.INTRO) {
            drawLevelIntro(gc);
        } else if (phase == GamePhase.LEVEL_COMPLETE) {
            drawLevelComplete(gc);
        } else if (paused) {
            drawPausedCard(gc);
        } else if (recap) {
            drawRecap(gc);
        }
    }

    // fresh / trashed / super-trashed turtle by lives; dead turtle on game over
    private void drawTurtle(GraphicsContext gc) {
        int lives = gameManager.isGameOver() ? 0 : gameManager.getLives();
        Image turtle = assets.getTurtle(lives);
        if (turtle != null) {
            drawSprite(gc, turtle, TURTLE_X, TURTLE_Y, TURTLE_SIZE);
        }
    }

    private void drawHud(GraphicsContext gc) {
        double hudCenter = width - 125;

        gc.setFill(COLOR_SCORE);
        drawCentered(gc, "Score: " + gameManager.getScore(), bold(16), hudCenter, 30);
        drawCentered(gc, gameManager.getLevelLabel(), bold(14), hudCenter, 55);

        gc.setFill(COLOR_LIVES);
        drawCentered(gc, "Lives: " + gameManager.getLives(), bold(16), hudCenter, 80);

        gc.setFill(COLOR_SCORE);
        drawCentered(gc, gameManager.getProgressText(), bold(13), hudCenter, 104);

        // combo: the streak, the multiplier it earns, and a 3-segment bar to the next multiplier
        int streak = gameManager.getStreak();
        if (streak > 0) {
            int mult = gameManager.getMultiplier();
            gc.setFill(mult >= 2 ? COLOR_LIVES : COLOR_SCORE);
            drawCentered(gc, "STREAK " + streak + "  x" + mult, bold(14), hudCenter, 128);

            boolean maxed = mult >= GameManager.MAX_MULTIPLIER;
            int into = streak % GameManager.STREAK_PER_TIER;
            for (int s = 0; s < GameManager.STREAK_PER_TIER; s++) {
                gc.setFill(maxed || s < into ? COLOR_LIVES : COLOR_SHADE);
                gc.fillRect(hudCenter - 80 + s * 55, 137, 50, 8);
            }
        }
    }

    // short banner above the sea: "NEW: Coffee Cup!", "Wrong bin!", "Washed away!"
    private void drawMessage(GraphicsContext gc) {
        String message = gameManager.getMessage();
        if (message.isEmpty()) return;

        Font font = bold(16);
        int w = textWidth(message, font);
        gc.setFill(Color.rgb(18, 58, 82, 0.9));
        gc.fillRoundRect(centerX - w / 2.0 - 14, 192, w + 28, 34, 16, 16);
        gc.setFill(gameManager.isMessageGood() ? COLOR_GOOD : COLOR_BAD);
        drawCentered(gc, message, font, centerX, 215);
    }

    // ================= the sea: bins and floating trash =================

    private void drawPlayfield(GraphicsContext gc, Playfield field, boolean showTrash) {
        BinSlot hovered = field.getHoveredSlot();
        for (BinSlot slot : field.getBinSlots()) {
            drawBin(gc, slot, slot == hovered);
        }

        if (showTrash) {
            for (Trash trash : field.getItems()) {   // the piece being dragged is last, so it is on top
                drawTrash(gc, trash, trash == field.getDragged());
            }
        }
    }

    private void drawBin(GraphicsContext gc, BinSlot slot, boolean hovered) {
        int x = slot.getX();
        int y = slot.getY();
        int w = slot.getWidth();
        int h = slot.getHeight();

        Image art = assets.getBin(slot.getType());
        if (art != null) {
            gc.drawImage(art, x, y, w, h);
        } else {
            gc.setFill(COLOR_SHADE);
            gc.fillRoundRect(x + 3, y + 6, w, h, 18, 18);
            gc.setFill(getBinColor(slot.getType()));
            gc.fillRoundRect(x, y, w, h, 18, 18);
        }

        if (hovered) {
            gc.setFill(Color.rgb(255, 255, 255, 0.35));
            gc.fillRoundRect(x - 4, y - 30, w + 8, h + 34, 20, 20);
        }

        // a quick white flash when this bin has just caught something
        int pulse = effects.getBinPulse(slot.getType());
        if (pulse > 0) {
            gc.setFill(Color.rgb(255, 255, 255, 0.5 * pulse / 12.0));
            gc.fillRoundRect(x - 3, y - 3, w + 6, h + 6, 20, 20);
        }

        // name plate above the bin
        String label = slot.getType().getLabel();
        Font font = bold(12);
        int plateW = textWidth(label, font) + 16;
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(x + w / 2.0 - plateW / 2.0, y - 24, plateW, 20, 10, 10);
        gc.setFill(Color.WHITE);
        drawCentered(gc, label, font, x + w / 2.0, y - 9);
    }

    private void drawTrash(GraphicsContext gc, Trash trash, boolean dragged) {
        double size = trash.getSize() * (dragged ? 1.15 : 1.0);

        if (trash.isGolden()) {
            drawGoldenGlow(gc, trash, size);
        }

        if (dragged) {
            gc.setFill(COLOR_SHADE);
            gc.fillOval(trash.getX() - size / 2, trash.getY() + size / 2 - 4, size, 14);
        }

        drawKindSprite(gc, trash.getKind(), trash.getX(), trash.getY(), size);

        if (trash.isGolden()) {
            drawStar(gc, trash.getX() - size / 2 + 8, trash.getY() - size / 2 + 8, 11, COLOR_GOLD);
        }

        if (trash.isComposite()) {
            // purple badge = made of several pieces (double-click to split)
            double bx = trash.getX() + size / 2 - 8;
            double by = trash.getY() - size / 2 + 8;
            gc.setFill(COLOR_MISS);
            gc.fillOval(bx - 11, by - 11, 22, 22);
            gc.setFill(Color.WHITE);
            drawCentered(gc, String.valueOf(trash.getKind().getParts().size()), bold(13), bx, by + 5);
        }
    }

    // a pulsing gold halo with a few sparkles: a bonus piece
    private void drawGoldenGlow(GraphicsContext gc, Trash trash, double size) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0);
        double r = size * (0.62 + 0.06 * pulse);
        gc.setFill(Color.rgb(255, 200, 61, 0.22 + 0.2 * pulse));
        gc.fillOval(trash.getX() - r, trash.getY() - r, r * 2, r * 2);
        gc.setStroke(COLOR_GOLD);
        gc.setLineWidth(3);
        gc.strokeOval(trash.getX() - r, trash.getY() - r, r * 2, r * 2);
        gc.setLineWidth(1);

        if (Math.random() < 0.12) {
            effects.sparkle(trash.getX() + (Math.random() - 0.5) * size, trash.getY() + (Math.random() - 0.5) * size);
        }
    }

    // your picture if it exists, otherwise a colored circle with the name
    private void drawKindSprite(GraphicsContext gc, TrashKind kind, double cx, double cy, double size) {
        Image sprite = assets.getTrash(kind);
        if (sprite != null) {
            drawSprite(gc, sprite, cx, cy, size);
            return;
        }

        gc.setFill(kind.isComposite() ? COLOR_MISS : getBinColor(kind.getBin()));
        gc.fillOval(cx - size / 2, cy - size / 2, size, size);
        gc.setFill(Color.WHITE);
        drawCentered(gc, kind.getDisplayName(), bold(11), cx, cy + 4);
    }

    // ================= background =================

    private void drawBackground(GraphicsContext gc) {
        Image background = assets.getBackground();
        if (background != null) {
            gc.drawImage(background, 0, 0, width, height);
            return;
        }

        gc.setFill(COLOR_SKY);
        gc.fillRect(0, 0, width, 225);

        gc.setFill(COLOR_SEA);
        gc.fillRect(0, 225, width, height - 225);
    }

    // ================= cards over the game =================

    private void drawLevelIntro(GraphicsContext gc) {
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(centerX - 220, 150, 440, 340, 24, 24);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, gameManager.getLevelData().getTitle(), bold(34), centerX, 198);

        gc.setFill(Color.WHITE);
        drawCentered(gc, "NEW: " + gameManager.getLevelData().getNewKindsText(), bold(22), centerX, 235);

        List<TrashKind> featured = gameManager.getLevelData().getNewKinds();
        for (int i = 0; i < featured.size(); i++) {
            double cx = centerX + (i - (featured.size() - 1) / 2.0) * 140;
            drawKindSprite(gc, featured.get(i), cx, 315, 110);
        }

        Font hintFont = plain(15);
        String[] hints = gameManager.getLevelData().getHintLines();
        for (int i = 0; i < hints.length; i++) {
            drawCentered(gc, hints[i], hintFont, centerX, 393 + i * 22);
        }

        drawButton(gc, BTN_INTRO_START, COLOR_GLASS, "START", bold(20), Color.WHITE, false);
    }

    private void drawLevelComplete(GraphicsContext gc) {
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(centerX - 200, 220, 400, 230, 24, 24);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, gameManager.getLevelData().getTitle() + " COMPLETE!", bold(28), centerX, 275);

        gc.setFill(Color.WHITE);
        drawCentered(gc, "Score: " + gameManager.getScore(), plain(20), centerX, 315);

        if (gameManager.getLevel() == (LevelData.SPECIAL_LEVEL - 1)) {
            drawCentered(gc, "A special level is next!", plain(14), centerX, 345);
        }

        drawButton(gc, BTN_COMPLETE_NEXT, COLOR_GLASS, "NEXT LEVEL", bold(18), Color.WHITE, false);
        drawButton(gc, BTN_COMPLETE_MENU, Color.WHITE, "LEVELS", bold(18), COLOR_PLASTIC, false);
    }

    // the card shown by ESC / the PAUSE button
    private void drawPausedCard(GraphicsContext gc) {
        gc.setFill(Color.rgb(0, 0, 0, 110 / 255.0));
        gc.fillRect(0, 0, width, height);

        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(centerX - 160, 205, 320, 305, 24, 24);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, "PAUSED", bold(34), centerX, 252);

        drawButton(gc, BTN_PAUSE_RESUME, COLOR_GLASS, "RESUME", bold(20), Color.WHITE, false);
        drawButton(gc, BTN_PAUSE_RESTART, COLOR_PAPER, "RESTART", bold(20), COLOR_SCORE, false);
        drawButton(gc, BTN_PAUSE_MENU, Color.WHITE, "MENU", bold(20), COLOR_PLASTIC, false);
        drawButton(gc, BTN_PAUSE_SOUND, COLOR_LOCKED,
                gameManager.getSettings().isMuted() ? "SOUND: OFF" : "SOUND: ON", bold(14), Color.WHITE, false);

        gc.setFill(Color.WHITE);
        drawCentered(gc, "ESC: resume     R: restart     M: menu", plain(13), centerX, 497);
    }

    // ================= recap: what you sorted, what went wrong, what to remember =================

    private void drawRecap(GraphicsContext gc) {
        RunStats stats = gameManager.getStats();
        int t = gameManager.getRecapTicks();

        gc.setFill(Color.rgb(0, 0, 0, 110 / 255.0));
        gc.fillRect(0, 0, width, height);
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(50, 25, 800, 650, 28, 28);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, gameManager.getRecapTitle(), bold(34), centerX, 75);

        gc.setFill(Color.WHITE);
        drawCentered(gc, "Score " + gameManager.getScore()
                + "   |   Sorted " + stats.getSortedCount()
                + "   |   Missed " + stats.getMissedCount()
                + "   |   Wrong " + stats.getWrongCount()
                + "   |   Combo " + gameManager.getBestStreak(), bold(16), centerX, 105);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, "WHAT YOU SORTED", bold(15), centerX, 140);
        drawRecapBins(gc, stats, t);

        gc.setFill(Color.YELLOW);
        drawCentered(gc, "WHAT WENT WRONG", bold(15), centerX, 332);
        drawRecapMistakes(gc, stats, t);

        if (!isMistakeListOpen()) {
            drawRecapLesson(gc, stats, t);   // the open list takes the lesson box's space
        }

        if (gameManager.isRecapDone()) {
            drawButton(gc, BTN_RECAP_CONTINUE, COLOR_GLASS, "CONTINUE", bold(18), Color.WHITE, false);
        } else {
            gc.setFill(Color.WHITE);
            drawCentered(gc, "Click or press ENTER to skip", plain(13), centerX, 650);
        }
    }

    // one tile per bin: sorted pieces fly in one after another and the counts tick up as they land
    private void drawRecapBins(GraphicsContext gc, RunStats stats, int t) {
        List<BinType> bins = gameManager.getRecapBins();
        int n = bins.size();
        if (n == 0) return;

        int gap = 10;
        int tileW = Math.min(110, (760 - gap * (n - 1)) / n);
        int tileH = 150;
        int tileY = 152;
        int startX = centerX - (n * tileW + (n - 1) * gap) / 2;

        List<RunStats.SortEvent> events = stats.getSorted();
        int[] counts = new int[n];
        double[] pulse = new double[n];
        List<List<TrashKind>> kinds = new ArrayList<>();
        for (int b = 0; b < n; b++) {
            kinds.add(new ArrayList<>());
        }

        // what has landed so far
        for (int i = 0; i < events.size(); i++) {
            int land = stats.getLandTick(i);
            if (land > t) continue;

            int b = bins.indexOf(events.get(i).getBin());
            if (b < 0) continue;

            counts[b]++;
            TrashKind kind = events.get(i).getKind();
            if (!kinds.get(b).contains(kind)) {
                kinds.get(b).add(kind);
            }
            int since = t - land;
            if (since < 8) {
                pulse[b] = Math.max(pulse[b], 1 - since / 8.0);   // a quick flash when something lands
            }
        }

        for (int b = 0; b < n; b++) {
            int x = startX + b * (tileW + gap);
            double cx = x + tileW / 2.0;

            gc.setFill(COLOR_SHADE);
            gc.fillRoundRect(x + 3, tileY + 5, tileW, tileH, 16, 16);
            gc.setFill(getBinColor(bins.get(b)));
            gc.fillRoundRect(x, tileY, tileW, tileH, 16, 16);
            if (pulse[b] > 0) {
                gc.setFill(Color.rgb(255, 255, 255, 0.4 * pulse[b]));
                gc.fillRoundRect(x, tileY, tileW, tileH, 16, 16);
            }

            // name plate
            String label = bins.get(b).getLabel();
            Font labelFont = bold(12);
            int plateW = textWidth(label, labelFont) + 14;
            gc.setFill(COLOR_SCORE);
            gc.fillRoundRect(cx - plateW / 2.0, tileY + 8, plateW, 20, 10, 10);
            gc.setFill(Color.WHITE);
            drawCentered(gc, label, labelFont, cx, tileY + 22);

            // count
            gc.setFill(Color.WHITE);
            gc.fillRoundRect(cx - 30, tileY + 40, 60, 46, 14, 14);
            gc.setFill(COLOR_SCORE);
            drawCentered(gc, String.valueOf(counts[b]), bold(34), cx, tileY + 76);

            // which kinds ended up in this bin
            List<TrashKind> shown = kinds.get(b);
            int icons = Math.min(3, shown.size());
            for (int j = 0; j < icons; j++) {
                drawKindSprite(gc, shown.get(j), cx + (j - (icons - 1) / 2.0) * 34, tileY + 112, 30);
            }
            if (shown.size() > 3) {
                gc.setFill(Color.WHITE);
                gc.fillRoundRect(cx - 14, tileY + 132, 28, 14, 7, 7);
                gc.setFill(COLOR_SCORE);
                drawCentered(gc, "+" + (shown.size() - 3), bold(11), cx, tileY + 143);
            }
        }

        // the pieces that are in the air right now
        for (int i = 0; i < events.size(); i++) {
            int launch = stats.getLaunchTick(i);
            int land = stats.getLandTick(i);
            if (t < launch || t >= land) continue;

            int b = bins.indexOf(events.get(i).getBin());
            if (b < 0) continue;

            double p = (t - launch) / (double) RunStats.FLIGHT_TICKS;
            double eased = 1 - (1 - p) * (1 - p);
            double cx = startX + b * (tileW + gap) + tileW / 2.0;
            double cy = (tileY - 35) + eased * 120;
            double size = 48 - eased * 22;
            drawKindSprite(gc, events.get(i).getKind(), cx, cy, size);
        }
    }

    // ---- mistake list: 3 rows by default, a dropdown shows all of them ----

    private void drawRecapMistakes(GraphicsContext gc, RunStats stats, int t) {
        List<RunStats.Mistake> mistakes = stats.getMistakes();

        if (mistakes.isEmpty()) {
            gc.setGlobalAlpha(recapFade(t, stats.getMistakeTick(0)));
            gc.setFill(COLOR_GOOD);
            drawCentered(gc, "No mistakes - perfect sorting!", bold(20), centerX, 395);
            gc.setGlobalAlpha(1.0);
            return;
        }

        int rows = stats.getMistakeRows();

        if (isMistakeListOpen()) {
            double viewH = Math.min(OPEN_ROWS, mistakes.size()) * ROW_H - 6;

            gc.save();
            gc.beginPath();
            gc.rect(80, LIST_TOP, 740, viewH);
            gc.clip();
            for (int i = 0; i < mistakes.size(); i++) {
                drawMistakeRow(gc, mistakes.get(i), 80, LIST_TOP + i * ROW_H - mistakeScroll);
            }
            gc.restore();

            if (mistakes.size() > OPEN_ROWS) {   // scrollbar
                double total = mistakes.size() * ROW_H - 6;
                gc.setFill(Color.rgb(255, 255, 255, 0.15));
                gc.fillRoundRect(828, LIST_TOP, 8, viewH, 8, 8);
                gc.setFill(Color.WHITE);
                gc.fillRoundRect(828, LIST_TOP + mistakeScroll / total * viewH, 8, viewH * viewH / total, 8, 8);
                gc.setFont(plain(12));
                gc.fillText("Scroll for more", 720, 332);
            }
        } else {
            for (int row = 0; row < rows; row++) {
                double a = recapFade(t, stats.getMistakeTick(row));
                if (a <= 0) continue;

                gc.setGlobalAlpha(a);
                drawMistakeRow(gc, mistakes.get(row), 80 + (1 - a) * 40, LIST_TOP + row * ROW_H);   // slides in
                gc.setGlobalAlpha(1.0);
            }
        }

        if (mistakes.size() <= rows) return;

        if (canExpandMistakes()) {
            int[] b = mistakeToggle();
            boolean open = isMistakeListOpen();
            drawButton(gc, b, Color.WHITE, open ? "SHOW LESS" : "SHOW ALL (" + mistakes.size() + ")",
                    bold(13), COLOR_SCORE, false);

            // little arrow: down = open the list, up = close it
            double ax = b[0] + b[2] - 22;
            double ay = b[1] + b[3] / 2.0;
            double dir = open ? -4 : 4;
            gc.setFill(COLOR_SCORE);
            gc.fillPolygon(new double[]{ax - 6, ax + 6, ax}, new double[]{ay - dir, ay - dir, ay + dir}, 3);
        } else {   // still animating
            gc.setGlobalAlpha(recapFade(t, stats.getMistakeTick(rows - 1) + 10));
            gc.setFill(Color.WHITE);
            drawCentered(gc, "+ " + (mistakes.size() - rows) + " more kinds of mistakes",
                    plain(13), centerX, LIST_TOP + rows * ROW_H + 12);
            gc.setGlobalAlpha(1.0);
        }
    }

    private void drawMistakeRow(GraphicsContext gc, RunStats.Mistake m, double x, double y) {
        gc.setFill(Color.rgb(255, 255, 255, 0.12));
        gc.fillRoundRect(x, y, 740, 34, 10, 10);

        drawKindSprite(gc, m.getKind(), x + 22, y + 17, 28);

        gc.setFill(Color.WHITE);
        gc.setFont(plain(14));
        gc.fillText(EcoFacts.describe(m), x + 44, y + 22);

        String tag;
        Color tagColor;
        Color tagText = Color.WHITE;
        switch (m.getType()) {
            case MISSED:
                tag = "MISSED";
                tagColor = COLOR_MISS;
                break;
            case WRONG_BIN:
                tag = "WRONG BIN";
                tagColor = COLOR_TIN;
                break;
            default:
                tag = "NOT SPLIT";
                tagColor = COLOR_PAPER;
                tagText = COLOR_SCORE;
                break;
        }
        int tagW = 84;
        double tagX = x + 740 - tagW - 8;
        gc.setFill(tagColor);
        gc.fillRoundRect(tagX, y + 7, tagW, 20, 10, 10);
        gc.setFill(tagText);
        drawCentered(gc, tag, bold(11), tagX + tagW / 2.0, y + 21);
    }

    private boolean canExpandMistakes() {
        return gameManager.getState() == GameState.PLAYING && gameManager.getPhase() == GamePhase.RECAP
                && gameManager.isRecapDone()
                && gameManager.getStats().getMistakes().size() > RunStats.MAX_MISTAKE_ROWS;
    }

    public boolean isMistakeListOpen() {
        return canExpandMistakes() && expandedStats == gameManager.getStats();
    }

    // the button sits just under the last visible row
    private int[] mistakeToggle() {
        int limit = isMistakeListOpen() ? OPEN_ROWS : RunStats.MAX_MISTAKE_ROWS;
        int shown = Math.min(limit, gameManager.getStats().getMistakes().size());
        return new int[]{centerX - 110, LIST_TOP + shown * ROW_H + 2, 220, 24};
    }

    public boolean isMistakeToggleHit(double x, double y) {
        return canExpandMistakes() && hit(mistakeToggle(), x, y);
    }

    public void toggleMistakeList() {
        expandedStats = isMistakeListOpen() ? null : gameManager.getStats();
        mistakeScroll = 0;
    }

    public void scrollMistakes(double deltaY) {
        if (!isMistakeListOpen()) return;

        int hidden = Math.max(0, gameManager.getStats().getMistakes().size() - OPEN_ROWS);
        mistakeScroll = Math.max(0, Math.min(hidden * ROW_H, mistakeScroll - deltaY));
    }

    // UP / DOWN scroll the open list, ESC closes it. true = the key has been used up
    public boolean handleRecapKey(KeyCode code) {
        if (!isMistakeListOpen()) return false;

        if (code == KeyCode.UP) {
            scrollMistakes(ROW_H);
        } else if (code == KeyCode.DOWN) {
            scrollMistakes(-ROW_H);
        } else if (code == KeyCode.ESCAPE) {
            toggleMistakeList();
        } else {
            return false;
        }
        return true;
    }

    // the "did you know?" box: explains the most common mistake, or teaches a fact after a clean run
    private void drawRecapLesson(GraphicsContext gc, RunStats stats, int t) {
        double a = recapFade(t, stats.getLessonTick());
        if (a <= 0) return;

        gc.setGlobalAlpha(a);
        gc.setFill(Color.rgb(255, 255, 255, 0.12));
        gc.fillRoundRect(80, 495, 740, 120, 16, 16);

        gc.setFill(Color.YELLOW);
        gc.setFont(bold(14));
        gc.fillText("DID YOU KNOW?", 100, 520);

        Font font = plain(15);
        List<String> lines = lessonLines(gameManager.getRecapLesson(), font);
        gc.setFill(Color.WHITE);
        gc.setFont(font);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            gc.fillText(lines.get(i), 100, 545 + i * 23);
        }
        gc.setGlobalAlpha(1.0);
    }

    // 0 before `start`, 1 once the fade is done
    private double recapFade(int t, int start) {
        return Math.max(0, Math.min(1, (t - start) / (double) RunStats.ROW_FADE_TICKS));
    }

    private List<String> lessonLines(String text, Font font) {
        if (!text.equals(lessonCacheText)) {
            lessonCacheText = text;
            lessonCacheLines = wrapText(text, font, 700);
        }
        return lessonCacheLines;
    }

    // splits text into lines no wider than maxWidth
    private List<String> wrapText(String text, Font font, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && textWidth(candidate, font) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    // ================= game over =================

    private void drawGameOverScreen(GraphicsContext gc) {
        gc.setFill(Color.rgb(0, 0, 0, 100 / 255.0));
        gc.fillRect(0, 0, width, height);

        gc.setFill(COLOR_MISS);
        gc.fillRoundRect(centerX - 150, 200, 300, 490 - 225, 30, 30);

        if (gameManager.isVictory()) {
            gc.setFill(COLOR_GOOD);
            drawCentered(gc, "YOU WIN!", bold(36), centerX, 245);
        } else {
            gc.setFill(Color.RED);
            drawCentered(gc, "GAME OVER", bold(36), centerX, 245);
        }

        String where = gameManager.getMode() == GameMode.LEVELS ? "Level " : "Stage ";
        gc.setFill(Color.WHITE);
        int whereNumber = gameManager.getMode() == GameMode.LEVELS ? gameManager.getLevel() : gameManager.getStage();
        drawCentered(gc, "Score: " + gameManager.getScore() + "   " + where + whereNumber,
                plain(20), centerX, 280);

        if (gameManager.isNewRecord() && (System.currentTimeMillis() / 400) % 2 == 0) {
            gc.setFill(Color.YELLOW);
            drawCentered(gc, "NEW HIGH SCORE!", bold(14), centerX, 298);
        }

        if (gameManager.isEnteringName()) {
            drawNameEntry(gc);
        } else {
            drawLeaderboard(gc);
        }
    }

    private void drawNameEntry(GraphicsContext gc) {
        gc.setFill(Color.WHITE);
        drawCentered(gc, "Enter your name:", plain(20), centerX, 325);

        gc.setFill(Color.WHITE);
        gc.fillRoundRect(centerX - 110, 340, 220, 36, 10, 10);

        boolean caretOn = (System.currentTimeMillis() / 500) % 2 == 0;
        String shown = gameManager.getNameInput() + (caretOn ? "_" : "");
        gc.setFill(COLOR_SCORE);
        gc.setFont(bold(20));
        gc.fillText(shown, centerX - 100, 365);

        gc.setFill(Color.WHITE);
        drawCentered(gc, "Press ENTER to confirm", plain(14), centerX, 405);
    }

    private void drawLeaderboard(GraphicsContext gc) {
        gc.setFill(Color.YELLOW);
        String heading = gameManager.getMode() == GameMode.LEVELS ? "TOP 3 - LEVELS" : "TOP 3 - UNLIMITED";
        drawCentered(gc, heading, bold(20), centerX, 322);

        Font plain18 = plain(18);
        gc.setFill(Color.WHITE);
        gc.setFont(plain18);
        List<ScoreEntry> top = gameManager.getTopScores();
        for (int i = 0; i < top.size(); i++) {
            ScoreEntry entry = top.get(i);
            int rowY = 346 + i * 26;
            gc.fillText((i + 1) + ". " + entry.getName(), centerX - 120, rowY);

            String scoreText = String.valueOf(entry.getScore());
            gc.fillText(scoreText, centerX + 120 - textWidth(scoreText, plain18), rowY);
        }

        drawButton(gc, BTN_RESTART, Color.WHITE, "RESTART", bold(20), COLOR_PAPER, false);
        drawButton(gc, BTN_GAMEOVER_MENU, Color.WHITE, "MENU", bold(20), COLOR_PLASTIC, false);
    }

    // ================= overlays on every screen =================

    // faint CRT lines: the retro look (can be switched off in SETTINGS)
    private void drawScanlines(GraphicsContext gc) {
        gc.setFill(Color.rgb(0, 0, 0, 0.07));
        for (int y = 0; y < height; y += 3) {
            gc.fillRect(0, y, width, 1);
        }
    }

    // "ACHIEVEMENT UNLOCKED" banner that slides down from the top
    private void drawToast(GraphicsContext gc) {
        if (toasts.isEmpty()) return;

        Achievement a = toasts.get(0);
        double p = Math.min(1, Math.min((TOAST_TICKS - toastTicks) / 15.0, toastTicks / 15.0));
        double x = centerX - 190;
        double y = -64 + p * 118;

        gc.setFill(COLOR_SHADE);
        gc.fillRoundRect(x + 3, y + 5, 380, 54, 14, 14);
        gc.setFill(COLOR_SCORE);
        gc.fillRoundRect(x, y, 380, 54, 14, 14);
        gc.setStroke(COLOR_GOLD);
        gc.setLineWidth(3);
        gc.strokeRoundRect(x, y, 380, 54, 14, 14);
        gc.setLineWidth(1);

        drawStar(gc, x + 30, y + 27, 17, COLOR_GOLD);
        gc.setFill(COLOR_GOLD);
        gc.setFont(bold(11));
        gc.fillText("ACHIEVEMENT UNLOCKED", x + 60, y + 21);
        gc.setFill(Color.WHITE);
        gc.setFont(bold(16));
        gc.fillText(a.getTitle(), x + 60, y + 43);
    }

    private void drawMuteButton(GraphicsContext gc) {
        boolean muted = gameManager.getSettings().isMuted();
        int[] b = BTN_MUTE;
        gc.setFill(Color.rgb(18, 58, 82, 0.85));
        gc.fillRoundRect(b[0], b[1], b[2], b[3], 10, 10);

        double cx = b[0] + b[2] / 2.0;
        double cy = b[1] + b[3] / 2.0;
        gc.setFill(Color.WHITE);
        gc.fillRect(cx - 10, cy - 4, 6, 8);
        gc.fillPolygon(new double[]{cx - 4, cx + 3, cx + 3, cx - 4}, new double[]{cy - 4, cy - 9, cy + 9, cy + 4}, 4);

        if (muted) {
            gc.setStroke(COLOR_BAD);
            gc.setLineWidth(3);
            gc.strokeLine(cx + 6, cy - 6, cx + 14, cy + 6);
            gc.strokeLine(cx + 14, cy - 6, cx + 6, cy + 6);
        } else {
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(2);
            gc.strokeArc(cx - 2, cy - 6, 12, 12, -50, 100, ArcType.OPEN);
            gc.strokeArc(cx + 2, cy - 10, 14, 20, -50, 100, ArcType.OPEN);
        }
        gc.setLineWidth(1);
    }

    // ================= buttons and hit-testing =================

    private void drawButton(GraphicsContext gc, int[] b, Color fill, String text,
                            Font font, Color textColor, boolean shadow) {
        double arc = b[3] > 50 ? 16 : 10;

        if (shadow) {
            gc.setFill(COLOR_SHADE);
            gc.fillRoundRect(b[0] + 4, b[1] + 6, b[2], b[3], arc, arc);
        }

        gc.setFill(fill);
        gc.fillRoundRect(b[0], b[1], b[2], b[3], arc, arc);

        gc.setFill(textColor);
        drawCentered(gc, text, font, b[0] + b[2] / 2.0, b[1] + b[3] / 2.0 + font.getSize() * 0.36);
    }

    private boolean hit(int[] b, double x, double y) {
        return x >= b[0] && x <= b[0] + b[2] && y >= b[1] && y <= b[1] + b[3];
    }

    public boolean isLevelsButtonHit(double x, double y) {return hit(BTN_LEVELS, x, y);}
    public boolean isUnlimitedButtonHit(double x, double y) {return hit(BTN_UNLIMITED, x, y);}
    public boolean isTutorialButtonHit(double x, double y) {return hit(BTN_TUTORIAL, x, y);}
    public boolean isHelpButtonHit(double x, double y) {return hit(BTN_MENU_HELP, x, y);}
    public boolean isTrophiesButtonHit(double x, double y) {return hit(BTN_MENU_TROPHIES, x, y);}
    public boolean isSettingsButtonHit(double x, double y) {return hit(BTN_MENU_SETTINGS, x, y);}
    public boolean isInstructionsBackHit(double x, double y) {return hit(BTN_INSTRUCTIONS_BACK, x, y);}
    public boolean isMuteHit(double x, double y) {return hit(BTN_MUTE, x, y);}
    public boolean isIntroStartHit(double x, double y) {return hit(BTN_INTRO_START, x, y);}
    public boolean isCompleteNextHit(double x, double y) {return hit(BTN_COMPLETE_NEXT, x, y);}
    public boolean isCompleteMenuHit(double x, double y) {return hit(BTN_COMPLETE_MENU, x, y);}
    public boolean isRestartButtonHit(double x, double y) {return hit(BTN_RESTART, x, y);}
    public boolean isGameOverMenuButtonHit(double x, double y) {return hit(BTN_GAMEOVER_MENU, x, y);}
    public boolean isBackButtonHit(double x, double y) {return hit(BTN_BACK, x, y);}
    public boolean isPauseHit(double x, double y) {return hit(BTN_PAUSE, x, y);}
    public boolean isPauseResumeHit(double x, double y) {return hit(BTN_PAUSE_RESUME, x, y);}
    public boolean isPauseRestartHit(double x, double y) {return hit(BTN_PAUSE_RESTART, x, y);}
    public boolean isPauseMenuHit(double x, double y) {return hit(BTN_PAUSE_MENU, x, y);}
    public boolean isPauseSoundHit(double x, double y) {return hit(BTN_PAUSE_SOUND, x, y);}
    public boolean isRecapContinueHit(double x, double y) {return hit(BTN_RECAP_CONTINUE, x, y);}

    // the tutorial's NEXT / PLAY LEVELS button only exists on some steps
    public boolean isTutorialNextHit(double x, double y) {
        return !gameManager.getTutorial().getButtonLabel().isEmpty() && hit(BTN_TUTORIAL_NEXT, x, y);
    }

    // ================= helpers =================

    // draws a picture centered on (cx, cy), fitted inside a size x size box (keeps its proportions)
    private void drawSprite(GraphicsContext gc, Image image, double cx, double cy, double size) {
        double scale = size / Math.max(image.getWidth(), image.getHeight());
        double w = image.getWidth() * scale;
        double h = image.getHeight() * scale;
        gc.drawImage(image, cx - w / 2, cy - h / 2, w, h);
    }

    private Font bold(double size) {
        return Fonts.bold(size);
    }

    private Font plain(double size) {
        return Fonts.plain(size);
    }

    private void drawCentered(GraphicsContext gc, String s, Font font, double centerX, double baselineY) {
        gc.setFont(font);
        gc.fillText(s, centerX - textWidth(s, font) / 2.0, baselineY);
    }

    // replaces Swing's FontMetrics.stringWidth
    private int textWidth(String s, Font font) {
        Text t = new Text(s);
        t.setFont(font);
        return (int) Math.round(t.getLayoutBounds().getWidth());
    }

    private Color getBinColor(BinType type) {
        switch (type) {
            case PAPER: return COLOR_PAPER;
            case PLASTIC: return COLOR_PLASTIC;
            case GLASS: return COLOR_GLASS;
            case METAL: return COLOR_METAL;
            case ORGANIC: return COLOR_ORGANIC;
            case RECYCLABLE: return COLOR_RECYCLABLE;
            default: return COLOR_TIN;   // HAZARD
        }
    }
}