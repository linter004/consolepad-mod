package dev.consolepad.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.consolepad.split.SplitView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pantalla dividida: cualquier enlace de un framebuffer que ponga el viewport al tamano de la ventana (bindWrite(true), y con el clear()) durante la pasada
 * de un jugador vuelve a dejarlo en su region. Antes solo se hacia con un @Redirect dentro de LevelRenderer.renderLevel, y Sodium 0.8 reescribe ese metodo:
 * el redirect no se aplicaba y el mundo se dibujaba con la proyeccion de la region sobre un viewport de toda la ventana (imagen estirada).
 */
@Mixin(RenderTarget.class)
public abstract class RenderTargetMixin {
    @Inject(method = "bindWrite(Z)V", at = @At("RETURN"), require = 0)
    private void consolepad$keepRegionViewport(boolean setViewport, CallbackInfo ci) {
        if (setViewport) SplitView.restoreViewport();
    }
}
