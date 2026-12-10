package dev.consolepad.mixin;

import dev.consolepad.split.HeldLightTest;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostico de la luz de la mano con Iris: que jugador y que valor lee Iris en cada pasada (lo registra la prueba HeldLightTest). Iris es opcional. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.IdMapUniforms$HeldItemSupplier", remap = false)
public abstract class IrisHeldItemMixin {
    @Shadow @Final private InteractionHand hand;
    @Shadow private int lightValue;

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void consolepad$record(CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND) HeldLightTest.irisUpdated(lightValue);
    }
}
