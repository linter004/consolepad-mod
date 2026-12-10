package dev.consolepad.split;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Lienzo de las ventanas extra: con "extraWindows" y alguna ventana extra abierta, la imagen principal de Minecraft es mas grande que la
 * ventana. P1 ocupa arriba a la izquierda exactamente el tamano de la ventana principal y cada jugador extra tiene a la derecha un hueco del
 * tamano de su ventana. Todo se dibuja como siempre (mundo, HUD y menus por regiones); al final la ventana principal muestra solo el trozo
 * de P1 ({@link #blitP1}) y cada ventana extra copia el suyo 1:1 ({@link ExtraWindows}).
 * Lo que vanilla calcula con el tamano de la ventana y debe usar el del lienzo: el tamano de la imagen principal y de los efectos
 * (desenfoque, contorno), la proyeccion del HUD y los menus, y el recorte de GuiGraphics (vuelta de la coordenada y).
 */
public final class Canvas {
    private static boolean applied;
    private static int width, height;
    /** Regiones en pixeles {x, yArriba, ancho, alto} por slot (0 = P1), las del ultimo calculo. */
    private static final int[][] rects = new int[4][];
    /** Pide medir en la proxima copia a la ventana principal: rejilla 4x4 de la region de P1 en el lienzo y de lo que muestra la ventana. */
    public static volatile boolean measure;
    public static volatile double[] measuredP1Region, measuredP1Window;

    private Canvas() {}

    /** true si la imagen principal es un lienzo (hay ventanas extra abiertas). */
    public static boolean active() {
        return applied;
    }

    public static int width() {
        return width;
    }

    public static int height() {
        return height;
    }

    /** Alto que vanilla debe usar donde da la vuelta a la coordenada y (recorte de GuiGraphics): el del lienzo si esta activo. */
    public static int flipHeight(int windowHeight) {
        return applied ? height : windowHeight;
    }

    /** Ancho y alto en pixeles que debe usar la proyeccion del HUD y los menus. */
    public static int guiProjectionWidth(int windowWidth) {
        return applied ? width : windowWidth;
    }

    public static int guiProjectionHeight(int windowHeight) {
        return applied ? height : windowHeight;
    }

    /** Proyecciones del HUD con el tamano de la ventana cambiadas por la del lienzo (para las pruebas). */
    public static volatile int projectionFixes;

    /**
     * Si hay lienzo y la matriz es la ortografica del HUD calculada con el tamano de la ventana (2/(ancho/escala), -2/(alto/escala)),
     * devuelve la del lienzo; si no, la misma.
     */
    public static org.joml.Matrix4f fixGuiProjection(org.joml.Matrix4f m, com.mojang.blaze3d.vertex.VertexSorting sorting) {
        if (!applied || sorting != com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z) return m;
        var win = Minecraft.getInstance().getWindow();
        double g = win.getGuiScale();
        float wantX = (float) (2.0 / (win.getWidth() / g)), wantY = (float) (-2.0 / (win.getHeight() / g));
        if (Math.abs(m.m00() - wantX) > 1e-6f || Math.abs(m.m11() - wantY) > 1e-6f) return m;
        projectionFixes++;
        org.joml.Matrix4f out = new org.joml.Matrix4f(m);
        out.m00((float) (2.0 / (width / g)));
        out.m11((float) (-2.0 / (height / g)));
        return out;
    }

    /** Region {x, yArriba, ancho, alto} en pixeles del lienzo del jugador del slot, o null. */
    public static int[] rect(int slot) {
        return rects[slot];
    }

    /** Al empezar cada fotograma: decide si hay lienzo, calcula las regiones y deja la imagen principal (y los efectos) del tamano justo. */
    public static void frameStart(Minecraft mc) {
        int extras = SplitRender.activeContexts().size();
        boolean want = SplitSettings.extraWindows() && mc.level != null && extras > 0 && ExtraWindows.count() == extras && SplitView.enabled;
        var win = mc.getWindow();
        int ww = win.getWidth(), wh = win.getHeight();
        if (want) {
            int x = ww, h = wh;
            rects[0] = new int[] {0, 0, ww, wh};
            for (int slot = 1; slot < 4; slot++) {
                rects[slot] = null;
                if (ExtraWindows.handle(slot) == 0L || SecondaryPlayers.context(slot) == null) continue;
                int[] s = ExtraWindows.framebufferSize(slot);
                int w = Math.max(64, s[0] > 0 ? s[0] : 854), hh = Math.max(64, s[1] > 0 ? s[1] : 480);
                rects[slot] = new int[] {x, 0, w, hh};
                x += w;
                h = Math.max(h, hh);
            }
            width = x;
            height = h;
            applied = true;
            RenderTarget main = mc.getMainRenderTarget();
            if (main.width != width || main.height != height) {
                main.resize(width, height, Minecraft.ON_OSX);
                mc.gameRenderer.resize(width, height);
                ConsolePad.LOGGER.info("[ventanas] lienzo {}x{} (ventana principal {}x{})", width, height, ww, wh);
            }
        } else if (applied) {
            applied = false;
            for (int i = 0; i < 4; i++) rects[i] = null;
            mc.resizeDisplay(); // vuelve todo al tamano de la ventana
            ConsolePad.LOGGER.info("[ventanas] sin lienzo: imagen principal {}x{}", ww, wh);
        }
    }

    /** Despues de que vanilla cambie el tamano de todo al de la ventana: si hay lienzo, se vuelve a poner. */
    public static void afterResizeDisplay(Minecraft mc) {
        if (!applied) return;
        RenderTarget main = mc.getMainRenderTarget();
        main.resize(width, height, Minecraft.ON_OSX);
        mc.gameRenderer.resize(width, height);
    }

    /** Copia a la ventana principal solo el trozo de P1 (sustituye a blitToScreen de la imagen principal). */
    public static void blitP1(RenderTarget main, int windowW, int windowH) {
        int srcY = height - windowH; // P1 esta arriba: en GL (origen abajo) empieza en alto - alto de ventana
        if (measure) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            measuredP1Region = ExtraWindows.grid(0, srcY, windowW, windowH);
        }
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
        com.mojang.blaze3d.systems.RenderSystem.disableScissor(); // por la cache de estado de GlStateManager
        GL30.glBlitFramebuffer(0, srcY, windowW, srcY + windowH, 0, 0, windowW, windowH, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        if (measure) {
            measure = false;
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
            GL11.glReadBuffer(GL11.GL_BACK);
            measuredP1Window = ExtraWindows.grid(0, 0, windowW, windowH);
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }
}
