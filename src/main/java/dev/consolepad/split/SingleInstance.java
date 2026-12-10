package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Aviso de juego repetido: si ya hay otro Minecraft con ConsolePad abierto desde la misma carpeta, los dos se reparten CPU y GPU (cada uno a la mitad de
 * FPS) y los dos leen los mandos. Paso jugando: un juego viejo seguia abierto detras y la pantalla dividida iba a 25 FPS. Se toma un cerrojo de archivo en
 * la carpeta del juego al arrancar; si otro lo tiene, se avisa con una notificacion (no se cierra nada). El cerrojo lo suelta el sistema al salir.
 */
public final class SingleInstance {
    private static boolean checked, other, shown;
    @SuppressWarnings("unused") private static FileChannel channel; // abierto mientras dure el juego
    @SuppressWarnings("unused") private static FileLock lock;
    /** Pruebas: cuantas veces se ha mostrado el aviso. */
    public static int warnings;

    private SingleInstance() {}

    /** True si otro juego tiene el cerrojo de esta carpeta. */
    public static boolean otherRunning() {
        check();
        return other;
    }

    private static void check() {
        if (checked) return;
        checked = true;
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("consolepad-instance.lock");
        try {
            channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            lock = channel.tryLock();
            other = lock == null;
        } catch (IOException | java.nio.channels.OverlappingFileLockException e) {
            other = true;
        }
        if (other) ConsolePad.LOGGER.warn("[split] Ya hay otro Minecraft con ConsolePad abierto en esta carpeta: los dos se reparten el rendimiento y los mandos");
    }

    /** Una vez por tick del cliente: muestra el aviso una vez, en el titulo o al entrar en un mundo (nunca en el autotest). */
    public static void tick(Minecraft mc) {
        if (shown || AutoTest.running() || ShotsTest.ENABLED) return;
        if (mc.screen == null && mc.level == null) return; // aun cargando
        if (!otherRunning()) {
            shown = true;
            return;
        }
        shown = true;
        warnings++;
        SystemToast.add(mc.getToasts(), new SystemToast.SystemToastId(15000L), I18n.lit("Hay otro Minecraft abierto"),
                I18n.lit("Cierra uno: los dos se reparten los FPS y los mandos"));
    }
}
