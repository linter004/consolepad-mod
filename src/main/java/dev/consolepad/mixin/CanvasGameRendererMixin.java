package dev.consolepad.mixin;

import dev.consolepad.split.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lienzo de las ventanas extra: la proyeccion del HUD y los menus cubre todo el lienzo (P1 sigue en las mismas unidades, arriba a la izquierda). */
@Mixin(GameRenderer.class)
public abstract class CanvasGameRendererMixin {
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;setOrtho(FFFFFF)Lorg/joml/Matrix4f;"), index = 1)
    private float consolepad$canvasRight(float right) {
        if (!Canvas.active()) return right;
        return (float) (Canvas.width() / Minecraft.getInstance().getWindow().getGuiScale());
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;setOrtho(FFFFFF)Lorg/joml/Matrix4f;"), index = 2)
    private float consolepad$canvasBottom(float bottom) {
        if (!Canvas.active()) return bottom;
        return (float) (Canvas.height() / Minecraft.getInstance().getWindow().getGuiScale());
    }
}
