package dev.consolepad.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.consolepad.split.ContextSwitcher;
import dev.consolepad.split.PlayerContext;
import dev.consolepad.split.SplitDiag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

/**
 * Sodium busca "su" renderizador del mundo con {@code SodiumWorldRenderer.instanceNullable()}, que lee {@code Minecraft.levelRenderer} (el de P1).
 * Lo usa, entre otras cosas, para ocultar las entidades que no estan en una seccion visible ({@code EntityRendererMixin} -> {@code isEntityVisible}):
 * en la pasada de P2-P4 las entidades se ocultaban o no segun lo que veia P1 y se veian a saltos. Dentro del contexto de un jugador extra (hilo de
 * dibujo) devuelve el de su LevelRenderer. Sodium es opcional (@Pseudo, require = 0); su interfaz se llama por reflexion.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer", remap = false)
public abstract class SodiumInstanceMixin {
    private static Method consolepad$getter;
    private static boolean consolepad$failed;

    @Inject(method = "instanceNullable()Lnet/caffeinemc/mods/sodium/client/render/SodiumWorldRenderer;", at = @At("HEAD"), cancellable = true, require = 0)
    private static void consolepad$perPlayer(CallbackInfoReturnable<Object> cir) {
        if (consolepad$failed || !RenderSystem.isOnRenderThread()) return;
        PlayerContext ctx = ContextSwitcher.current();
        if (ctx == null || ctx.renderer == null || ctx.released) return;
        // Sin mundo todavia, el SodiumWorldRenderer del extra no tiene renderSectionManager: mejor el de P1 que un NPE.
        if (((LevelRendererLevelAccessor) ctx.renderer).consolepad$getLevel() == null) return;
        try {
            if (consolepad$getter == null) {
                consolepad$getter = Class.forName("net.caffeinemc.mods.sodium.client.world.LevelRendererExtension").getMethod("sodium$getWorldRenderer");
            }
            Object r = consolepad$getter.invoke(ctx.renderer);
            if (r != null) {
                cir.setReturnValue(r);
                SplitDiag.sodiumInstanceRedirects++;
            }
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            consolepad$failed = true;
        }
    }
}
