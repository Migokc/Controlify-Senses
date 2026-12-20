package dev.senses.mixin;

import dev.senses.Audio;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.mojang.blaze3d.audio.Channel", remap=false)
abstract class ChannelMixin {
    @Inject(method="<init>(I)V", at=@At("RETURN"))
    private void senses$source(int id, CallbackInfo ci) { Audio.open(this, id); }

    @Inject(method={"attachStaticBuffer","m_83656_"}, at=@At("HEAD"))
    private void senses$attach(@Coerce Object buffer, CallbackInfo ci) { Audio.attach(this, buffer); }

    @Inject(method={"pumpBuffers","m_83652_"}, at=@At("HEAD"))
    private void senses$begin(int count, CallbackInfo ci) { Audio.pumping(this); }

    @Inject(method={"pumpBuffers","m_83652_"}, at=@At("RETURN"))
    private void senses$end(int count, CallbackInfo ci) { Audio.pumping(null); }

    @Inject(method={"setVolume","m_83666_"}, at=@At("HEAD"))
    private void senses$volume(float value, CallbackInfo ci) { Audio.volume(this, value); }

    @Inject(method={"setPitch","m_83650_"}, at=@At("HEAD"))
    private void senses$pitch(float value, CallbackInfo ci) { Audio.pitch(this, value); }

    @Inject(method={"pause","m_83677_"}, at=@At("HEAD"))
    private void senses$pause(CallbackInfo ci) { Audio.pause(this, true); }

    @Inject(method={"unpause","m_83678_"}, at=@At("HEAD"))
    private void senses$resume(CallbackInfo ci) { Audio.pause(this, false); }

    @Inject(method={"stop","m_83679_","destroy","m_83665_"}, at=@At("HEAD"))
    private void senses$stop(CallbackInfo ci) { Audio.stop(this); }
}
