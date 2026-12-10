package dev.consolepad.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.consolepad.split.Canvas;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lienzo de las ventanas extra: el recorte de GuiGraphics da la vuelta a la coordenada y con el alto del lienzo, no con el de la ventana. */
@Mixin(GuiGraphics.class)
public abstract class CanvasGuiGraphicsMixin {
    @Redirect(method = "applyScissor", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getHeight()I"))
    private int consolepad$canvasFlip(Window window) {
        return Canvas.flipHeight(window.getHeight());
    }
}
