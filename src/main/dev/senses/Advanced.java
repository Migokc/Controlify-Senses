package dev.senses;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import net.minecraft.network.chat.Component;
import java.awt.Color;
import java.util.*;
import java.util.function.*;

/** YACL is linked only from the optional Controlify mixins. */
public final class Advanced {
    private final Settings saved = Client.CONFIG, defaults = new Settings();
    private final List<Consumer<Settings>> pending = new ArrayList<>();

    public static void tab(YetAnotherConfigLib.Builder screen) {
        ConfigCategory.Builder category = ConfigCategory.createBuilder().name(text("Advanced"));
        add(category);
        screen.category(category.build());
    }

    public static void add(ConfigCategory.Builder category) {
        try {
            Advanced panel = new Advanced();
            category.group(panel.audio()).group(panel.lighting()).group(panel.controls());
        } catch (RuntimeException | LinkageError e) {
            Device.log("Advanced options unavailable: "+e);
        }
    }

    private static Component text(String label) {
        try {
            for (String name : List.of("literal","m_237113_")) {
                try { return (Component)Component.class.getMethod(name,String.class).invoke(null,label); }
                catch (NoSuchMethodException ignored) {}
            }
            throw new IllegalStateException("Component.literal unavailable");
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private <T> Option<T> option(String label,String help,Function<Settings,T> get,BiConsumer<Settings,T> set,
                                  Function<Option<T>,ControllerBuilder<T>> controller) {
        Option<T> option=Option.<T>createBuilder().name(text(label))
            .description(OptionDescription.of(text(help)))
            .binding(get.apply(defaults),()->get.apply(saved),value->{ set.accept(saved,value); saved.save(); })
            .controller(controller).build();
        pending.add(s->set.accept(s,option.pendingValue()));
        return option;
    }

    private Option<Integer> slider(String label,String help,Function<Settings,Float> get,BiConsumer<Settings,Float> set) {
        return option(label,help,s->Math.round(get.apply(s)*100),(s,n)->set.accept(s,n/100f),
            o->IntegerSliderControllerBuilder.create(o).range(0,100).step(1).formatValue(n->text(n+"%")));
    }

    private Option<String> choice(String label,String help,List<String> values,
                                  Function<Settings,String> get,BiConsumer<Settings,String> set) {
        return option(label,help,get,set,o->CyclingListControllerBuilder.create(o).values(values).formatValue(Advanced::text));
    }

    private ButtonOption preview(boolean sound) {
        return ButtonOption.createBuilder().name(text(sound?"Speaker & grip test":"Preview lights"))
            .text(text("Try for 3s")).description(OptionDescription.of(text(sound?
                "Play two notes, then a separate grip pulse. Uses your unsaved sound and Bluetooth settings.":
                "Show the selected colors and player pattern on the pad before saving.")))
            .action(screen->{
                Settings sample=new Settings();
                pending.forEach(read->read.accept(sample));
                if (!sound) sample.speaker=0;
                Client.preview(sample,sound);
            }).build();
    }

    private OptionGroup audio() {
        return OptionGroup.createBuilder().name(text("Senses  /  Sound & haptics"))
            .option(choice("Bluetooth audio","Experimental. Full sends grip and speaker audio. Try Haptics only for dropouts. Off keeps wireless triggers and lights. USB is unaffected.",
                Settings.WIRELESS,s->s.bluetooth,(s,v)->s.bluetooth=v))
            .option(slider("Player speaker","Local player sounds, including damage and falls. Zero keeps the headset route.",s->s.speaker,(s,v)->s.speaker=v))
            .option(slider("Haptic volume","Master strength of both grip actuators.",s->s.haptics,(s,v)->s.haptics=v))
            .option(slider("Bass","Emphasize the low end of impacts and footsteps.",s->s.bass,(s,v)->s.bass=v))
            .option(slider("Sharpness","Raise for crisp attacks or lower for softer contact.",s->s.sharpness,(s,v)->s.sharpness=v))
            .option(slider("Damage","Impact strength for incoming damage, including silent hits.",s->s.damage,(s,v)->s.damage=v))
            .option(slider("Footsteps","Surface texture while walking and running.",s->s.steps,(s,v)->s.steps=v))
            .option(slider("Elytra","Wind grows with flight speed.",s->s.flight,(s,v)->s.flight=v))
            .option(slider("Explosions","Nearby blasts and fireworks.",s->s.blasts,(s,v)->s.blasts=v))
            .option(slider("Lightning","Thunder and close strikes.",s->s.lightning,(s,v)->s.lightning=v))
            .option(slider("Water","Strong splashes and softer alternating swim strokes.",s->s.water,(s,v)->s.water=v))
            .option(slider("Fishing","Hands-On Fishing casts, nibbles, reel clicks, fish runs and catches.",s->s.fishing,(s,v)->s.fishing=v))
            .option(slider("Station feedback","Diegesis station actions including stirring, crafting and fitting rod parts.",s->s.stations,(s,v)->s.stations=v))
            .option(slider("Throwables","Thrown items, fishing casts and ender pearl arrivals.",s->s.throwsLevel,(s,v)->s.throwsLevel=v))
            .option(slider("Block impacts","Strength of each mining sound.",s->s.blocks,(s,v)->s.blocks=v))
            .option(slider("Room reflections","Reverb response with Sound Physics Remastered.",s->s.reverb,(s,v)->s.reverb=v))
            .option(preview(true)).build();
    }

    private OptionGroup lighting() {
        return OptionGroup.createBuilder().name(text("Senses  /  Lightbar & player LEDs"))
            .option(choice("Lightbar","Context follows health, furnace fuel, brewing and liquid colors. Crafting tables are dark brown. Pause fades to black. Color changes ease over half a second. Player LEDs stay independent.",
                Settings.MODES,s->s.mode,(s,v)->s.mode=v))
            .option(option("Base color","Used for Solid, Breathing and full health.",s->s.color,(s,v)->s.color=v,
                o->ColorControllerBuilder.create(o).allowAlpha(false)))
            .option(option("Damage color","Health mode flashes this color when hit.",s->s.accent,(s,v)->s.accent=v,
                o->ColorControllerBuilder.create(o).allowAlpha(false)))
            .option(slider("Lightbar brightness","Scale the lightbar independently of player LEDs.",s->s.brightness,(s,v)->s.brightness=v))
            .option(choice("Player LEDs","Use the five white lights as a health meter or choose a player pattern.",
                Settings.DOTS,s->s.dots,(s,v)->s.dots=v))
            .option(preview(false)).build();
    }

    private OptionGroup controls() {
        return OptionGroup.createBuilder().name(text("Senses  /  Controls & vibration"))
            .option(option("Keep fullscreen","Prevent automatic minimization when a Windows GLFW fullscreen window loses focus. Turn off to restore normal minimization.",s->s.keepFullscreen,(s,v)->s.keepFullscreen=v,TickBoxControllerBuilder::create))
            .option(option("Menu trackpad","Touch anywhere on the pad to point at the corresponding spot on the entire screen. Lift and use the D-pad to resume navigation.",s->s.trackpad>0,(s,v)->s.trackpad=v?1:0,TickBoxControllerBuilder::create))
            .option(option("Cursor trail","Fade a copy of the touch cursor from each frame over 125 ms.",s->s.trail,(s,v)->s.trail=v,TickBoxControllerBuilder::create))
            .option(option("Analog bow","Start drawing at 5% trigger travel on supported servers. Release quickly to shoot or slowly to lower the bow.",s->s.analogBow,(s,v)->s.analogBow=v,TickBoxControllerBuilder::create))
            .option(option("Adaptive triggers","Apply weapon and mining resistance.",s->s.triggers,(s,v)->s.triggers=v,TickBoxControllerBuilder::create))
            .option(slider("Mining force","Scales the pull for the current tool and target. Very fast breaks stay free.",s->s.mining,(s,v)->s.mining=v))
            .option(option("Station cursor","Enable Controlify's virtual mouse automatically at Diegesis stations.",s->s.stationCursor,(s,v)->s.stationCursor=v,TickBoxControllerBuilder::create))
            .option(slider("Fishing gyro","Hands-On Fishing 1.2.0+ with hand casting. Hold Use and flick forward to cast as your wrist stops. Faster swings and sharper stops cast farther. Release and press again to reel. Zero restores button casting.",s->s.castGyro,(s,v)->s.castGyro=v))
            .option(slider("Station gyro","Try 35% for board tools, skillets and stirring. Grab a ladle or alchemy rod, then stir with roll and pitch. Hold a skillet handle and flick up to toss. Zero restores button and cursor controls.",s->s.stationGyro,(s,v)->s.stationGyro=v))
            .option(option("Swap L2 and R2","Match reversed attack and use bindings.",s->s.swap,(s,v)->s.swap=v,TickBoxControllerBuilder::create))
            .option(option("Avoid duplicate rumble","Suppress matching Controlify gameplay vibration while Senses is active. Keep menu and inventory feedback.",
                s->s.suppress,(s,v)->s.suppress=v,TickBoxControllerBuilder::create))
            .option(option("Log sound events","Record matched sound IDs in the game log.",s->s.debug,(s,v)->s.debug=v,TickBoxControllerBuilder::create))
            .build();
    }
}
