package model;

// Every trophy in the game, in one table. To add one: add a line here, then call unlock(...) in GameManager.
public enum Achievement {
    FIRST_CATCH("First Catch", "Sort your very first piece of trash.", false),
    SPLIT_SECOND("Split Second", "Double-click to split a mixed piece.", false),
    HOT_STREAK("Hot Streak", "Sort 6 pieces in a row (x3 combo).", false),
    ON_FIRE("On Fire", "Sort 10 pieces in a row.", false),
    UNSTOPPABLE("Unstoppable", "Sort 25 pieces in a row.", false),
    LIFE_SAVER("Turtle Medic", "Heal the turtle with an 8-piece streak.", false),
    MIDAS("Golden Touch", "Sort a golden piece of trash.", false),
    CLEAN_SWEEP("Clean Sweep", "Clear a level without a single mistake.", false),
    HALFWAY("Halfway There", "Clear level 5.", false),
    SEA_HERO("Sea Hero", "Clear the special level.", false),
    DEEP_DIVER("Deep Diver", "Reach stage 5 in Unlimited.", false),
    HIGH_ROLLER("High Roller", "Score 500 points in one run.", false),
    GRADUATE("Sweeper Graduate", "Finish the tutorial.", false),
    CLOSE_CALL("Close Call", "Clear a level with only one life left.", true);

    private final String title;
    private final String description;
    private final boolean secret;

    Achievement(String title, String description, boolean secret){
        this.title = title;
        this.description = description;
        this.secret = secret;
    }

    public String getTitle() {return title;}
    public String getDescription() {return description;}
    public boolean isSecret() {return secret;}
}
