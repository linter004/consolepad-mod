package dev.consolepad.split;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.consolepad.ConsolePad;
import dev.consolepad.pad.PadAction;
import dev.consolepad.pad.PadSettings;
import dev.consolepad.pad.PadState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Rueda de acciones rapidas de cada jugador: mantener el boton de la rueda (cruceta izquierda por defecto) la abre en su region, el stick derecho elige una
 * entrada (la camara no gira mientras esta abierta) y soltar el boton la ejecuta como un comando del propio jugador ("/time set day"...). Si no se eligio
 * nada, soltar la cierra sin hacer nada. Las entradas son las de config/consolepad/wheel.json ([{"label": "Dia", "command": "time set day"}, ...], hasta 8):
 * se crea con unas por defecto y se puede editar a mano. Los comandos necesitan permiso, como en el chat (en un mundo de un jugador, trucos activados).
 */
public final class QuickWheel {
    public record Entry(String label, String command) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int MAX_ENTRIES = 8;
    private static volatile List<Entry> entries;

    private static final boolean[] OPEN = new boolean[4];
    private static final int[] SELECTED = {-1, -1, -1, -1};
    private static final int[] SWALLOW = new int[4];

    /** True si el boton esta retenido por la rueda (la acaba de cancelar y sigue pulsado). Se libera al soltarlo. */
    public static boolean swallowed(int slot, int code, PadState s) {
        if (slot < 0 || slot > 3 || (SWALLOW[slot] & (1 << code)) == 0) return false;
        if (s.isDown(code)) return true;
        SWALLOW[slot] &= ~(1 << code);
        return false;
    }
    private static final float[] HELD = new float[4];
    /** Pagina de la rueda abierta de cada jugador (0 = sus entradas, 1 = gestos, marca y dar objeto). */
    private static final int[] PAGE = new int[4];
    /** Pruebas: false = la rueda solo tiene sus entradas (una pagina), como antes de existir la de gestos. */
    private static volatile boolean builtinPage = true;
    /** Cuantos comandos ha ejecutado la rueda de cada jugador y el ultimo (diagnostico y pruebas). */
    public static final int[] executed = new int[4];
    public static final String[] lastCommand = {"", "", "", ""};

    private QuickWheel() {}

    /** Pruebas: las entradas de fabrica en el idioma activo. */
    public static List<Entry> defaultEntriesForTest() {
        return defaults();
    }

    private static List<Entry> defaults() {
        List<Entry> l = new ArrayList<>();
        l.add(new Entry(I18n.tr("Día"), "time set day"));
        l.add(new Entry(I18n.tr("Despejar"), "weather clear"));
        l.add(new Entry(I18n.tr("Noche"), "time set night"));
        l.add(new Entry(I18n.tr("Ir con alguien"), "tp @s @a[sort=furthest,limit=1,distance=0.01..]"));
        l.add(new Entry(I18n.tr("Supervivencia"), "gamemode survival"));
        l.add(new Entry(I18n.tr("Curarme"), "effect give @s minecraft:instant_health 1 10 true"));
        l.add(new Entry(I18n.tr("Creativo"), "gamemode creative"));
        l.add(new Entry(I18n.tr("Traer a alguien"), "tp @a[sort=furthest,limit=1,distance=0.01..] @s"));
        return l;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("consolepad").resolve("wheel.json");
    }

    /** Las entradas de la rueda (se leen una vez; se crea el archivo con las de fabrica si no existe). */
    public static List<Entry> entries() {
        List<Entry> e = entries;
        if (e != null) return e;
        Path path = file();
        List<Entry> loaded = null;
        if (Files.isRegularFile(path)) {
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                List<Entry> read = GSON.fromJson(r, new TypeToken<List<Entry>>() {}.getType());
                if (read != null) {
                    loaded = new ArrayList<>();
                    for (Entry en : read) {
                        if (en != null && en.label() != null && en.command() != null && !en.command().isBlank() && loaded.size() < MAX_ENTRIES) loaded.add(en);
                    }
                    if (loaded.isEmpty()) loaded = null;
                }
            } catch (IOException | RuntimeException ex) {
                ConsolePad.LOGGER.warn("No se pudo leer {} ({}); se usan las entradas de fabrica", path, ex.toString());
            }
        }
        boolean fresh = loaded == null;
        if (fresh) loaded = defaults();
        entries = loaded;
        if (fresh && !Files.isRegularFile(path)) {
            try {
                Files.createDirectories(path.getParent());
                try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                    GSON.toJson(loaded, w);
                }
            } catch (IOException | RuntimeException ex) {
                ConsolePad.LOGGER.warn("No se pudo guardar {}: {}", path, ex.toString());
            }
        }
        return loaded;
    }

    /** Las entradas que usa un jugador: las suyas si las ha cambiado, si no las comunes. */
    public static List<Entry> listFor(PadSettings cfg) {
        if (cfg != null && cfg.wheel != null && !cfg.wheel.isEmpty()) {
            List<Entry> out = new ArrayList<>();
            for (PadSettings.WheelEntry e : cfg.wheel) {
                if (e != null && e.label != null && e.command != null && !e.command.isBlank() && out.size() < MAX_ENTRIES) out.add(new Entry(e.label, e.command));
            }
            if (!out.isEmpty()) return out;
        }
        return entries();
    }

    /** Pruebas: sustituye las entradas sin tocar el archivo (null = volver a leerlas). */
    public static void setEntriesForTest(List<Entry> list) {
        entries = list;
        builtinPage = list == null;
    }

    /** Cuantas paginas tiene la rueda (2 con la de gestos). */
    public static int pageCount() {
        return builtinPage ? 2 : 1;
    }

    public static int page(int slot) {
        return slot >= 0 && slot < 4 ? PAGE[slot] : 0;
    }

    /** Las entradas que se ven ahora en la rueda del jugador (segun su pagina). */
    public static List<Entry> shown(int slot, PadSettings cfg) {
        return builtinPage && PAGE[slot] == 1 ? Coop.wheelEntries() : listFor(cfg);
    }

    /** Pruebas y LB/RB: cambia de pagina de la rueda abierta. */
    public static void turnPage(int slot, int dir) {
        if (!OPEN[slot] || pageCount() < 2) return;
        PAGE[slot] = Math.floorMod(PAGE[slot] + dir, pageCount());
        SELECTED[slot] = -1;
    }

    public static boolean isOpen(int slot) {
        return slot >= 0 && slot < 4 && OPEN[slot];
    }

    public static int selected(int slot) {
        return SELECTED[slot];
    }

    /** Boton de la rueda segun los bindings del jugador, o -1 si no tiene. */
    public static int buttonOf(PadSettings cfg) {
        for (var e : cfg.bindings.entrySet()) if (e.getValue() == PadAction.QUICK_WHEEL) return e.getKey();
        return -1;
    }

    public static void closeWheel(int slot) {
        close(slot);
    }

    private static void close(int slot) {
        OPEN[slot] = false;
        PAGE[slot] = 0;
        SELECTED[slot] = -1;
        HELD[slot] = 0f;
    }

    /** Entrada de la rueda del jugador una vez por fotograma. {@code send} ejecuta un comando como ese jugador. */
    public static void frame(int slot, PadState s, PadSettings cfg, boolean inWorld, float dt, Consumer<String> send) {
        int code = buttonOf(cfg);
        if (code < 0 || !inWorld) {
            close(slot);
            return;
        }
        List<Entry> list = shown(slot, cfg);
        if (!OPEN[slot]) {
            if (s.pressed(code) && !listFor(cfg).isEmpty()) {
                PAGE[slot] = 0;
                OPEN[slot] = true;
                SELECTED[slot] = -1;
                HELD[slot] = 0f;
            }
            return;
        }
        HELD[slot] += dt;
        if (s.pressed(PadState.B)) { // "Cancelar": cierra sin ejecutar y B no hace su accion de juego (soltar objeto) hasta soltarlo
            SWALLOW[slot] |= 1 << PadState.B;
            close(slot);
            return;
        }
        if (s.pressed(PadState.RB)) turnPage(slot, 1); // LB y RB cambian de pagina mientras la rueda esta abierta
        if (s.pressed(PadState.LB)) turnPage(slot, -1);
        list = shown(slot, cfg);
        if (!s.isDown(code)) { // soltar: ejecuta lo elegido
            int sel = SELECTED[slot];
            boolean run = sel >= 0 && sel < list.size() && HELD[slot] >= 0.08f;
            close(slot);
            if (run) {
                String cmd = list.get(sel).command();
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                executed[slot]++;
                lastCommand[slot] = cmd;
                if (!Coop.run(slot, cmd)) send.accept(cmd); // los gestos, la marca y dar objeto son internos

            }
            return;
        }
        float rx = s.rx, ry = s.ry;
        if (Math.hypot(rx, ry) > 0.55) {
            double angle = Math.atan2(rx, -ry); // 0 = arriba, en el sentido de las agujas del reloj
            if (angle < 0) angle += Math.PI * 2;
            SELECTED[slot] = (int) Math.round(angle / (Math.PI * 2 / list.size())) % list.size();
        }
    }

    /** Posicion del centro de la entrada i en una rueda de n entradas con radio r alrededor de (cx, cy). */
    public static int[] slice(int i, int n, int cx, int cy, int r) {
        double a = i * Math.PI * 2 / n;
        return new int[] {cx + (int) Math.round(Math.sin(a) * r), cy - (int) Math.round(Math.cos(a) * r)};
    }

    /** Radio (centros de los iconos) de la rueda en una region de w x h (unidades de GUI de su interfaz): deja sitio a las pestanas de arriba y al anillo. */
    public static int radius(int w, int h) {
        int r = Math.max(26, Math.min(78, Math.min(w, h) * 28 / 100));
        return Math.max(22, Math.min(r, h / 2 - 27));
    }

    /** Mitad del lado del icono cuadrado de cada entrada. */
    private static final int HALF = 10;

    private static final java.util.Map<String, net.minecraft.world.item.ItemStack> STACKS = new java.util.HashMap<>();

    /** Objeto que hace de icono de una entrada (null = la primera letra de su nombre). */
    private static net.minecraft.world.item.ItemStack iconFor(Entry e) {
        String c = e.command();
        net.minecraft.world.item.Item it = null;
        if (c.startsWith(Coop.PREFIX)) {
            it = switch (c.substring(Coop.PREFIX.length())) {
                case "mark" -> net.minecraft.world.item.Items.COMPASS;
                case "unmark" -> net.minecraft.world.item.Items.BARRIER;
                case "give" -> net.minecraft.world.item.Items.CHEST;
                case "map" -> net.minecraft.world.item.Items.FILLED_MAP;
                default -> null;
            };
        } else if (c.startsWith("time set day")) it = net.minecraft.world.item.Items.SUNFLOWER;
        else if (c.startsWith("time set night")) it = net.minecraft.world.item.Items.CLOCK;
        else if (c.startsWith("weather")) it = net.minecraft.world.item.Items.WATER_BUCKET;
        else if (c.startsWith("tp ")) it = net.minecraft.world.item.Items.ENDER_PEARL;
        else if (c.startsWith("gamemode survival")) it = net.minecraft.world.item.Items.IRON_SWORD;
        else if (c.startsWith("gamemode creative")) it = net.minecraft.world.item.Items.GRASS_BLOCK;
        else if (c.startsWith("effect give")) it = net.minecraft.world.item.Items.GOLDEN_APPLE;
        if (it == null) return null;
        final net.minecraft.world.item.Item icon = it;
        return STACKS.computeIfAbsent(c, k -> new net.minecraft.world.item.ItemStack(icon));
    }

    /** Mezcla dos colores ARGB (t = 0 da a, t = 1 da b). */
    private static int lerpArgb(int a, int b, float t) {
        int r = 0;
        for (int sh = 0; sh < 32; sh += 8) {
            int ca = (a >>> sh) & 255, cb = (b >>> sh) & 255;
            r |= Math.round(ca + (cb - ca) * t) << sh;
        }
        return r;
    }

    /** El mismo color con su alfa multiplicado por k (0..1). */
    private static int scaleAlpha(int argb, double k) {
        int a = (int) Math.round(((argb >>> 24) & 255) * k);
        return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
    }

    /** Distancia angular (0..PI) entre a y b. */
    private static double angDiff(double a, double b) {
        double d = a - b;
        return Math.abs(d - Math.PI * 2 * Math.floor((d + Math.PI) / (Math.PI * 2)));
    }

    /** Fraccion (0..1) de un pixel dentro de la forma, con 4x4 muestras. */
    private static double coverage(double px, double py, double r0, double r1, double ca, double half, boolean full) {
        int in = 0;
        for (int sy = 0; sy < 4; sy++) {
            for (int sx = 0; sx < 4; sx++) {
                double x = px + (sx + 0.5) / 4, y = py + (sy + 0.5) / 4;
                double d = Math.sqrt(x * x + y * y);
                if (d < r0 || d > r1) continue;
                if (!full && angDiff(Math.atan2(x, -y), ca) > half) continue;
                in++;
            }
        }
        return in / 16.0;
    }

    /**
     * Anillo (r0 a r1, r0 = 0 da un disco) o sector del anillo centrado en el angulo ca (0 = arriba, sentido horario) con semiancho half (half >= PI = entero),
     * con los bordes suavizados: los pixeles del borde llevan el alfa de la parte que cubren. El GUI solo dibuja rectangulos: los pixeles enteros van en tiras.
     */
    private static void shape(GuiGraphics g, int cx, int cy, double r0, double r1, double ca, double half, int argb) {
        boolean full = half >= Math.PI;
        if (full) { // anillo entero: por filas, tiras macizas y solo los pixeles cerca de los bordes se calculan (simetrico a izquierda y derecha)
            int lim = (int) Math.ceil(r1) + 2;
            for (int y = -lim; y < lim; y++) {
                double my = y + 0.5;
                if (Math.abs(my) > r1 + 1) continue;
                double xo = Math.sqrt(Math.max(0, r1 * r1 - my * my));
                boolean hasInner = r0 > 0 && Math.abs(my) < r0 + 1;
                double xi = hasInner ? Math.sqrt(Math.max(0, r0 * r0 - my * my)) : 0;
                int b0 = Math.max(0, (int) Math.floor(xo - 1.5)), b1 = (int) Math.ceil(xo + 1.5);
                int a0 = hasInner ? Math.max(0, (int) Math.floor(xi - 1.5)) : 0, a1 = hasInner ? (int) Math.ceil(xi + 1.5) : -1;
                if (hasInner && a1 >= b0) {
                    edgePixels(g, cx, cy, y, a0, b1, r0, r1, argb);
                } else {
                    if (hasInner) edgePixels(g, cx, cy, y, a0, a1, r0, r1, argb);
                    int s0 = a1 + 1, s1 = b0; // [s0, s1) macizo
                    if (s1 > s0) {
                        g.fill(cx + s0, cy + y, cx + s1, cy + y + 1, argb);
                        g.fill(cx - s1, cy + y, cx - s0, cy + y + 1, argb);
                    }
                    edgePixels(g, cx, cy, y, b0, b1, r0, r1, argb);
                }
            }
            return;
        }
        // Sector: solo su recuadro (puntos del arco interior y exterior y los extremos de los ejes que caen dentro).
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (int i = 0; i <= 12; i++) {
            double a = ca - half + 2 * half * i / 12.0;
            for (double rr : new double[] {r0, r1}) {
                double x = Math.sin(a) * rr, y = -Math.cos(a) * rr;
                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
        }
        int x0 = (int) Math.floor(minX) - 2, x1 = (int) Math.ceil(maxX) + 2, y0 = (int) Math.floor(minY) - 2, y1 = (int) Math.ceil(maxY) + 2;
        for (int y = y0; y < y1; y++) {
            int run = Integer.MIN_VALUE;
            for (int x = x0; x <= x1; x++) {
                double k = x < x1 ? pixel(x, y, r0, r1, ca, half, false) : 0;
                boolean solid = k >= 0.999;
                if (solid && run == Integer.MIN_VALUE) run = x;
                if (!solid && run != Integer.MIN_VALUE) {
                    g.fill(cx + run, cy + y, cx + x, cy + y + 1, argb);
                    run = Integer.MIN_VALUE;
                }
                if (!solid && k > 0.01) g.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, scaleAlpha(argb, k));
            }
        }
    }

    /** Pixeles x0..x1 (y sus simetricos a la izquierda) de la fila y de un anillo entero, uno a uno. */
    private static void edgePixels(GuiGraphics g, int cx, int cy, int y, int x0, int x1, double r0, double r1, int argb) {
        for (int x = x0; x <= x1; x++) {
            double k = pixel(x, y, r0, r1, 0, Math.PI, true);
            if (k <= 0.01) continue;
            int c = k >= 0.999 ? argb : scaleAlpha(argb, k);
            g.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, c);
            g.fill(cx - x - 1, cy + y, cx - x, cy + y + 1, c);
        }
    }

    /** Parte (0..1) del pixel (x, y) dentro de la forma: entero o vacio si esta lejos de los bordes, si no con muestras. */
    private static double pixel(int x, int y, double r0, double r1, double ca, double half, boolean full) {
        double mx = x + 0.5, my = y + 0.5, d = Math.sqrt(mx * mx + my * my);
        if (d + 0.75 < r0 || d - 0.75 > r1) return 0;
        double edge = full ? Double.MAX_VALUE : (half - angDiff(Math.atan2(mx, -my), ca)) * Math.max(d, 1);
        if (edge < -1.0) return 0;
        if (d - 0.75 > r0 && d + 0.75 < r1 && edge > 1.0) return 1;
        return coverage(x, y, r0, r1, ca, half, full);
    }

    /** Punta pequena (rombo de 2 px de radio) en el punto del anillo de radio rad y angulo a. */
    private static void tip(GuiGraphics g, int cx, int cy, double rad, double a, int argb) {
        int px = cx + (int) Math.round(Math.sin(a) * rad), py = cy - (int) Math.round(Math.cos(a) * rad);
        g.fill(px - 1, py - 2, px + 1, py + 2, argb);
        g.fill(px - 2, py - 1, px + 2, py + 1, argb);
    }

    private static String pageName(int page) {
        return page == 0 ? I18n.tr("General") : I18n.tr("Cooperativo");
    }

    /** Ultima caja dibujada por jugador {x, y, ancho, alto} de la entrada elegida o de la rueda entera (pruebas). */
    public static final int[][] lastBounds = new int[4][4];
    /** Pixel de la ventana en el sector elegido (entre el icono y el borde) y en el contorno azul, o null sin eleccion (pruebas de color). */
    public static final int[][] lastSectorPx = new int[4][];
    public static final int[][] lastArcPx = new int[4][];

    /** Angulo dibujado del sector elegido de cada jugador (se desliza hacia el elegido) y cuando se dibujo por ultima vez. */
    private static final double[] ANIM = {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
    private static final long[] ANIM_AT = new long[4];
    /** Brillo del sector elegido (0..1): se funde al cambiar de entrada. */
    private static final float[] GLOW = new float[4];
    private static final int[] GLOW_SEL = {-1, -1, -1, -1};

    // Colores (ARGB).
    private static final int RING = 0xBF1B2433, RING_EDGE = 0x40FFFFFF, HOLE = 0xE0101418, HOLE_EDGE = 0x33FFFFFF, SEPARATOR = 0x1AFFFFFF;
    private static final int SEL_BASE = 0x594A90D9, SEL_IN = 0x402E5A8A, SEL_OUT = 0x736FB4F0, SEL_LIGHT = 0x4DFFFFFF, SEL_SHADOW = 0x4D000000;
    private static final int BLUE = 0xFF3FA9F5, BLUE_SOFT = 0x993FA9F5;

    /** Pixel de la ventana del punto (x, y) del GUI con la pose actual. */
    private static int[] windowPx(GuiGraphics g, double x, double y) {
        org.joml.Vector3f v = g.pose().last().pose().transformPosition((float) x, (float) y, 0f, new org.joml.Vector3f());
        double k = Minecraft.getInstance().getWindow().getGuiScale();
        return new int[] {(int) Math.floor(v.x * k), (int) Math.floor(v.y * k)};
    }

    /**
     * Dibuja la rueda abierta del jugador en el centro de su region: pestanas arriba (LB y RB las cambian), un anillo azul marino translucido y redondo con
     * separadores finos, un hueco oscuro con el nombre de la entrada elegida, un icono cuadrado por entrada y "Cancelar" (B) a la derecha. La entrada elegida
     * lleva un sector azul suave con relieve (mas claro hacia fuera, luz en el borde exterior y sombra en el interior) y un contorno azul con puntas; al
     * cambiar de entrada el sector se desliza y su brillo se funde.
     */
    public static void render(Minecraft mc, GuiGraphics g, int slot, int w, int h) {
        if (!OPEN[slot]) {
            ANIM[slot] = Double.NaN;
            GLOW_SEL[slot] = -1;
            lastSectorPx[slot] = lastArcPx[slot] = null;
            return;
        }
        Font font = mc.font;
        var pad = ConsolePad.PADS.slot(slot);
        List<Entry> list = shown(slot, pad.settings);
        int n = list.size();
        int cx = w / 2, cy = h / 2, r = radius(w, h);
        int outer = r + HALF + 4, inner = Math.max(8, r - HALF - 4);
        int sel = SELECTED[slot];
        long now = System.nanoTime();
        float dt = ANIM_AT[slot] == 0 ? 0f : Math.min(0.1f, (now - ANIM_AT[slot]) / 1e9f);
        ANIM_AT[slot] = now;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        // Anillo: borde exterior claro, relleno azul marino translucido, hueco oscuro con su borde fino.
        shape(g, cx, cy, outer, outer + 1, 0, Math.PI, RING_EDGE);
        shape(g, cx, cy, inner + 1, outer, 0, Math.PI, RING);
        shape(g, cx, cy, inner, inner + 1, 0, Math.PI, HOLE_EDGE);
        shape(g, cx, cy, 0, inner, 0, Math.PI, HOLE);
        // Separadores entre las entradas, del borde interior al exterior.
        if (n > 1) {
            for (int i = 0; i < n; i++) {
                double a = (i + 0.5) * Math.PI * 2 / n;
                double sx = Math.sin(a), sy = -Math.cos(a);
                for (double t = inner + 1.5; t < outer; t += 1.0) {
                    int px = cx + (int) Math.floor(sx * t), py = cy + (int) Math.floor(sy * t);
                    g.fill(px, py, px + 1, py + 1, SEPARATOR);
                }
            }
        }
        lastSectorPx[slot] = lastArcPx[slot] = null;
        if (sel >= 0 && sel < n) {
            double target = sel * Math.PI * 2 / n, half = Math.PI / n;
            // Deslizar el angulo dibujado hacia el elegido (unos 100 ms) por el camino corto.
            if (Double.isNaN(ANIM[slot])) ANIM[slot] = target;
            else {
                double d = target - ANIM[slot];
                d -= Math.PI * 2 * Math.floor((d + Math.PI) / (Math.PI * 2));
                ANIM[slot] = Math.abs(d) < 0.002 ? target : ANIM[slot] + d * (1 - Math.exp(-dt / 0.035));
            }
            if (GLOW_SEL[slot] != sel) {
                GLOW_SEL[slot] = sel;
                GLOW[slot] = GLOW[slot] > 0 ? 0.35f : 1f; // la primera eleccion aparece entera; los cambios se funden
            }
            GLOW[slot] = Math.min(1f, GLOW[slot] + dt / 0.1f);
            double ca = ANIM[slot];
            float gl = GLOW[slot];
            int bands = 6;
            shape(g, cx, cy, inner + 1, outer, ca, half, scaleAlpha(SEL_BASE, gl));
            for (int b = 0; b < bands; b++) { // relieve: mas claro hacia fuera
                double b0 = inner + 1 + (outer - inner - 1) * (double) b / bands, b1 = inner + 1 + (outer - inner - 1) * (double) (b + 1) / bands;
                shape(g, cx, cy, b0, b1, ca, half, scaleAlpha(lerpArgb(SEL_IN, SEL_OUT, (b + 0.5f) / bands), gl));
            }
            shape(g, cx, cy, outer - 1, outer, ca, half, scaleAlpha(SEL_LIGHT, gl)); // luz en el borde exterior
            shape(g, cx, cy, inner + 1, inner + 2, ca, half, scaleAlpha(SEL_SHADOW, gl)); // sombra en el interior
            shape(g, cx, cy, outer + 1, outer + 3, ca, half, BLUE); // contorno azul por fuera
            tip(g, cx, cy, outer + 2, ca - half, BLUE);
            tip(g, cx, cy, outer + 2, ca + half, BLUE);
            shape(g, cx, cy, inner - 1, inner + 1, ca, half * 0.9, BLUE_SOFT); // arco fino en el borde del hueco
            if (ANIM[slot] == target) {
                double mid = r + HALF + 2.5;
                lastSectorPx[slot] = windowPx(g, cx + Math.sin(target) * mid, cy - Math.cos(target) * mid);
                lastArcPx[slot] = windowPx(g, cx + Math.sin(target) * (outer + 2), cy - Math.cos(target) * (outer + 2));
            }
        } else {
            ANIM[slot] = Double.NaN;
            GLOW_SEL[slot] = -1;
        }
        // Puntos entre las entradas (sobre los separadores, a la altura de los iconos).
        for (int i = 0; i < n; i++) {
            double a = (i + 0.5) * Math.PI * 2 / n;
            int dx = cx + (int) Math.round(Math.sin(a) * r), dy = cy - (int) Math.round(Math.cos(a) * r);
            g.fill(dx - 1, dy - 1, dx + 1, dy + 1, 0x80FFFFFF);
        }
        int labelsUnder = n <= 5 ? 1 : 0;
        for (int i = 0; i < n; i++) {
            int[] p = slice(i, n, cx, cy, r);
            boolean on = i == sel;
            int x0 = p[0] - HALF, y0 = p[1] - HALF;
            g.fill(x0 - 1, y0 - 1, x0 + 2 * HALF + 1, y0 + 2 * HALF + 1, on ? BLUE : 0xFF4A5568);
            g.fill(x0, y0, x0 + 2 * HALF, y0 + 2 * HALF, on ? 0xFF1E3A5C : 0xFF141B26);
            net.minecraft.world.item.ItemStack st = iconFor(list.get(i));
            if (st != null) g.renderItem(st, p[0] - 8, p[1] - 8);
            else {
                String ch = list.get(i).label().isEmpty() ? "?" : list.get(i).label().substring(0, 1).toUpperCase();
                g.drawString(font, ch, p[0] - font.width(ch) / 2, p[1] - 4, on ? 0xFFFFFFFF : 0xFFC0C8D4, false);
            }
            if (labelsUnder == 1 && !on) { // la elegida lleva su nombre en el hueco
                String lab = font.plainSubstrByWidth(list.get(i).label(), 64);
                g.drawString(font, lab, p[0] - font.width(lab) / 2, p[1] + HALF + 2, 0xFFB0B8C4, true);
            }
        }
        int outerDrawn = outer + 3;
        if (sel >= 0 && sel < n) { // el nombre de la entrada elegida en el hueco y su comando debajo del anillo
            String name = font.plainSubstrByWidth(list.get(sel).label(), inner * 2 - 4);
            g.drawString(font, name, cx - font.width(name) / 2, cy - 4, 0xFFFFFFFF, true);
            String cmd = list.get(sel).command();
            String shownText = font.plainSubstrByWidth(cmd.startsWith(Coop.PREFIX) ? list.get(sel).label() : "/" + cmd, Math.max(40, w - 10));
            g.drawCenteredString(font, shownText, cx, cy + outerDrawn + 3, 0xFFA0A8B4);
        }
        // Pestanas (LB / RB) arriba.
        int minX = cx - outerDrawn, minY = cy - outerDrawn, maxX = cx + outerDrawn + 1, maxY = cy + outerDrawn + 1;
        var type = pad.iconType();
        if (pageCount() > 1) {
            int tabY = Math.max(1, cy - outerDrawn - 14);
            int tabsW = 0;
            int[] tw = new int[pageCount()];
            for (int i = 0; i < pageCount(); i++) {
                tw[i] = font.width(pageName(i)) + 10;
                tabsW += tw[i] + 2;
            }
            int x = cx - tabsW / 2;
            String lb = dev.consolepad.split.PadNames.button(PadState.LB, type), rb = dev.consolepad.split.PadNames.button(PadState.RB, type);
            int lbW = Math.max(PadIcons.width(font, PadState.LB, type), font.width(lb));
            if (PadIcons.draw(g, font, x - 4 - lbW, tabY + 1, PadState.LB, type) == 0) g.drawString(font, lb, x - 4 - font.width(lb), tabY + 3, 0xFFB0B0B8, true);
            for (int i = 0; i < pageCount(); i++) {
                boolean cur = i == PAGE[slot];
                g.fill(x, tabY, x + tw[i], tabY + 13, cur ? 0xFFF4F4F4 : 0xA0101418);
                g.drawString(font, pageName(i), x + 5, tabY + 3, cur ? 0xFF101014 : 0xFFA0A8B4, false);
                x += tw[i] + 2;
            }
            if (PadIcons.draw(g, font, x + 2, tabY + 1, PadState.RB, type) == 0) g.drawString(font, rb, x + 2, tabY + 3, 0xFFB0B0B8, true);
            minY = Math.min(minY, tabY);
        }
        // "Cancelar" (B) a la derecha del anillo.
        String cancel = I18n.tr("Cancelar");
        int cw = font.width(cancel);
        int hx = Math.min(cx + outerDrawn + 4, Math.max(2, w - cw - 14)), hy = cy + outer / 3;
        g.fill(hx - 2, hy - 2, hx + cw + 14, hy + 11, 0xA0101418);
        if (PadIcons.draw(g, font, hx, hy, PadState.B, type) == 0) g.drawString(font, "B", hx, hy + 1, 0xFFFF6060, true);
        g.drawString(font, cancel, hx + 12, hy + 1, 0xFFFFFFFF, true);
        maxX = Math.max(maxX, hx + cw + 14);
        g.pose().popPose();
        minX = Math.max(minX, 0);
        minY = Math.max(minY, 0);
        lastBounds[slot] = new int[] {minX, minY, maxX - minX, maxY - minY};
    }
}
