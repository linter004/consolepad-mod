package dev.consolepad.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.consolepad.split.Canvas;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Lienzo de las ventanas extra: cualquier codigo que ponga la proyeccion del HUD con el tamano de la ventana (algunos mods lo hacen a mitad del
 * HUD; medido con los mods del usuario: el HUD de P1 salia estirado x1,56 y el de P2 no se veia) recibe la del lienzo.
 */
@Mixin(RenderSystem.class)
public abstract class CanvasProjectionMixin {
    @ModifyVariable(method = "setProjectionMatrix", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static Matrix4f consolepad$canvasProjection(Matrix4f m, Matrix4f same, VertexSorting sorting) {
        return Canvas.fixGuiProjection(m, sorting);
    }
}
