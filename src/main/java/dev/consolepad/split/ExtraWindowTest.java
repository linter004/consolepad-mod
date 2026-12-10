package dev.consolepad.split;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/**
 * Ventana propia para cada jugador extra (casilla 49, con P2 dentro): al encender la opcion se abre una ventana para P2 (y solo una por
 * extra), visible y sin quitar el foco a la principal; en cada fotograma se copia su region y lo que muestra es lo mismo que la region
 * (rejilla 4x4 de brillo); la ventana principal sigue activa; al apagarla se cierra. Restaura la opcion como estaba.
 */
public final class ExtraWindowTest {
    private static int t;
    private static boolean old;
    private static int copies0;
    private static double invGray = -1, invChroma = -1;

    private ExtraWindowTest() {}

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }

    /** Una vez por tick; true cuando ha terminado. */
    private static int fixes0, skipped0;
    private static boolean pickupLoaded;

    /** Anade un aviso de recogida de Pick Up Notifier (como al coger un objeto); false si el mod no esta. */
    private static boolean pickupNotice(Minecraft mc) {
        try {
            Class.forName("fuzs.pickupnotifier.client.handler.AddEntriesHandler").getMethod("addItemEntry", Minecraft.class, net.minecraft.world.item.ItemStack.class)
                    .invoke(null, mc, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 3));
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return false;
        }
    }

    public static boolean run(Minecraft mc) {
        t++;
        PlayerContext c = SecondaryPlayers.context(1);
        if (t == 1) {
            if (c == null) {
                t = 0;
                return true;
            }
            mc.setScreen(null);
            old = SplitSettings.extraWindows();
            SplitSettings.setExtraWindows(false);
        }
        if (t == 5) SplitSettings.setExtraWindows(true);
        if (t == 12) { // tamano automatico al abrirse
            boolean[] ok = new boolean[1];
            String txt = ExtraWindows.placementSelfTest(ok);
            check("ventanas extra: reparto automatico con monitores de ejemplo (16:9 de 2/3 del monitor, monitor libre para cada extra) " + txt, ok[0]);
            int[] fb = ExtraWindows.framebufferSize(1);
            var areas = ExtraWindows.workAreas();
            boolean own = ExtraWindows.ownMonitor[1];
            boolean sixteenNine = Math.abs(fb[0] * 9 - fb[1] * 16) <= 16 * 2;
            check("ventanas extra: la de P2 se abre " + (own ? "ocupando un monitor libre" : "en 16:9") + " (" + fb[0] + "x" + fb[1] + ", " + areas.size() + " monitores, el primero "
                    + (areas.isEmpty() ? "-" : Arrays.toString(areas.get(0))) + ")",
                    own ? fb[0] > 1000 : sixteenNine && fb[0] >= 640 && !areas.isEmpty() && fb[0] <= areas.get(0)[2]);
        }
        if (t == 20 && ExtraWindows.handle(1) != 0L) GLFW.glfwSetWindowSize(ExtraWindows.handle(1), 900, 640); // mas alta que la principal: el lienzo se recrea
        if (t == 20) GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1600, 900); // ventana principal grande, como al jugar
        if (t == 28) ContextSwitcher.run(c, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(c.player)));
        if (t == 36) {
            AutoTest.requestShot("canvas-inv.png");
            int ch = Canvas.height();
            int[] q = {c.px, c.py, c.pw, c.ph};
            AutoTest.probe(img -> { // fondo del inventario de P2 en su hueco del lienzo: pixeles gris claro sin color (C6C6C6 en vanilla)
                int y0 = ch - (q[1] + q[3]);
                int gray = 0, n = 0;
                for (int yy = y0; yy < y0 + q[3]; yy += 2) for (int xx = q[0]; xx < q[0] + q[2]; xx += 2) {
                    int abgr = img.getPixelRGBA(xx, yy);
                    int rr = abgr & 255, gg = (abgr >> 8) & 255, bb = (abgr >> 16) & 255;
                    if (Math.max(rr, Math.max(gg, bb)) - Math.min(rr, Math.min(gg, bb)) <= 4 && rr >= 170 && rr <= 225) gray++;
                    n++;
                }
                invGray = 100.0 * gray / n;
            });
            dev.consolepad.ConsolePad.LOGGER.info("[ventanas-diag] lienzo {}x{} activo {}; P1 px {} gui {}; P2 px {},{},{},{} gui {},{},{},{} escala {} pantalla {} logico {}x{}; guiScale {}",
                    Canvas.width(), Canvas.height(), Canvas.active(), Arrays.toString(SplitView.p1Px), Arrays.toString(SplitView.p1Gui), c.px, c.py, c.pw, c.ph, c.gx, c.gy, c.gw, c.gh, c.screenScale,
                    c.screen == null ? "ninguna" : c.screen.getClass().getSimpleName(), c.logicalW, c.logicalH, mc.getWindow().getGuiScale());
        }
        if (t == 39) ContextSwitcher.run(c, () -> mc.setScreen(null));
        if (t == 40) { // Pick Up Notifier: un aviso de P1 (su dibujo deja el area de dibujo del tamano de la ventana) y uno desde el contexto de P2
            fixes0 = SplitDiag.hudViewportFixes;
            skipped0 = SplitDiag.pickupNoticesSkipped;
            pickupLoaded = pickupNotice(mc);
            ContextSwitcher.run(c, () -> pickupNotice(mc));
        }
        if (t == 40) {
            copies0 = ExtraWindows.copies[1];
            ExtraWindows.measure = true;
            Canvas.measure = true;
        }
        if (t == 60) {
            int extras = SecondaryPlayers.contexts().size();
            long h = ExtraWindows.handle(1);
            boolean visible = h != 0 && GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_VISIBLE) == GLFW.GLFW_TRUE;
            check("ventanas extra: una ventana por jugador extra (" + ExtraWindows.count() + " de " + extras + "), la de P2 visible (" + visible + ") de "
                    + Arrays.toString(ExtraWindows.windowSize[1]) + " y la principal sigue activa (" + mc.isWindowActive() + ")",
                    ExtraWindows.count() == extras && visible && mc.isWindowActive());
            int d = ExtraWindows.copies[1] - copies0;
            double[] a = ExtraWindows.measuredRegion[1], b = ExtraWindows.measuredWindow[1];
            double diff = 0, mean = 0;
            if (a != null && b != null) {
                for (int i = 0; i < 16; i++) {
                    diff += Math.abs(a[i] - b[i]);
                    mean += a[i];
                }
                diff /= 16;
                mean /= 16;
            }
            Settings2Test.check(String.format("ventanas extra: la ventana de P2 se actualiza en cada fotograma (%d copias en 20 ticks) y muestra su region (diferencia media %.1f, brillo %.0f; region %s, ventana %s)",
                    d, a == null || b == null ? -1.0 : diff, mean, Arrays.toString(a == null ? null : Arrays.stream(a).mapToLong(Math::round).toArray()), Arrays.toString(b == null ? null : Arrays.stream(b).mapToLong(Math::round).toArray())),
                    d > 10 && a != null && b != null && diff < 6 && mean > 15);
            check(String.format("ventanas extra: el inventario de P2 se dibuja en su hueco del lienzo (%.1f %% de pixeles del fondo gris del inventario; proyecciones del HUD corregidas %d)", invGray, Canvas.projectionFixes),
                    invGray > 2);
            var win = mc.getWindow();
            var main = mc.getMainRenderTarget();
            int[] fb = ExtraWindows.framebufferSize(1);
            boolean canvasOk = Canvas.active() && main.width == win.getWidth() + fb[0] && main.height == Math.max(win.getHeight(), fb[1]);
            boolean p1Ok = Arrays.equals(SplitView.p1Px, new int[] {0, main.height - win.getHeight(), win.getWidth(), win.getHeight()});
            boolean p2Ok = c.pw == fb[0] && c.ph == fb[1];
            check("ventanas extra: la ventana principal es toda de P1 (" + Arrays.toString(SplitView.p1Px) + ", ventana " + win.getWidth() + "x" + win.getHeight() + ") y P2 se dibuja al tamano de su ventana ("
                    + c.pw + "x" + c.ph + ", ventana " + Arrays.toString(fb) + ") en un lienzo de " + main.width + "x" + main.height, canvasOk && p1Ok && p2Ok);
            double[] r = Canvas.measuredP1Region, w = Canvas.measuredP1Window;
            double dd = 0, mm = 0;
            if (r != null && w != null) for (int i = 0; i < 16; i++) {
                dd += Math.abs(r[i] - w[i]) / 16;
                mm += r[i] / 16;
            }
            check(String.format("ventanas extra: la ventana principal muestra solo a P1 (diferencia media con su region %.1f, brillo %.0f)", r == null || w == null ? -1.0 : dd, mm),
                    r != null && w != null && dd < 3 && mm > 15);
            SplitSettings.setExtraWindows(false);
        }
        if (t == 59 && pickupLoaded) { // antes de apagar las ventanas (t == 60): lienzo activo
            var main = mc.getMainRenderTarget();
            int[] vp = SplitDiag.extraHudViewport;
            check("ventanas extra: con un aviso de Pick Up Notifier en el HUD de P1, el HUD de P2 se dibuja con el area de dibujo de todo el lienzo (" + Arrays.toString(vp) + ", lienzo " + main.width + "x" + main.height
                    + ", devueltas " + (SplitDiag.hudViewportFixes - fixes0) + ")", vp[0] == 0 && vp[1] == 0 && vp[2] == main.width && vp[3] == main.height && SplitDiag.hudViewportFixes > fixes0);
            check("ventanas extra: lo que recoge P2 no sale en los avisos de Pick Up Notifier de P1 (descartados " + (SplitDiag.pickupNoticesSkipped - skipped0) + ")", SplitDiag.pickupNoticesSkipped > skipped0);
        }
        if (t == 66) GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480);
        if (t == 70) {
            var main = mc.getMainRenderTarget();
            check("ventanas extra: al apagar la opcion se cierran (" + ExtraWindows.count() + " abiertas) y la imagen principal vuelve al tamano de la ventana (" + main.width + "x" + main.height + ")",
                    ExtraWindows.count() == 0 && !Canvas.active() && main.width == mc.getWindow().getWidth() && main.height == mc.getWindow().getHeight());
            multi = 3;
            mt = 0;
        }
        if (t > 70) return runMulti(mc);
        return false;
    }

    /** Jugadores de la fase con varias ventanas (3 y luego 4; 0 = terminado) y su contador. */
    private static int multi, mt, copiesMulti0[] = new int[4];

    /** Con 3 y 4 jugadores: una ventana por extra, cada una al tamano de su hueco y mostrando su region, y la principal solo a P1. */
    private static boolean runMulti(Minecraft mc) {
        if (multi == 0) { // vuelta a 2 jugadores y la opcion como estaba
            if (!AutoTest.leaveTo(mc, 2)) return false;
            SplitSettings.setExtraWindows(old);
            t = 0;
            return true;
        }
        if (mt == 0) {
            if (!AutoTest.joinTo(mc, multi)) return false;
            for (int i = 1; i < multi; i++) {
                PlayerContext pc = SecondaryPlayers.context(i);
                if (pc != null) ContextSwitcher.run(pc, () -> mc.setScreen(null));
            }
            SplitSettings.setExtraWindows(true);
        }
        mt++;
        if (mt == 30) {
            for (int i = 1; i < 4; i++) copiesMulti0[i] = ExtraWindows.copies[i];
            ExtraWindows.measure = true;
            Canvas.measure = true;
        }
        if (mt == 50) {
            int extras = multi - 1;
            var win = mc.getWindow();
            var main = mc.getMainRenderTarget();
            int sumW = win.getWidth(), maxH = win.getHeight();
            StringBuilder b = new StringBuilder();
            boolean ok = ExtraWindows.count() == extras && Canvas.active();
            for (int i = 1; i < multi; i++) {
                PlayerContext pc = SecondaryPlayers.context(i);
                int[] fb = ExtraWindows.framebufferSize(i);
                sumW += fb[0];
                maxH = Math.max(maxH, fb[1]);
                double[] ra = ExtraWindows.measuredRegion[i], wa = ExtraWindows.measuredWindow[i];
                double diff = -1, mean = 0;
                if (ra != null && wa != null) {
                    diff = 0;
                    for (int k = 0; k < 16; k++) {
                        diff += Math.abs(ra[k] - wa[k]) / 16;
                        mean += ra[k] / 16;
                    }
                }
                int copies = ExtraWindows.copies[i] - copiesMulti0[i];
                boolean visible = ExtraWindows.handle(i) != 0 && GLFW.glfwGetWindowAttrib(ExtraWindows.handle(i), GLFW.GLFW_VISIBLE) == GLFW.GLFW_TRUE;
                boolean sizeOk = pc != null && pc.pw == fb[0] && pc.ph == fb[1];
                b.append(String.format(" P%d: %dx%d ventana %s, %d copias, diferencia %.1f, brillo %.0f, visible %b;", i + 1, pc == null ? 0 : pc.pw, pc == null ? 0 : pc.ph,
                        Arrays.toString(fb), copies, diff, mean, visible));
                ok &= visible && sizeOk && copies > 10 && diff >= 0 && diff < 6 && mean > 15;
            }
            ok &= main.width == sumW && main.height == maxH;
            double[] r = Canvas.measuredP1Region, w = Canvas.measuredP1Window;
            double dd = -1;
            if (r != null && w != null) {
                dd = 0;
                for (int k = 0; k < 16; k++) dd += Math.abs(r[k] - w[k]) / 16;
            }
            ok &= dd >= 0 && dd < 3 && mc.isWindowActive();
            check(String.format("ventanas extra con %d jugadores: una ventana por extra (%d), lienzo %dx%d, principal solo P1 (diferencia %.1f, activa %b);%s",
                    multi, ExtraWindows.count(), main.width, main.height, dd, mc.isWindowActive(), b), ok);
            SplitSettings.setExtraWindows(false);
        }
        if (mt == 56) {
            var main = mc.getMainRenderTarget();
            check("ventanas extra con " + multi + " jugadores: al apagar se cierran todas (" + ExtraWindows.count() + ") y la imagen vuelve a " + main.width + "x" + main.height,
                    ExtraWindows.count() == 0 && !Canvas.active() && main.width == mc.getWindow().getWidth());
            multi = multi == 3 ? 4 : 0;
            mt = 0;
        }
        return false;
    }
}
