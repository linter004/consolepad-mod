package dev.consolepad.split;

import com.mojang.blaze3d.platform.NativeImage;
import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;

import java.util.Arrays;

/**
 * Imagen propia por jugador (casilla 49, con P2 dentro): mide la imagen de la ventana con la opcion apagada y encendida y comprueba que
 * cada region se ve igual (rejilla de 8x8 celdas de brillo medio por region), que cada jugador tiene una imagen del tamano de su region
 * y que se copia a la ventana en cada fotograma. Restaura la opcion como estaba.
 */
public final class OwnTargetTest {
    private static final int G = 8;
    private static int t;
    private static boolean old;
    /** [fase 0 apagada / 1 encendida][jugador][celda]. */
    private static final double[][][] cells = new double[2][2][G * G];
    private static int blits0, blits1;

    private OwnTargetTest() {}

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }

    private static double[] grid(NativeImage img, int x, int yTop, int w, int h) {
        double[] out = new double[G * G];
        for (int cy = 0; cy < G; cy++) {
            for (int cx = 0; cx < G; cx++) {
                double sum = 0;
                int n = 0;
                int x0 = x + cx * w / G, x1 = x + (cx + 1) * w / G, y0 = yTop + cy * h / G, y1 = yTop + (cy + 1) * h / G;
                for (int yy = y0; yy < y1; yy += 3) {
                    for (int xx = x0; xx < x1; xx += 3) {
                        int abgr = img.getPixelRGBA(xx, yy);
                        sum += 0.299 * (abgr & 255) + 0.587 * ((abgr >> 8) & 255) + 0.114 * ((abgr >> 16) & 255);
                        n++;
                    }
                }
                out[cy * G + cx] = n == 0 ? 0 : sum / n;
            }
        }
        return out;
    }

    private static void measure(Minecraft mc, PlayerContext c, int phase) {
        int H = mc.getWindow().getHeight();
        int[] p = SplitView.p1Px.clone();
        int[] q = {c.px, c.py, c.pw, c.ph};
        AutoTest.probe(img -> {
            cells[phase][0] = grid(img, p[0], H - (p[1] + p[3]), p[2], p[3]);
            cells[phase][1] = grid(img, q[0], H - (q[1] + q[3]), q[2], q[3]);
        });
    }

    /** {diferencia media, celdas muy distintas, brillo medio}. */
    private static double[] compare(int who) {
        double sum = 0, mean = 0;
        int big = 0;
        for (int i = 0; i < G * G; i++) {
            double d = Math.abs(cells[0][who][i] - cells[1][who][i]);
            sum += d;
            if (d > 40) big++;
            mean += cells[1][who][i];
        }
        return new double[] {sum / (G * G), big, mean / (G * G)};
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        t++;
        PlayerContext c = SecondaryPlayers.context(1);
        if (t == 1) {
            if (c == null || IrisCompat.shadersActive()) { // sin P2 o con shaders no aplica
                t = 0;
                return true;
            }
            mc.setScreen(null);
            old = SplitSettings.ownTargets();
            SplitSettings.setOwnTargets(false);
        }
        if (t == 20) measure(mc, c, 0);
        if (t == 25) {
            blits0 = PlayerTargets.blits[0];
            blits1 = PlayerTargets.blits[1];
            SplitSettings.setOwnTargets(true);
        }
        if (t == 50) measure(mc, c, 1);
        if (t == 55) {
            int d0 = PlayerTargets.blits[0] - blits0, d1 = PlayerTargets.blits[1] - blits1;
            boolean size0 = PlayerTargets.lastSize[0][0] == SplitView.p1Px[2] && PlayerTargets.lastSize[0][1] == SplitView.p1Px[3];
            boolean size1 = PlayerTargets.lastSize[1][0] == c.pw && PlayerTargets.lastSize[1][1] == c.ph;
            check("imagen propia por jugador: cada jugador se dibuja en su imagen, del tamano de su region (P1 " + Arrays.toString(PlayerTargets.lastSize[0]) + ", P2 "
                    + Arrays.toString(PlayerTargets.lastSize[1]) + ") y se copia a la ventana en cada fotograma (" + d0 + " y " + d1 + " copias)", size0 && size1 && d0 > 10 && d1 > 10);
            double[] a = compare(0), b = compare(1);
            ConsolePad.LOGGER.info("[autotest] imagen propia: P1 apagada {} / encendida {}", Arrays.toString(cells[0][0]), Arrays.toString(cells[1][0]));
            ConsolePad.LOGGER.info("[autotest] imagen propia: P2 apagada {} / encendida {}", Arrays.toString(cells[0][1]), Arrays.toString(cells[1][1]));
            check(String.format("imagen propia por jugador: cada region se ve igual que sin ella (diferencia media P1 %.1f, P2 %.1f; celdas muy distintas %d y %d; brillo %.0f y %.0f)",
                    a[0], b[0], (int) a[1], (int) b[1], a[2], b[2]), a[0] < 6 && b[0] < 6 && a[1] <= 2 && b[1] <= 2 && a[2] > 15 && b[2] > 15);
            SplitSettings.setOwnTargets(old);
            t = 0;
            return true;
        }
        return false;
    }
}
