package dev.visudo.entry.mixin;

import dev.visudo.entry.Entry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera since 26.1, when the game came with its own names. */
@Mixin(targets = "net.minecraft.client.Camera", remap = false)
abstract class Camera26 {
    @Inject(method = "alignWithEntity", at = @At("TAIL"), remap = false)
    private void visudo$fly(CallbackInfo ci) {
        Entry.frame(this);
    }
}
