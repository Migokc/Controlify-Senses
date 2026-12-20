package dev.senses;

import java.lang.reflect.Method;
import static dev.senses.Access.call;

/** Render thread only. Do not change focus, monitor, video mode or Minecraft's pause policy. */
final class Fullscreen {
    private static boolean unavailable=!System.getProperty("os.name","").startsWith("Windows");
    private static Method current,read,write;
    private static int autoIconify;
    private static long changed;
    private static Object window;
    private static boolean applied;

    static void update(Object mc,boolean enabled) {
        if (unavailable || (!enabled && changed==0 && !applied)) return;
        try {
            Object next=call(mc,"getWindow/m_91268_");
            boolean wanted=enabled && (boolean)call(next,"isFullscreen/m_85440_");
            if (window==next && wanted==applied) return;
            if (window!=next) changed=0; // Never touch a retired native handle.
            window=next;
            if (wanted || changed!=0) {
                long handle=(long)call(next,"getWindow/m_85439_");
                if (!apply(handle,wanted)) return;
            }
            applied=wanted;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            unavailable=true; // SDL windows and loaders without GLFW have no such attribute.
            Device.log("Fullscreen window setting unavailable: "+e);
        }
    }

    private static boolean apply(long handle,boolean enable) throws ReflectiveOperationException {
        if (current==null) {
            Class<?> glfw=Class.forName("org.lwjgl.glfw.GLFW");
            autoIconify=glfw.getField("GLFW_AUTO_ICONIFY").getInt(null);
            read=glfw.getMethod("glfwGetWindowAttrib",long.class,int.class);
            write=glfw.getMethod("glfwSetWindowAttrib",long.class,int.class,int.class);
            current=glfw.getMethod("glfwGetCurrentContext");
        }
        if (handle==0 || (long)current.invoke(null)!=handle) return false;
        if (enable && (int)read.invoke(null,handle,autoIconify)==1) {
            write.invoke(null,handle,autoIconify,0);
            changed=handle;
        } else if (!enable && changed==handle) {
            write.invoke(null,handle,autoIconify,1);
            changed=0;
        }
        return true;
    }

    static void restore() {
        try { if (changed!=0) apply(changed,false); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        window=null;
        changed=0;
        applied=false;
    }
}
