package engine;

import model.BinType;

// Something worth reacting to (a sound, a particle burst, a popup). The rules classes only
// announce events; App hands them to the sound and the drawing code, so the rules never touch either.
public class GameEvent {
    public enum Type {
        UI_CLICK, GRAB, SORTED, GOLDEN, WRONG, UNSPLIT, MISSED, SPLIT, NEEDS_SPLIT,
        STREAK, EXTRA_LIFE, STAGE_UP, BONUS, LEVEL_COMPLETE, GAME_OVER, VICTORY, ACHIEVEMENT, RECORD
    }

    private final Type type;
    private final double x;
    private final double y;
    private int value;
    private int extra;
    private String text = "";
    private BinType bin;

    private GameEvent(Type type, double x, double y){
        this.type = type;
        this.x = x;
        this.y = y;
    }

    public static GameEvent at(Type type, double x, double y){
        return new GameEvent(type, x, y);
    }

    public GameEvent value(int value) {this.value = value; return this;}
    public GameEvent extra(int extra) {this.extra = extra; return this;}
    public GameEvent text(String text) {this.text = text; return this;}
    public GameEvent bin(BinType bin) {this.bin = bin; return this;}

    public Type getType() {return type;}
    public double getX() {return x;}
    public double getY() {return y;}
    public int getValue() {return value;}
    public int getExtra() {return extra;}
    public String getText() {return text;}
    public BinType getBin() {return bin;}
}
