package dev.consolepad.mixin;

import dev.consolepad.split.ContextSwitcher;
import dev.consolepad.split.SplitRender;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Con shaders, Iris dibuja la mano en primera persona con su propio HandRenderer (renderSolid/renderTranslucent) y lee directamente
 * GameRenderer.itemInHandRenderer, que es el de P1: P2-P4 veian en su mano el objeto (y la animacion de cambio) de P1. Aqui cada pasada usa la mano
 * del jugador que se dibuja, como hace GameRendererMixin con el camino de vanilla, y se respeta "ocultar mano". Iris es opcional (@Pseudo, require = 0).
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
public abstract class IrisHandRendererMixin {
    @Redirect(method = {"renderSolid", "renderTranslucent"}, require = 0,
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/renderer/GameRenderer;itemInHandRenderer:Lnet/minecraft/client/renderer/ItemInHandRenderer;", remap = true))
    private ItemInHandRenderer consolepad$ownHand(GameRenderer self) {
        dev.consolepad.split.SplitDiag.irisHandRedirects++;
        ItemInHandRenderer hand = ContextSwitcher.handOr(self.itemInHandRenderer);
        dev.consolepad.split.SplitDiag.irisHandItem[SplitRender.passSlot & 3] = ((ItemInHandRendererAccessor) hand).consolepad$getMainHandItem().getItem();
        return hand;
    }

    @Inject(method = {"renderSolid", "renderTranslucent"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void consolepad$hideHand(CallbackInfo ci) {
        int slot = SplitRender.passSlot;
        if (dev.consolepad.ConsolePad.PADS != null && !dev.consolepad.ConsolePad.PADS.slot(slot).settings.showHand) ci.cancel();
    }
}
