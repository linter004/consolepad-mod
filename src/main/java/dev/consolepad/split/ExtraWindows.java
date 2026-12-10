package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Ventanas extra ("extraWindows" en split.json): cada jugador extra tiene una ventana propia del sistema que muestra su parte de la imagen
 * (mundo, HUD y menus) a tamano completo, con el mismo aspecto (bandas negras si la ventana tiene otra forma). La ventana comparte el contexto
 * OpenGL con la principal: al final de cada fotograma (RenderFrameEvent.Post, con la imagen principal ya completa) se pasa a su contexto, se
 * copia la region del jugador desde la textura de la imagen principal y se muestra sin esperar al monitor. La ventana principal no cambia
 * (paso siguiente: que muestre solo a P1). Pulsar en una ventana extra no cuenta como perder el foco del juego.
 */
public final class ExtraWindows {
    private static final class Win {
        long handle;
        GLCapabilities caps;
        int fbo, fboTexture = -1;
        int slot;
    }

    private static final Win[] WINS = new Win[4];
    private static GLCapabilities mainCaps;
    /** Fotogramas copiados por jugador (para las pruebas). */
    public static final int[] copies = new int[4];
    /** Pide medir en el proximo fotograma: rejilla 4x4 de brillo de la region en la imagen principal y en la ventana del jugador. */
    public static volatile boolean measure;
    public static final double[][] measuredRegion = new double[4][], measuredWindow = new double[4][];
    /** Tamano {ancho, alto} de la imagen de cada ventana en la ultima copia. */
    public static final int[][] windowSize = new int[4][2];

    /** Si la ventana de cada jugador se abrio ocupando un monitor libre (si no, 16:9 en el monitor de la principal). */
    public static final boolean[] ownMonitor = new boolean[4];

    private ExtraWindows() {}

    /** Areas de trabajo {x, y, ancho, alto} de los monitores (sin la barra de tareas), en orden de lectura. */
    public static java.util.List<int[]> workAreas() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        org.lwjgl.PointerBuffer ms = GLFW.glfwGetMonitors();
        if (ms == null) return out;
        for (int i = 0; i < ms.limit(); i++) {
            int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
            GLFW.glfwGetMonitorWorkarea(ms.get(i), x, y, w, h);
            if (w[0] > 0 && h[0] > 0) out.add(new int[] {x[0], y[0], w[0], h[0]});
        }
        out.sort(java.util.Comparator.<int[]>comparingInt(r -> r[1]).thenComparingInt(r -> r[0]));
        return out;
    }

    /** Alto aproximado de la barra de titulo de una ventana con bordes. */
    private static final int TITLE = 40;

    /**
     * Donde y como abrir la ventana del jugador del slot: {x, y, ancho, alto, 1 si ocupa un monitor libre / 0 si va en 16:9}.
     * Los monitores donde no esta la principal se reparten en orden (P2 el primero libre, P3 el segundo...): esa ventana se maximiza alli.
     * Si no queda monitor libre, la ventana es 16:9, de 2/3 del ancho del monitor de la principal (1280x720 en uno de 1920x1080) sin pasar
     * de su alto, centrada y un poco desplazada por jugador para que no se tapen del todo.
     */
    public static int[] placement(java.util.List<int[]> areas, int[] mainRect, int slot) {
        if (areas.isEmpty()) return new int[] {mainRect[0] + 40 * slot, mainRect[1] + 40 * slot, 1280, 720, 0};
        int cx = mainRect[0] + mainRect[2] / 2, cy = mainRect[1] + mainRect[3] / 2;
        int[] home = areas.get(0);
        java.util.List<int[]> free = new java.util.ArrayList<>();
        for (int[] a : areas) {
            if (cx >= a[0] && cx < a[0] + a[2] && cy >= a[1] && cy < a[1] + a[3]) home = a;
        }
        for (int[] a : areas) if (a != home) free.add(a);
        if (slot - 1 < free.size()) {
            int[] a = free.get(slot - 1);
            int w = a[2] - 16, h = a[3] - TITLE - 8;
            return new int[] {a[0] + 8, a[1] + TITLE, w, h, 1};
        }
        int w = home[2] * 2 / 3;
        int h = w * 9 / 16;
        int maxH = home[3] - TITLE - 3 * 40;
        if (h > maxH) {
            h = maxH;
            w = h * 16 / 9;
        }
        w = Math.max(320, w / 16 * 16);
        h = w * 9 / 16;
        int step = 40 * (slot - 1);
        int x = home[0] + (home[2] - w) / 2 + step, y = home[1] + TITLE + Math.max(0, (home[3] - TITLE - h) / 2 - 40) + step;
        return new int[] {x, y, w, h, 0};
    }

    /** Comprueba {@link #placement} con monitores de ejemplo (sirve aunque el equipo de pruebas tenga uno solo). Devuelve el texto y si va bien. */
    public static String placementSelfTest(boolean[] ok) {
        java.util.List<int[]> one = java.util.List.of(new int[] {0, 0, 1920, 1040});
        java.util.List<int[]> two = java.util.List.of(new int[] {0, 0, 1920, 1040}, new int[] {1920, 0, 2560, 1400});
        java.util.List<int[]> small = java.util.List.of(new int[] {0, 0, 1366, 728});
        int[] a = placement(one, new int[] {100, 100, 1600, 900}, 1);
        int[] b = placement(one, new int[] {100, 100, 1600, 900}, 2);
        int[] c = placement(two, new int[] {100, 100, 1600, 900}, 1);
        int[] d = placement(two, new int[] {100, 100, 1600, 900}, 2);
        int[] e = placement(two, new int[] {2000, 100, 1600, 900}, 1); // la principal en el segundo monitor: P2 al primero
        int[] f = placement(small, new int[] {0, 0, 1280, 700}, 1);
        boolean r = a[4] == 0 && a[2] == 1280 && a[3] == 720 && a[0] >= 0 && a[0] + a[2] <= 1920 && a[1] + a[3] <= 1040
                && b[0] != a[0] && b[1] != a[1] && b[2] == 1280
                && c[4] == 1 && c[0] >= 1920 && c[2] > 2400 && d[4] == 0 && d[0] + d[2] <= 1920
                && e[4] == 1 && e[0] < 1920
                && f[4] == 0 && f[3] <= 728 - TITLE && Math.abs(f[2] * 9 - f[3] * 16) < 16 && f[1] + f[3] <= 728;
        ok[0] = r;
        return java.util.Arrays.toString(a) + " " + java.util.Arrays.toString(b) + " " + java.util.Arrays.toString(c) + " " + java.util.Arrays.toString(d) + " "
                + java.util.Arrays.toString(e) + " " + java.util.Arrays.toString(f);
    }

    public static int count() {
        int n = 0;
        for (Win w : WINS) if (w != null) n++;
        return n;
    }

    /** Tamano {ancho, alto} del framebuffer de la ventana del jugador ({0, 0} si no hay o esta minimizada). */
    public static int[] framebufferSize(int slot) {
        Win w = WINS[slot];
        int[] fw = new int[1], fh = new int[1];
        if (w != null) GLFW.glfwGetFramebufferSize(w.handle, fw, fh);
        return new int[] {fw[0], fh[0]};
    }

    public static long handle(int slot) {
        Win w = WINS[slot];
        return w == null ? 0L : w.handle;
    }

    /** true si alguna ventana extra tiene el foco del sistema. */
    public static boolean anyFocused() {
        for (Win w : WINS) if (w != null && GLFW.glfwGetWindowAttrib(w.handle, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE) return true;
        return false;
    }

    /** Una vez por tick del cliente: abre la ventana de cada extra que juega y cierra las que sobran. */
    public static void tick(Minecraft mc) {
        boolean on = SplitSettings.extraWindows() && mc.level != null;
        for (int slot = 1; slot < 4; slot++) {
            PlayerContext c = on ? SecondaryPlayers.context(slot) : null;
            boolean want = c != null && c.player != null;
            if (want && WINS[slot] == null) open(mc, slot, c);
            else if (!want && WINS[slot] != null) close(mc, slot);
            if (WINS[slot] != null && GLFW.glfwWindowShouldClose(WINS[slot].handle)) GLFW.glfwSetWindowShouldClose(WINS[slot].handle, false); // la ventana se quita desde el juego
        }
    }

    private static void open(Minecraft mc, int slot, PlayerContext c) {
        long main = mc.getWindow().getWindow();
        mainCaps = GL.getCapabilities();
        int[] mx = new int[1], my = new int[1], mw = new int[1], mh = new int[1];
        GLFW.glfwGetWindowPos(main, mx, my);
        GLFW.glfwGetWindowSize(main, mw, mh);
        int[] place = placement(workAreas(), new int[] {mx[0], my[0], mw[0], mh[0]}, slot);
        int w = place[2], h = place[3];
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_NATIVE_CONTEXT_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE); // no quita el foco a la ventana principal al abrirse
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        long handle = GLFW.glfwCreateWindow(w, h, "Minecraft - " + I18n.fmt("Jugador {0}", slot + 1), MemoryUtil.NULL, main);
        GLFW.glfwDefaultWindowHints();
        if (handle == MemoryUtil.NULL) {
            ConsolePad.LOGGER.warn("[ventanas] no se pudo abrir la ventana de P{}", slot + 1);
            SplitSettings.setExtraWindows(false);
            return;
        }
        GLFW.glfwSetWindowPos(handle, place[0], place[1]);
        if (place[4] == 1) GLFW.glfwMaximizeWindow(handle); // monitor libre: la ventana lo ocupa (con la barra de tareas a la vista)
        else GLFW.glfwSetWindowAspectRatio(handle, 16, 9); // monitor compartido con la principal: siempre 16:9 al cambiarla de tamano
        ownMonitor[slot] = place[4] == 1;
        Win win = new Win();
        win.handle = handle;
        win.slot = slot;
        GLFW.glfwMakeContextCurrent(handle);
        win.caps = GL.createCapabilities();
        GLFW.glfwSwapInterval(0); // no espera al monitor: la principal ya lo hace
        win.fbo = GL30.glGenFramebuffers();
        GLFW.glfwMakeContextCurrent(main);
        GL.setCapabilities(mainCaps);
        GLFW.glfwSetWindowFocusCallback(handle, (wh, focused) -> {
            if (focused) Minecraft.getInstance().setWindowActive(true); // la principal acaba de perder el foco: sigue contando como activa
        });
        WINS[slot] = win;
        ConsolePad.LOGGER.info("[ventanas] ventana de P{} abierta ({}x{})", slot + 1, w, h);
    }

    private static void close(Minecraft mc, int slot) {
        Win win = WINS[slot];
        WINS[slot] = null;
        long main = mc.getWindow().getWindow();
        GLCapabilities caps = GL.getCapabilities();
        GLFW.glfwMakeContextCurrent(win.handle);
        GL.setCapabilities(win.caps);
        GL30.glDeleteFramebuffers(win.fbo);
        GLFW.glfwMakeContextCurrent(main);
        GL.setCapabilities(caps);
        GLFW.glfwDestroyWindow(win.handle);
        ConsolePad.LOGGER.info("[ventanas] ventana de P{} cerrada", slot + 1);
    }

    public static void closeAll() {
        Minecraft mc = Minecraft.getInstance();
        for (int slot = 1; slot < 4; slot++) if (WINS[slot] != null) close(mc, slot);
    }

    /** Al final de cada fotograma: copia la region de cada jugador a su ventana. */
    public static void frame(Minecraft mc) {
        if (count() == 0) return;
        var target = mc.getMainRenderTarget();
        int tex = target.getColorTextureId();
        long main = mc.getWindow().getWindow();
        boolean doMeasure = measure;
        measure = false;
        if (doMeasure) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
            for (int slot = 1; slot < 4; slot++) {
                PlayerContext c = SecondaryPlayers.context(slot);
                if (WINS[slot] != null && c != null && c.pw > 0) measuredRegion[slot] = grid(c.px, c.py, c.pw, c.ph);
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        }
        GL11.glFlush(); // la imagen principal debe estar terminada antes de leerla desde otro contexto
        GLCapabilities caps = GL.getCapabilities();
        try {
            for (int slot = 1; slot < 4; slot++) {
                Win win = WINS[slot];
                PlayerContext c = SecondaryPlayers.context(slot);
                if (win == null || c == null || c.pw <= 0 || c.ph <= 0) continue;
                GLFW.glfwMakeContextCurrent(win.handle);
                GL.setCapabilities(win.caps);
                int[] fw = new int[1], fh = new int[1];
                GLFW.glfwGetFramebufferSize(win.handle, fw, fh);
                if (fw[0] <= 0 || fh[0] <= 0) continue; // minimizada
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, win.fbo);
                // Se enlaza en cada fotograma: al cambiar de tamano la imagen principal se recrea y OpenGL suele reutilizar el mismo numero
                // de textura, y este FBO (de otro contexto) seguia leyendo la textura vieja (medido: ventana de P2 congelada, sin su inventario).
                GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
                win.fboTexture = tex;
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                GL11.glViewport(0, 0, fw[0], fh[0]);
                GL11.glClearColor(0f, 0f, 0f, 1f);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                // Mismo aspecto que la region: se ajusta dentro de la ventana, centrado.
                double s = Math.min(fw[0] / (double) c.pw, fh[0] / (double) c.ph);
                int dw = (int) Math.round(c.pw * s), dh = (int) Math.round(c.ph * s);
                int dx = (fw[0] - dw) / 2, dy = (fh[0] - dh) / 2;
                GL30.glBlitFramebuffer(c.px, c.py, c.px + c.pw, c.py + c.ph, dx, dy, dx + dw, dy + dh, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
                if (doMeasure) {
                    GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
                    GL11.glReadBuffer(GL11.GL_BACK);
                    measuredWindow[slot] = grid(dx, dy, dw, dh);
                }
                windowSize[slot][0] = fw[0];
                windowSize[slot][1] = fh[0];
                GLFW.glfwSwapBuffers(win.handle);
                copies[slot]++;
            }
        } finally {
            GLFW.glfwMakeContextCurrent(main);
            GL.setCapabilities(caps);
        }
    }

    /** Rejilla 4x4 de brillo medio del framebuffer de lectura actual (x, y desde abajo). */
    public static double[] grid(int x, int y, int w, int h) {
        ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);
        try {
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glReadPixels(x, y, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
            double[] out = new double[16];
            int[] n = new int[16];
            for (int yy = 0; yy < h; yy += 2) {
                for (int xx = 0; xx < w; xx += 2) {
                    int i = (yy * w + xx) * 4;
                    double l = 0.299 * (buf.get(i) & 255) + 0.587 * (buf.get(i + 1) & 255) + 0.114 * (buf.get(i + 2) & 255);
                    int cell = Math.min(3, yy * 4 / h) * 4 + Math.min(3, xx * 4 / w);
                    out[cell] += l;
                    n[cell]++;
                }
            }
            for (int k = 0; k < 16; k++) out[k] = n[k] == 0 ? 0 : out[k] / n[k];
            return out;
        } finally {
            MemoryUtil.memFree(buf);
        }
    }
}
