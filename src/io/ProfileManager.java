package io;

import model.Achievement;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Properties;

// The player's lifetime record: unlocked trophies and personal bests, in profile.properties.
public class ProfileManager {
    private final String fileName;
    private final Properties props = new Properties();

    public ProfileManager(String fileName){
        this.fileName = fileName;
        File file = new File(fileName);
        if(file.exists()){
            try(FileReader reader = new FileReader(file)){
                props.load(reader);
            }catch(Exception e){}
        }
    }

    public boolean isUnlocked(Achievement a){
        return "1".equals(props.getProperty("ach." + a.name()));
    }

    // true only the first time; saved right away so a trophy is never lost
    public boolean unlock(Achievement a){
        if(isUnlocked(a)) return false;
        props.setProperty("ach." + a.name(), "1");
        save();
        return true;
    }

    public int getUnlockedCount(){
        int count = 0;
        for(Achievement a : Achievement.values()){
            if(isUnlocked(a)) count++;
        }
        return count;
    }

    public int getInt(String key){
        try{
            return Integer.parseInt(props.getProperty(key, "0").trim());
        }catch(NumberFormatException e){
            return 0;
        }
    }

    public void addInt(String key, int delta){
        props.setProperty(key, String.valueOf(getInt(key) + delta));
    }

    // keeps the larger value; true when it was beaten
    public boolean recordMax(String key, int value){
        if(value > getInt(key)){
            props.setProperty(key, String.valueOf(value));
            return true;
        }
        return false;
    }

    public void save(){
        try(FileWriter writer = new FileWriter(fileName)){
            props.store(writer, "Sea Sweep profile");
        }catch(Exception e){}
    }
}
