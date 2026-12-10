package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.PointerBuffer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * "Una ventana para todos los monitores" (opcion "spanMonitors" de split.json): la ventana del juego pasa a no tener bordes y a cubrir el
 * rectangulo que forman todos los monitores, y el reparto de la pantalla dividida sigue a los monitores: cada jugador ocupa un monitor
 * entero (en orden de lectura: de arriba abajo y de izquierda a derecha) y, si hay mas jugadores que monitores, los ultimos monitores
 * se reparten como siempre (lado a lado o apilado). Con un solo monitor es una ventana sin bordes a pantalla completa.
 * Al apagarla se devuelven los bordes, la posicion y el tamano de antes. Las llamadas a GLFW se hacen en el tick del cliente (hilo principal).
 */
public final class MultiMonitor {
    /** Monitores {x, y, ancho, alto} en pixeles de la ventana (origen arriba a la izquierda), ordenados; vacio si la opcion no esta aplicada. */
    private static volatile int[][] monitorsInWindow = new int[0][];
    private static boolean applied;
    private static int prevX, prevY, prevW, prevH;
    private static boolean prevDecorated = true;
    /** Para las pruebas: el rectangulo que se pidio (en coordenadas de pantalla) al aplicar. */
    public static volatile int[] lastUnion = new int[0];

    private MultiMonitor() {}

    /** true si la ventana esta repartida por monitores. */
    public static boolean active() {
        return applied && monitorsInWindow.length > 0;
    }

    /** Monitores {x, y, ancho, alto} en coordenadas de pantalla (escritorio virtual), en orden de lectura. */
    public static List<int[]> monitors() {
        List<int[]> out = new ArrayList<>();
        PointerBuffer ms = GLFW.glfwGetMonitors();
        if (ms == null) return out;
        for (int i = 0; i < ms.limit(); i++) {
            long m = ms.get(i);
            GLFWVidMode mode = GLFW.glfwGetVideoMode(m);
            if (mode == null) continue;
            int[] x = new int[1], y = new int[1];
            GLFW.glfwGetMonitorPos(m, x, y);
            out.add(new int[] {x[0], y[0], mode.width(), mode.height()});
        }
        out.sort(Comparator.<int[]>comparingInt(r -> r[1]).thenComparingInt(r -> r[0]));
        return out;
    }

    /** El rectangulo {x, y, ancho, alto} que cubre todos los monitores. */
    public static int[] union(List<int[]> mons) {
        if (mons.isEmpty()) return new int[0];
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        for (int[] r : mons) {
            x0 = Math.min(x0, r[0]);
            y0 = Math.min(y0, r[1]);
            x1 = Math.max(x1, r[0] + r[2]);
            y1 = Math.max(y1, r[1] + r[3]);
        }
        return new int[] {x0, y0, x1 - x0, y1 - y0};
    }

    /** Una vez por tick del cliente: aplica o quita la opcion cuando cambia, y sigue a los monitores si se conecta o quita uno. */
    public static void tick(Minecraft mc) {
        boolean want = SplitSettings.spanMonitors();
        long h = mc.getWindow().getWindow();
        if (want && !applied) {
            if (mc.getWindow().isFullscreen()) { // la pantalla completa de Minecraft es de un solo monitor
                mc.getWindow().toggleFullScreen();
                mc.options.fullscreen().set(false);
            }
            int[] x = new int[1], y = new int[1], w = new int[1], hh = new int[1];
            GLFW.glfwGetWindowPos(h, x, y);
            GLFW.glfwGetWindowSize(h, w, hh);
            prevX = x[0];
            prevY = y[0];
            prevW = w[0];
            prevH = hh[0];
            prevDecorated = GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE;
            applied = true;
            place(mc, h);
            ConsolePad.LOGGER.info("[multimonitor] ventana en todos los monitores: {} -> {}", java.util.Arrays.toString(new int[] {prevX, prevY, prevW, prevH}), java.util.Arrays.toString(lastUnion));
        } else if (applied && mc.getWindow().isFullscreen()) { // F11 con la opcion puesta: manda la pantalla completa, sin tocar la ventana
            applied = false;
            monitorsInWindow = new int[0][];
            SplitSettings.setSpanMonitors(false);
        } else if (!want && applied) {
            applied = false;
            monitorsInWindow = new int[0][];
            GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, prevDecorated ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
            GLFW.glfwSetWindowSize(h, prevW, prevH);
            GLFW.glfwSetWindowPos(h, prevX, prevY);
            ConsolePad.LOGGER.info("[multimonitor] ventana devuelta a {}", java.util.Arrays.toString(new int[] {prevX, prevY, prevW, prevH}));
        } else if (applied) {
            int[] u = union(monitors());
            if (!java.util.Arrays.equals(u, lastUnion)) place(mc, h); // se ha conectado o quitado un monitor
            else refreshRelative(mc, h);
        }
    }

    private static void place(Minecraft mc, long h) {
        List<int[]> mons = monitors();
        int[] u = union(mons);
        lastUnion = u;
        if (u.length == 0) return;
        GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowPos(h, u[0], u[1]);
        GLFW.glfwSetWindowSize(h, u[2], u[3]);
        refreshRelative(mc, h);
    }

    /** Pasa los monitores a pixeles de la ventana (por si la ventana no esta exactamente donde se pidio, o el framebuffer escala). */
    private static void refreshRelative(Minecraft mc, long h) {
        int[] x = new int[1], y = new int[1], w = new int[1], hh = new int[1];
        GLFW.glfwGetWindowPos(h, x, y);
        GLFW.glfwGetWindowSize(h, w, hh);
        int fw = mc.getWindow().getWidth(), fh = mc.getWindow().getHeight();
        double sx = w[0] > 0 ? (double) fw / w[0] : 1, sy = hh[0] > 0 ? (double) fh / hh[0] : 1;
        List<int[]> rel = new ArrayList<>();
        for (int[] m : monitors()) {
            int x0 = (int) Math.round((m[0] - x[0]) * sx), y0 = (int) Math.round((m[1] - y[0]) * sy);
            int x1 = (int) Math.round((m[0] + m[2] - x[0]) * sx), y1 = (int) Math.round((m[1] + m[3] - y[0]) * sy);
            x0 = Math.max(0, x0);
            y0 = Math.max(0, y0);
            x1 = Math.min(fw, x1);
            y1 = Math.min(fh, y1);
            if (x1 - x0 > 16 && y1 - y0 > 16) rel.add(new int[] {x0, y0, x1 - x0, y1 - y0});
        }
        monitorsInWindow = rel.toArray(new int[0][]);
    }

    /** Monitores en pixeles de la ventana (para las pruebas). */
    public static int[][] monitorsInWindow() {
        return monitorsInWindow;
    }

    /** Regiones en pixeles de la ventana {x, yArriba, ancho, alto} de n jugadores con la opcion aplicada. */
    public static int[][] pixelRects(int n) {
        return layout(n, monitorsInWindow, SplitSettings.orientation());
    }

    /**
     * Reparto de n jugadores en los monitores dados (en orden): uno por monitor; si hay mas jugadores que monitores, a los ultimos monitores
     * les toca uno mas y se dividen como una ventana normal. Si sobran monitores, los ultimos quedan sin jugador.
     */
    public static int[][] layout(int n, int[][] mons, SplitSettings.Orientation o) {
        int m = Math.min(mons.length, n);
        int[][] out = new int[n][];
        int base = n / m, extra = n % m, k = 0;
        for (int i = 0; i < m; i++) {
            int c = base + (i >= m - extra ? 1 : 0);
            int[] mon = mons[i];
            int[][] sub = SplitLayout.rects(c, mon[2], mon[3], o, false);
            for (int[] s : sub) out[k++] = new int[] {mon[0] + s[0], mon[1] + s[1], s[2], s[3]};
        }
        return out;
    }

    /** Pasa regiones en pixeles a unidades de GUI (bordes redondeados hacia abajo, para que sigan encajando sin huecos). */
    public static int[][] toGui(int[][] pix, double scale) {
        int[][] out = new int[pix.length][];
        for (int i = 0; i < pix.length; i++) {
            int[] p = pix[i];
            int x0 = (int) Math.floor(p[0] / scale), y0 = (int) Math.floor(p[1] / scale);
            int x1 = (int) Math.floor((p[0] + p[2]) / scale), y1 = (int) Math.floor((p[1] + p[3]) / scale);
            out[i] = new int[] {x0, y0, x1 - x0, y1 - y0};
        }
        return out;
    }

    /** Autocomprobacion del reparto, sin ventana: null si bien. */
    public static String selfTest() {
        var side = SplitSettings.Orientation.SIDE_BY_SIDE;
        int[][] two = {{0, 0, 1920, 1080}, {1920, 0, 1920, 1080}};
        int[][] r = layout(2, two, side);
        if (!java.util.Arrays.equals(r[0], two[0]) || !java.util.Arrays.equals(r[1], two[1])) return "2 jugadores en 2 monitores: " + java.util.Arrays.deepToString(r);
        r = layout(1, two, side);
        if (r.length != 1 || !java.util.Arrays.equals(r[0], two[0])) return "1 jugador en 2 monitores: " + java.util.Arrays.deepToString(r);
        r = layout(3, two, side);
        if (!java.util.Arrays.equals(r[0], two[0]) || !java.util.Arrays.equals(r[1], new int[] {1920, 0, 960, 1080}) || !java.util.Arrays.equals(r[2], new int[] {2880, 0, 960, 1080}))
            return "3 jugadores en 2 monitores: " + java.util.Arrays.deepToString(r);
        r = layout(4, two, side);
        if (!java.util.Arrays.equals(r[0], new int[] {0, 0, 960, 1080}) || !java.util.Arrays.equals(r[3], new int[] {2880, 0, 960, 1080})) return "4 jugadores en 2 monitores: " + java.util.Arrays.deepToString(r);
        int[][] grid = {{0, 0, 1920, 1080}, {1920, 0, 1920, 1080}, {0, 1080, 1920, 1080}, {1920, 1080, 1920, 1080}};
        r = layout(4, grid, side);
        for (int i = 0; i < 4; i++) if (!java.util.Arrays.equals(r[i], grid[i])) return "4 jugadores en 2x2 monitores: " + java.util.Arrays.deepToString(r);
        int[][] mixed = {{0, 0, 2560, 1440}, {2560, 360, 1920, 1080}};
        r = layout(2, mixed, side);
        if (!java.util.Arrays.equals(r[1], mixed[1])) return "monitores distintos: " + java.util.Arrays.deepToString(r);
        int[][] one = {{0, 0, 1920, 1080}};
        r = layout(4, one, side);
        if (!java.util.Arrays.equals(r[3], new int[] {960, 540, 960, 540})) return "4 jugadores en 1 monitor: " + java.util.Arrays.deepToString(r);
        int[][] g = toGui(new int[][] {{0, 0, 1920, 1080}, {1920, 0, 1920, 1080}}, 3);
        if (g[0][2] != 640 || g[1][0] != 640 || g[1][2] != 640) return "a unidades de GUI: " + java.util.Arrays.deepToString(g);
        var mons = java.util.List.of(new int[] {1920, 0, 1920, 1080}, new int[] {0, 0, 1920, 1080});
        if (!java.util.Arrays.equals(union(mons), new int[] {0, 0, 3840, 1080})) return "rectangulo de todos: " + java.util.Arrays.toString(union(mons));
        return null;
    }
}
