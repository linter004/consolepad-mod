package dev.consolepad.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.consolepad.split.Canvas;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lienzo de las ventanas extra: la ventana principal muestra solo el trozo de P1 de la imagen principal. */
@Mixin(RenderTarget.class)
public abstract class CanvasRenderTargetMixin {
    @Inject(method = "blitToScreen(IIZ)V", at = @At("HEAD"), cancellable = true)
    private void consolepad$canvasBlit(int width, int height, boolean disableBlend, CallbackInfo ci) {
        if (!Canvas.active()) return;
        RenderTarget self = (RenderTarget) (Object) this;
        if (self != Minecraft.getInstance().getMainRenderTarget()) return;
        Canvas.blitP1(self, width, height);
        ci.cancel();
    }
}
