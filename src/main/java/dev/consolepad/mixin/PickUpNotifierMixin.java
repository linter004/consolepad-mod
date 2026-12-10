package dev.consolepad.mixin;

import dev.consolepad.split.ContextSwitcher;
import dev.consolepad.split.SplitDiag;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pick Up Notifier tiene una sola lista de avisos y solo la dibuja el HUD de P1: lo que recogian P2 a P4 (sus paquetes se tratan en su contexto,
 * donde {@code mc.player} es el suyo) salia en el HUD de P1. Dentro del contexto de un jugador extra no se anade nada. Opcional (@Pseudo, require = 0).
 */
@Pseudo
@Mixin(targets = "fuzs.pickupnotifier.client.handler.AddEntriesHandler", remap = false)
public abstract class PickUpNotifierMixin {
    @Inject(method = "onEntityPickup(Lnet/minecraft/client/Minecraft;III)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void consolepad$pickup(Minecraft mc, int item, int player, int amount, CallbackInfo ci) {
        skip(ci);
    }

    @Inject(method = "addPickUpEntry(Lnet/minecraft/client/Minecraft;II)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void consolepad$pickupEntry(Minecraft mc, int item, int amount, CallbackInfo ci) {
        skip(ci);
    }

    @Inject(method = "addItemEntry(Lnet/minecraft/client/Minecraft;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void consolepad$itemEntry(Minecraft mc, ItemStack stack, CallbackInfo ci) {
        skip(ci);
    }

    private static void skip(CallbackInfo ci) {
        if (ContextSwitcher.current() != null) {
            SplitDiag.pickupNoticesSkipped++;
            ci.cancel();
        }
    }
}
