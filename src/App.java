import audio.SoundManager;
import engine.GameConfig;
import engine.GameEvent;
import engine.GameManager;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import view.GamePanel;

public class App extends Application {

    private GameManager manager;
    private SoundManager sound;
    private boolean windowFocused = true;

    @Override
    public void start(Stage stage) {
        manager = new GameManager();
        GamePanel panel = new GamePanel(manager);
        sound = new SoundManager();

        // The game is drawn on a fixed 900x700 canvas that is scaled to fit the window, so it works on small
        // screens, can be resized, and goes fullscreen with F11 (mouse coordinates stay in game pixels).
        Pane root = new Pane(panel);
        root.setStyle("-fx-background-color: #0b1f2e;");

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        double fit = Math.min(1.0, Math.min((screen.getHeight() - 70) / GameConfig.WINDOW_HEIGHT,
                (screen.getWidth() - 20) / GameConfig.WINDOW_WIDTH));
        Scene scene = new Scene(root, GameConfig.WINDOW_WIDTH * fit, GameConfig.WINDOW_HEIGHT * fit);

        scene.widthProperty().addListener((obs, o, n) -> fitPanel(panel, scene));
        scene.heightProperty().addListener((obs, o, n) -> fitPanel(panel, scene));
        fitPanel(panel, scene);

        // keyboard: what a key does depends on the current screen
        scene.setOnKeyPressed(e -> {
            KeyCode code = e.getCode();

            if (code == KeyCode.F11) {
                stage.setFullScreen(!stage.isFullScreen());
                return;
            }

            // the open mistake list uses UP / DOWN / ESC first
            if (panel.handleRecapKey(code)) {
                return;
            }

            switch (manager.getState()) {
                case MENU:
                    if (code == KeyCode.ENTER || code == KeyCode.L) {
                        manager.openLevelSelect();
                    } else if (code == KeyCode.U) {
                        manager.startUnlimited();
                    } else if (code == KeyCode.T) {
                        manager.startTutorial();
                    } else if (code == KeyCode.H) {
                        manager.openInstructions();
                    } else if (code == KeyCode.A) {
                        manager.openAchievements();
                    } else if (code == KeyCode.S) {
                        manager.openSettings();
                    }
                    break;

                case LEVEL_SELECT:
                    if (code == KeyCode.ESCAPE) {
                        manager.returnToMenu();
                    }
                    break;

                case INSTRUCTIONS:
                case ACHIEVEMENTS:
                    if (code == KeyCode.ESCAPE || code == KeyCode.ENTER) {
                        manager.returnToMenu();
                    }
                    break;

                case SETTINGS:
                    if (code == KeyCode.ESCAPE) {
                        manager.returnToMenu();
                    }
                    break;

                case TUTORIAL:
                    if (code == KeyCode.ESCAPE) {
                        manager.returnToMenu();
                    } else if (code == KeyCode.ENTER) {
                        manager.tutorialConfirm();
                    }
                    break;

                case PLAYING:
                    handlePlayingKey(manager, code);
                    break;
            }
        });

        // typed characters for the username (handles shift/caps correctly)
        scene.setOnKeyTyped(e -> {
            String typed = e.getCharacter();
            if (!typed.isEmpty() && !Character.isISOControl(typed.charAt(0))) {
                manager.typeNameCharacter(typed.charAt(0));
            }
        });

        // mouse: drag and drop (and double-click) on the sea
        panel.setOnMousePressed(e -> manager.mousePressed(e.getX(), e.getY(), e.getClickCount()));
        panel.setOnMouseDragged(e -> manager.mouseDragged(e.getX(), e.getY()));
        panel.setOnMouseReleased(e -> manager.mouseReleased(e.getX(), e.getY()));

        // mouse wheel / touchpad: scrolls the recap's mistake list
        panel.setOnScroll(e -> panel.scrollMistakes(e.getDeltaY()));

        // mouse: the buttons on each screen
        panel.setOnMouseClicked(e -> handleClick(manager, panel, e.getX(), e.getY()));

        stage.setTitle("Sea Sweep!");
        stage.setMinWidth(480);
        stage.setMinHeight(400);
        stage.setFullScreenExitHint("F11 or ESC: exit fullscreen");
        stage.setScene(scene);

        // switching to another window stops the game instead of letting the sea carry on
        stage.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            windowFocused = isFocused;
            if (!isFocused) {
                manager.pause();
            }
        });

        stage.show();
        sound.startMusic();

        panel.render(); // first frame

        // 16 ms fixed tick: update first, then sound + effects for what happened, then render
        Timeline gameLoop = new Timeline(new KeyFrame(Duration.millis(16), e -> {
            manager.processFrameUpdate(0.016);

            sound.sync(manager.getSettings(), manager.shouldDuckMusic() || !windowFocused);
            for (GameEvent event : manager.drainEvents()) {
                sound.onEvent(event);
                panel.onEvent(event);
            }

            panel.render();
        }));
        gameLoop.setCycleCount(Animation.INDEFINITE);
        gameLoop.play();
    }

    @Override
    public void stop() {
        if (manager != null) {
            manager.saveProfile();
        }
        if (sound != null) {
            sound.close();
        }
    }

    // scales the game canvas to the window, keeping its proportions, centered
    private static void fitPanel(GamePanel panel, Scene scene) {
        double s = Math.min(scene.getWidth() / GameConfig.WINDOW_WIDTH, scene.getHeight() / GameConfig.WINDOW_HEIGHT);
        if (s <= 0) return;
        panel.setScaleX(s);
        panel.setScaleY(s);
        panel.setLayoutX((scene.getWidth() - GameConfig.WINDOW_WIDTH) / 2.0);
        panel.setLayoutY((scene.getHeight() - GameConfig.WINDOW_HEIGHT) / 2.0);
    }

    private static void handlePlayingKey(GameManager manager, KeyCode code) {
        if (manager.isEnteringName()) {
            if (code == KeyCode.ENTER) {
                manager.submitName();
            } else if (code == KeyCode.BACK_SPACE) {
                manager.deleteNameCharacter();
            }
            return;
        }

        if (code == KeyCode.ESCAPE) {
            switch (manager.getPhase()) {
                case RUNNING:
                    manager.pause();
                    break;
                case PAUSED:
                    manager.resume();
                    break;
                case GAME_OVER:
                    manager.returnToMenu();
                    break;
                case RECAP:
                    manager.advanceRecap();   // skip the animation, or continue once it has finished
                    break;
                default:
                    manager.exitRun();   // intro / level-complete card: nothing at stake, just leave
                    break;
            }
            return;
        }

        switch (manager.getPhase()) {
            case INTRO:
                if (code == KeyCode.ENTER) {
                    manager.confirmIntro();
                }
                break;
            case LEVEL_COMPLETE:
                if (code == KeyCode.ENTER) {
                    manager.nextLevel();
                }
                break;
            case RECAP:
                if (code == KeyCode.ENTER) {
                    manager.advanceRecap();
                }
                break;
            case PAUSED:
                if (code == KeyCode.R) {
                    manager.restart();
                } else if (code == KeyCode.M) {
                    manager.returnToMenu();
                }
                break;
            case GAME_OVER:
                if (code == KeyCode.R) {
                    manager.restart();
                } else if (code == KeyCode.M) {
                    manager.returnToMenu();
                }
                break;
            default:
                break;
        }
    }

    private static void handleClick(GameManager manager, GamePanel panel, double x, double y) {
        // the speaker icon is on every screen
        if (panel.isMuteHit(x, y)) {
            manager.toggleMute();
            return;
        }

        switch (manager.getState()) {
            case MENU:
                if (panel.isLevelsButtonHit(x, y)) {
                    manager.openLevelSelect();
                } else if (panel.isUnlimitedButtonHit(x, y)) {
                    manager.startUnlimited();
                } else if (panel.isTutorialButtonHit(x, y)) {
                    manager.startTutorial();
                } else if (panel.isHelpButtonHit(x, y)) {
                    manager.openInstructions();
                } else if (panel.isTrophiesButtonHit(x, y)) {
                    manager.openAchievements();
                } else if (panel.isSettingsButtonHit(x, y)) {
                    manager.openSettings();
                }
                break;

            case LEVEL_SELECT:
                if (panel.isBackButtonHit(x, y)) {
                    manager.returnToMenu();
                } else {
                    int level = panel.levelAt(x, y);
                    if (level > 0) {
                        manager.startLevel(level);   // ignored by the manager if the level is locked
                    }
                }
                break;

            case INSTRUCTIONS:
                if (panel.isInstructionsBackHit(x, y)) {
                    manager.returnToMenu();
                }
                break;

            case ACHIEVEMENTS:
                if (panel.isBackButtonHit(x, y)) {
                    manager.returnToMenu();
                }
                break;

            case SETTINGS:
                switch (panel.settingsHit(x, y)) {
                    case GamePanel.SET_MUSIC_DOWN: manager.changeMusicVolume(-0.1); break;
                    case GamePanel.SET_MUSIC_UP: manager.changeMusicVolume(0.1); break;
                    case GamePanel.SET_SFX_DOWN: manager.changeSfxVolume(-0.1); break;
                    case GamePanel.SET_SFX_UP: manager.changeSfxVolume(0.1); break;
                    case GamePanel.SET_MUTE: manager.toggleMute(); break;
                    case GamePanel.SET_SCANLINES: manager.toggleScanlines(); break;
                    case GamePanel.SET_FONT: manager.toggleRetroFont(); break;
                    case GamePanel.SET_BACK: manager.returnToMenu(); break;
                    default: break;
                }
                break;

            case TUTORIAL:
                if (panel.isBackButtonHit(x, y)) {
                    manager.returnToMenu();
                } else if (panel.isTutorialNextHit(x, y)) {
                    manager.tutorialConfirm();
                }
                break;

            case PLAYING:
                switch (manager.getPhase()) {
                    case RUNNING:
                        if (panel.isPauseHit(x, y)) {
                            manager.pause();
                        }
                        break;
                    case PAUSED:
                        if (panel.isPauseResumeHit(x, y)) {
                            manager.resume();
                        } else if (panel.isPauseRestartHit(x, y)) {
                            manager.restart();
                        } else if (panel.isPauseMenuHit(x, y)) {
                            manager.returnToMenu();
                        } else if (panel.isPauseSoundHit(x, y)) {
                            manager.toggleMute();
                        }
                        break;
                    case RECAP:
                        if (!manager.isRecapDone()) {
                            manager.skipRecap();
                        } else if (panel.isMistakeToggleHit(x, y)) {
                            panel.toggleMistakeList();
                        } else if (panel.isRecapContinueHit(x, y)) {
                            manager.continueRecap();
                        }
                        break;
                    case INTRO:
                        if (panel.isIntroStartHit(x, y)) {
                            manager.confirmIntro();
                        }
                        break;
                    case LEVEL_COMPLETE:
                        if (panel.isCompleteNextHit(x, y)) {
                            manager.nextLevel();
                        } else if (panel.isCompleteMenuHit(x, y)) {
                            manager.openLevelSelect();
                        }
                        break;
                    case GAME_OVER:
                        if (manager.canRestart()) {
                            if (panel.isRestartButtonHit(x, y)) {
                                manager.restart();
                            } else if (panel.isGameOverMenuButtonHit(x, y)) {
                                manager.returnToMenu();
                            }
                        }
                        break;
                    default:
                        break;
                }
                break;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}