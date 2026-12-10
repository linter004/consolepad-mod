package dev.consolepad.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Nivel de un LevelRenderer: null hasta que recibe el mundo (con Sodium, hasta entonces no tiene renderSectionManager). */
@Mixin(LevelRenderer.class)
public interface LevelRendererLevelAccessor {
    @Accessor("level")
    ClientLevel consolepad$getLevel();
}
