package engine;

import io.HighScoreManager;
import io.ProfileManager;
import io.ProgressManager;
import io.SettingsManager;
import model.Achievement;
import model.BinType;
import model.ScoreEntry;
import model.Trash;
import model.TrashKind;
import model.TrashSpawner;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// The rules: modes, levels, score, lives, combos, spawning, and what a drop on a bin means.
// It never plays a sound or draws anything: it announces GameEvents (see drainEvents) and App passes them on.
public class GameManager {
    private final int START_LIVES = 3;
    private final int POINTS_PER_PIECE = 10;

    // ---- combos and bonuses ----
    public static final int STREAK_PER_TIER = 3;       // correct sorts in a row for each +1 multiplier
    public static final int MAX_MULTIPLIER = 5;
    private final int LIFE_STREAK = 8;                 // a streak this long heals one life (never above the start)
    private final int GOLDEN_CHANCE_PERCENT = 7;       // chance a spawned single-material piece is golden
    private final int GOLDEN_BONUS = 40;               // extra base points for a golden piece (then x multiplier)
    private final int CLEAR_BONUS = 50;                // for clearing a level
    private final int PERFECT_BONUS = 100;             // ...with no mistakes at all

    // ---- unlimited mode: its own tuning, independent of the level table ----
    // Only the trash introduction order (pool, bins, "new" pieces per stage) is shared with LevelData.
    private final int PIECES_PER_STAGE = 10;                 // correct sorts before the next stage
    private final double UNLIMITED_START_SPEED = 1.2;        // float speed at the very start
    private final double UNLIMITED_SPEED_RAMP = 0.01;        // extra speed per correct sort
    private final double UNLIMITED_MAX_SPEED = 4.0;
    private final int UNLIMITED_START_ON_SCREEN = 2;         // most pieces at once on stage 1
    private final int UNLIMITED_MAX_ON_SCREEN = 4;
    private final int UNLIMITED_STAGES_PER_EXTRA_PIECE = 3;  // one more piece allowed every N stages
    private final int UNLIMITED_SPAWN_DELAY_START = 95;      // ticks between pieces on stage 1
    private final int UNLIMITED_SPAWN_DELAY_STEP = 5;        // shorter by this much per stage
    private final int UNLIMITED_SPAWN_DELAY_MIN = 35;
    private final int MESSAGE_TICKS = 150;
    private final int MAX_NAME_LENGTH = 10;
    private final int TOP_SCORE_COUNT = 3;

    private GameState state = GameState.MENU;
    private GameMode mode = GameMode.LEVELS;
    private GamePhase phase = GamePhase.RUNNING;

    private final Playfield playfield = new Playfield(GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT);
    private final TrashSpawner spawner = new TrashSpawner();
    private final TutorialManager tutorial = new TutorialManager();
    private final HighScoreManager levelScores = new HighScoreManager("highscore-levels.txt");
    private final HighScoreManager unlimitedScores = new HighScoreManager("highscore-unlimited.txt");
    private final ProgressManager progress = new ProgressManager("progress.txt", LevelData.TOTAL_LEVELS);
    private final SettingsManager settings = new SettingsManager("settings.properties");
    private final ProfileManager profile = new ProfileManager("profile.properties");
    private final Random rand = new Random();
    private final List<GameEvent> events = new ArrayList<>();

    private int cleared;                   // how many levels have been cleared (level N is open when N <= cleared + 1)
    private int level = 1;                 // levels mode only: the level being played
    private int stage = 1;                 // unlimited mode only: the current stage
    private LevelData levelData = LevelData.get(1);
    private int score = 0;
    private int lives = START_LIVES;
    private int correctCount = 0;
    private int spawnedThisLevel = 0;
    private int spawnTimer = 0;
    private int streak = 0;                // correct sorts in a row (any mistake resets it)
    private int bestStreak = 0;            // best streak this level / run

    private RunStats stats = new RunStats();   // what happened this level (or this whole unlimited run)
    private int recapTicks = 0;                // how far the recap animation has got
    private boolean recapEndsRun = false;      // true: the game-over screen follows the recap
    private String recapLesson = "";           // the text in the "did you know?" box

    private boolean victory = false;
    private boolean enteringName = false;
    private boolean newRecord = false;
    private final StringBuilder nameInput = new StringBuilder();
    private List<ScoreEntry> topScores = new ArrayList<>();
    private int bestLevelsScore = 0;
    private int bestUnlimitedScore = 0;

    private String message = "";
    private boolean messageGood = true;
    private int messageTicks = 0;

    public GameManager(){
        cleared = progress.loadCleared();
        refreshBests();
    }

    // ================= events =================

    private void emit(GameEvent e){
        events.add(e);
    }

    private void click(){
        emit(GameEvent.at(GameEvent.Type.UI_CLICK, 0, 0));
    }

    private void unlock(Achievement a){
        if(profile.unlock(a)){
            emit(GameEvent.at(GameEvent.Type.ACHIEVEMENT, 0, 0).text(a.name()));
        }
    }

    // everything that happened since the last call (App calls this once per tick)
    public List<GameEvent> drainEvents(){
        List<GameEvent> out = new ArrayList<>(events);
        events.clear();
        out.addAll(tutorial.drainEvents());
        return out;
    }

    // ================= screens =================

    // the grid of levels (from the menu, the tutorial, or the level-complete card)
    public void openLevelSelect(){
        if(state == GameState.PLAYING && enteringName) return;
        click();
        state = GameState.LEVEL_SELECT;
    }

    public void openInstructions(){
        if(state != GameState.MENU) return;
        click();
        state = GameState.INSTRUCTIONS;
    }

    public void openAchievements(){
        if(state != GameState.MENU) return;
        click();
        state = GameState.ACHIEVEMENTS;
    }

    public void openSettings(){
        if(state != GameState.MENU) return;
        click();
        state = GameState.SETTINGS;
    }

    // starts one specific level from the grid; locked levels are refused here, not just greyed out on screen
    public void startLevel(int number){
        if(!isUnlocked(number)) return;

        click();
        mode = GameMode.LEVELS;
        score = 0;
        level = number;
        state = GameState.PLAYING;
        beginLevel();
    }

    public void startUnlimited(){
        click();
        mode = GameMode.UNLIMITED;
        score = 0;
        stage = 1;
        correctCount = 0;
        state = GameState.PLAYING;

        resetRound();
        phase = GamePhase.RUNNING;
        announceNewTrash();
    }

    public void startTutorial(){
        click();
        tutorial.start();
        state = GameState.TUTORIAL;
    }

    // from the tutorial, the grid, the info screens, or a run (unless the name prompt is open)
    public void returnToMenu(){
        if(state == GameState.TUTORIAL || state == GameState.LEVEL_SELECT
                || state == GameState.INSTRUCTIONS || state == GameState.ACHIEVEMENTS || state == GameState.SETTINGS
                || (state == GameState.PLAYING && !enteringName)){
            click();
            state = GameState.MENU;
        }
    }

    // leaving a run quietly (ESC on a card): back to the grid in levels mode, the menu in unlimited
    public void exitRun(){
        if(state != GameState.PLAYING || enteringName) return;
        click();
        state = (mode == GameMode.LEVELS) ? GameState.LEVEL_SELECT : GameState.MENU;
    }

    public void tutorialConfirm(){
        if(state != GameState.TUTORIAL) return;

        if(tutorial.isFinished()){
            unlock(Achievement.GRADUATE);
            openLevelSelect();
        }else{
            click();
            tutorial.confirm();
        }
    }

    // ================= settings =================

    // lifetime stats (total sorted, best streak) are kept in memory during play; App saves them on exit
    public void saveProfile() {profile.save();}

    public SettingsManager getSettings() {return settings;}
    public void toggleMute() {settings.toggleMuted(); click();}
    public void changeMusicVolume(double delta) {settings.changeMusicVolume(delta); click();}
    public void changeSfxVolume(double delta) {settings.changeSfxVolume(delta); click();}
    public void toggleScanlines() {settings.toggleScanlines(); click();}
    public void toggleRetroFont() {settings.toggleRetroFont(); click();}

    // ================= progress =================

    public boolean isUnlocked(int number){
        return number >= 1 && number <= Math.min(LevelData.TOTAL_LEVELS, cleared + 1);
    }

    public boolean isCleared(int number){
        return number >= 1 && number <= cleared;
    }

    public int getClearedCount() {return cleared;}

    // only ever goes up, so replaying an old level can't lock anything again
    private void recordCleared(int number){
        if(number > cleared){
            cleared = Math.min(LevelData.TOTAL_LEVELS, number);
            progress.saveCleared(cleared);
        }
    }

    // ================= levels =================

    private void beginLevel(){
        levelData = LevelData.get(level);
        resetRound();
        phase = GamePhase.INTRO;
    }

    private void resetRound(){
        lives = START_LIVES;
        streak = 0;
        bestStreak = 0;
        spawnedThisLevel = 0;
        spawnTimer = 30;
        victory = false;
        enteringName = false;
        newRecord = false;
        nameInput.setLength(0);
        topScores = new ArrayList<>();
        clearMessage();
        stats = new RunStats();

        playfield.clear();
        playfield.setBins(currentBins());
    }

    public void confirmIntro(){
        if(state == GameState.PLAYING && phase == GamePhase.INTRO){
            click();
            phase = GamePhase.RUNNING;
        }
    }

    public void nextLevel(){
        if(state == GameState.PLAYING && phase == GamePhase.LEVEL_COMPLETE){
            click();
            level++;
            beginLevel();
        }
    }

    // ================= pause =================

    public void pause(){
        if(state == GameState.PLAYING && phase == GamePhase.RUNNING){
            click();
            playfield.cancelDrag();   // don't leave a piece glued to the mouse
            phase = GamePhase.PAUSED;
        }
    }

    public void resume(){
        if(state == GameState.PLAYING && phase == GamePhase.PAUSED){
            click();
            phase = GamePhase.RUNNING;
        }
    }

    public boolean isPaused() {return phase == GamePhase.PAUSED;}

    // ================= one tick =================

    public void processFrameUpdate(double deltaTime){
        if(state == GameState.TUTORIAL){
            tutorial.update();
            return;
        }
        if(state == GameState.PLAYING && phase == GamePhase.RECAP){
            recapTicks++;
            return;
        }
        // INTRO, PAUSED, LEVEL_COMPLETE and GAME_OVER all stop here, so a pause freezes everything
        if(state != GameState.PLAYING || phase != GamePhase.RUNNING) return;

        if(messageTicks > 0){
            messageTicks--;
        }

        int washedAway = playfield.update();
        for(Trash missed : playfield.getWashedAway()){
            stats.recordMissed(missed.getKind());
            double edgeX = Math.max(30, Math.min(GameConfig.WINDOW_WIDTH - 30, missed.getX()));
            emit(GameEvent.at(GameEvent.Type.MISSED, edgeX, missed.getY()));
        }
        for(int i = 0; i < washedAway && phase == GamePhase.RUNNING; i++){
            loseLife("Washed away! You lost a life.");
        }
        if(phase != GamePhase.RUNNING) return;

        spawnStep();
        checkLevelComplete();
    }

    private void spawnStep(){
        if(mode == GameMode.LEVELS && spawnedThisLevel >= levelData.getQuota()) return;

        if(spawnTimer > 0){
            spawnTimer--;
            if(playfield.isEmpty() && spawnTimer > 15){
                spawnTimer = 15;   // don't make the player stare at an empty sea
            }
            return;
        }
        if(playfield.size() >= maxOnScreen()) return;

        TrashKind kind = spawner.pickKind(currentPool(), currentFeatured());
        Trash trash = spawner.createTrash(kind, GameConfig.WINDOW_WIDTH, currentSpeed(),
                GameConfig.BAND_TOP, GameConfig.BAND_BOTTOM);

        // now and then a shiny bonus piece (never on level 1, which is still teaching the basics)
        if(!trash.isComposite() && (mode == GameMode.UNLIMITED || level >= 2)
                && rand.nextInt(100) < GOLDEN_CHANCE_PERCENT){
            trash.setGolden(true);
        }

        if(playfield.hasRoomFor(trash)){
            playfield.add(trash);
            spawnedThisLevel++;
            spawnTimer = spawnDelay();
        }
    }

    // unlimited: starts at UNLIMITED_START_SPEED and ramps per correct sort, whatever the stage
    private double currentSpeed(){
        if(mode == GameMode.UNLIMITED){
            return Math.min(UNLIMITED_MAX_SPEED, UNLIMITED_START_SPEED + UNLIMITED_SPEED_RAMP * correctCount);
        }
        return levelData.getSpeed();
    }

    // what can appear right now: levels read the level table, unlimited reads its own stages
    private List<TrashKind> currentPool(){
        return mode == GameMode.UNLIMITED ? UnlimitedData.getPool(stage) : levelData.getPool();
    }

    private List<TrashKind> currentFeatured(){
        return mode == GameMode.UNLIMITED ? UnlimitedData.getNewKinds(stage) : levelData.getNewKinds();
    }

    private List<BinType> currentBins(){
        return mode == GameMode.UNLIMITED ? UnlimitedData.getBins(stage) : levelData.getBins();
    }

    private String currentNewKindsText(){
        return mode == GameMode.UNLIMITED ? UnlimitedData.getNewKindsText(stage) : levelData.getNewKindsText();
    }

    private int maxOnScreen(){
        if(mode == GameMode.UNLIMITED){
            return Math.min(UNLIMITED_MAX_ON_SCREEN,
                    UNLIMITED_START_ON_SCREEN + (stage - 1) / UNLIMITED_STAGES_PER_EXTRA_PIECE);
        }
        return levelData.getMaxOnScreen();
    }

    private int spawnDelay(){
        if(mode == GameMode.UNLIMITED){
            return Math.max(UNLIMITED_SPAWN_DELAY_MIN,
                    UNLIMITED_SPAWN_DELAY_START - UNLIMITED_SPAWN_DELAY_STEP * stage);
        }
        return Math.max(35, 95 - 5 * level);
    }

    private void checkLevelComplete(){
        if(mode != GameMode.LEVELS) return;

        if(spawnedThisLevel >= levelData.getQuota() && playfield.isEmpty()){
            recordCleared(level);   // unlocks the next level (and is saved right away)
            awardLevelBonus();
            if(level >= 5) unlock(Achievement.HALFWAY);
            if(lives == 1) unlock(Achievement.CLOSE_CALL);

            if(level >= LevelData.TOTAL_LEVELS){
                endRun(true);
            }else{
                emit(GameEvent.at(GameEvent.Type.LEVEL_COMPLETE, GameConfig.WINDOW_WIDTH / 2.0, 200));
                profile.save();
                beginRecap(false);
            }
        }
    }

    private void awardLevelBonus(){
        boolean perfect = stats.getMistakes().isEmpty();
        int bonus = CLEAR_BONUS + (perfect ? PERFECT_BONUS : 0);
        if(perfect) unlock(Achievement.CLEAN_SWEEP);
        score += bonus;
        emit(GameEvent.at(GameEvent.Type.BONUS, GameConfig.WINDOW_WIDTH / 2.0, 330)
                .value(bonus).text(perfect ? "PERFECT!" : "CLEARED!"));
    }

    // ================= mouse =================

    public void mousePressed(double x, double y, int clickCount){
        if(state == GameState.TUTORIAL){
            tutorial.mousePressed(x, y, clickCount);
        }else if(state == GameState.PLAYING && phase == GamePhase.RUNNING){
            Playfield.PressResult result = playfield.press(x, y, clickCount);
            if(result == Playfield.PressResult.SPLIT){
                emit(GameEvent.at(GameEvent.Type.SPLIT, x, y));
                profile.addInt("totalSplits", 1);
                unlock(Achievement.SPLIT_SECOND);
            }else if(result == Playfield.PressResult.GRABBED){
                emit(GameEvent.at(GameEvent.Type.GRAB, x, y));
            }
        }
    }

    public void mouseDragged(double x, double y){
        if(state == GameState.TUTORIAL){
            tutorial.mouseDragged(x, y);
        }else if(state == GameState.PLAYING && phase == GamePhase.RUNNING){
            playfield.dragTo(x, y);
        }
    }

    public void mouseReleased(double x, double y){
        if(state == GameState.TUTORIAL){
            tutorial.mouseReleased();
        }else if(state == GameState.PLAYING && phase == GamePhase.RUNNING){
            handleDrop(playfield.release());
        }
    }

    private void handleDrop(Playfield.DropResult result){
        Trash dropped = playfield.getLastDropped();
        BinType droppedBin = playfield.getLastDropBin();
        double dx = dropped != null ? dropped.getX() : GameConfig.WINDOW_WIDTH / 2.0;
        double dy = dropped != null ? dropped.getY() : GameConfig.BAND_BOTTOM;

        switch(result){
            case CORRECT:
                if(dropped != null){
                    stats.recordSorted(dropped.getKind(), droppedBin);
                }
                scoreCorrect(dropped, droppedBin, dx, dy);
                correctCount++;
                checkStageUp();
                break;
            case WRONG:
                if(dropped != null){
                    stats.recordWrong(dropped.getKind(), droppedBin);
                }
                emit(GameEvent.at(GameEvent.Type.WRONG, dx, dy).bin(droppedBin));
                loseLife("Wrong bin! You lost a life.");
                break;
            case UNSPLIT:
                if(dropped != null){
                    stats.recordNotSplit(dropped.getKind());
                }
                emit(GameEvent.at(GameEvent.Type.UNSPLIT, dx, dy));
                loseLife("Split it first! You lost a life.");
                break;
            case NEEDS_SPLIT:
                emit(GameEvent.at(GameEvent.Type.NEEDS_SPLIT, dx, dy));
                setMessage("Double-click it first to split it into pieces!", false);
                break;
            default:
                break;
        }
    }

    // a correct sort: streak, multiplier, points, bonus pieces, healing, trophies
    private void scoreCorrect(Trash dropped, BinType bin, double x, double y){
        int multiplierBefore = getMultiplier();
        streak++;
        bestStreak = Math.max(bestStreak, streak);
        int multiplier = getMultiplier();

        boolean golden = dropped != null && dropped.isGolden();
        int points = (POINTS_PER_PIECE + (golden ? GOLDEN_BONUS : 0)) * multiplier;
        score += points;

        emit(GameEvent.at(GameEvent.Type.SORTED, x, y).value(points).extra(streak).bin(bin));
        if(golden){
            emit(GameEvent.at(GameEvent.Type.GOLDEN, x, y).value(GOLDEN_BONUS * multiplier));
            unlock(Achievement.MIDAS);
        }
        if(multiplier > multiplierBefore){
            emit(GameEvent.at(GameEvent.Type.STREAK, GameConfig.WINDOW_WIDTH / 2.0, 170).value(multiplier));
        }
        if(streak % LIFE_STREAK == 0 && lives < START_LIVES){
            lives++;
            emit(GameEvent.at(GameEvent.Type.EXTRA_LIFE, x, y));
            unlock(Achievement.LIFE_SAVER);
        }

        profile.addInt("totalSorted", 1);
        profile.recordMax("bestStreak", streak);

        unlock(Achievement.FIRST_CATCH);
        if(streak >= 6) unlock(Achievement.HOT_STREAK);
        if(streak >= 10) unlock(Achievement.ON_FIRE);
        if(streak >= 25) unlock(Achievement.UNSTOPPABLE);
        if(score >= 500) unlock(Achievement.HIGH_ROLLER);
    }

    // unlimited mode: every PIECES_PER_STAGE correct sorts the next stage's trash and bin arrive
    private void checkStageUp(){
        if(mode != GameMode.UNLIMITED) return;

        int newStage = Math.min(UnlimitedData.LAST_STAGE, 1 + correctCount / PIECES_PER_STAGE);
        if(newStage > stage){
            stage = newStage;
            playfield.setBins(currentBins());
            announceNewTrash();
            emit(GameEvent.at(GameEvent.Type.STAGE_UP, GameConfig.WINDOW_WIDTH / 2.0, 170).value(stage));
            if(stage >= 5) unlock(Achievement.DEEP_DIVER);
        }
    }

    private void announceNewTrash(){
        setMessage("NEW: " + currentNewKindsText() + "!", true);
    }

    private void loseLife(String reason){
        streak = 0;
        lives--;
        setMessage(reason, false);
        if(lives <= 0){
            endRun(false);
        }
    }

    private void endRun(boolean won){
        victory = won;
        if(won) unlock(Achievement.SEA_HERO);
        emit(GameEvent.at(won ? GameEvent.Type.VICTORY : GameEvent.Type.GAME_OVER, GameConfig.WINDOW_WIDTH / 2.0, 300));
        profile.addInt("gamesPlayed", 1);
        profile.save();
        beginRecap(true);
    }

    // ================= recap =================

    // after a level or a game over: an animation of what was sorted, what went wrong, and a lesson
    private void beginRecap(boolean endsRun){
        phase = GamePhase.RECAP;
        recapTicks = 0;
        recapEndsRun = endsRun;
        enteringName = false;   // the name prompt only opens once the recap is dismissed
        recapLesson = stats.getMistakes().isEmpty()
                ? EcoFacts.praiseFor(stats)
                : EcoFacts.lessonFor(stats.getTopMistake());
    }

    public boolean isRecapDone(){
        return phase == GamePhase.RECAP && recapTicks >= stats.getTotalTicks();
    }

    // first click / ENTER: jump to the end of the animation
    public void skipRecap(){
        if(state == GameState.PLAYING && phase == GamePhase.RECAP
                && recapTicks >= RunStats.INPUT_DELAY && !isRecapDone()){
            recapTicks = stats.getTotalTicks();
        }
    }

    // once the animation is finished: on to the level-complete card or the game-over screen
    public void continueRecap(){
        if(state == GameState.PLAYING && isRecapDone() && recapTicks >= RunStats.INPUT_DELAY){
            click();
            if(recapEndsRun){
                phase = GamePhase.GAME_OVER;
                enteringName = true;
                nameInput.setLength(0);
            }else{
                phase = GamePhase.LEVEL_COMPLETE;
            }
        }
    }

    // ENTER / ESC: skip the animation, or continue if it has already finished
    public void advanceRecap(){
        if(isRecapDone()){
            continueRecap();
        }else{
            skipRecap();
        }
    }

    // ================= name entry and leaderboard =================

    public void typeNameCharacter(char c){
        if(!enteringName || nameInput.length() >= MAX_NAME_LENGTH) return;

        if(Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-'){
            nameInput.append(Character.toUpperCase(c));
        }
    }

    public void deleteNameCharacter(){
        if(enteringName && nameInput.length() > 0){
            nameInput.deleteCharAt(nameInput.length() - 1);
        }
    }

    public void submitName(){
        if(!enteringName) return;

        String name = nameInput.toString().trim();
        if(name.isEmpty()){
            name = "PLAYER";
        }

        HighScoreManager scores = (mode == GameMode.LEVELS) ? levelScores : unlimitedScores;
        List<ScoreEntry> before = scores.getTopScores(1);
        newRecord = score > 0 && (before.isEmpty() || score > before.get(0).getScore());

        scores.saveScore(name, score);
        topScores = scores.getTopScores(TOP_SCORE_COUNT);
        enteringName = false;
        refreshBests();

        click();
        if(newRecord){
            emit(GameEvent.at(GameEvent.Type.RECORD, GameConfig.WINDOW_WIDTH / 2.0, 300));
        }
    }

    private void refreshBests(){
        List<ScoreEntry> l = levelScores.getTopScores(1);
        bestLevelsScore = l.isEmpty() ? 0 : l.get(0).getScore();
        List<ScoreEntry> u = unlimitedScores.getTopScores(1);
        bestUnlimitedScore = u.isEmpty() ? 0 : u.get(0).getScore();
    }

    // restart is offered on the game-over screen (after the name is entered) and on the pause card
    public boolean canRestart(){
        if(state != GameState.PLAYING) return false;
        return phase == GamePhase.PAUSED || (phase == GamePhase.GAME_OVER && !enteringName);
    }

    // starts the same level (levels mode) or a fresh unlimited run from the beginning
    public void restart(){
        if(!canRestart()) return;

        if(mode == GameMode.LEVELS){
            startLevel(level);
        }else{
            startUnlimited();
        }
    }

    // ================= messages =================

    private void setMessage(String text, boolean good){
        message = text;
        messageGood = good;
        messageTicks = MESSAGE_TICKS;
    }

    private void clearMessage(){
        message = "";
        messageTicks = 0;
    }

    // ================= what the screen reads =================

    public GameState getState() {return state;}
    public GameMode getMode() {return mode;}
    public GamePhase getPhase() {return phase;}
    public Playfield getPlayfield() {return playfield;}
    public TutorialManager getTutorial() {return tutorial;}
    public LevelData getLevelData() {return levelData;}
    public int getLevel() {return level;}
    public int getStage() {return stage;}
    public int getScore() {return score;}
    public int getLives() {return lives;}
    public int getStreak() {return streak;}
    public int getBestStreak() {return bestStreak;}
    public int getMultiplier() {return Math.min(MAX_MULTIPLIER, 1 + streak / STREAK_PER_TIER);}
    public boolean isGameOver() {return phase == GamePhase.GAME_OVER;}
    public boolean isVictory() {return victory;}
    public boolean isEnteringName() {return enteringName;}
    public boolean isNewRecord() {return newRecord;}
    public String getNameInput() {return nameInput.toString();}
    public List<ScoreEntry> getTopScores() {return new ArrayList<>(topScores);}
    public String getMessage() {return messageTicks > 0 ? message : "";}
    public boolean isMessageGood() {return messageGood;}
    public int getBestScore(GameMode m) {return m == GameMode.LEVELS ? bestLevelsScore : bestUnlimitedScore;}
    public boolean isAchievementUnlocked(Achievement a) {return profile.isUnlocked(a);}
    public int getUnlockedCount() {return profile.getUnlockedCount();}
    public int getBestStreakEver() {return profile.getInt("bestStreak");}

    // true while the music should sit lower (the game is paused)
    public boolean shouldDuckMusic() {return state == GameState.PLAYING && phase == GamePhase.PAUSED;}

    // the recap screen
    public RunStats getStats() {return stats;}
    public int getRecapTicks() {return recapTicks;}
    public String getRecapLesson() {return recapLesson;}
    public List<BinType> getRecapBins() {return currentBins();}

    public String getRecapTitle(){
        if(recapEndsRun){
            return victory ? "YOU WIN!" : "GAME OVER";
        }
        return levelData.getTitle() + " COMPLETE!";
    }

    public String getLevelLabel(){
        return mode == GameMode.LEVELS ? levelData.getTitle() : "UNLIMITED - STAGE " + stage;
    }

    public String getProgressText(){
        if(mode == GameMode.LEVELS){
            return "Pieces: " + Math.min(spawnedThisLevel, levelData.getQuota()) + "/" + levelData.getQuota();
        }
        return "Sorted: " + correctCount;
    }
}
