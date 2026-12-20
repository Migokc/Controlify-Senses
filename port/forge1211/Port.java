// SPDX-License-Identifier: LGPL-3.0-or-later
import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Rewrite only the remaining binary-compatible loader references in the pinned LTS jars. */
public class Port extends Remapper {
    private static final String FORGE="net/minecraftforge/";
    public String map(String n) {
        if (!n.startsWith("net/neoforged/")) return n;
        return n.replace("net/neoforged/neoforge/common/NeoForge",FORGE+"common/MinecraftForge")
                .replace("net/neoforged/neoforge/", FORGE)
                .replace("net/neoforged/bus/", FORGE+"eventbus/")
                .replace("net/neoforged/neoforgespi/", FORGE+"forgespi/")
                .replace("net/neoforged/", FORGE);
    }

    void fixTarget(AnnotationNode at) {
        at.values.replaceAll(v -> v instanceof String s ? s.replace(";onClick(DDI)V",";onClick(DD)V") : v);
    }

    byte[] convert(byte[] bytes) {
        ClassNode node=new ClassNode();
        new ClassReader(bytes).accept(node,ClassReader.EXPAND_FRAMES);
        for (MethodNode m : node.methods) {
            // Forge's Mixin leaves inherited method handles in lambdas pointing at
            // the non-loadable superclass mixin. Bind them to the actual screen.
            for (var op : m.instructions) {
                if (!(op instanceof InvokeDynamicInsnNode indy)) continue;
                for (int i=0; i<indy.bsmArgs.length; ++i) {
                    if (indy.bsmArgs[i] instanceof Handle h && h.getOwner().equals(node.superName)
                            && node.superName.endsWith("/AbstractContainerScreenMixin")) {
                        indy.bsmArgs[i]=new Handle(h.getTag(),"net/minecraft/client/gui/screens/inventory/AbstractContainerScreen",
                                h.getName(),h.getDesc(),h.isInterface());
                    }
                }
            }
            if (m.name.equals("getRecipeBookComponent") && m.visibleAnnotations!=null) {
                for (AnnotationNode a : m.visibleAnnotations)
                    if (a.desc.endsWith("/Shadow;")) a.visit("remap",false);
            }
            if (m.name.equals("openKeyboardInVmouseMode")) {
                // Forge passes the coordinates without NeoForge's extra mouse button.
                m.desc=m.desc.replace(";DDI)Z",";DD)Z");
                m.localVariables.removeIf(v -> v.index==6);
                for (var op : m.instructions)
                    if (op instanceof FrameNode f && f.local.size()>4) f.local.set(4,TOP);
                for (AnnotationNode a : m.visibleAnnotations) {
                    if (!a.desc.endsWith("/WrapWithCondition;")) continue;
                    for (Object value : a.values) {
                        if (value instanceof List<?> items) for (Object item:items)
                            if (item instanceof AnnotationNode at) fixTarget(at);
                        if (value instanceof AnnotationNode at) fixTarget(at);
                    }
                }
            }
        }
        if (node.name.endsWith("/NeoforgePlatformMainImpl") || node.name.endsWith("/C2SNetworkApiNeoforge")) {
            node.methods.removeIf(m -> m.name.equals("getModEventBus") && (m.access & ACC_PRIVATE)!=0);
            for (MethodNode method : node.methods) {
                if (!method.name.equals("deferredRegister")) continue;
                method.instructions.clear();
                method.localVariables=null;
                method.tryCatchBlocks.clear();
                for (int i=1;i<=3;i++) method.visitVarInsn(ALOAD,i);
                method.visitMethodInsn(INVOKESTATIC,"dev/isxander/controlify/ControlifyBootstrap","register",method.desc,false);
                method.visitInsn(ARETURN);
            }
        }
        ClassWriter result=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(new ClassRemapper(result,this));
        return result.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        var remapper=new Port();
        for (String file:args) {
            Path path=Path.of(file);
            Files.write(path,remapper.convert(Files.readAllBytes(path)));
        }
    }
}
