package dev.senses;

import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.awt.Color;

/** Shared by client and audio threads. Sliders store normalized values. */
final class Settings {
    private static final Path FILE = Path.of("config","controlify-senses.properties");
    volatile float haptics=.48f, speaker=.24f, reverb=.55f, bass=.5f, sharpness=.5f;
    volatile float fishing=.8f, stations=.8f, stationGyro=0, castGyro=.5f;
    volatile boolean stationCursor=true, keepFullscreen=true;
    volatile float trackpad=1;
    volatile float flight=.55f,blasts=.85f,lightning=.80f;
    volatile boolean trail=true, analogBow=true;
    volatile float water=.75f, throwsLevel=.85f;
    volatile float damage=.8f, steps=.72f, blocks=.85f, mining=1, brightness=.55f;
    volatile boolean triggers=true, swap, debug, suppress=true;
    volatile Color color=new Color(0x269CFF), accent=new Color(0xFF422D);
    static final List<String> MODES=List.of("Unchanged","Solid","Breathing","Health","Context","Spectrum","Off");
    static final List<String> DOTS=List.of("Unchanged","Off","Player 1","Player 2","Player 3","Player 4","All","Health");
    volatile String mode="Unchanged", dots="Unchanged";
    static final List<String> WIRELESS=List.of("Full","Haptics only","Off");
    volatile String bluetooth="Full";

    static Settings read() {
        Settings s=new Settings();
        if (Files.notExists(FILE)) { s.save(); return s; }
        try (Reader in=Files.newBufferedReader(FILE)) {
            Properties p=new Properties();
            p.load(in);
            s.load(p);
        } catch (IOException | IllegalArgumentException e) {
            Device.log("Config unavailable: "+e);
        }
        return s;
    }

    void load(Properties p) {
        haptics=gain(p,"haptics",haptics);
        speaker=gain(p,"speaker",speaker);
        reverb=gain(p,"reverb",reverb);
        bass=gain(p,"bass",bass);
        sharpness=gain(p,"sharpness",sharpness);
        damage=gain(p,"damage",damage);
        steps=gain(p,"steps",steps);
        blocks=gain(p,"blocks",blocks);
        fishing=gain(p,"fishing",fishing);
        stations=gain(p,"stations",stations);
        stationGyro=gain(p,"stationGyro",stationGyro);
        castGyro=gain(p,"castGyro",castGyro);
        keepFullscreen=Boolean.parseBoolean(p.getProperty("keepFullscreen","true"));
        stationCursor=Boolean.parseBoolean(p.getProperty("stationCursor","true"));
        trackpad=gain(p,"trackpad",trackpad);
        analogBow=Boolean.parseBoolean(p.getProperty("analogBow","true"));
        trail=Boolean.parseBoolean(p.getProperty("trail","true"));
        flight=gain(p,"flight",flight);
        blasts=gain(p,"blasts",blasts);
        lightning=gain(p,"lightning",lightning);
        water=gain(p,"water",water);
        throwsLevel=gain(p,"throwables",throwsLevel);
        mining=gain(p,"mining",mining);
        brightness=gain(p,"brightness",brightness);
        triggers=Boolean.parseBoolean(p.getProperty("triggers","true"));
        suppress=Boolean.parseBoolean(p.getProperty("suppress","true"));
        swap=Boolean.parseBoolean(p.getProperty("swapTriggers","false"));
        debug=Boolean.parseBoolean(p.getProperty("debug","false"));
        color=rgb(p,"color",color);
        accent=rgb(p,"accent",accent);
        mode=choice(p,"mode",MODES);
        dots=choice(p,"dots",DOTS);
        bluetooth=choice(p,"bluetooth",WIRELESS);
    }

    Properties values() {
        Properties p=new Properties();
        p.setProperty("fishing",""+fishing);
        p.setProperty("stations",""+stations);
        p.setProperty("stationGyro",""+stationGyro);
        p.setProperty("castGyro",""+castGyro);
        p.setProperty("keepFullscreen",""+keepFullscreen);
        p.setProperty("stationCursor",""+stationCursor);
        p.setProperty("trackpad",""+trackpad);
        p.setProperty("analogBow",""+analogBow);
        p.setProperty("trail",""+trail);
        p.setProperty("flight",""+flight);
        p.setProperty("blasts",""+blasts);
        p.setProperty("lightning",""+lightning);
        p.setProperty("water",""+water);
        p.setProperty("throwables",""+throwsLevel);
        p.setProperty("bluetooth",bluetooth);
        p.putAll(Map.of("haptics",""+haptics,"speaker",""+speaker,"reverb",""+reverb,"bass",""+bass,
            "sharpness",""+sharpness,"damage",""+damage,"steps",""+steps,"blocks",""+blocks,
            "mining",""+mining,"brightness",""+brightness));
        p.putAll(Map.of("triggers",""+triggers,"swapTriggers",""+swap,"debug",""+debug,"suppress",""+suppress,
            "mode",mode,"dots",dots,"color",hex(color),"accent",hex(accent)));
        return p;
    }

    synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Path tmp=Files.createTempFile(FILE.getParent(),"senses",".tmp");
            try (Writer out=Files.newBufferedWriter(tmp)) {
                values().store(out,"Controlify Senses / Advanced. Gains range from 0 to 1.");
            }
            Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { Device.log("Unable to save settings: "+e); }
    }
    private static String hex(Color c) { return String.format("#%06X",c.getRGB() & 0xffffff); }
    private static Color rgb(Properties p,String key,Color fallback) {
        try { return Color.decode(p.getProperty(key,"")); }
        catch (NumberFormatException ex) { return fallback; }
    }
    private static String choice(Properties p,String key,List<String> allowed) {
        String value=p.getProperty(key,"");
        return allowed.contains(value) ? value : allowed.get(0);
    }
    private static float gain(Properties p,String key,float fallback) {
        try {
            float f=Float.parseFloat(p.getProperty(key,""));
            if (Float.isFinite(f)) return Math.min(1,Math.max(0,f));
        } catch (NumberFormatException ignored) {}
        return fallback;
    }
}
