package dev.consolepad.split;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.consolepad.mixin.MinecraftInvoker;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL30;

/**
 * Imagen propia por jugador ("ownTargets" en split.json): durante la pasada de mundo de un jugador, la imagen principal de Minecraft
 * ({@code Minecraft.mainRenderTarget}) se cambia por una del tamano de su region; asi todo lo que vanilla dibuja "en la ventana" (cielo,
 * mundo, mano, el borrado inicial) va a su imagen, con el viewport en (0, 0). Al terminar se devuelve la principal y se copia su color
 * a la region del jugador. Es el primer paso para dar a cada jugador su propia ventana y para los shaders en pantalla dividida.
 * Con shaders de Iris no se usa (Iris tiene sus propias imagenes, que siguen siendo del tamano de la ventana).
 */
public final class PlayerTargets {
    private static final RenderTarget[] TARGETS = new RenderTarget[4];
    /** Copias a la ventana hechas por jugador (para las pruebas). */
    public static final int[] blits = new int[4];
    /** Tamano {ancho, alto} de la imagen de cada jugador en la ultima pasada (para las pruebas). */
    public static final int[][] lastSize = new int[4][2];

    private PlayerTargets() {}

    /** true si esta pasada debe ir a la imagen propia del jugador. */
    public static boolean use() {
        return SplitSettings.ownTargets() && !IrisCompat.shadersActive();
    }

    /** La imagen del jugador, creada o redimensionada a w x h. */
    private static RenderTarget target(int slot, int w, int h) {
        RenderTarget t = TARGETS[slot];
        if (t == null) {
            t = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            t.setClearColor(0f, 0f, 0f, 0f);
            TARGETS[slot] = t;
        } else if (t.width != w || t.height != h) {
            t.resize(w, h, Minecraft.ON_OSX);
        }
        return t;
    }

    /** Pone la imagen del jugador como la principal y la deja enlazada; devuelve la principal de verdad para {@link #end}. */
    public static RenderTarget begin(Minecraft mc, int slot, int w, int h) {
        RenderTarget main = mc.getMainRenderTarget();
        RenderTarget own = target(slot, w, h);
        ((MinecraftInvoker) mc).consolepad$setMainRenderTarget(own);
        own.bindWrite(true);
        lastSize[slot][0] = w;
        lastSize[slot][1] = h;
        return main;
    }

    /** Devuelve la principal y copia el color de la imagen del jugador a su region (x, y desde abajo a la izquierda, en pixeles). */
    public static void end(Minecraft mc, RenderTarget main, int slot, int x, int y, int w, int h) {
        RenderTarget own = TARGETS[slot];
        ((MinecraftInvoker) mc).consolepad$setMainRenderTarget(main);
        if (own == null) return;
        RenderSystem.disableScissor();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, own.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, x, y, x + w, y + h, GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        main.bindWrite(false);
        blits[slot]++;
    }

    /** Libera las imagenes (al salir del mundo o apagar la opcion). */
    public static void release() {
        for (int i = 0; i < TARGETS.length; i++) {
            if (TARGETS[i] != null) {
                TARGETS[i].destroyBuffers();
                TARGETS[i] = null;
            }
        }
    }
}
