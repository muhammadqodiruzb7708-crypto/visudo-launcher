package dev.visudo.entry.mixin;

import dev.visudo.entry.Way;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game itself, 1.14.4 to 1.21.11. */
@Mixin(targets = "net.minecraft.class_310", remap = false)
abstract class Client1 {
    @Inject(method = "method_1574", at = @At("TAIL"), remap = false)
    private void visudo$tick(CallbackInfo ci) {
        Way.tick(this);
    }

    /** Called when a world is left, before it is saved. The name is the same in all its forms. */
    @Inject(method = "method_18096", at = @At("HEAD"), remap = false)
    private void visudo$leave(CallbackInfo ci) {
        Way.leave(this);
    }
}
