package dev.consolepad.mixin;

import dev.consolepad.split.SecondaryPlayers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * LambDynamicLights con el programador "culling" (el de por defecto) solo reconstruye las secciones que estan en el campo de vision de P1 y deja las
 * demas para cuando P1 las mire: lo que solo ve un jugador extra no se actualizaba. Con jugadores extra no hay campo de vision (null = reconstruir todo
 * lo que haga falta, como el programador "simple"). Opcional (@Pseudo, require = 0).
 */
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.engine.scheduler.CullingChunkRebuildScheduler", remap = false)
public abstract class LambDynLightsCullingMixin {
    @Inject(method = "getFrustum", at = @At("HEAD"), cancellable = true, require = 0)
    private void consolepad$noP1Frustum(LevelRenderer renderer, CallbackInfoReturnable<Frustum> cir) {
        if (!SecondaryPlayers.contexts().isEmpty()) cir.setReturnValue(null);
    }
}
