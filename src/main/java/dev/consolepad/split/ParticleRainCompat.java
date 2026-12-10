package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.mixin.ParticleEngineAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Compatibilidad con el mod Particle Rain: cancela el tickRain de vanilla (LevelRenderer) y crea su lluvia con ParticleSpawner.onTick, que solo mira la camara
 * y el nivel de Minecraft (P1). Sin esto, los jugadores extra se quedaban sin lluvia. Se llama a su ParticleSpawner.tick(nivel, posicion) por reflexion (no hay
 * dependencia de compilacion), dentro del contexto del extra, de modo que las particulas nacen en su nivel y alrededor de su camara.
 * Los contadores internos de Particle Rain son estaticos y se comparten entre jugadores: la densidad reparte el mismo presupuesto entre todos.
 */
final class ParticleRainCompat {
    private static boolean tried;
    private static MethodHandle tick;

    private ParticleRainCompat() {}

    /** True si Particle Rain esta instalado (y se pudo enlazar su metodo). */
    static boolean present() {
        if (!tried) {
            tried = true;
            try {
                Class<?> c = Class.forName("pigcart.particlerain.ParticleSpawner");
                tick = MethodHandles.publicLookup().findStatic(c, "tick", MethodType.methodType(void.class, ClientLevel.class, Vec3.class));
                ConsolePad.LOGGER.info("[compat] Particle Rain: su lluvia tambien se crea alrededor de los jugadores extra");
            } catch (ReflectiveOperationException | LinkageError e) {
                tick = null;
            }
        }
        return tick != null;
    }

    /** Un tick de la lluvia de Particle Rain para el jugador en curso (el contexto del extra ya esta puesto). */
    static void tick(Minecraft mc, Camera camera, int slot) {
        if (!present() || mc.level == null || !camera.isInitialized()) return;
        int before = particleCount(mc);
        try {
            tick.invoke(mc.level, camera.getPosition());
        } catch (Throwable t) {
            ConsolePad.LOGGER.warn("[compat] Particle Rain fallo para el jugador {}; se desactiva su lluvia en los extras", slot + 1, t);
            tick = null;
            return;
        }
        int added = particleCount(mc) - before;
        if (added > 0 && slot >= 0 && slot < SplitDiag.rainSpawned.length) SplitDiag.rainSpawned[slot] += added;
    }

    private static int particleCount(Minecraft mc) {
        var acc = (ParticleEngineAccessor) mc.particleEngine;
        int n = acc.consolepad$getParticlesToAdd().size();
        for (var q : acc.consolepad$getParticles().values()) n += q.size();
        return n;
    }
}
