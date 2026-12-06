package view;

import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

// Headings and buttons use a pixel font (assets/fonts/pixel.ttf) for the retro look; long body text stays
// in Arial so it remains easy to read. If the font file is missing, or the player switches it off in
// SETTINGS, everything falls back to plain Arial.
public final class Fonts {
    private static final String[] FONT_FILES = {"assets/fonts/pixel.ttf", "assets/fonts/PressStart2P-Regular.ttf"};
    private static final double RETRO_SCALE = 0.6;   // the pixel font is wide, so it is drawn smaller
    private static final double RETRO_MIN = 8;

    private static final String FAMILY = loadFamily();
    private static final Map<Double, Font> boldCache = new HashMap<>();
    private static final Map<Double, Font> plainCache = new HashMap<>();
    private static boolean retro = true;

    private Fonts() {}

    private static String loadFamily(){
        for(String path : FONT_FILES){
            File file = new File(path);
            if(file.exists()){
                Font loaded = Font.loadFont(file.toURI().toString(), 12);
                if(loaded != null){
                    return loaded.getFamily();
                }
            }
        }
        return null;
    }

    public static boolean isRetroAvailable() {return FAMILY != null;}

    public static void setRetro(boolean on){
        if(on != retro){
            retro = on;
            boldCache.clear();
        }
    }

    public static Font bold(double size){
        return boldCache.computeIfAbsent(size, s ->
                (retro && FAMILY != null)
                        ? Font.font(FAMILY, Math.max(RETRO_MIN, s * RETRO_SCALE))
                        : Font.font("Arial", FontWeight.BOLD, s));
    }

    public static Font plain(double size){
        return plainCache.computeIfAbsent(size, s -> Font.font("Arial", FontWeight.NORMAL, s));
    }
}
