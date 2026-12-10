package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/**
 * Una ventana para todos los monitores (casilla 49, con P2 dentro): al encender la opcion la ventana pierde los bordes y cubre el rectangulo
 * de todos los monitores, y las regiones de P1 y P2 son las que da el reparto por monitores; al apagarla vuelven los bordes, el tamano y
 * la posicion de antes y el reparto normal. Restaura la opcion como estaba.
 */
public final class MonitorSpanTest {
    private static int t;
    private static boolean old;
    private static int[] before;
    private static boolean oldBorderless;

    private static void f11(Minecraft mc) {
        mc.getWindow().toggleFullScreen();
        mc.options.fullscreen().set(mc.getWindow().isFullscreen());
    }

    private MonitorSpanTest() {}

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }

    private static int[] windowRect(long h) {
        int[] x = new int[1], y = new int[1], w = new int[1], hh = new int[1];
        GLFW.glfwGetWindowPos(h, x, y);
        GLFW.glfwGetWindowSize(h, w, hh);
        return new int[] {x[0], y[0], w[0], hh[0]};
    }

    /** Region de P1 en pixeles con origen arriba a la izquierda. */
    private static int[] p1Top(Minecraft mc) {
        int[] p = SplitView.p1Px;
        return new int[] {p[0], mc.getWindow().getHeight() - (p[1] + p[3]), p[2], p[3]};
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        t++;
        long h = mc.getWindow().getWindow();
        if (t == 1) {
            mc.setScreen(null);
            old = SplitSettings.spanMonitors();
            if (old) SplitSettings.setSpanMonitors(false);
        }
        if (t == 10) {
            before = windowRect(h);
            SplitSettings.setSpanMonitors(true);
        }
        if (t == 40) {
            var mons = MultiMonitor.monitors();
            int[] u = MultiMonitor.union(mons);
            int[] now = windowRect(h);
            boolean decorated = GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE;
            ConsolePad.LOGGER.info("[autotest] monitores {} ; ventana {} ; framebuffer {}x{} ; regiones {}", Arrays.deepToString(mons.toArray()), Arrays.toString(now),
                    mc.getWindow().getWidth(), mc.getWindow().getHeight(), Arrays.deepToString(MultiMonitor.monitorsInWindow()));
            check("un monitor por jugador: la ventana pierde los bordes y cubre todos los monitores (" + mons.size() + " monitores, todos " + Arrays.toString(u) + ", ventana " + Arrays.toString(now) + ")",
                    MultiMonitor.active() && !decorated && Arrays.equals(u, now));
            int n = 1 + SecondaryPlayers.contexts().size();
            int[][] want = MultiMonitor.pixelRects(n);
            boolean p1 = Arrays.equals(p1Top(mc), want[0]);
            boolean p2 = true;
            for (var c : SecondaryPlayers.contexts()) {
                int i = 1 + SecondaryPlayers.contexts().indexOf(c);
                int[] got = {c.px, mc.getWindow().getHeight() - (c.py + c.ph), c.pw, c.ph};
                if (!Arrays.equals(got, want[i])) p2 = false;
            }
            int[] m0 = MultiMonitor.monitorsInWindow().length > 0 ? MultiMonitor.monitorsInWindow()[0] : new int[0];
            boolean p1Monitor = n > mons.size() || Arrays.equals(want[0], m0); // con un monitor por jugador, P1 tiene el primero entero
            check("un monitor por jugador: las regiones siguen a los monitores (" + n + " jugadores; P1 " + Arrays.toString(p1Top(mc)) + ", esperada " + Arrays.toString(want[0]) + ", primer monitor " + Arrays.toString(m0) + ")",
                    p1 && p2 && p1Monitor);
            SplitSettings.setSpanMonitors(false);
        }
        if (t == 70) {
            int[] now = windowRect(h);
            boolean decorated = GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE;
            int n = 1 + SecondaryPlayers.contexts().size();
            int[] normal = SplitLayout.rects(n, mc.getWindow().getWidth(), mc.getWindow().getHeight())[0];
            check("un monitor por jugador: al apagarla vuelven los bordes, la ventana de antes " + Arrays.toString(before) + " (ahora " + Arrays.toString(now) + ") y el reparto normal",
                    !MultiMonitor.active() && decorated && Arrays.equals(before, now) && Arrays.equals(p1Top(mc), normal));
            if (old) SplitSettings.setSpanMonitors(true);
            oldBorderless = SplitSettings.borderlessFullscreen();
            SplitSettings.setBorderlessFullscreen(true);
            f11(mc); // como F11
        }
        if (t == 100) {
            int[] now = windowRect(h);
            boolean decorated = GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE;
            boolean exclusive = GLFW.glfwGetWindowMonitor(h) != 0L;
            boolean onMonitor = false;
            for (int[] m : MultiMonitor.monitors()) if (Arrays.equals(m, now)) onMonitor = true;
            check("F11 sin bordes: pantalla completa en ventana (exclusiva " + exclusive + ", bordes " + decorated + ", ventana " + Arrays.toString(now) + " = un monitor " + onMonitor + ", fullscreen " + mc.getWindow().isFullscreen() + ")",
                    mc.getWindow().isFullscreen() && !exclusive && !decorated && onMonitor && Borderless.active);
            f11(mc);
        }
        if (t == 130) {
            int[] now = windowRect(h);
            boolean decorated = GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE;
            check("F11 sin bordes: al pulsarla otra vez vuelve la ventana de antes " + Arrays.toString(before) + " con bordes (ahora " + Arrays.toString(now) + ", bordes " + decorated + ")",
                    !mc.getWindow().isFullscreen() && decorated && Arrays.equals(before, now) && !Borderless.active);
            SplitSettings.setBorderlessFullscreen(oldBorderless);
            t = 0;
            return true;
        }
        return false;
    }
}
