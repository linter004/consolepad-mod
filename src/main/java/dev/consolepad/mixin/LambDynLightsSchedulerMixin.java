package dev.consolepad.mixin;

import dev.consolepad.split.PlayerContext;
import dev.consolepad.split.SecondaryPlayers;
import dev.consolepad.split.SplitDiag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * LambDynamicLights (luz de la antorcha en la mano): tiene una sola lista de luces para todos los mundos, pero cuando una luz se mueve marca las
 * secciones a reconstruir solo en {@code Minecraft.levelRenderer}, que es el de P1. Los mundos de P2-P4 se dibujan con su propio LevelRenderer y no se
 * reconstruian nunca: la antorcha de un jugador extra (y la de P1) no alumbraba en su vista. Aqui cada seccion marcada se marca tambien en el de cada
 * jugador extra (con Sodium, setSectionDirty va a la copia de Sodium de ese LevelRenderer). Opcional (@Pseudo, require = 0).
 */
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.engine.scheduler.ChunkRebuildScheduler", remap = false)
public abstract class LambDynLightsSchedulerMixin {
    @Inject(method = "scheduleChunkRebuild(III)V", at = @At("TAIL"), require = 0)
    private void consolepad$alsoExtras(int x, int y, int z, CallbackInfo ci) {
        LevelRenderer main = Minecraft.getInstance().levelRenderer;
        for (PlayerContext c : SecondaryPlayers.contexts()) {
            if (c.released || c.renderer == null || c.renderer == main) continue;
            // El contexto existe antes de que su LevelRenderer reciba el mundo (Sodium crea entonces renderSectionManager): solo los listos.
            if (((LevelRendererLevelAccessor) c.renderer).consolepad$getLevel() == null) { SplitDiag.dynLightExtraSkipped++; continue; }
            try {
                c.renderer.setSectionDirty(x, y, z);
                SplitDiag.dynLightExtraDirty++;
            } catch (RuntimeException e) {
                SplitDiag.dynLightExtraSkipped++;
            }
        }
    }
}
