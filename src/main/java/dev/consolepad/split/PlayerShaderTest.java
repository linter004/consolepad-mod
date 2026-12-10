package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.pad.PadSettings;
import net.minecraft.client.Minecraft;

/**
 * Ajustes de shader por jugador (ConsolePad Lite con Iris), casilla 49 con P2 dentro: a mediodia y mirando al suelo se mide el brillo y el color (max - min de RGB)
 * de un trozo de terreno en la region de P1 y en la de P2, primero con los dos "como el pack" y despues con P2 con sombras quitadas, luz suave 0 y saturacion 1.6.
 * Solo debe cambiar la region de P2. Comprueba tambien que el uniform "consolepadPlayer" se registro en Iris. Sin Iris no hace nada. Restaura hora, mirada y ajustes.
 */
public final class PlayerShaderTest {
    private static int t;
    private static long prevTime;
    private static float prevP1Pitch, prevP2Pitch;
    private static int prevShadows1, prevShadows2;
    private static boolean prevOff1, prevOff2;
    private static float prevSoft1, prevSoft2, prevSat1, prevSat2;
    /** [fase][jugador][0 brillo, 1 color]. */
    private static final double[][][] m = new double[3][2][2];

    private PlayerShaderTest() {}

    private static double[] patch(com.mojang.blaze3d.platform.NativeImage img, int x, int yTop, int w, int h) {
        int cx = x + w / 2, cy = yTop + (int) (h * 0.62), r = Math.max(6, Math.min(w, h) / 16);
        double lum = 0, chroma = 0;
        int n = 0;
        for (int yy = cy - r; yy <= cy + r; yy++) {
            for (int xx = cx - r; xx <= cx + r; xx++) {
                int abgr = img.getPixelRGBA(xx, yy);
                int rr = abgr & 255, g = (abgr >> 8) & 255, b = (abgr >> 16) & 255;
                lum += 0.299 * rr + 0.587 * g + 0.114 * b;
                chroma += Math.max(rr, Math.max(g, b)) - Math.min(rr, Math.min(g, b));
                n++;
            }
        }
        return new double[] {lum / n, chroma / n};
    }

    private static void measure(Minecraft mc, PlayerContext c, int phase) {
        int H = mc.getWindow().getHeight();
        int[] p = SplitView.p1Px.clone();
        int[] q = {c.px, c.py, c.pw, c.ph};
        AutoTest.probe(img -> {
            m[phase][0] = patch(img, p[0], H - (p[1] + p[3]), p[2], p[3]);
            m[phase][1] = patch(img, q[0], H - (q[1] + q[3]), q[2], q[3]);
        });
    }

    private static void set(PadSettings s, int shadows, float soft, float sat) {
        s.shaderShadows = shadows;
        s.shaderSoft = soft;
        s.shaderSaturation = sat;
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        if (!Compat.iris()) return true;
        t++;
        PlayerContext c = SecondaryPlayers.context(1);
        if (c == null || c.player == null || ConsolePad.PADS == null) {
            t = 0;
            return true;
        }
        var srv = mc.getSingleplayerServer();
        PadSettings s1 = ConsolePad.PADS.slot(0).settings, s2 = ConsolePad.PADS.slot(1).settings;
        if (t == 1) {
            mc.setScreen(null);
            SecondaryTick.scriptActive = false;
            prevP1Pitch = mc.player.getXRot();
            prevP2Pitch = c.player.getXRot();
            prevTime = srv.overworld().getDayTime();
            prevShadows1 = s1.shaderShadows; prevSoft1 = s1.shaderSoft; prevSat1 = s1.shaderSaturation;
            prevOff1 = s1.shaderOff; prevOff2 = s2.shaderOff;
            s1.shaderOff = false; s2.shaderOff = false;
            prevShadows2 = s2.shaderShadows; prevSoft2 = s2.shaderSoft; prevSat2 = s2.shaderSaturation;
            srv.execute(() -> srv.overworld().setDayTime(6000L)); // mediodia
            set(s1, 0, -1f, -1f);
            set(s2, 0, -1f, -1f);
        }
        mc.player.setXRot(70f);
        c.player.setXRot(70f);
        switch (t) {
            case 50 -> measure(mc, c, 0);
            case 55 -> set(s2, 2, 0f, 1.6f);
            case 95 -> measure(mc, c, 1);
            case 100 -> { set(s2, 0, -1f, -1f); s2.shaderOff = true; }
            case 140 -> measure(mc, c, 2);
            case 145 -> {
                double d2 = Math.abs(m[1][1][0] - m[0][1][0]) + Math.abs(m[1][1][1] - m[0][1][1]);
                double d1 = Math.abs(m[1][0][0] - m[0][0][0]) + Math.abs(m[1][0][1] - m[0][0][1]);
                ConsolePad.LOGGER.info("[playershader] P1 brillo/color {}/{} -> {}/{}; P2 {}/{} -> {}/{}; uniform registrado en {} programas",
                        r(m[0][0][0]), r(m[0][0][1]), r(m[1][0][0]), r(m[1][0][1]), r(m[0][1][0]), r(m[0][1][1]), r(m[1][1][0]), r(m[1][1][1]),
                        IrisCompat.playerUniformsRegistered);
                Settings2Test.check("shader por jugador: el uniform consolepadPlayer esta en Iris (" + IrisCompat.playerUniformsRegistered + ")",
                        IrisCompat.playerUniformsRegistered > 0);
                Settings2Test.check("shader por jugador: los ajustes de P2 cambian su region (" + r(d2) + ") y no la de P1 (" + r(d1) + ")", d2 > 6 && d1 < 2);
                double o2 = Math.abs(m[2][1][0] - m[0][1][0]) + Math.abs(m[2][1][1] - m[0][1][1]);
                double o1 = Math.abs(m[2][0][0] - m[0][0][0]) + Math.abs(m[2][0][1] - m[0][0][1]);
                ConsolePad.LOGGER.info("[playershader] shader apagado para P2: P1 {}/{}, P2 {}/{}", r(m[2][0][0]), r(m[2][0][1]), r(m[2][1][0]), r(m[2][1][1]));
                Settings2Test.check("shader por jugador: apagarlo para P2 cambia su region (" + r(o2) + ") y no la de P1 (" + r(o1) + ")", o2 > 6 && o1 < 2);
                s1.shaderOff = prevOff1;
                s2.shaderOff = prevOff2;
                set(s1, prevShadows1, prevSoft1, prevSat1);
                set(s2, prevShadows2, prevSoft2, prevSat2);
                long time = prevTime;
                srv.execute(() -> srv.overworld().setDayTime(time));
                mc.player.setXRot(prevP1Pitch);
                c.player.setXRot(prevP2Pitch);
                t = 0;
                return true;
            }
            default -> {}
        }
        return false;
    }

    private static String r(double v) {
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }
}
