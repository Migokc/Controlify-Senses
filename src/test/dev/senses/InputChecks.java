package dev.senses;

import java.util.Optional;
import static dev.senses.ControllerInput.*;

final class InputChecks {
    enum Mode {
        KEYBOARD_MOUSE, CONTROLLER, MIXED;
        public boolean isController() { return this!=KEYBOARD_MOUSE; }
    }
    record Api(Mode currentInputMode,Object config) {}
    record StationApi(Mode currentInputMode,Optional<?> getCurrentController) {}
    record StationPad(Optional<?> gyro) {}
    static class ControlifyConfig {}
    static class ConfigManager {
        public boolean mixedInput;
        public ConfigManager getSettings() { return this; }
        public ConfigManager globalSettings() { return this; }
    }
    static class LegacyPad {
        public boolean mixedInput;
        public Optional<?> dualSense() { return Optional.of(this); }
        public Optional<?> input() { return Optional.of(this); }
        public LegacyPad confObj() { return this; }
    }
    record Pad(boolean sony) {
        public Optional<?> dualsense() { return sony ? Optional.of(this) : Optional.empty(); }
    }

    static void run() throws ReflectiveOperationException {
        var sensor=new Object();
        var connected=Optional.of(new StationPad(Optional.of(sensor)));
        for (Mode mode:new Mode[]{Mode.CONTROLLER,Mode.KEYBOARD_MOUSE,Mode.MIXED,Mode.KEYBOARD_MOUSE}) {
            var api=new StationApi(mode,connected);
            assert Stations.stationGyro(api,.35)==(mode==Mode.KEYBOARD_MOUSE ? null : sensor)
                    : "Station must release manual controls immediately on keyboard handoff";
            assert Stations.stationGyro(api,0)==null;
            assert Stations.stationGyro(new StationApi(mode,Optional.empty()),.35)==null;
            assert Stations.stationGyro(new StationApi(mode,Optional.of(new StationPad(Optional.empty()))),.35)==null;
        }
        var legacy=new LegacyPad();
        var global=new ConfigManager();
        var modern=new Pad(true);
        for (Object pad : new Object[]{legacy,modern}) {
            Object config=pad==legacy ? new ControlifyConfig() : global;
            var keyboard=new Api(Mode.KEYBOARD_MOUSE,config);
            var controller=new Api(Mode.CONTROLLER,config);
            assert resolve(keyboard,pad)==KEYBOARD;
            assert resolve(controller,pad)==ACTIVE;
            assert resolve(keyboard,pad)==KEYBOARD;
            assert resolve(new Api(Mode.MIXED,config),pad)==ACTIVE;
            legacy.mixedInput=global.mixedInput=true;
            assert resolve(keyboard,pad)==ACTIVE : "Mixed input stays active during keyboard use";
            assert resolve(controller,null)==OTHER;
            assert resolve(controller,new Pad(false))==OTHER;
            legacy.mixedInput=global.mixedInput=false;
            assert resolve(keyboard,pad)==KEYBOARD;
        }
        System.out.println("Controller selection, keyboard handoff and mixed input passed");
    }
}
