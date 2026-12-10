package dev.consolepad.mixin;

import dev.consolepad.split.Canvas;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lienzo de las ventanas extra: tras cambiar el tamano de la ventana, la imagen principal vuelve a ser del tamano del lienzo. */
@Mixin(Minecraft.class)
public abstract class CanvasMinecraftMixin {
    @Inject(method = "resizeDisplay", at = @At("TAIL"))
    private void consolepad$canvasResize(CallbackInfo ci) {
        Canvas.afterResizeDisplay((Minecraft) (Object) this);
    }
}
