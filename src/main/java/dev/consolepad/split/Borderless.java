package dev.consolepad.split;

/**
 * Pantalla completa sin bordes ("borderlessFullscreen" en split.json, encendida por defecto): F11 pone la ventana sin bordes sobre su monitor
 * en lugar de la pantalla completa exclusiva. Lo hace {@code WindowBorderlessMixin}.
 */
public final class Borderless {
    /** true mientras la ventana esta en pantalla completa sin bordes. */
    public static volatile boolean active;

    private Borderless() {}

    public static boolean enabled() {
        return SplitSettings.borderlessFullscreen();
    }
}
