package dev.senses;

/** Silent discovery by default. Explicit previews use a Bluetooth pad. */
public final class Probe {
    public static void main(String[] args) throws Exception {
        Settings options = new Settings();
        options.speaker=0;
        options.triggers=false;
        Mixer mixer=new Mixer();
        try (Device device = new Device(options, mixer)) {
            Device.log("One Sony DualSense detected: " + (device.findPad() != 0));
            Device.log("One matching four-channel endpoint detected: " + (device.findAudio() != 0));
            if (args.length==1 && args[0].equals("landing-test")) {
                options.bluetooth="Haptics only";
                if (!device.tick(Effects.FREE,true) || !device.bluetoothConnected())
                    throw new IllegalStateException("No Bluetooth DualSense grip audio");
                Device.log("Ready for three 75 Hz landing pulses, speaker off");
                for (int tick=0;tick<200;tick++) {
                    if (!device.tick(Effects.FREE,true) || !device.bluetoothConnected())
                        throw new IllegalStateException("Bluetooth grip audio disconnected");
                    if (tick==100 || tick==135 || tick==170) {
                        mixer.skilletLanding();
                        Device.log("Landing pulse "+(1+(tick-100)/35));
                    }
                    Thread.sleep(50);
                }
                Device.log("Landing preview finished");
            } else if (args.length==1 && args[0].equals("grip-test")) {
                options.bluetooth="Haptics only";
                for (int tick=0;tick<40;tick++) {
                    if (!device.tick(Effects.FREE,true) || !device.bluetoothConnected())
                        throw new IllegalStateException("No Bluetooth audio");
                    if (tick==6 || tick==21) {
                        options.haptics=tick==6 ? .48f : .95f;
                        mixer.tone(150,410,Mixer.Route.WEAPON);
                    }
                    Thread.sleep(50);
                }
                Device.log("Grip-only preview finished");
            } else if (args.length==1 && args[0].equals("bluetooth-test")) {
                if (!device.tick(Effects.FREE,true) || !device.bluetoothConnected())
                    throw new IllegalStateException("No Bluetooth DualSense audio handle. "+device.sdl.SDL_GetError());
                options.speaker=.34f;
                Device.log("Starting speaker and grip preview");
                for (int tick=0;tick<40;tick++) {
                    if (!device.tick(Effects.FREE,true) || !device.bluetoothConnected())
                        throw new IllegalStateException("Bluetooth audio stopped");
                    if (tick==5) mixer.tone(740,210,Mixer.Route.SPEAKER);
                    if (tick==12) mixer.tone(988,200,Mixer.Route.SPEAKER);
                    if (tick==26) mixer.tone(150,360,Mixer.Route.PULSE);
                    Thread.sleep(50);
                }
                Device.log("Bluetooth preview finished");
            } else if (device.findPad() != 0 && device.findAudio() != 0) {
                for (int i=0;i<60 && !device.tick(Effects.FREE,true);i++) Thread.sleep(50);
                if (!device.tick(Effects.FREE,true))
                    throw new IllegalStateException("Audio device failed: " + device.sdl.SDL_GetError());
                Device.log("Silent quad stream opened");
                device.hdFocus(false,false);
                device.tick(Effects.FREE,false);
                Thread.sleep(3200);
                device.hdFocus(true,true);
                // The worker owns the stream. Allow it to service the focus event before checking.
                Thread.sleep(150);
                for (int i=0;i<60 && !device.tick(Effects.FREE,true);i++) Thread.sleep(50);
                if (!device.tick(Effects.FREE,true)) throw new IllegalStateException("USB audio did not recover");
                Device.log("Silent quad stream ready after focus recovery");
            }
        }
    }
}
