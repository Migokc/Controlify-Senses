package dev.senses;

import java.lang.reflect.Method;
import static dev.senses.Access.*;

/** Draw the same resource as Controlify, including the player's resource pack overrides. */
final class CursorTrail {
    private static Object texture, pipeline;
    private static Method tinted;
    private static boolean failed;

    private static void init(Object graphics,boolean modern) throws ReflectiveOperationException {
        String root="dev.isxander.controlify."+(modern?"impl.":"")+"utils.";
        texture=Class.forName(root+"CUtil").getMethod("rl",String.class).invoke(null,"textures/gui/virtual_mouse.png");
        if (modern) pipeline=Class.forName(root+"render.GuiPipelines").getField("GUI_TEXTURED").get(null);
        Class<?> type=modern?graphics.getClass():Class.forName(root+"render.Blit");
        for (Method method:type.getMethods()) {
            String name=method.getName();
            if (modern ? !name.equals("blit") : !(name.equals("tex") || name.equals("blitTex"))) continue;
            Class<?>[] args=method.getParameterTypes();
            if (args.length==11 && args[0].isInstance(modern?pipeline:graphics)
                    && args[1].isInstance(texture) && args[4]==float.class && args[10]==int.class) {
                tinted=method;
                return;
            }
        }
        throw new NoSuchMethodException("Controlify tinted cursor renderer");
    }

    static void draw(TouchPath path,Object graphics,Object game,boolean modern,double x,double y) {
        if (failed) return;
        try {
            if (tinted==null) init(graphics,modern);
            Object window=call(game,"getWindow/m_91268_");
            int w=(int)call(window,"getGuiScaledWidth/m_85445_");
            int h=(int)call(window,"getGuiScaledHeight/m_85446_");
            long now=System.nanoTime();
            path.frame(x,y,now);
            // Controlify draws this frame's full-opacity cursor immediately afterwards.
            if (path.size()<2) return;
            Object pose=call(graphics,"pose/m_280168_");
            boolean flat=pose.getClass().getName().equals("org.joml.Matrix3x2fStack");
            call(pose,flat?"pushMatrix":"pushPose/m_85836_");
            try {
                if (flat) {
                    call(graphics,"nextStratum");
                    pose.getClass().getMethod("scale",float.class,float.class).invoke(pose,.5f,.5f);
                } else {
                    call(pose,"translate/m_85837_",0f,0f,999f);
                    call(pose,"scale/m_85841_",.5f,.5f,1f);
                }
                for (int i=0;i<path.size()-1;i++) {
                    int alpha=(int)Math.round(255*path.opacity(i,now));
                    if (alpha==0) continue;
                    int left=(int)Math.round(path.x(i)*w*2)-16;
                    int top=(int)Math.round(path.y(i)*h*2)-16;
                    tinted.invoke(modern?graphics:null,modern?pipeline:graphics,texture,left,top,
                            0f,0f,32,32,32,32,(alpha<<24)|0xffffff);
                }
            } finally {
                call(pose,flat?"popMatrix":"popPose/m_85849_");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed=true;
            Device.log("Cursor trail unavailable: "+e);
        }
    }
}
