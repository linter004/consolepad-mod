package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.pad.PadAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Casilla 39, despues del giro: (a) P2 anda con el stick izquierdo simulado y se mide, fotograma a fotograma, la posicion de la camara de P2 que se dibuja
 * (sin retrocesos ni saltos, rapidez casi constante, giro y altura quietos); (b) P1 y P2 reciben objetos distintos y el inventario de P2 (servidor, cliente
 * de P2 y pantalla de inventario de P2) no es el de P1. Restaura las 36 casillas de los dos, el modo de juego de P2 y los bloques del pasillo.
 * Pensada tambien para correr con los mods del usuario (CONSOLEPAD_KEEP_MODS=1): anota los paquetes que recibe P2 mientras anda.
 */
public final class WalkInvTest {
    private static int t;
    private static volatile boolean sampling;
    private static final ArrayList<double[]> samples = new ArrayList<>(); // {t s, camara de P2 x y z giro, cuerpo de P2 en el mundo de P1 x y z giro, camara de P1 x y z giro, balanceo de P2 fase amplitud, de P1 fase amplitud}
    private static final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private static ItemStack[] saved1, saved2;
    private static GameType mode2;

    private static int pre;
    /** Animacion de andar (walkAnimation.speed) sumada por tick: {P1 propio, P2 propio, cuerpo de P2 en el mundo de P1, cuerpo de P1 en el mundo de P2}. */
    private static final double[] anim = new double[4];
    private static int animN;
    /** Particulas de pisada (TerrainParticle) junto a cada cuerpo al correr: {P1 en su mundo, P2 en el mundo de P1, P1 en el mundo de P2}. */
    private static final int[] sprintParts = new int[3];
    private static double cx, cy, cz;
    private static Vec3 preClient, preServer;

    private WalkInvTest() {}

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }

    /** Al final de cada fotograma (AutoTest.frameEnd). */
    static void frame() {
        if (!sampling) return;
        PlayerContext c = SecondaryPlayers.context(1);
        if (c == null || c.player == null) return;
        Vec3 p = c.camera.getPosition();
        Minecraft mc = Minecraft.getInstance();
        var remote = mc.level == null ? null : mc.level.getPlayerByUUID(c.player.getUUID()); // el cuerpo de P2 que ve P1
        Vec3 r = remote == null ? Vec3.ZERO : remote.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(true));
        Vec3 q = mc.gameRenderer.getMainCamera().getPosition();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        var p2 = c.player;
        var p1 = mc.player;
        samples.add(new double[] {System.nanoTime() / 1e9, p.x, p.y, p.z, c.camera.getYRot(), r.x, r.y, r.z, remote == null ? 0 : remote.getYRot(),
                q.x, q.y, q.z, mc.gameRenderer.getMainCamera().getYRot(),
                p2.walkDist + (p2.walkDist - p2.walkDistO) * pt, net.minecraft.util.Mth.lerp(pt, p2.oBob, p2.bob), // fase y amplitud del balanceo (GameRenderer.bobView)
                p1.walkDist + (p1.walkDist - p1.walkDistO) * pt, net.minecraft.util.Mth.lerp(pt, p1.oBob, p1.bob)});
    }

    private static ServerPlayer sp(Minecraft mc, net.minecraft.world.entity.player.Player p) {
        return mc.getSingleplayerServer().getPlayerList().getPlayer(p.getUUID());
    }

    private static void stick(float ly) {
        for (int i = 0; i < 2; i++) {
            var slot = ConsolePad.PADS.slot(i);
            if (slot.device != null) slot.device.state.simLy = ly;
        }
    }

    private static void sampleAnim(Minecraft mc, PlayerContext c) {
        var r2in1 = mc.level.getPlayerByUUID(c.player.getUUID());
        var r1in2 = c.level == null ? null : c.level.getPlayerByUUID(mc.player.getUUID());
        anim[0] += mc.player.walkAnimation.speed();
        anim[1] += c.player.walkAnimation.speed();
        if (r2in1 != null) anim[2] += r2in1.walkAnimation.speed();
        if (r1in2 != null) anim[3] += r1in2.walkAnimation.speed();
        animN++;
    }

    /** El cuerpo que ve el otro jugador mueve las piernas casi como el propio (si no, parece que flota). */
    private static void animVerdict() {
        int n = Math.max(1, animN);
        double a1 = anim[0] / n, a2 = anim[1] / n, r2 = anim[2] / n, r1 = anim[3] / n;
        check(String.format(Locale.ROOT, "animacion de andar: P2 visto por P1 %.2f (P2 propio %.2f), P1 visto por P2 %.2f (P1 propio %.2f)", r2, a2, r1, a1),
                a1 > 0.2 && a2 > 0.2 && r2 > 0.6 * a2 && r1 > 0.6 * a1);
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        t++;
        PlayerContext c = SecondaryPlayers.context(1);
        if (c == null || c.player == null || mc.player == null) {
            check("andar e inventario de P2: P2 no esta dentro", false);
            t = 0;
            return true;
        }
        var server = mc.getSingleplayerServer();
        ServerPlayer s1 = sp(mc, mc.player), s2 = sp(mc, c.player);
        if (pre < 60) { // primero anda donde este, sin preparar nada (como al jugar): servidor y cliente de P2 deben ir a la par, sin correcciones de posicion
            pre++;
            t = 0;
            if (pre == 1) {
                mc.setScreen(null);
                SecondaryTick.scriptActive = false;
                preClient = c.player.position();
                preServer = s2.position();
                SplitDiag.p2Packets.clear();
                SplitDiag.countP2Packets = true;
                var slot = ConsolePad.PADS.slot(1);
                if (slot.device != null) slot.device.state.simLy = -1f;
            }
            if (pre == 41) {
                var slot = ConsolePad.PADS.slot(1);
                if (slot.device != null) slot.device.state.simLy = 0f;
            }
            if (pre == 59) {
                SplitDiag.countP2Packets = false;
                Vec3 cl = c.player.position(), sv = s2.position();
                int corr = SplitDiag.p2Packets.getOrDefault("handleMovePlayer", 0);
                String msg = String.format(Locale.ROOT, "cliente %.2f bloques, servidor %.2f bloques, diferencia final %.2f, correcciones de posicion %d, modo %s, en el suelo %s",
                        cl.subtract(preClient).horizontalDistance(), sv.subtract(preServer).horizontalDistance(), cl.distanceTo(sv), corr, s2.gameMode.getGameModeForPlayer(), c.player.onGround());
                check("andar con P2 donde esta: el servidor sigue al cliente (" + msg + ")", cl.distanceTo(sv) < 0.5 && corr == 0 && cl.subtract(preClient).horizontalDistance() > 0.5);
            }
            return false;
        }
        if (t == 1) {
            mc.setScreen(null);
            SecondaryTick.scriptActive = false;
            blocks.clear();
            server.execute(() -> {
                mode2 = s2.gameMode.getGameModeForPlayer();
                s2.setGameMode(GameType.SURVIVAL);
                s2.getAbilities().flying = false;
                s2.onUpdateAbilities();
                s1.getAbilities().flying = false;
                s1.onUpdateAbilities();
                var level = s2.serverLevel();
                int x = s2.getBlockX(), y = s2.getBlockY(), z = s2.getBlockZ();
                BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
                for (int dz = -24; dz <= 24; dz++) {
                    for (int dx = -4; dx <= 4; dx++) {
                        for (int dy = -1; dy <= 2; dy++) {
                            bp.set(x + dx, y + dy, z + dz);
                            BlockState want = dy < 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                            if (level.getBlockState(bp) != want) {
                                blocks.put(bp.immutable(), level.getBlockState(bp));
                                level.setBlock(bp, want, 2);
                            }
                        }
                    }
                }
                cx = x; cy = y; cz = z;
                s2.teleportTo(level, x + 2.5, y, z - 12 + 0.5, 0f, 0f); // mira hacia +z, con 36 bloques llanos por delante
                s1.teleportTo(level, x - 1.5, y, z - 12 + 0.5, 0f, 0f); // P1 anda a la par (referencia vanilla)
            });
        }
        if (t == 30) { // (a) anda 3 s con el stick a fondo
            samples.clear();
            SplitDiag.p2Packets.clear();
            SplitDiag.countP2Packets = true;
            stick(-1f);
        }
        if (t == 40) { // ya ha acelerado
            sampling = true;
            java.util.Arrays.fill(anim, 0);
            animN = 0;
        }
        if (t >= 40 && t < 90) sampleAnim(mc, c);
        if (t == 90) {
            sampling = false;
            SplitDiag.countP2Packets = false;
            stick(0f);
            // La variacion de la rapidez por fotograma depende del ritmo de fotogramas (ruido de medida igual para todos): se compara con P1, que es vanilla.
            refCv = 99;
            refCv = walkVerdict("la camara de P1 (referencia)", 9);
            walkVerdict("la camara de P2", 1);
            walkVerdict("el cuerpo de P2 visto por P1", 5);
            refCv = 99;
            refCv = bobVerdict("P1 (referencia)", 15);
            bobVerdict("P2", 13);
            animVerdict();
        }
        if (t == 100) { // (b) objetos distintos a cada uno
            server.execute(() -> {
                saved1 = new ItemStack[36];
                saved2 = new ItemStack[36];
                for (int i = 0; i < 36; i++) {
                    saved1[i] = s1.getInventory().getItem(i).copy();
                    saved2[i] = s2.getInventory().getItem(i).copy();
                    s1.getInventory().setItem(i, ItemStack.EMPTY);
                    s2.getInventory().setItem(i, ItemStack.EMPTY);
                }
                s1.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 5));
                s1.getInventory().setItem(9, new ItemStack(Items.OAK_LOG, 11));
                s2.getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
                s2.getInventory().setItem(20, new ItemStack(Items.APPLE, 3));
                s1.containerMenu.broadcastChanges();
                s2.containerMenu.broadcastChanges();
            });
        }
        if (t == 115) {
            var i1 = mc.player.getInventory();
            var i2 = c.player.getInventory();
            boolean server1 = s1.getInventory().getItem(0).is(Items.DIAMOND) && s1.getInventory().getItem(20).isEmpty();
            boolean server2 = s2.getInventory().getItem(0).is(Items.EMERALD) && s2.getInventory().getItem(9).isEmpty();
            check("inventario en el servidor: P1 " + s1.getInventory().getItem(0) + " / P2 " + s2.getInventory().getItem(0) + " (distintos)", server1 && server2);
            boolean client1 = i1.getItem(0).is(Items.DIAMOND) && i1.getItem(9).is(Items.OAK_LOG) && i1.getItem(20).isEmpty();
            boolean client2 = i2.getItem(0).is(Items.EMERALD) && i2.getItem(20).is(Items.APPLE) && i2.getItem(9).isEmpty();
            check("inventario en el cliente: P1 " + i1.getItem(0) + "," + i1.getItem(9) + " / P2 " + i2.getItem(0) + "," + i2.getItem(20) + " (cada uno el suyo; mismo objeto: " + (i1 == i2) + ")",
                    client1 && client2 && i1 != i2);
            SecondaryTick.scriptActive = true;
            SecondaryTick.scriptForward = 0f;
            SecondaryTick.scriptActions = java.util.EnumSet.of(PadAction.INVENTORY);
        }
        if (t == 117) SecondaryTick.scriptActions = java.util.EnumSet.noneOf(PadAction.class);
        if (t == 106) { // con las pantallas cerradas: lo que dibuja la barra de cada uno
            for (var set : SplitDiag.itemsDrawn) set.clear();
            SplitDiag.itemsRecording = true;
        }
        if (t == 112) {
            SplitDiag.itemsRecording = false;
            var d1 = SplitDiag.itemsDrawn[0];
            var d2 = SplitDiag.itemsDrawn[1];
            check("barra dibujada: P1 " + d1 + " / P2 " + d2 + " (P1 con diamante y sin esmeralda, P2 al reves)",
                    d1.contains("diamond") && !d1.contains("emerald") && d2.contains("emerald") && !d2.contains("diamond"));
            if (SplitDiag.irisHandRedirects > 0) { // con shaders Iris dibuja la mano por su cuenta: cada uno debe ver la suya, no la de P1
                var own1 = mc.player.getMainHandItem().getItem();
                var own2 = c.player.getMainHandItem().getItem();
                check("mano dibujada por Iris: P1 " + SplitDiag.irisHandItem[0] + " (suya " + own1 + ") / P2 " + SplitDiag.irisHandItem[1] + " (suya " + own2 + ")",
                        SplitDiag.irisHandItem[0] == own1 && SplitDiag.irisHandItem[1] == own2);
            } else {
                dev.consolepad.ConsolePad.LOGGER.info("[autotest] mano de Iris: sin shaders activos, no se mide");
            }
        }
        if (t == 122) {
            for (var set : SplitDiag.itemsDrawn) set.clear();
            SplitDiag.itemsRecording = true;
        }
        if (t == 128) {
            SplitDiag.itemsRecording = false;
            var d2 = SplitDiag.itemsDrawn[1];
            check("pantalla de inventario de P2 dibujada: " + d2 + " (esmeralda y manzana, sin diamante ni tronco de P1)",
                    d2.contains("emerald") && d2.contains("apple") && !d2.contains("diamond") && !d2.contains("oak_log"));
        }
        if (t == 130) {
            var scr = c.screen;
            boolean ok = false;
            String what = String.valueOf(scr == null ? null : scr.getClass().getSimpleName());
            if (scr instanceof AbstractContainerScreen<?> acs) {
                var menu = acs.getMenu();
                ItemStack hot0 = menu.slots.size() > 36 ? menu.getSlot(36).getItem() : ItemStack.EMPTY; // InventoryMenu: 36 = casilla 0 de la barra
                ItemStack log = menu.slots.size() > 9 ? menu.getSlot(9).getItem() : ItemStack.EMPTY;   // 9 = casilla 9 del inventario
                what += " menu de P2: " + (menu == c.player.inventoryMenu) + ", de P1: " + (menu == mc.player.inventoryMenu) + ", barra[0] " + hot0 + ", inv[9] " + log;
                ok = menu == c.player.inventoryMenu && hot0.is(Items.EMERALD) && log.isEmpty();
            }
            check("pantalla de inventario de P2 con sus objetos (" + what + ")", ok);
            check("P1 sigue sin pantalla y con sus diamantes (" + mc.screen + ", " + mc.player.getInventory().getItem(0) + ")", mc.screen == null && mc.player.getInventory().getItem(0).is(Items.DIAMOND));
            if (c.screen != null) ContextSwitcher.run(c, () -> mc.player.closeContainer());
            SecondaryTick.scriptActive = false;
        }
        if (t == 140) { // (c) los dos corren por el pasillo: cada uno ve al otro con animacion de andar y particulas de pisada
            server.execute(() -> {
                var level = s2.serverLevel();
                s2.teleportTo(level, cx + 2.5, cy, cz - 12 + 0.5, 0f, 0f);
                s1.teleportTo(level, cx - 1.5, cy, cz - 12 + 0.5, 0f, 0f);
            });
        }
        if (t == 150) stick(-1f);
        if (t >= 150 && t < 200) {
            mc.player.setSprinting(true);
            c.player.setSprinting(true);
        }
        if (t == 160) {
            java.util.Arrays.fill(anim, 0);
            animN = 0;
            java.util.Arrays.fill(sprintParts, 0);
        }
        if (t >= 160 && t < 200) {
            sampleAnim(mc, c);
            var r2in1 = mc.level.getPlayerByUUID(c.player.getUUID());
            var r1in2 = c.level.getPlayerByUUID(mc.player.getUUID());
            for (var part : V1Test.allParticles(mc)) {
                if (!part.getClass().getSimpleName().equals("TerrainParticle")) continue;
                var lv = V1Test.levelOf(part);
                Vec3 at = part.getBoundingBox().getCenter();
                if (lv == mc.level && at.distanceTo(mc.player.position()) < 1.5) sprintParts[0]++;
                if (lv == mc.level && r2in1 != null && at.distanceTo(r2in1.position()) < 1.5) sprintParts[1]++;
                if (lv == c.level && r1in2 != null && at.distanceTo(r1in2.position()) < 1.5) sprintParts[2]++;
            }
        }
        if (t == 200) {
            stick(0f);
            mc.player.setSprinting(false);
            c.player.setSprinting(false);
            animVerdict();
            check(String.format(Locale.ROOT, "particulas de pisada al correr: P1 en su mundo %d, P2 visto por P1 %d, P1 visto por P2 %d (tickCulling de Entity Culling: %s)", sprintParts[0], sprintParts[1], sprintParts[2], EntityCullingCompat.tickCullingNow()),
                    sprintParts[0] > 0 && sprintParts[1] > 0 && sprintParts[2] > 0);
            server.execute(() -> {
                for (int i = 0; i < 36; i++) {
                    s1.getInventory().setItem(i, saved1[i]);
                    s2.getInventory().setItem(i, saved2[i]);
                }
                s1.containerMenu.broadcastChanges();
                s2.containerMenu.broadcastChanges();
                if (mode2 != null) s2.setGameMode(mode2);
                var level = s2.serverLevel();
                for (var e : blocks.entrySet()) level.setBlock(e.getKey(), e.getValue(), 2);
            });
        }
        if (t == 210) {
            t = 0;
            pre = 0;
            return true;
        }
        return false;
    }

    /** Balanceo de la vista al andar: la fase avanza siempre y sin tirones, y la amplitud no salta. */
    private static double refCv = 99;

    private static double bobVerdict(String who, int col) {
        int n = samples.size(), back = 0, rates = 0;
        double sum = 0, sum2 = 0, maxAmpStep = 0;
        for (int i = 1; i < n; i++) {
            double[] p = samples.get(i - 1), q = samples.get(i);
            double dt = q[0] - p[0], d = q[col] - p[col];
            if (d < -1e-4) back++;
            maxAmpStep = Math.max(maxAmpStep, Math.abs(q[col + 1] - p[col + 1]));
            if (dt > 0) {
                sum += d / dt;
                sum2 += (d / dt) * (d / dt);
                rates++;
            }
        }
        double mean = sum / Math.max(1, rates);
        double cv = mean == 0 ? 99 : Math.sqrt(Math.max(0, sum2 / Math.max(1, rates) - mean * mean)) / Math.abs(mean);
        String msg = String.format(Locale.ROOT, "fase %.2f/s, variacion %.2f, retrocesos %d, salto max de amplitud %.3f (amplitud final %.3f)", mean, cv, back, maxAmpStep, n > 0 ? samples.get(n - 1)[col + 1] : 0);
        check("andar: balanceo de la vista de " + who + " continuo (" + msg + ")", n > 20 && mean > 0.5 && back == 0 && cv <= refCv * 1.3 + 0.1 && maxAmpStep < 0.05);
        return cv;
    }

    private static double walkVerdict(String what, int col) {
        int n = samples.size();
        if (n < 20) {
            check("andar con P2 (" + what + "): muy pocos fotogramas medidos (" + n + ")", false);
            return 99;
        }
        double[] a = samples.get(0), b = samples.get(n - 1);
        double dx = b[col] - a[col], dz = b[col + 2] - a[col + 2], dist = Math.hypot(dx, dz);
        double ux = dist > 0 ? dx / dist : 0, uz = dist > 0 ? dz / dist : 0;
        int back = 0, jumps = 0, still = 0, yawMoves = 0;
        double maxStep = 0, maxBack = 0, maxDy = 0, sumRate = 0, sumRate2 = 0;
        int rates = 0;
        ArrayList<Double> steps = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            double[] p = samples.get(i - 1), q = samples.get(i);
            double dt = q[0] - p[0];
            double step = (q[col] - p[col]) * ux + (q[col + 2] - p[col + 2]) * uz;
            steps.add(step);
            if (step < -0.005) { back++; maxBack = Math.max(maxBack, -step); }
            if (Math.abs(step) < 1e-4) still++;
            maxStep = Math.max(maxStep, step);
            maxDy = Math.max(maxDy, Math.abs(q[col + 1] - p[col + 1]));
            if (Math.abs(q[col + 3] - p[col + 3]) > 0.5) yawMoves++;
            if (dt > 0) {
                double r = step / dt;
                sumRate += r;
                sumRate2 += r * r;
                rates++;
            }
        }
        steps.sort(null);
        double median = steps.get(steps.size() / 2);
        for (double s : steps) if (s > Math.max(0.25, 4 * median)) jumps++;
        double mean = sumRate / Math.max(1, rates);
        double cv = mean == 0 ? 99 : Math.sqrt(Math.max(0, sumRate2 / Math.max(1, rates) - mean * mean)) / Math.abs(mean);
        double secs = b[0] - a[0];
        String msg = String.format(Locale.ROOT,
                "%d fotogramas en %.2f s: %.2f bloques (%.2f b/s), retrocesos %d (max %.3f), saltos %d (paso max %.3f, mediana %.3f), quietos %.0f %%, variacion %.2f, giros %d, subida max %.3f",
                n, secs, dist, dist / Math.max(1e-6, secs), back, maxBack, jumps, maxStep, median, 100.0 * still / (n - 1), cv, yawMoves, maxDy);
        StringBuilder pk = new StringBuilder();
        SplitDiag.p2Packets.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(8)
                .forEach(e -> pk.append(' ').append(e.getKey()).append('=').append(e.getValue()));
        if (col == 1) ConsolePad.LOGGER.info("[autotest] andar P2: paquetes recibidos mientras anda:{}", pk);
        check("andar con P2: " + what + " avanza sin retrocesos ni saltos (" + msg + ")",
                dist > 4 && back == 0 && jumps == 0 && still < 0.15 * (n - 1) && cv <= refCv * 1.3 + 0.1 && yawMoves == 0 && maxDy < 0.1);
        return cv;
    }
}
