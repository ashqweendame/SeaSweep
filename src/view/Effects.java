package view;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import engine.GameConfig;
import model.BinType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

// Purely visual feedback: pixel-square particles, floating score popups, screen shake, screen flash and the
// little pulse on a bin that just caught something. Nothing here touches game rules.
public class Effects {
    private static final int MAX_PARTICLES = 700;
    private static final Color[] CONFETTI = {
        Color.web("#F5B400"), Color.web("#E0447A"), Color.web("#09c3db"), Color.web("#7CFC9A"), Color.WHITE
    };

    private static class Particle {
        double x, y, vx, vy, gravity, size;
        int life, maxLife;
        Color color;
    }

    private static class Popup {
        String text;
        double x, y, vy, size;
        int life;
        Color color;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();
    private final Map<BinType, Integer> binPulse = new EnumMap<>(BinType.class);
    private final Random rand = new Random();

    private double shake;
    private double shakeX;
    private double shakeY;
    private int flashTicks;
    private int flashMax = 1;
    private Color flashColor = Color.WHITE;

    // ---- spawning ----

    public void burst(double x, double y, Color color, int count, double speed){
        for(int i = 0; i < count && particles.size() < MAX_PARTICLES; i++){
            double angle = rand.nextDouble() * Math.PI * 2;
            double v = speed * (0.4 + rand.nextDouble() * 0.8);
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            p.vx = Math.cos(angle) * v;
            p.vy = Math.sin(angle) * v - 1;
            p.gravity = 0.12;
            p.size = 3 + rand.nextInt(4);
            p.maxLife = 24 + rand.nextInt(20);
            p.life = p.maxLife;
            p.color = color;
            particles.add(p);
        }
    }

    public void sparkle(double x, double y){
        if(particles.size() >= MAX_PARTICLES) return;
        Particle p = new Particle();
        p.x = x;
        p.y = y;
        p.vx = (rand.nextDouble() - 0.5) * 0.6;
        p.vy = -0.5 - rand.nextDouble() * 0.6;
        p.gravity = 0;
        p.size = 3;
        p.maxLife = 20 + rand.nextInt(10);
        p.life = p.maxLife;
        p.color = Color.web("#FFE680");
        particles.add(p);
    }

    public void confetti(int width){
        for(int i = 0; i < 120 && particles.size() < MAX_PARTICLES; i++){
            Particle p = new Particle();
            p.x = rand.nextDouble() * width;
            p.y = -10 - rand.nextDouble() * 80;
            p.vx = (rand.nextDouble() - 0.5) * 2;
            p.vy = 1 + rand.nextDouble() * 2.5;
            p.gravity = 0.04;
            p.size = 5 + rand.nextInt(3);
            p.maxLife = 110 + rand.nextInt(50);
            p.life = p.maxLife;
            p.color = CONFETTI[rand.nextInt(CONFETTI.length)];
            particles.add(p);
        }
    }

    public void popup(String text, double x, double y, Color color, double size){
        popup(text, x, y, color, size, true);
    }

    // rise = false: the text stays where it is (used where there is no room to float)
    public void popup(String text, double x, double y, Color color, double size, boolean rise){
        Popup p = new Popup();
        p.text = text;
        double half = textWidth(text, size) / 2.0 + 6;   // keep the whole text on screen, e.g. MISSED! at the edge
        p.x = Math.max(half, Math.min(GameConfig.WINDOW_WIDTH - half, x));
        p.y = y;
        p.vy = rise ? -0.9 : 0;
        p.size = size;
        p.life = 55;
        p.color = color;
        popups.add(p);
    }

    public void shake(double magnitude) {shake = Math.max(shake, magnitude);}

    public void flash(Color color, int ticks){
        flashColor = color;
        flashTicks = ticks;
        flashMax = Math.max(1, ticks);
    }

    public void pulseBin(BinType type) {binPulse.put(type, 12);}
    public int getBinPulse(BinType type) {return binPulse.getOrDefault(type, 0);}
    public double getShakeX() {return shakeX;}
    public double getShakeY() {return shakeY;}

    public void clear(){
        particles.clear();
        popups.clear();
        binPulse.clear();
        shake = 0;
        shakeX = 0;
        shakeY = 0;
        flashTicks = 0;
    }

    // ---- one tick ----

    public void update(){
        Iterator<Particle> it = particles.iterator();
        while(it.hasNext()){
            Particle p = it.next();
            p.vy += p.gravity;
            p.x += p.vx;
            p.y += p.vy;
            if(--p.life <= 0){
                it.remove();
            }
        }

        Iterator<Popup> pit = popups.iterator();
        while(pit.hasNext()){
            Popup p = pit.next();
            p.y += p.vy;
            p.vy *= 0.96;
            if(--p.life <= 0){
                pit.remove();
            }
        }

        for(BinType type : new ArrayList<>(binPulse.keySet())){
            int left = binPulse.get(type) - 1;
            if(left <= 0) binPulse.remove(type); else binPulse.put(type, left);
        }

        shake *= 0.85;
        if(shake < 0.3){
            shake = 0;
            shakeX = 0;
            shakeY = 0;
        }else{
            shakeX = (rand.nextDouble() * 2 - 1) * shake;
            shakeY = (rand.nextDouble() * 2 - 1) * shake;
        }

        if(flashTicks > 0) flashTicks--;
    }

    // ---- drawing ----

    public void draw(GraphicsContext gc){
        for(Particle p : particles){
            gc.setGlobalAlpha(Math.max(0, Math.min(1, p.life / (double) p.maxLife)));
            gc.setFill(p.color);
            gc.fillRect(Math.round(p.x - p.size / 2), Math.round(p.y - p.size / 2), p.size, p.size);
        }

        for(Popup p : popups){
            gc.setGlobalAlpha(Math.min(1, p.life / 20.0));
            gc.setFont(Fonts.bold(p.size));
            double x = p.x - textWidth(p.text, p.size) / 2.0;
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
            gc.fillText(p.text, x + 2, p.y + 2);
            gc.setFill(p.color);
            gc.fillText(p.text, x, p.y);
        }
        gc.setGlobalAlpha(1.0);
    }

    public void drawFlash(GraphicsContext gc, int width, int height){
        if(flashTicks <= 0) return;
        gc.setGlobalAlpha(0.35 * flashTicks / flashMax);
        gc.setFill(flashColor);
        gc.fillRect(0, 0, width, height);
        gc.setGlobalAlpha(1.0);
    }

    private int textWidth(String s, double size){
        Text t = new Text(s);
        t.setFont(Fonts.bold(size));
        return (int) Math.round(t.getLayoutBounds().getWidth());
    }
}
