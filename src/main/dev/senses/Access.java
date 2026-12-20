package dev.senses;

import java.lang.reflect.*;
import java.util.concurrent.*;

/** Public member names in Mojang mappings and production Forge SRG. Cache per runtime class. */
final class Access {
    private static final ClassValue<ConcurrentMap<String, AccessibleObject>> CACHE = new ClassValue<>() {
        protected ConcurrentMap<String, AccessibleObject> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    static Object field(Object owner, String names) throws ReflectiveOperationException {
        Class<?> type = owner.getClass();
        var cache = CACHE.get(type);
        Field f = (Field)cache.get(names);
        if (f == null) {
            for (String name : names.split("/")) {
                try { f = type.getField(name); break; }
                catch (NoSuchFieldException ignored) {}
            }
            if (f == null) throw new NoSuchFieldException(type + " " + names);
            cache.put(names, f);
        }
        return f.get(owner);
    }

    static Object call(Object owner, String names, Object... args) throws ReflectiveOperationException {
        Class<?> type = owner.getClass();
        if (type.getName().startsWith("net.minecraft.client.resources.sounds.") ||
                names.startsWith("getIdentifier/") || names.startsWith("getSource/") || names.startsWith("isRelative/")) {
            type = SoundType.INSTANCE;
        }
        return invoke(type, owner, names, args);
    }

    private static class SoundType {
        static final Class<?> INSTANCE = load();
        static Class<?> load() {
            try { return Class.forName("net.minecraft.client.resources.sounds.SoundInstance"); }
            catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
        }
    }

    static double coordinate(Object obj, int axis, boolean sound) throws ReflectiveOperationException {
        String name = sound ? SOUND_COORDS[axis] : PLAYER_COORDS[axis];
        return ((Number)invoke(sound ? SoundType.INSTANCE : obj.getClass(), obj, name)).doubleValue();
    }
    private static final String[] SOUND_COORDS = {"getX/m_7772_", "getY/m_7780_", "getZ/m_7778_"};
    private static final String[] PLAYER_COORDS = {"getX/m_20185_", "getY/m_20186_", "getZ/m_20189_"};

    private static Object invoke(Class<?> type, Object owner, String names, Object... args) throws ReflectiveOperationException {
        var cache = CACHE.get(type);
        Method method = (Method)cache.get(names);
        if (method == null) {
            outer: for (String name : names.split("/")) {
                for (Method m : type.getMethods()) {
                    if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                        method = m;
                        break outer;
                    }
                }
            }
            if (method == null) throw new NoSuchMethodException(type + " " + names);
            cache.put(names, method);
        }
        return method.invoke(owner, args);
    }
}
