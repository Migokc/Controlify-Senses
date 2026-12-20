package dev.senses.mixin;

import dev.senses.Audio;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.mojang.blaze3d.audio.SoundBuffer", remap=false)
abstract class BufferMixin {
    @Inject(method="<init>(Ljava/nio/ByteBuffer;Ljavax/sound/sampled/AudioFormat;)V", at=@At("RETURN"))
    private void senses$decoded(ByteBuffer pcm, AudioFormat format, CallbackInfo ci) {
        Audio.buffer(this, pcm, format);
    }
}
