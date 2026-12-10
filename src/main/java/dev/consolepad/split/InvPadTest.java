package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.client.PadDriver;
import dev.consolepad.mixin.CreativeScreenAccessor;
import dev.consolepad.mixin.MouseHandlerInvoker;
import dev.consolepad.pad.PadManager;
import dev.consolepad.pad.PadState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Mando en los inventarios como en Minecraft for Windows (casilla 43, antes del crafteo; con P2 si esta dentro y con P1), solo con botones simulados:
 * la cruceta mueve la seleccion, A coge, Y con un objeto en el cursor lo suelta, Y sobre un objeto lo mueve rapido; en el creativo LB/RB cambian de
 * categoria, LT/RT pasan al inventario y vuelven, A coge uno de la lista, Y coge la pila y LS salta entre la lista y la barra.
 */
public final class InvPadTest {
    private static int t, pass;
    private static GameType prevMode;
    private static List<ItemStack> saved;
    private static CreativeModeTab tab0, tabNext;
    private static int drops0, focus0;
    private static volatile int droppedDirt = -1;
    private static double[] mark, panelFrom, panelNext;
    private static int quickTries, panelTries;
    private static boolean panelSeen;

    private InvPadTest() {}

    private static void check(String name, boolean ok) {
        Settings2Test.check(name, ok);
    }

    private static void sim(int slot, int bits) {
        PadManager.Device d = ConsolePad.PADS.slot(slot).device;
        if (d != null) d.state.simDown = bits;
    }

    private static Screen screenOf(Minecraft mc, int slot) {
        return slot == 0 ? mc.screen : SecondaryPlayers.context(slot).screen;
    }

    private static Player playerOf(Minecraft mc, int slot) {
        return slot == 0 ? mc.player : SecondaryPlayers.context(slot).player;
    }

    private static <T> T in(int slot, Supplier<T> body) {
        if (slot == 0) return body.get();
        Object[] out = new Object[1];
        ContextSwitcher.run(SecondaryPlayers.context(slot), () -> out[0] = body.get());
        @SuppressWarnings("unchecked") T v = (T) out[0];
        return v;
    }

    private static double[] cursor(Minecraft mc, int slot) {
        if (slot == 0) return PadDriver.guiCursor(mc);
        PlayerContext c = SecondaryPlayers.context(slot);
        return new double[] {c.cursorX, c.cursorY};
    }

    private static void cursorTo(Minecraft mc, int slot, double x, double y) {
        if (slot == 0) {
            double[] gc = PadDriver.guiCursor(mc);
            long window = mc.getWindow().getWindow();
            GLFW.glfwSetCursorPos(window, x * gc[2], y * gc[3]);
            ((MouseHandlerInvoker) mc.mouseHandler).consolepad$onMove(window, x * gc[2], y * gc[3]);
        } else {
            PlayerContext c = SecondaryPlayers.context(slot);
            c.cursorX = x;
            c.cursorY = y;
        }
    }

    private static double[] center(Screen screen, Slot sl) {
        var c = (AbstractContainerScreen<?>) screen;
        return new double[] {c.getGuiLeft() + sl.x + 8, c.getGuiTop() + sl.y + 8};
    }

    private static double[] center(Screen screen, int menuSlot) {
        return screen instanceof AbstractContainerScreen<?> c ? center(screen, c.getMenu().slots.get(menuSlot)) : new double[] {-99, -99};
    }

    private static boolean near(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) < 1.5 && Math.abs(a[1] - b[1]) < 1.5;
    }

    private static ItemStack carried(Minecraft mc, int slot) {
        return screenOf(mc, slot) instanceof AbstractContainerScreen<?> c ? c.getMenu().getCarried() : ItemStack.EMPTY;
    }

    private static void close(Minecraft mc, int slot) {
        if (slot == 0) {
            if (mc.screen != null) mc.screen.onClose();
        } else {
            PlayerContext c = SecondaryPlayers.context(slot);
            ContextSwitcher.run(c, () -> {
                if (mc.screen != null) mc.screen.onClose();
            });
        }
    }

    private static String bar(int slot) {
        return PadHints.lastBar[slot];
    }

    /** La barra dice esos textos; con una pantalla de bedrockmenus, ConsolePad no dibuja la suya y bedrockmenus dibuja la de mando. */
    private static boolean barSays(Screen screen, int slot, String... parts) {
        if (BedrockCompat.owns(screen)) return bar(slot).isEmpty() && BedrockCompat.barFrames() > 0;
        for (String p : parts) if (!bar(slot).contains(p)) return false;
        return true;
    }

    private static String mode0 = "";

    /** Hueco del panel derecho de bedrockmenus (vista "ambos"): ni de la lista ni del {@code Inventory}; su contenedor es propio. */
    private static boolean isPanel(Slot sl) {
        return sl.getClass().getSimpleName().equals("PanelSlot");
    }

    private static boolean hints(int slot) {
        return ConsolePad.PADS.slot(slot).settings.showHints;
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        t++;
        int slot = pass == 0 ? 1 : 0;
        PlayerContext c = slot == 0 ? null : SecondaryPlayers.context(slot);
        if ((slot != 0 && (c == null || c.player == null)) || ConsolePad.PADS.slot(slot).device == null) { // sin P2 (o sin mando): solo P1
            t = 0;
            if (pass == 0) {
                pass = 1;
                return false;
            }
            pass = 0;
            return true;
        }
        var server = mc.getSingleplayerServer();
        ServerPlayer sp = server.getPlayerList().getPlayer(playerOf(mc, slot).getUUID());
        String who = "P" + (slot + 1) + " mando Bedrock";
        Screen screen = screenOf(mc, slot);
        // ---------------------------------------------------------------- supervivencia
        if (t == 1) {
            if (mc.screen != null && slot == 0) mc.setScreen(null);
            SecondaryTick.scriptActive = false;
            server.execute(() -> {
                saved = new ArrayList<>();
                for (ItemStack st : sp.getInventory().items) saved.add(st.copy());
                prevMode = sp.gameMode.getGameModeForPlayer();
                sp.setGameMode(GameType.SURVIVAL);
                for (int i = 0; i < sp.getInventory().items.size(); i++) sp.getInventory().items.set(i, ItemStack.EMPTY);
                sp.getInventory().items.set(9, new ItemStack(Items.DIRT, 8)); // hueco 9 del menu (arriba a la izquierda de la bolsa)
                sp.getInventory().items.set(0, new ItemStack(Items.COBBLESTONE, 5)); // hueco 36 del menu (barra)
                for (ItemEntity e : sp.serverLevel().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(30))) e.discard();
            });
        }
        if (t == 12) {
            if (slot == 0) mc.setScreen(new InventoryScreen(mc.player));
            else ContextSwitcher.run(c, () -> mc.setScreen(new InventoryScreen(c.player)));
        }
        if (t == 30 && screen instanceof InventoryScreen) {
            if (ConsoleCraft.bookVisible(screen)) in(slot, () -> ConsoleCraft.toggleBook(screen)); // sin libro: los huecos en su sitio
            double[] p = center(screen, 9);
            cursorTo(mc, slot, p[0], p[1]);
        }
        if (t == 34) sim(slot, 1 << PadState.DPAD_RIGHT);
        if (t == 38) sim(slot, 0);
        if (t == 46) {
            double[] cur = cursor(mc, slot), want = center(screen, 10);
            check(who + ": la cruceta derecha mueve la seleccion del hueco 9 al 10 (cursor " + (int) cur[0] + "," + (int) cur[1] + ", hueco " + (int) want[0] + "," + (int) want[1] + ")",
                    screen instanceof InventoryScreen && near(cur, want));
            double[] p = center(screen, 9);
            cursorTo(mc, slot, p[0], p[1]);
        }
        if (t == 50) sim(slot, 1 << PadState.A);
        if (t == 54) sim(slot, 0);
        if (t == 64) {
            ItemStack held = carried(mc, slot);
            check(who + ": A coge la pila de 8 de tierra (en el cursor " + held.getCount() + " " + held.getItem() + ")", held.is(Items.DIRT) && held.getCount() == 8);
            if (hints(slot)) check(who + ": con un objeto en el cursor la barra dice A Colocar, X Colocar uno, Y Soltar ('" + bar(slot) + "')",
                    barSays(screen, slot, PadState.A + ":Colocar|", PadState.Y + ":Soltar"));
            drops0 = InvPad.drops[slot];
            sim(slot, 1 << PadState.Y);
        }
        if (t == 68) sim(slot, 0);
        if (t == 80) server.execute(() -> {
            int n = 0;
            for (ItemEntity e : sp.serverLevel().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(8))) {
                if (!e.getItem().is(Items.DIRT)) continue;
                n += e.getItem().getCount();
                e.discard(); // si no, el jugador la vuelve a recoger y cae en el hueco 0 de la barra (falseaba el mover rapido)
            }
            droppedDirt = n;
        });
        if (t == 90) {
            check(who + ": Y con un objeto en el cursor lo suelta (cursor vacio=" + carried(mc, slot).isEmpty() + ", tierra en el inventario " + sp.getInventory().countItem(Items.DIRT)
                            + ", tierra en el suelo " + droppedDirt + ", soltados " + (InvPad.drops[slot] - drops0) + ")",
                    carried(mc, slot).isEmpty() && sp.getInventory().countItem(Items.DIRT) == 0 && droppedDirt == 8 && InvPad.drops[slot] == drops0 + 1
                            && screenOf(mc, slot) instanceof InventoryScreen);
            quickTries = 0;
        }
        if (t >= 90 && t <= 100 && screen instanceof InventoryScreen) { // el cursor de P1 es el raton real: se vuelve a poner sobre el hueco hasta soltar Y
            double[] p = center(screen, 36);
            cursorTo(mc, slot, p[0], p[1]);
        }
        if (t == 96) sim(slot, 1 << PadState.Y);
        if (t == 100) sim(slot, 0);
        if (t == 112) {
            int hot = sp.getInventory().items.get(0).getCount(), total = sp.getInventory().countItem(Items.COBBLESTONE);
            if (hot != 0 && total == 5 && carried(mc, slot).isEmpty() && ++quickTries < 3) { // no se pulso sobre el hueco (raton movido): otra vez
                ConsolePad.LOGGER.info("[autotest] {}: el mover rapido no se hizo (intento {}), se repite", who, quickTries);
                t = 90;
                return false;
            }
            check(who + ": Y sobre un objeto lo mueve rapido de la barra a la bolsa (hueco 0 de la barra " + hot + ", piedra " + total + ", intentos " + (quickTries + 1) + ")",
                    hot == 0 && total == 5 && carried(mc, slot).isEmpty());
            close(mc, slot);
            server.execute(() -> sp.setGameMode(GameType.CREATIVE));
        }
        // ---------------------------------------------------------------- creativo
        if (t == 130) {
            if (slot == 0) mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true));
            else ContextSwitcher.run(c, () -> mc.setScreen(new CreativeModeInventoryScreen(c.player, c.player.connection.enabledFeatures(), true)));
        }
        if (t == 140 && screen instanceof CreativeModeInventoryScreen) {
            in(slot, () -> {
                TabNav.select(screen, BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(CreativeModeTabs.BUILDING_BLOCKS));
                return 0;
            });
        }
        if (t == 150) {
            tab0 = in(slot, CreativeScreenAccessor::consolepad$selectedTab);
            tabNext = in(slot, () -> {
                var nav = TabNav.navTabs(screen);
                return nav.size() < 2 ? null : nav.get((nav.indexOf(tab0) + 1) % nav.size());
            });
            check(who + ": creativo abierto en la primera categoria", screen instanceof CreativeModeInventoryScreen && tab0.getType() == CreativeModeTab.Type.CATEGORY && tabNext != null);
            sim(slot, 1 << PadState.RB);
        }
        if (t == 154) sim(slot, 0);
        if (t == 162) {
            var now = in(slot, CreativeScreenAccessor::consolepad$selectedTab);
            check(who + ": RB pasa a la categoria siguiente del creativo (" + now.getDisplayName().getString() + ")", now == tabNext);
            sim(slot, 1 << PadState.LB);
        }
        if (t == 166) sim(slot, 0);
        if (t == 174) {
            var now = in(slot, CreativeScreenAccessor::consolepad$selectedTab);
            check(who + ": LB vuelve a la categoria anterior (" + now.getDisplayName().getString() + ")", now == tab0);
            mode0 = BedrockCompat.isCreative(screen) ? BedrockCompat.creativeMode(screen) : "";
            sim(slot, 1 << PadState.RT);
        }
        if (t == 178) sim(slot, 0);
        if (t == 186) {
            var now = in(slot, CreativeScreenAccessor::consolepad$selectedTab);
            if (BedrockCompat.isCreative(screen)) { // bedrockmenus: tres vistas arriba a la derecha (objetos, ambos, inventario)
                String want = AutoTest.ccNextMode(mode0, 1), mode = BedrockCompat.creativeMode(screen);
                check(who + ": bedrockmenus: RT pasa a la vista siguiente (" + mode0 + " -> " + mode + ", esperada " + want + ")", mode.equals(want));
            } else {
                check(who + ": RT pasa a la pestana del inventario (" + now.getType() + ")", now.getType() == CreativeModeTab.Type.INVENTORY);
            }
            sim(slot, 1 << PadState.LT);
        }
        if (t == 190) sim(slot, 0);
        if (t == 198) {
            var now = in(slot, CreativeScreenAccessor::consolepad$selectedTab);
            check(who + ": LT vuelve a la misma categoria (" + now.getDisplayName().getString() + ")" + (mode0.isEmpty() ? "" : " y a la vista " + mode0 + " (" + BedrockCompat.creativeMode(screen) + ")"),
                    now == tab0 && (mode0.isEmpty() || mode0.equals(BedrockCompat.creativeMode(screen))));
            var cs = (AbstractContainerScreen<?>) screen;
            List<Slot> list = InvPad.listSlots(cs);
            mark = list.isEmpty() ? null : center(screen, list.get(0));
            if (mark != null) cursorTo(mc, slot, mark[0], mark[1]);
        }
        if (t == 206) {
            if (hints(slot)) check(who + ": sobre la lista del creativo la barra dice A Coger uno, Y Coger pila ('" + bar(slot) + "')",
                    barSays(screen, slot, PadState.A + ":Coger uno", PadState.Y + ":Coger pila"));
            sim(slot, 1 << PadState.A);
        }
        if (t == 210) sim(slot, 0);
        if (t == 220) {
            ItemStack held = carried(mc, slot);
            check(who + ": A en la lista del creativo coge uno (" + held.getCount() + " " + held.getItem() + ")", mark != null && held.getCount() == 1);
            sim(slot, 1 << PadState.Y);
        }
        if (t == 224) sim(slot, 0);
        if (t == 234) {
            check(who + ": Y suelta el objeto del cursor en el creativo (vacio=" + carried(mc, slot).isEmpty() + ")", carried(mc, slot).isEmpty());
            if (mark != null) cursorTo(mc, slot, mark[0], mark[1]);
        }
        if (t == 238) sim(slot, 1 << PadState.Y);
        if (t == 242) sim(slot, 0);
        if (t == 252) {
            ItemStack held = carried(mc, slot);
            check(who + ": Y en la lista del creativo coge la pila (" + held.getCount() + " de " + held.getMaxStackSize() + ")", !held.isEmpty() && held.getCount() == held.getMaxStackSize());
            focus0 = InvPad.focusSwitches[slot];
            sim(slot, 1 << PadState.L3);
        }
        if (t == 256) sim(slot, 0);
        if (t == 266) {
            double[] cur = InvPad.lastFocus[slot].clone(); // destino de LS (el cursor de P1 es el raton real y puede moverse despues)
            boolean onInv = false;
            for (Slot sl : InvPad.inventorySlots((AbstractContainerScreen<?>) screen)) onInv |= near(cur, center(screen, sl));
            check(who + ": LS pasa el foco de la lista a la barra de objetos (destino " + (int) cur[0] + "," + (int) cur[1] + ")", onInv && InvPad.focusSwitches[slot] == focus0 + 1);
            sim(slot, 1 << PadState.L3);
        }
        if (t == 270) sim(slot, 0);
        if (t == 280) {
            double[] cur = InvPad.lastFocus[slot].clone();
            check(who + ": LS otra vez vuelve al mismo hueco de la lista (destino " + (int) cur[0] + "," + (int) cur[1] + ", hueco " + (mark == null ? "-" : (int) mark[0] + "," + (int) mark[1]) + ")",
                    mark != null && near(cur, mark) && InvPad.focusSwitches[slot] == focus0 + 2);
            sim(slot, 1 << PadState.Y); // suelta la pila
        }
        if (t == 284) sim(slot, 0);
        // ---------------------------------------------------------------- bedrockmenus, vista "ambos": la cruceta y la Y llegan a la bolsa del panel derecho
        if (t == 286 && BedrockCompat.isCreative(screen)) {
            in(slot, () -> { // bolsa, arriba a la izquierda; en creativo lo pone el cliente y lo manda al servidor (como la lista del creativo)
                ItemStack stone = new ItemStack(Items.STONE, 3);
                mc.player.inventoryMenu.getSlot(9).set(stone);
                mc.gameMode.handleCreativeModeItemAdd(stone, 9);
                BedrockCompat.setCreativeMode(screen, "BOTH");
                return 0;
            });
            panelTries = 0;
        }
        if (t == 296 && BedrockCompat.isCreative(screen)) {
            panelFrom = panelNext = null;
            var cs = (AbstractContainerScreen<?>) screen;
            Slot from = null;
            for (Slot sl : cs.getMenu().slots) if (sl.isActive() && isPanel(sl) && sl.getItem().is(Items.STONE)) from = sl;
            if (from != null) {
                for (Slot sl : cs.getMenu().slots) // el hueco de la derecha en la misma fila
                    if (sl.isActive() && isPanel(sl) && sl.y == from.y && sl.x > from.x && (panelNext == null || sl.x < panelNext[0] - cs.getGuiLeft() - 8)) panelNext = center(screen, sl);
                panelFrom = center(screen, from);
                cursorTo(mc, slot, panelFrom[0], panelFrom[1]);
            }
            panelSeen = false;
            if (!"BOTH".equals(BedrockCompat.creativeMode(screen))) { // region demasiado estrecha para los dos paneles
                ConsolePad.LOGGER.info("[autotest] {}: sin vista ambos en esta region ({}), no se prueba la bolsa del panel", who, BedrockCompat.creativeMode(screen));
                panelFrom = null;
            } else if (panelFrom == null || panelNext == null)
                check(who + ": bedrockmenus: vista ambos con la bolsa como huecos del menu (" + BedrockCompat.creativeMode(screen) + ", piedra en un hueco del panel " + (panelFrom != null) + ")", false);
        }
        boolean panelOk = BedrockCompat.isCreative(screen) && panelFrom != null && panelNext != null;
        if (panelOk && t == 300) sim(slot, 1 << PadState.DPAD_RIGHT);
        if (panelOk && t == 304) sim(slot, 0);
        if (panelOk && t > 300 && t <= 312) panelSeen |= near(cursor(mc, slot), panelNext); // basta con que llegue: el raton real de P1 puede moverlo despues
        if (panelOk && t == 312) {
            double[] cur = cursor(mc, slot);
            check(who + ": bedrockmenus: la cruceta derecha mueve la seleccion por la bolsa del panel derecho (cursor " + (int) cur[0] + "," + (int) cur[1] + ", hueco " + (int) panelNext[0] + "," + (int) panelNext[1] + ")", panelSeen);
        }
        if (panelOk && t >= 314 && t <= 322) cursorTo(mc, slot, panelFrom[0], panelFrom[1]);
        if (panelOk && t == 318) sim(slot, 1 << PadState.Y);
        if (panelOk && t == 322) sim(slot, 0);
        if (panelOk && t == 334) {
            int bag = sp.getInventory().items.get(9).getCount(), total = sp.getInventory().countItem(Items.STONE), hot = 0;
            for (int i = 0; i < 9; i++) if (sp.getInventory().items.get(i).is(Items.STONE)) hot += sp.getInventory().items.get(i).getCount();
            if (bag != 0 && ++panelTries < 3) {
                ConsolePad.LOGGER.info("[autotest] {}: el mover rapido del panel no se hizo (intento {}), se repite", who, panelTries);
                t = 313;
                return false;
            }
            check(who + ": bedrockmenus: Y sobre la bolsa del panel derecho la mueve rapido a la barra (bolsa " + bag + ", barra " + hot + ", piedra " + total + ")",
                    bag == 0 && hot == 3 && total == 3 && carried(mc, slot).isEmpty());
        }
        if (t == 340) {
            close(mc, slot);
            server.execute(() -> {
                for (int i = 0; i < sp.getInventory().items.size(); i++) sp.getInventory().items.set(i, saved.get(i).copy());
                sp.setGameMode(prevMode);
                for (ItemEntity e : sp.serverLevel().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(30))) e.discard();
            });
        }
        if (t == 356) {
            t = 0;
            if (pass == 0) {
                pass = 1;
                return false;
            }
            pass = 0;
            return true;
        }
        return false;
    }
}
