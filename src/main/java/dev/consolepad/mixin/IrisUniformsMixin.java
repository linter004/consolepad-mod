package dev.consolepad.mixin;

import dev.consolepad.split.IrisCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anade a los programas de Iris el uniform "consolepadPlayer" con los ajustes de shader del jugador de cada pasada (ver IrisCompat.registerUniforms).
 * Iris es opcional (@Pseudo, require = 0) y su UniformHolder no esta en el classpath: se recibe como Object con @Coerce y se usa por reflexion.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.IrisExclusiveUniforms", remap = false)
public abstract class IrisUniformsMixin {
    @Inject(method = "addIrisExclusiveUniforms", at = @At("TAIL"), require = 0)
    private static void consolepad$playerUniforms(@Coerce Object uniforms, CallbackInfo ci) {
        IrisCompat.registerUniforms(uniforms);
    }
}
