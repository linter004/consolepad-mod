package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.client.PadDriver;
import dev.consolepad.mixin.MouseHandlerInvoker;
import dev.consolepad.pad.PadManager;
import dev.consolepad.pad.PadState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Creativo con mando (casilla 49): el jugador coge un objeto de la lista con A y lo deja con A en la barra rapida y, con bedrockmenus en la vista
 * "ambos", en la bolsa del panel derecho. Se mira en el servidor que el objeto llego. Primero P2, despues P1.
 */
public final class CreativePlaceTest {
    private static int t, pass;
    private static GameType prevMode;
    private static List<ItemStack> saved;
    private static ItemStack picked = ItemStack.EMPTY;
    private static String mode0;

    private CreativePlaceTest() {}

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

    private static void cursorAt(Minecraft mc, int slot, Slot sl) {
        var screen = (AbstractContainerScreen<?>) screenOf(mc, slot);
        double x = screen.getGuiLeft() + sl.x + 8, y = screen.getGuiTop() + sl.y + 8;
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

    /** Hueco del menu del creativo que muestra el hueco {@code target} del menu del jugador (barra: 45 + i; panel de bedrockmenus: su campo target). */
    private static Slot slotFor(AbstractContainerScreen<?> s, int target) {
        for (Slot sl : s.getMenu().slots) {
            try {
                var f = sl.getClass().getDeclaredField("target");
                f.setAccessible(true);
                if (f.get(sl) instanceof Integer i && i == target) return sl;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static Slot firstPicker(AbstractContainerScreen<?> s) {
        for (int i = 0; i < Math.min(45, s.getMenu().slots.size()); i++) {
            Slot sl = s.getMenu().slots.get(i);
            if (sl.hasItem() && sl.isActive()) return sl;
        }
        return null;
    }

    private static <T> T in(Minecraft mc, int slot, java.util.function.Supplier<T> f) {
        if (slot == 0) return f.get();
        Object[] out = new Object[1];
        ContextSwitcher.run(SecondaryPlayers.context(slot), () -> out[0] = f.get());
        @SuppressWarnings("unchecked") T r = (T) out[0];
        return r;
    }

    /** Una vez por tick; true cuando ha terminado. */
    public static boolean run(Minecraft mc) {
        t++;
        int slot = pass == 0 ? 1 : 0;
        PlayerContext c = SecondaryPlayers.context(1);
        if (c == null || c.player == null || ConsolePad.PADS.slot(slot).device == null) {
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
        String who = "P" + (slot + 1);
        if (t == 1) {
            if (slot == 0) mc.setScreen(null);
            else ContextSwitcher.run(c, () -> mc.setScreen(null));
            SecondaryTick.scriptActive = false;
            server.execute(() -> {
                saved = new ArrayList<>();
                for (ItemStack st : sp.getInventory().items) saved.add(st.copy());
                prevMode = sp.gameMode.getGameModeForPlayer();
                sp.setGameMode(GameType.CREATIVE);
                for (int i = 0; i < sp.getInventory().items.size(); i++) sp.getInventory().items.set(i, ItemStack.EMPTY);
            });
        }
        if (t == 15) {
            if (slot == 0) mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true));
            else ContextSwitcher.run(c, () -> mc.setScreen(new CreativeModeInventoryScreen(c.player, c.player.connection.enabledFeatures(), true)));
        }
        if (t == 30 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s) {
            if (BedrockCompat.isCreative(s)) {
                mode0 = BedrockCompat.creativeMode(s);
                in(mc, slot, () -> {
                    BedrockCompat.setCreativeMode(s, "BOTH");
                    return 0;
                });
            }
        }
        // 1) A en la lista coge, A en el hueco 2 de la barra deja
        if (t == 40 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s) { // la lista del creativo es por jugador: se lee en su contexto
            Slot p = in(mc, slot, () -> firstPicker(s));
            if (p != null) {
                picked = in(mc, slot, () -> p.getItem().copy());
                cursorAt(mc, slot, p);
            }
        }
        if (t == 45) sim(slot, 1 << PadState.A);
        if (t == 49) sim(slot, 0);
        if (t == 60 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s) {
            ItemStack carried = playerOf(mc, slot).containerMenu.getCarried();
            Settings2Test.check(who + ": creativo: A en la lista coge " + picked.getItem() + " (en el cursor " + carried.getItem() + ")", !picked.isEmpty() && ItemStack.isSameItem(carried, picked));
            Slot hb = slotFor(s, 38); // barra rapida, hueco 2 (indice 38 del menu del jugador)
            if (hb == null && s.getMenu().slots.size() > 47) hb = s.getMenu().slots.get(47);
            if (hb != null) cursorAt(mc, slot, hb);
        }
        if (t == 65) sim(slot, 1 << PadState.A);
        if (t == 69) sim(slot, 0);
        if (t == 90) {
            ItemStack srv = sp.getInventory().items.get(2);
            ItemStack carried = playerOf(mc, slot).containerMenu.getCarried();
            Settings2Test.check(who + ": creativo: A en la barra rapida deja el objeto (servidor hueco 2: " + srv + ", en el cursor " + carried + ")",
                    ItemStack.isSameItem(srv, picked) && carried.isEmpty());
        }
        // 2) con bedrockmenus en "ambos": A en la lista coge, A en la bolsa (hueco 9 del inventario) deja
        if (t == 95 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s) {
            Slot p = in(mc, slot, () -> firstPicker(s));
            if (p != null) cursorAt(mc, slot, p);
        }
        if (t == 100) sim(slot, 1 << PadState.A);
        if (t == 104) sim(slot, 0);
        if (t == 115 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s) {
            Slot bag = slotFor(s, 9);
            if (bag != null) cursorAt(mc, slot, bag);
            else if (BedrockCompat.isCreative(s)) Settings2Test.check(who + ": creativo: la vista 'ambos' tiene el hueco 9 de la bolsa", false);
        }
        if (t == 120 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s && slotFor(s, 9) != null) sim(slot, 1 << PadState.A);
        if (t == 124) sim(slot, 0);
        if (t == 145 && screenOf(mc, slot) instanceof AbstractContainerScreen<?> s && slotFor(s, 9) != null) {
            ItemStack srv = sp.getInventory().items.get(9);
            ItemStack carried = playerOf(mc, slot).containerMenu.getCarried();
            Settings2Test.check(who + ": creativo: A en la bolsa del panel derecho deja el objeto (servidor hueco 9: " + srv + ", en el cursor " + carried + ")",
                    ItemStack.isSameItem(srv, picked) && carried.isEmpty());
        }
        if (t == 150) {
            if (screenOf(mc, slot) instanceof Screen s && mode0 != null && BedrockCompat.isCreative(s)) in(mc, slot, () -> {
                BedrockCompat.setCreativeMode(s, mode0);
                return 0;
            });
            playerOf(mc, slot).containerMenu.setCarried(ItemStack.EMPTY);
            if (slot == 0) {
                if (mc.screen != null) mc.screen.onClose();
            } else {
                ContextSwitcher.run(c, () -> {
                    if (mc.screen != null) mc.screen.onClose();
                });
            }
        }
        if (t == 165) {
            server.execute(() -> {
                for (int i = 0; i < sp.getInventory().items.size(); i++) sp.getInventory().items.set(i, saved.get(i).copy());
                sp.setGameMode(prevMode);
                for (ItemEntity e : sp.serverLevel().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(30))) e.discard();
            });
        }
        if (t == 180) {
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
