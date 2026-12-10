package dev.consolepad.split;

import dev.consolepad.ConsolePad;

import java.lang.reflect.Field;

/**
 * Compatibilidad con Entity Culling. Todo lo que decide lo decide con la camara de P1 (su hilo de ocultado no ve el contexto de los demas jugadores):
 * <ul>
 *   <li>"tickCulling" se salta el tick de las entidades que cree que no se ven: congelaba a los jugadores y animales que solo ve otro jugador (no
 *       mueven las piernas, sin particulas de pisada).</li>
 *   <li>El ocultado de dibujo ("skipEntityCulling" / "skipBlockEntityCulling" en falso) escondia en la vista de P2-P4 lo que P1 no ve, y como cambia
 *       segun P1 se mueve, mobs, jugadores y cofres aparecian y desaparecian (se veian "a pocos FPS").</li>
 * </ul>
 * Mientras haya jugadores extra se apagan las tres cosas y al volver a un jugador se deja como estaba. Por reflexion: no hay dependencia de compilacion.
 */
public final class EntityCullingCompat {
    /** Campo de la config y valor que se fuerza con pantalla dividida. */
    private record Forced(String name, boolean value) {}

    private static final Forced[] FORCED = {
            new Forced("tickCulling", false),
            new Forced("skipEntityCulling", true),
            new Forced("skipBlockEntityCulling", true),
    };

    private static boolean tried;
    private static Object config;
    private static final Field[] fields = new Field[FORCED.length];
    /** Valores del usuario guardados mientras se fuerzan; null si no se han tocado. */
    private static boolean[] saved;

    private EntityCullingCompat() {}

    private static boolean present() {
        if (!tried) {
            tried = true;
            try {
                Class<?> base = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
                Field inst = base.getDeclaredField("instance");
                inst.setAccessible(true);
                Object mod = inst.get(null);
                Field cfg = base.getField("config"); // publico, en la clase madre (EntityCullingVersionlessBase)
                config = mod == null ? null : cfg.get(mod);
                if (config != null) {
                    for (int i = 0; i < FORCED.length; i++) {
                        try {
                            Field f = config.getClass().getDeclaredField(FORCED[i].name());
                            f.setAccessible(true);
                            fields[i] = f;
                        } catch (NoSuchFieldException e) {
                            fields[i] = null; // otra version del mod: se fuerza lo que exista
                        }
                    }
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                config = null;
            }
        }
        if (config == null) return false;
        for (Field f : fields) {
            if (f != null) return true;
        }
        return false;
    }

    /** Una vez por tick del cliente: con jugadores extra fuerza los valores de {@link #FORCED} y los devuelve al quedarse solo P1. */
    public static void tick(boolean split) {
        if (!present()) return;
        try {
            if (split && saved == null) {
                saved = new boolean[FORCED.length];
                StringBuilder changed = new StringBuilder();
                for (int i = 0; i < FORCED.length; i++) {
                    if (fields[i] == null) continue;
                    saved[i] = fields[i].getBoolean(config);
                    if (saved[i] != FORCED[i].value()) {
                        fields[i].setBoolean(config, FORCED[i].value());
                        changed.append(changed.isEmpty() ? "" : ", ").append(FORCED[i].name()).append('=').append(FORCED[i].value());
                    }
                }
                if (!changed.isEmpty()) {
                    ConsolePad.LOGGER.info("[compat] Entity Culling: {} mientras hay pantalla dividida (decide con la camara de P1)", changed);
                }
            } else if (!split && saved != null) {
                for (int i = 0; i < FORCED.length; i++) {
                    if (fields[i] != null) fields[i].setBoolean(config, saved[i]);
                }
                saved = null;
            }
        } catch (IllegalAccessException e) {
            config = null;
        }
    }

    private static Boolean read(int i) {
        if (!present() || fields[i] == null) return null;
        try {
            return fields[i].getBoolean(config);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    /** Pruebas: si el tickCulling de Entity Culling esta encendido ahora (null si el mod no esta). */
    public static Boolean tickCullingNow() {
        return read(0);
    }

    /** Pruebas: si el ocultado de dibujo de entidades de Entity Culling esta saltado ahora (null si el mod no esta). */
    public static Boolean skipEntityCullingNow() {
        return read(1);
    }
}
