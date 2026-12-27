package dev.visudo.entry.mixin;

import dev.visudo.entry.Entry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera of 1.14.4 to 1.21.11, under the names Fabric gives it. */
@Mixin(targets = "net.minecraft.class_4184", remap = false)
abstract class Camera1 {
    @Inject(method = "method_19321", at = @At("TAIL"), remap = false)
    private void visudo$fly(CallbackInfo ci) {
        Entry.frame(this);
    }
}
