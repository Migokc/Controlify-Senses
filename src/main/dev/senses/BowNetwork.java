package dev.senses;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import static dev.senses.Access.*;

/** The optional, versioned play channel is the server capability. One byte precedes vanilla release. */
public final class BowNetwork {
    private static final String FORGE="net.minecraftforge.network.";
    private static final String NEO="net.neoforged.neoforge.network.";
    private static final String PAYLOAD="net.minecraft.network.protocol.common.custom.CustomPacketPayload";
    private static final String NAME="controlify_senses", PATH="bow_v1";
    private static Object channel,id,type;
    private static Class<?> payload;
    private static boolean neo,legacy,warned;
    private static volatile boolean ready;

    private record Draw(int percent) implements InvocationHandler {
        public Object invoke(Object proxy,Method method,Object[] args) throws ReflectiveOperationException {
            return switch (method.getName()) {
                case "id" -> id;
                case "type" -> type;
                case "write" -> call(args[0],"writeByte",percent);
                case "toString" -> "Senses bow "+percent;
                case "hashCode" -> percent;
                case "equals" -> proxy==args[0];
                default -> throw new UnsupportedOperationException(method.toString());
            };
        }
    }

    static void problem(Throwable e) {
        if (!warned) {
            System.out.println("[Controlify Senses] Analog bow unavailable: "+e);
            if (e.getCause()!=null) System.out.println("[Controlify Senses] "+e.getCause());
            warned=true;
        }
    }

    public static void register(Object bus) {
        try {
            Path file=Path.of("config","controlify-senses-server.properties");
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) Files.writeString(file,"# Restart the server after changing this setting.\nanalogBow=true\n",StandardOpenOption.CREATE_NEW);
            Properties config=new Properties();
            try (Reader r=Files.newBufferedReader(file)) { config.load(r); }
            // Disabled servers never advertise the channel, even to clients that have Senses.
            if (!Boolean.parseBoolean(config.getProperty("analogBow","true"))) return;
            Class<?> location;
            try { location=Class.forName("net.minecraft.resources.ResourceLocation"); }
            catch (ClassNotFoundException newer) { location=Class.forName("net.minecraft.resources.Identifier"); }
            try { id=location.getMethod("fromNamespaceAndPath",String.class,String.class).invoke(null,NAME,PATH); }
            catch (NoSuchMethodException older) { id=location.getConstructor(String.class,String.class).newInstance(NAME,PATH); }
            neo=bus!=null;
            if (!neo) forge();
            else {
                Class<?> event;
                try { event=Class.forName(NEO+"event.RegisterPayloadHandlersEvent"); }
                catch (ClassNotFoundException old) { legacy=true; event=Class.forName(NEO+"event.RegisterPayloadHandlerEvent"); }
                Class.forName("net.neoforged.bus.api.IEventBus").getMethod("addListener",Class.class,Consumer.class)
                        .invoke(bus,event,(Consumer<Object>)BowNetwork::neo);
            }
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError e) { problem(e); }
    }

    private static void forge() throws ReflectiveOperationException {
        BiConsumer<Draw,Object> encode=(draw,buf)->{
            try { call(buf,"writeByte",draw.percent); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        };
        Function<Object,Draw> decode=buf->{
            try { return read(buf); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        };
        Class<?> builder;
        try { builder=Class.forName(FORGE+"ChannelBuilder"); }
        catch (ClassNotFoundException old) { builder=null; legacy=true; }
        if (legacy) {
            Predicate<String> optional=v->true;
            channel=Class.forName(FORGE+"NetworkRegistry").getMethod("newSimpleChannel",id.getClass(),
                    Supplier.class,Predicate.class,Predicate.class).invoke(null,id,(Supplier<String>)()->"1",optional,optional);
            Object direction=Class.forName(FORGE+"NetworkDirection").getField("PLAY_TO_SERVER").get(null);
            BiConsumer<Draw,Supplier<?>> receive=(draw,context)->{
                try {
                    Object ctx=context.get();
                    Object sender=call(ctx,"getSender");
                    call(ctx,"enqueueWork",(Runnable)()->BowDraw.arm(sender,draw.percent));
                    call(ctx,"setPacketHandled",true);
                } catch (ReflectiveOperationException e) { problem(e); }
            };
            call(channel,"registerMessage",0,Draw.class,encode,decode,receive,Optional.of(direction));
        } else {
            Object b=builder.getMethod("named",String.class).invoke(null,NAME+":"+PATH);
            call(b,"networkProtocolVersion",1);
            call(b,"optional");
            channel=call(b,"simpleChannel");
            Object msg=call(channel,"messageBuilder",Draw.class);
            call(msg,"direction",Class.forName("net.minecraft.network.protocol.PacketFlow").getField("SERVERBOUND").get(null));
            call(msg,"encoder",encode);
            call(msg,"decoder",decode);
            call(msg,"consumerMainThread",(BiConsumer<Draw,Object>)(draw,ctx)->{
                try { BowDraw.arm(call(ctx,"getSender"),draw.percent); }
                catch (ReflectiveOperationException e) { problem(e); }
            });
            call(msg,"add");
            call(channel,"build");
        }
        registered();
    }

    private static void registered() {
        ready=true;
        System.out.println("[Controlify Senses] Registered optional bow_v1 channel");
    }

    private static Draw read(Object buf) throws ReflectiveOperationException {
        return new Draw(((Number)call(buf,"readUnsignedByte")).intValue());
    }

    private static Object proxy(Class<?> iface,InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(),new Class<?>[]{iface},handler);
    }

    private static Object handler(Class<?> iface) {
        return proxy(iface,(self,method,args)->{
            if (!method.getName().equals("handle")) return objectMethod(self,method,args);
            Draw draw=(Draw)Proxy.getInvocationHandler(args[0]);
            Object ctx=args[1];
            if (legacy) {
                if (!call(ctx,"flow").toString().equals("SERVERBOUND")) return null;
                Object player=((Optional<?>)call(ctx,"player")).orElse(null);
                Class.forName(NEO+"handling.ISynchronizedWorkHandler").getMethod("execute",Runnable.class)
                        .invoke(call(ctx,"workHandler"),(Runnable)()->BowDraw.arm(player,draw.percent));
            } else {
                Object player=Class.forName(NEO+"handling.IPayloadContext").getMethod("player").invoke(ctx);
                BowDraw.arm(player,draw.percent);
            }
            return null;
        });
    }

    private static Object objectMethod(Object self,Method method,Object[] args) {
        return switch(method.getName()) {
            case "toString" -> NAME+":"+PATH;
            case "hashCode" -> System.identityHashCode(self);
            case "equals" -> self==args[0];
            default -> throw new UnsupportedOperationException(method.toString());
        };
    }

    private static void neo(Object event) {
        try {
            payload=Class.forName(PAYLOAD);
            Object registrar=call(event,"registrar",legacy?NAME:"1");
            Class<?> api=Class.forName(NEO+"registration."+(legacy?"IPayloadRegistrar":"PayloadRegistrar"));
            registrar=api.getMethod("optional").invoke(registrar);
            if (legacy) {
                Class<?> reader=Class.forName("net.minecraft.network.FriendlyByteBuf$Reader");
                Class<?> h=Class.forName(NEO+"handling.IPlayPayloadHandler");
                Object decoder=proxy(reader,(self,m,a)->m.getName().equals("apply") || m.getName().equals("read")
                        ? proxy(payload,read(a[0])) : objectMethod(self,m,a));
                api.getMethod("play",id.getClass(),reader,h).invoke(registrar,id,decoder,handler(h));
            } else {
                type=Class.forName(PAYLOAD+"$Type").getConstructor(id.getClass()).newInstance(id);
                Class<?> codec=Class.forName("net.minecraft.network.codec.StreamCodec");
                Object io=proxy(codec,(self,m,a)->switch(m.getName()) {
                    case "decode" -> proxy(payload,read(a[0]));
                    case "encode" -> { call(a[0],"writeByte",((Draw)Proxy.getInvocationHandler(a[1])).percent); yield null; }
                    default -> {
                        if (m.isDefault()) yield InvocationHandler.invokeDefault(self,m,a);
                        yield objectMethod(self,m,a);
                    }
                });
                Class<?> h=Class.forName(NEO+"handling.IPayloadHandler");
                api.getMethod("playToServer",type.getClass(),codec,h).invoke(registrar,type,io,handler(h));
            }
            registered();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { problem(e); }
    }

    static boolean supported(Object listener) throws ReflectiveOperationException {
        if (!ready || listener==null) return false;
        Object connection=call(listener,"getConnection/m_104910_");
        if ((boolean)call(connection,"isMemoryConnection/m_129531_")) return true;
        if (!neo) return (boolean)call(channel,"isRemotePresent",connection);
        Class<?> registry=Class.forName(NEO+"registration.NetworkRegistry");
        if (legacy) return (boolean)registry.getMethod("isConnected",Class.forName("net.minecraft.network.protocol.common.ClientCommonPacketListener"),id.getClass())
                .invoke(registry.getMethod("getInstance").invoke(null),listener,id);
        return (boolean)registry.getMethod("hasChannel",Class.forName("net.neoforged.neoforge.common.extensions.ICommonPacketListener"),id.getClass())
                .invoke(null,listener,id);
    }

    static void send(Object listener,int percent) throws ReflectiveOperationException {
        if (!supported(listener)) return;
        Draw draw=new Draw(percent);
        if (!neo) {
            if (legacy) call(channel,"sendToServer",draw);
            else channel.getClass().getMethod("send",Object.class,Class.forName("net.minecraft.network.Connection"))
                    .invoke(channel,draw,call(listener,"getConnection"));
        } else {
            Object packet=proxy(payload,draw);
            if (legacy) {
                Object target=call(Class.forName(NEO+"PacketDistributor").getField("SERVER").get(null),"noArg");
                Object packets=Array.newInstance(payload,1);
                Array.set(packets,0,packet);
                target.getClass().getMethod("send",packets.getClass()).invoke(target,packets);
            } else {
                Class<?> distributor;
                try { distributor=Class.forName("net.neoforged.neoforge.client.network.ClientPacketDistributor"); }
                catch (ClassNotFoundException old) { distributor=Class.forName(NEO+"PacketDistributor"); }
                Object empty=Array.newInstance(payload,0);
                distributor.getMethod("sendToServer",payload,empty.getClass()).invoke(null,packet,empty);
            }
        }
    }
}
