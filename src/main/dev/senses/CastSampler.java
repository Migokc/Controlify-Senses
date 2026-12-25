package dev.senses;

import com.sun.jna.Pointer;
import java.util.concurrent.locks.LockSupport;

/** Sample only during wind-up. A short flick can fit between two client ticks. */
final class CastSampler implements AutoCloseable {
    private static final int GYRO=2;
    final CastGesture motion;
    private final Thread worker;
    private volatile boolean stopped;
    volatile boolean finished, released;
    volatile long lastSample=System.nanoTime();

    static CastSampler open(Device.SDL sdl,Pointer pad,int axis,float sensitivity) {
        boolean enable=sdl.SDL_GamepadSensorEnabled(pad,GYRO)==0;
        if (enable && sdl.SDL_SetGamepadSensorEnabled(pad,GYRO,(byte)1)==0) return null;
        try {
            if (sdl.SDL_GetGamepadSensorData(pad,GYRO,new float[3],3)!=0)
                return new CastSampler(sdl,pad,axis,sensitivity,enable);
        } catch (RuntimeException | LinkageError e) {
            if (enable) sdl.SDL_SetGamepadSensorEnabled(pad,GYRO,(byte)0);
            throw e;
        }
        if (enable) sdl.SDL_SetGamepadSensorEnabled(pad,GYRO,(byte)0);
        return null;
    }

    private CastSampler(Device.SDL sdl,Pointer pad,int axis,float sensitivity,boolean restore) {
        motion=new CastGesture(sensitivity);
        worker=new Thread(()->{
            float[] rates=new float[3];
            try {
                while (!stopped) {
                    LockSupport.parkNanos(4_000_000L);
                    if (stopped) break;
                    sdl.SDL_UpdateGamepads();
                    if (sdl.SDL_GamepadConnected(pad)==0 || sdl.SDL_GetGamepadSensorData(pad,GYRO,rates,3)==0) break;
                    long now=System.nanoTime();
                    boolean held=sdl.SDL_GetGamepadAxis(pad,axis)>1638;
                    if (!held) released=true;
                    motion.sample(rates[0],rates[1],rates[2],(now-lastSample)*1e-9,held);
                    lastSample=now;
                    if (motion.power()>=0 || (!held && !motion.trackingStroke())) break;
                }
            } catch (RuntimeException | LinkageError e) {
                Device.log("Fishing gyro unavailable: "+e);
            } finally {
                finished=true;
                if (restore) sdl.SDL_SetGamepadSensorEnabled(pad,GYRO,(byte)0);
            }
        },"Senses fishing gyro");
        worker.setDaemon(true);
        worker.start();
    }

    public void close() {
        stopped=true;
        LockSupport.unpark(worker);
        boolean interrupt=false;
        while (worker.isAlive()) {
            try {worker.join();} catch (InterruptedException e) {interrupt=true;}
        }
        if (interrupt) Thread.currentThread().interrupt();
    }
}
