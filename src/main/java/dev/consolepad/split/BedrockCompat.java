package dev.consolepad.split;

import net.minecraft.client.gui.screens.Screen;

/**
 * Pantallas de inventario del mod bedrockmenus (aspecto de Minecraft for Windows). ConsolePad maneja el mando en ellas y bedrockmenus dibuja la barra
 * de botones ({@code PadBadges}); no hay dependencia de compilacion: se reconocen por el paquete y se llaman sus metodos publicos por reflexion.
 */
public final class BedrockCompat {
    private BedrockCompat() {}

    /** True si la pantalla es de bedrockmenus (entonces ConsolePad no dibuja su barra de ayuda ni sus fichas de pestanas). */
    public static boolean owns(Screen screen) {
        return screen != null && screen.getClass().getName().startsWith("dev.bedrockmenus.");
    }

    /** True si es el creativo de bedrockmenus (tres vistas arriba a la derecha: solo objetos, ambos, solo inventario). */
    public static boolean isCreative(Screen screen) {
        return owns(screen) && has(screen, "debugMode", String.class);
    }

    /** Vistas del creativo de bedrockmenus en el orden de sus pestanas de arriba a la derecha. */
    public static final String[] CREATIVE_MODES = {"CREATIVE", "BOTH", "INVENTORY"};

    /** Vista actual del creativo de bedrockmenus ("CREATIVE", "BOTH" o "INVENTORY"). */
    public static String creativeMode(Screen screen) {
        if (!Boolean.TRUE.equals(call(screen, "creativeVisible"))) return "INVENTORY";
        return Boolean.TRUE.equals(call(screen, "twoPanels")) ? "BOTH" : "CREATIVE";
    }

    public static void setCreativeMode(Screen screen, String mode) {
        try {
            screen.getClass().getMethod("debugMode", String.class).invoke(screen, mode);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    /** Abre o cierra el libro del inventario de bedrockmenus (no tiene el boton verde de vanilla); false si la pantalla no sabe. */
    public static boolean setBookOpen(Screen screen, boolean open) {
        try {
            screen.getClass().getMethod("setBookOpen", boolean.class).invoke(screen, open);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Al arrancar: si esta bedrockmenus, le dice cuando un jugador juega con mando (para que su barra de botones no dependa de que el raton
     * no se mueva: el cursor de ConsolePad lo mueve el propio mando). Sin bedrockmenus no hace nada.
     */
    public static void install() {
        try {
            Class<?> c = Class.forName("dev.bedrockmenus.BedrockMenus", false, BedrockCompat.class.getClassLoader());
            c.getField("padSource").set(null, (java.util.function.BooleanSupplier) BedrockCompat::padShown);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
    }

    /** True si el jugador del contexto actual (P1 si no hay) juega con mando. */
    static boolean padShown() {
        PlayerContext ctx = ContextSwitcher.current();
        int slot = ctx == null ? 0 : ctx.slotIndex;
        if (slot == 0 && SplitSettings.p1Keyboard()) return false;
        if (dev.consolepad.ConsolePad.PADS == null) return false;
        var ps = dev.consolepad.ConsolePad.PADS.slot(slot);
        return ps != null && ps.device != null;
    }

    /**
     * Las pantallas de los jugadores extra no pasan por {@code ScreenEvent.Opening} (ConsolePad las coloca a mano): aqui se cambian el inventario
     * y el creativo de vanilla por los de bedrockmenus, como bedrockmenus hace con los de P1. Sin bedrockmenus devuelve la misma pantalla.
     */
    public static Screen replace(Screen screen) {
        if (screen == null) return null;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return screen;
        try {
            ClassLoader cl = BedrockCompat.class.getClassLoader();
            if (screen.getClass() == net.minecraft.client.gui.screens.inventory.InventoryScreen.class) {
                Class<?> c = Class.forName("dev.bedrockmenus.screen.BedrockInventoryScreen", true, cl);
                return (Screen) c.getConstructor(net.minecraft.world.entity.player.Player.class).newInstance(mc.player);
            }
            if (screen.getClass() == net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class) {
                Class<?> c = Class.forName("dev.bedrockmenus.screen.BedrockCreativeScreen", true, cl);
                boolean op = mc.options.operatorItemsTab().get() && mc.player.canUseGameMasterBlocks();
                return (Screen) c.getConstructor(net.minecraft.client.player.LocalPlayer.class, net.minecraft.world.flag.FeatureFlagSet.class, boolean.class)
                        .newInstance(mc.player, mc.player.connection.enabledFeatures(), op);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
        return screen;
    }

    /** Veces que bedrockmenus ha dibujado su barra de mando ({@code PadBadges.barFrames}), o -1 sin bedrockmenus (pruebas). */
    public static int barFrames() {
        try {
            return Class.forName("dev.bedrockmenus.screen.PadBadges", false, BedrockCompat.class.getClassLoader()).getField("barFrames").getInt(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return -1;
        }
    }

    private static boolean has(Screen screen, String name, Class<?>... args) {
        try {
            screen.getClass().getMethod(name, args);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static Object call(Screen screen, String name) {
        try {
            return screen.getClass().getMethod(name).invoke(screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
