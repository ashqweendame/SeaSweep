package io;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Properties;

// Sound and display options, saved to settings.properties after every change.
// A missing or garbled file just means the defaults.
public class SettingsManager {
    private final String fileName;
    private double musicVolume = 0.6;
    private double sfxVolume = 0.8;
    private boolean muted = false;
    private boolean scanlines = true;
    private boolean retroFont = true;

    public SettingsManager(String fileName){
        this.fileName = fileName;
        load();
    }

    private void load(){
        File file = new File(fileName);
        if(!file.exists()) return;

        try(FileReader reader = new FileReader(file)){
            Properties p = new Properties();
            p.load(reader);
            musicVolume = clamp(parse(p.getProperty("music"), musicVolume));
            sfxVolume = clamp(parse(p.getProperty("sfx"), sfxVolume));
            muted = Boolean.parseBoolean(p.getProperty("muted", "false"));
            scanlines = Boolean.parseBoolean(p.getProperty("scanlines", "true"));
            retroFont = Boolean.parseBoolean(p.getProperty("retroFont", "true"));
        }catch(Exception e){}
    }

    private void save(){
        Properties p = new Properties();
        p.setProperty("music", String.valueOf(musicVolume));
        p.setProperty("sfx", String.valueOf(sfxVolume));
        p.setProperty("muted", String.valueOf(muted));
        p.setProperty("scanlines", String.valueOf(scanlines));
        p.setProperty("retroFont", String.valueOf(retroFont));
        try(FileWriter writer = new FileWriter(fileName)){
            p.store(writer, "Sea Sweep settings");
        }catch(Exception e){}
    }

    private double parse(String text, double fallback){
        try{
            return text == null ? fallback : Double.parseDouble(text);
        }catch(NumberFormatException e){
            return fallback;
        }
    }

    private double clamp(double v){
        return Math.max(0, Math.min(1, Math.round(v * 10) / 10.0));   // steps of 0.1
    }

    public double getMusicVolume() {return musicVolume;}
    public double getSfxVolume() {return sfxVolume;}
    public boolean isMuted() {return muted;}
    public boolean isScanlines() {return scanlines;}
    public boolean isRetroFont() {return retroFont;}

    public void changeMusicVolume(double delta){ musicVolume = clamp(musicVolume + delta); save(); }
    public void changeSfxVolume(double delta){ sfxVolume = clamp(sfxVolume + delta); save(); }
    public void toggleMuted(){ muted = !muted; save(); }
    public void toggleScanlines(){ scanlines = !scanlines; save(); }
    public void toggleRetroFont(){ retroFont = !retroFont; save(); }
}
