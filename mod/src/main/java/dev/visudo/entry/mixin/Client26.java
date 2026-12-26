package dev.visudo.entry.mixin;

import dev.visudo.entry.Way;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game itself since 26.1. */
@Mixin(targets = "net.minecraft.client.Minecraft", remap = false)
abstract class Client26 {
    @Inject(method = "tick", at = @At("TAIL"), remap = false)
    private void visudo$tick(CallbackInfo ci) {
        Way.tick(this);
    }
}
