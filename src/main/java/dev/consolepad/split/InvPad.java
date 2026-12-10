package dev.consolepad.split;

import dev.consolepad.mixin.ContainerScreenInvoker;
import dev.consolepad.mixin.CreativeScreenAccessor;
import dev.consolepad.pad.PadState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Mando en los inventarios como en Minecraft for Windows (docs de bedrockmenus, referencia-bedrock.md, seccion "Inventario"), para P1 y los extra:
 * <ul>
 * <li>LS (pulsar): cambia el foco entre la lista (libro de recetas o lista del creativo) y el inventario; con el libro cerrado lo abre.</li>
 * <li>LT/RT: pestanas de arriba a la derecha (supervivencia: con o sin libro; creativo: objetos o inventario, y en bedrockmenus las tres vistas).</li>
 * <li>Y con un objeto en el cursor: lo suelta (lo tira fuera).</li>
 * </ul>
 * LB/RB (categorias) siguen en {@link TabNav} y {@link ConsoleCraft}; A, X, el mover rapido de Y y la pila del creativo (Y = mover rapido de vanilla
 * sobre la lista) los hace el clic normal. Estado por jugador (slot 0 a 3).
 */
public final class InvPad {
    /** Mueve el cursor del jugador a un punto de la pantalla (unidades de la pantalla). */
    public interface Cursor {
        void move(double x, double y);
    }

    private static final int[] LAST_INV = {-1, -1, -1, -1}, LAST_LIST = {-1, -1, -1, -1};
    private static final boolean[] PENDING_LIST = new boolean[4];
    private static final CreativeModeTab[] LAST_ITEM_TAB = new CreativeModeTab[4];
    /** Contadores para las pruebas: soltados con Y, cambios de foco con LS y cambios de pestana con LT/RT. */
    public static final int[] drops = new int[4], focusSwitches = new int[4], topTabs = new int[4];
    /** Ultimo punto al que LS llevo el cursor de cada jugador (pruebas: el cursor de P1 es el raton real y puede moverse despues). */
    public static final double[][] lastFocus = new double[4][2];

    private InvPad() {}

    /** Entrada de una pantalla de contenedor, una vez por fotograma. Devuelve los botones gastados (bits de PadState: A o Y). */
    public static int handle(Minecraft mc, Screen screen, PadState s, int slot, double cx, double cy, Cursor cursor) {
        if (!(screen instanceof AbstractContainerScreen<?> c) || slot < 0 || slot > 3) return 0;
        int used = 0;
        if (PENDING_LIST[slot]) { // el libro se abrio con LS en el fotograma anterior: el foco va a la primera receta
            PENDING_LIST[slot] = false;
            focusList(screen, cursor);
        }
        if (s.pressed(PadState.L3)) {
            final int who = slot;
            final Cursor inner = cursor;
            switchFocus(c, slot, cx, cy, (x, y) -> {
                lastFocus[who][0] = x;
                lastFocus[who][1] = y;
                inner.move(x, y);
            });
        }
        int dir = s.pressed(PadState.LT) ? -1 : s.pressed(PadState.RT) ? 1 : 0;
        if (dir != 0) topTab(c, slot, dir, cursor);
        if (s.pressed(PadState.Y) && !c.getMenu().getCarried().isEmpty()) {
            drop(mc, c);
            drops[slot]++;
            used |= 1 << PadState.Y;
        }
        // Creativo de bedrockmenus: su clic izquierdo sobre una familia de la lista la despliega; con mando A coge uno (como en Windows), asi que el
        // clic se manda directo al hueco, como un clic de vanilla en la lista.
        if (s.pressed(PadState.A) && BedrockCompat.isCreative(c) && c.getMenu().getCarried().isEmpty()) {
            Slot hov = c.getSlotUnderMouse();
            if (isPicker(hov) && hov.hasItem()) {
                ((ContainerScreenInvoker) c).consolepad$slotClicked(hov, hov.index, 0, ClickType.PICKUP);
                used |= 1 << PadState.A;
            }
        }
        return used;
    }

    // ------------------------------------------------------------------ Y: soltar

    /** Tira lo que lleva el cursor, como un clic fuera de la ventana. */
    private static void drop(Minecraft mc, AbstractContainerScreen<?> c) {
        if (c instanceof CreativeModeInventoryScreen) { // el creativo solo tira con un clic fuera de verdad (hasClickedOutside): se hace a mano como vanilla
            ItemStack carried = c.getMenu().getCarried();
            if (mc.player == null || mc.gameMode == null) return;
            mc.player.drop(carried, true);
            mc.gameMode.handleCreativeModeItemDrop(carried);
            c.getMenu().setCarried(ItemStack.EMPTY);
            return;
        }
        ((ContainerScreenInvoker) c).consolepad$slotClicked(null, -999, 0, ClickType.PICKUP);
    }

    // ------------------------------------------------------------------ LT/RT: pestanas de arriba a la derecha

    private static void topTab(AbstractContainerScreen<?> c, int slot, int dir, Cursor cursor) {
        if (BedrockCompat.isCreative(c)) {
            String[] modes = BedrockCompat.CREATIVE_MODES;
            int i = java.util.Arrays.asList(modes).indexOf(BedrockCompat.creativeMode(c));
            BedrockCompat.setCreativeMode(c, modes[Math.floorMod(i + dir, modes.length)]);
            topTabs[slot]++;
            return;
        }
        if (c instanceof CreativeModeInventoryScreen) { // dos vistas en vanilla: la categoria de objetos y el inventario de supervivencia
            CreativeModeTab now = CreativeScreenAccessor.consolepad$selectedTab();
            CreativeModeTab inv = BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(CreativeModeTabs.INVENTORY);
            if (now.getType() == CreativeModeTab.Type.INVENTORY) {
                CreativeModeTab back = LAST_ITEM_TAB[slot];
                List<CreativeModeTab> tabs = TabNav.navTabs(c);
                if (back == null || !tabs.contains(back)) back = tabs.isEmpty() ? null : tabs.get(0);
                if (back != null) TabNav.select(c, back);
            } else {
                LAST_ITEM_TAB[slot] = now;
                TabNav.select(c, inv);
            }
            TabNav.lastPadTabNanos = System.nanoTime();
            topTabs[slot]++;
            return;
        }
        if (ConsoleCraft.applies(c)) { // con o sin libro de recetas; el cursor sigue sobre el mismo hueco aunque el panel se mueva
            Slot hov = c.getSlotUnderMouse();
            if (ConsoleCraft.toggleBook(c)) topTabs[slot]++;
            if (hov != null && hov.isActive()) cursor.move(c.getGuiLeft() + hov.x + 8, c.getGuiTop() + hov.y + 8);
        }
    }

    // ------------------------------------------------------------------ LS: foco entre la lista y el inventario

    private static void switchFocus(AbstractContainerScreen<?> c, int slot, double cx, double cy, Cursor cursor) {
        if (ConsoleCraft.applies(c)) {
            if (!ConsoleCraft.bookVisible(c)) {
                Slot hov = c.getSlotUnderMouse();
                if (hov != null && isInventory(hov)) LAST_INV[slot] = hov.index;
                if (ConsoleCraft.toggleBook(c)) PENDING_LIST[slot] = true;
                focusSwitches[slot]++;
                return;
            }
            if (ConsoleCraft.inBook(c, cx, cy)) { // en el libro: al inventario (si el libro tapa el panel, region estrecha, se cierra antes)
                if (ConsoleCraft.bookCovers(c)) ConsoleCraft.toggleBook(c);
                moveTo(c, pick(inventorySlots(c), LAST_INV[slot]), cursor);
            } else {
                Slot hov = c.getSlotUnderMouse();
                if (hov != null) LAST_INV[slot] = hov.index;
                focusList(c, cursor);
            }
            focusSwitches[slot]++;
            return;
        }
        List<Slot> list = listSlots(c), inv = inventorySlots(c);
        if (list.isEmpty() || inv.isEmpty()) return;
        Slot hov = c.getSlotUnderMouse();
        boolean inList = hov != null ? list.contains(hov) : cy < top(inv);
        if (hov != null) {
            if (inList) LAST_LIST[slot] = hov.index;
            else LAST_INV[slot] = hov.index;
        }
        moveTo(c, inList ? pick(inv, LAST_INV[slot]) : pick(list, LAST_LIST[slot]), cursor);
        focusSwitches[slot]++;
    }

    /** Cursor a la primera receta del libro (o a la primera categoria si la pagina no tiene recetas). */
    private static void focusList(Screen screen, Cursor cursor) {
        if (!ConsoleCraft.bookVisible(screen)) return;
        List<RecipeButton> rs = ConsoleCraft.visibleRecipes(screen);
        if (!rs.isEmpty()) {
            RecipeButton b = rs.get(0);
            cursor.move(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
            return;
        }
        var tabs = ConsoleCraft.visibleTabs(screen);
        if (!tabs.isEmpty()) cursor.move(tabs.get(0).getX() + tabs.get(0).getWidth() / 2.0, tabs.get(0).getY() + tabs.get(0).getHeight() / 2.0);
    }

    private static void moveTo(AbstractContainerScreen<?> c, Slot target, Cursor cursor) {
        if (target != null) cursor.move(c.getGuiLeft() + target.x + 8, c.getGuiTop() + target.y + 8);
    }

    /** Hueco de la lista del creativo (el contenedor de vanilla que comparten todas las pantallas del creativo, tambien las de bedrockmenus). */
    public static boolean isPicker(Slot slot) {
        return slot != null && slot.container == CreativeScreenAccessor.consolepad$container();
    }

    private static boolean isInventory(Slot slot) {
        return slot.container instanceof Inventory && slot.getContainerSlot() < 36; // sin armadura ni otra mano
    }

    /** Huecos de la lista del creativo que se ven. */
    public static List<Slot> listSlots(AbstractContainerScreen<?> c) {
        List<Slot> out = new ArrayList<>();
        for (Slot sl : c.getMenu().slots) if (sl.isActive() && isPicker(sl)) out.add(sl);
        return out;
    }

    /** Huecos del inventario del jugador (bolsa y barra) que se ven. */
    public static List<Slot> inventorySlots(AbstractContainerScreen<?> c) {
        List<Slot> out = new ArrayList<>();
        for (Slot sl : c.getMenu().slots) if (sl.isActive() && isInventory(sl)) out.add(sl);
        return out;
    }

    private static int top(List<Slot> group) {
        int y = Integer.MAX_VALUE;
        for (Slot sl : group) y = Math.min(y, sl.y);
        return y;
    }

    /** El hueco recordado si sigue en el grupo; si no, el de arriba a la izquierda. */
    private static Slot pick(List<Slot> group, int remembered) {
        Slot best = null;
        for (Slot sl : group) {
            if (sl.index == remembered) return sl;
            if (best == null || sl.y < best.y || (sl.y == best.y && sl.x < best.x)) best = sl;
        }
        return best;
    }

    /** True si el cursor esta en la lista (libro de recetas o lista del creativo): para el texto de LS en la barra de ayuda. */
    public static boolean cursorInList(AbstractContainerScreen<?> c, int slot) {
        if (ConsoleCraft.applies(c)) return ConsoleCraft.bookVisible(c) && ConsoleCraft.hovering(slot);
        return isPicker(c.getSlotUnderMouse());
    }
}
