package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Luz de la antorcha en la mano con Iris y un pack con heldBlockLightValue (ConsolePad Lite), casilla 49 con P2 dentro: de noche y mirando al suelo, se mide el brillo
 * medio de un trozo de terreno en la region de P1 y en la de P2 sin antorchas, con antorcha solo P1 y con antorcha solo P2. La region de un jugador solo debe aclararse
 * cuando la antorcha la lleva el. Tambien registra, por pasada, que jugador y que valor de luz leyo Iris. Sin Iris no hace nada. Restaura hora, manos y mirada.
 */
public final class HeldLightTest {
    private static int t;
    private static long prevTime;
    private static ItemStack prevP1 = ItemStack.EMPTY, prevP2 = ItemStack.EMPTY, prevP1Off = ItemStack.EMPTY, prevP2Off = ItemStack.EMPTY;
    private static float prevP1Pitch, prevP2Pitch;
    /** [fase][jugador] brillo medio 0..255. */
    private static final double[][] lum = new double[3][2];
    /** Valor que leyo Iris en la ultima actualizacion de cada pasada (slot de la pasada), y nombre del jugador del cliente en ese momento. */
    private static final int[] irisLight = {-1, -1, -1, -1};
    private static final String[] irisPlayer = new String[4];
    private static final int[][] irisSeen = new int[3][];
    private static boolean recording;

    private HeldLightTest() {}

    /** Desde IrisHeldItemMixin al terminar HeldItemSupplier.update (mano principal). */
    public static void irisUpdated(int light) {
        if (!recording) return;
        int s = SplitRender.passSlot & 3;
        irisLight[s] = light;
        var p = Minecraft.getInstance().player;
        irisPlayer[s] = p == null ? "-" : p.getGameProfile().getName();
    }

    private static void setHands(Minecraft mc, ServerPlayer a, ServerPlayer b, boolean torchA, boolean torchB) {
        mc.getSingleplayerServer().execute(() -> {
            a.getInventory().setItem(a.getInventory().selected, torchA ? new ItemStack(Items.TORCH) : ItemStack.EMPTY);
            b.getInventory().setItem(b.getInventory().selected, torchB ? new ItemStack(Items.TORCH) : ItemStack.EMPTY);
            a.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            b.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        });
    }

    private static double patch(com.mojang.blaze3d.platform.NativeImage img, int x, int yTop, int w, int h) {
        // trozo de suelo por debajo del centro (lejos de la cruz y del HUD)
        int cx = x + w / 2, cy = yTop + (int) (h * 0.62), r = Math.max(6, Math.min(w, h) / 16);
        double sum = 0;
        int n = 0;
        for (int yy = cy - r; yy <= cy + r; yy++) {
            for (int xx = cx - r; xx <= cx + r; xx++) {
                int abgr = img.getPixelRGBA(xx, yy);
                sum += 0.299 * (abgr & 255) + 0.587 * ((abgr >> 8) & 255) + 0.114 * ((abgr >> 16) & 255);
                n++;
            }
        }
        return sum / n;
    }

    private static void measure(Minecraft mc, PlayerContext c, int phase) {
        int H = mc.getWindow().getHeight();
        int[] p = SplitView.p1Px.clone();
        int[] q = {c.px, c.py, c.pw, c.ph};
        AutoTest.probe(img -> {
            lum[phase][0] = patch(img, p[0], H - (p[1] + p[3]), p[2], p[3]);
            lum[phase][1] = patch(img, q[0], H - (q[1] + q[3]), q[2], q[3]);
        });
        irisSeen[phase] = new int[] {irisLight[0], irisLight[1]};
        ConsolePad.LOGGER.info("[heldlight] fase {}: Iris leyo en la pasada de P1 luz={} (jugador {}), en la de P2 luz={} (jugador {})",
                phase, irisLight[0], irisPlayer[0], irisLight[1], irisPlayer[1]);
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        boolean shaders = Compat.iris() && IrisCompat.shadersActive();
        if (!shaders && !Compat.lambDynLights()) return true;
        t++;
        PlayerContext c = SecondaryPlayers.context(1);
        if (c == null || c.player == null) {
            t = 0;
            return true;
        }
        var srv = mc.getSingleplayerServer();
        ServerPlayer a = srv.getPlayerList().getPlayer(mc.player.getUUID());
        ServerPlayer b = srv.getPlayerList().getPlayer(c.player.getUUID());
        if (t == 1) {
            mc.setScreen(null);
            SecondaryTick.scriptActive = false;
            prevP1 = a.getInventory().getSelected().copy();
            prevP2 = b.getInventory().getSelected().copy();
            prevP1Off = a.getOffhandItem().copy();
            prevP2Off = b.getOffhandItem().copy();
            prevP1Pitch = mc.player.getXRot();
            prevP2Pitch = c.player.getXRot();
            prevTime = srv.overworld().getDayTime();
            srv.execute(() -> srv.overworld().setDayTime(18000L)); // medianoche
            setHands(mc, a, b, false, false);
            recording = true;
        }
        mc.player.setXRot(70f);
        c.player.setXRot(70f);
        switch (t) {
            case 50 -> measure(mc, c, 0);
            case 55 -> setHands(mc, a, b, true, false);
            case 95 -> measure(mc, c, 1);
            case 100 -> setHands(mc, a, b, false, true);
            case 140 -> measure(mc, c, 2);
            case 150 -> {
                ConsolePad.LOGGER.info("[heldlight] brillo P1/P2: sin antorcha {}/{}, antorcha P1 {}/{}, antorcha P2 {}/{}",
                        r(lum[0][0]), r(lum[0][1]), r(lum[1][0]), r(lum[1][1]), r(lum[2][0]), r(lum[2][1]));
                double up1 = lum[1][0] - lum[0][0], leak1 = lum[1][1] - lum[0][1], up2 = lum[2][1] - lum[0][1], leak2 = lum[2][0] - lum[0][0];
                if (shaders) {
                    check("luz de la mano con Iris: antorcha de P1 aclara su region (+" + r(up1) + ") y no la de P2 (" + r(leak1) + ")", up1 > 8 && Math.abs(leak1) < 4);
                    check("luz de la mano con Iris: antorcha de P2 aclara su region (+" + r(up2) + ") y no la de P1 (" + r(leak2) + ")", up2 > 8 && Math.abs(leak2) < 4);
                } else { // LambDynamicLights: la luz es del mundo; si estan cerca la del otro tambien se ve, asi que solo se mide la propia
                    check("luz de la mano con LambDynamicLights: antorcha de P1 aclara su region (+" + r(up1) + ", en la de P2 " + r(leak1) + ")", up1 > 8);
                    check("luz de la mano con LambDynamicLights: antorcha de P2 aclara su region (+" + r(up2) + ", en la de P1 " + r(leak2) + ", secciones marcadas en extras "
                            + SplitDiag.dynLightExtraDirty + ", omitidas " + SplitDiag.dynLightExtraSkipped + ")", up2 > 8 && SplitDiag.dynLightExtraDirty > 0);
                }
                if (Compat.sodium()) check("Sodium usa el renderizador de cada jugador en su pasada (" + SplitDiag.sodiumInstanceRedirects + " veces)", SplitDiag.sodiumInstanceRedirects > 0);
                Boolean skip = EntityCullingCompat.skipEntityCullingNow();
                if (skip != null) check("Entity Culling no oculta entidades con la camara de P1 mientras hay pantalla dividida (skipEntityCulling=" + skip + ")", skip);
                recording = false;
                ItemStack r1 = prevP1, r2 = prevP2, o1 = prevP1Off, o2 = prevP2Off;
                long time = prevTime;
                srv.execute(() -> {
                    a.getInventory().setItem(a.getInventory().selected, r1);
                    b.getInventory().setItem(b.getInventory().selected, r2);
                    a.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, o1);
                    b.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, o2);
                    srv.overworld().setDayTime(time);
                });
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

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }
}
