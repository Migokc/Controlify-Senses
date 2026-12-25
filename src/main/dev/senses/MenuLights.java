package dev.senses;

import java.lang.reflect.Field;
import java.util.Optional;
import static dev.senses.Access.call;
import static dev.senses.Lights.Context;

/** Reads only the focused menu, using the same fuel, brew and liquid values as its renderer. */
final class MenuLights {
    private static Object focusController;
    private static boolean warned;
    private static final ClassValue<Optional<Field>> FUEL_DATA=new ClassValue<>() {
        @Override protected Optional<Field> computeValue(Class<?> type) {
            for (Class<?> c=type;c!=null;c=c.getSuperclass()) {
                for (String name:new String[]{"data","f_38956_"}) {
                    try {
                        Field field=c.getDeclaredField(name);
                        if (field.trySetAccessible()) return Optional.of(field);
                    } catch (NoSuchFieldException | SecurityException ignored) {}
                }
            }
            return Optional.empty();
        }
    };

    static Context read(Object screen) {
        if (screen==null) return Context.MENU;
        Context fallback=Context.MENU;
        for (Class<?> c=screen.getClass();c!=null && fallback==Context.MENU;c=c.getSuperclass())
            fallback=Lights.context(c.getSimpleName());
        try {
            if (Stations.focused(screen)) {
                if (focusController==null)
                    focusController=Class.forName("com.pockyl.diegesis.impl.client.focus.FocusController")
                            .getMethod("get").invoke(null);
                Object view=call(focusController,"station");
                if (view!=null && (boolean)call(view,"isFocused")) return station(view);
            } else if (fallback==Context.FURNACE || fallback==Context.BREW) {
                return machine(fallback,call(screen,"getMenu/m_6262_"));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            if (!warned) Device.log("Using static menu lighting: "+e);
            warned=true;
        }
        return fallback;
    }

    static String stationId(Object view) throws ReflectiveOperationException {
        String id=call(call(view,"type"),"id").toString();
        return id.substring(id.indexOf(':')+1);
    }

    static Context station(Object view) throws ReflectiveOperationException {
        String id=stationId(view);
        Context base=Lights.context(id);
        if (base==Context.FURNACE || base==Context.BREW) {
            Object access=call(view,"menu");
            return access==null ? base : machine(base,call(access,"handle"));
        }
        if (id.equals("alchemist_cauldron")) {
            Object behavior=call(view,"behavior");
            if (behavior instanceof AlchemyRod.Liquid brew) {
                int color=brew.senses$brewColor();
                if (color>=0) return new Context("potion",color);
            }
        }
        String surface=switch(id) {
            case "melting_pot" -> "melt";
            case "ed_vat" -> "brew";
            case "mixing_bowl" -> "batter";
            default -> id.endsWith("_pot") || id.contains("cooking_cauldron") ? "broth" : null;
        };
        if (surface!=null) {
            Object broth=((Optional<?>)call(view,"node",surface)).orElse(null);
            if (broth!=null) {
                Object liquid=call(broth,"liquid");
                if (liquid!=null && ((Number)call(liquid,"fraction")).doubleValue()>.001)
                    return new Context("broth",(int)call(liquid,"color")&0xffffff);
            }
            return new Context("emptyPot",0x28201c);
        }
        if (id.endsWith("_stove") || id.endsWith("_cooking_pan")) return Lights.context("stove");
        if (id.endsWith("_drawer") || id.endsWith("_cabinet")) return Context.INVENTORY;
        return base==Context.MENU ? Context.STATION : base;
    }

    static Context machine(Context base,Object menu) throws ReflectiveOperationException {
        if (menu==null) return base;
        if (base==Context.BREW) {
            int left=(int)call(menu,"getBrewingTicks/m_39103_");
            if (left<=0) return base;
            int total=400;
            try { total=(int)call(menu,"getTotalBrewingTicks"); }
            catch (NoSuchMethodException legacy) { /* Fixed duration before custom brew times. */ }
            return new Context("brewing",Lights.mix(0x6615cc,0x32f5c6,1-unit(left,total)));
        }
        // Public flame height in older Forge menus has only 13 steps. Prefer
        // the synchronized ticks so even short fuels produce a continuous fade.
        Field field=FUEL_DATA.get(menu.getClass()).orElse(null);
        if (field!=null) {
            Object data=field.get(menu);
            if (data!=null) {
                int left=(int)call(data,"get/m_6413_",0);
                // Vanilla's flame uses only slots 0 and 1. The arrow (2 and 3)
                // resets between recipes even while the same fuel is burning.
                if (left<=0) return base;
                int total=(int)call(data,"get/m_6413_",1);
                return furnace(true,unit(left,total>0 ? total : 200));
            }
        }
        if (!(boolean)call(menu,"isLit/m_38997_")) return base;
        Number fraction=(Number)call(menu,"getLitProgress/m_38996_");
        return furnace(true,fraction instanceof Integer ? fraction.intValue()/13.0 : fraction.doubleValue());
    }

    private static double unit(int left,int total) {
        return Math.max(0,Math.min(1,(double)left/Math.max(1,total)));
    }

    static Context furnace(boolean lit,double remaining) {
        return lit ? new Context("fuel",Lights.mix(0,0xff4a00,Math.max(0,Math.min(1,remaining)))) : Context.FURNACE;
    }
}
