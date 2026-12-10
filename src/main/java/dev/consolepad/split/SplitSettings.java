package dev.consolepad.split;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.consolepad.ConsolePad;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Ajustes de la pantalla dividida que son de todos los jugadores (no de uno): la orientacion del reparto y el estilo de los iconos de botones. Se guardan en
 * config/consolepad/split.json y se leen al primer uso; al cambiarlos se recalcula todo en el siguiente fotograma
 * ({@link SplitLayout#update} corre cada fotograma).
 */
public final class SplitSettings {
    /** Lado a lado (columnas) o apilado (filas). Con 4 jugadores son cuadrantes en ambos casos. */
    public enum Orientation {
        SIDE_BY_SIDE, STACKED
    }

    /** Estilos de iconos de botones (atlas en textures/gui/prompts/<estilo>.png, ver tools/PromptAtlas.java). */
    public static final String[] PROMPT_STYLES = {"default_color", "default_white", "retro_color", "retro_white", "stylized"};
    public static final String DEFAULT_PROMPT_STYLE = "default_color";

    private static final class Data {
        String orientation = Orientation.SIDE_BY_SIDE.name();
        String promptStyle = DEFAULT_PROMPT_STYLE;
        Boolean autoViewDistance = Boolean.TRUE;
        Boolean playerLimits = Boolean.TRUE;
        String compat = "auto";
        Boolean welcomeSeen = Boolean.FALSE;
        Boolean keepShaders = Boolean.FALSE;
        Boolean soundOcclusion = Boolean.TRUE;
        Boolean soundPerPlayer = Boolean.TRUE;
        Boolean adaptivePerformance = Boolean.TRUE;
        Boolean savingMode = Boolean.FALSE;
        String language = "auto";
        Boolean separators = Boolean.FALSE; // apagada por defecto (2026-12-08: el usuario no quiere la linea negra)
        Boolean sleepNotice = Boolean.TRUE;
        /** Una ventana sin bordes sobre todos los monitores, con un monitor por jugador (MultiMonitor). */
        Boolean spanMonitors = Boolean.FALSE;
        /** F11: pantalla completa sin bordes (ventana) en lugar de la exclusiva (Borderless). */
        Boolean borderlessFullscreen = Boolean.TRUE;
        /** Imagen propia por jugador en la pasada de mundo (PlayerTargets). */
        Boolean ownTargets = Boolean.FALSE;
        /** Una ventana del sistema por jugador extra (ExtraWindows). */
        Boolean extraWindows = Boolean.FALSE;
        Integer targetFps = 40;
        Integer padLostLeaveSeconds = 30;
        Boolean askPlayers = Boolean.TRUE;
        /** Cooperativo: dano entre jugadores locales (apagado por defecto), aviso de muerte y distancia (bloques) a la que se avisa de un companero lejos (0 = nunca). */
        Boolean friendlyFire = Boolean.FALSE;
        /** El jugador 1 juega con teclado y raton: ningun mando se asigna al slot 0 (los mandos son de P2 a P4). */
        Boolean p1Keyboard = Boolean.FALSE;
        /** Con 3 jugadores: cuadrantes y un mapa grande en el cuarto ("mapQuadrant"; no por defecto). */
        Boolean mapQuadrant = Boolean.FALSE;
        Boolean deathNotice = Boolean.TRUE;
        Integer farWarning = 150;
        java.util.Map<String, String> worldOrientation = new java.util.HashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile Data data;

    private SplitSettings() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("consolepad").resolve("split.json");
    }

    private static Data data() {
        Data d = data;
        if (d == null) {
            d = new Data();
            Path path = file();
            boolean complete = false;
            if (Files.isRegularFile(path)) {
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    Data read = GSON.fromJson(reader, Data.class);
                    if (read != null) {
                        complete = read.orientation != null && read.promptStyle != null;
                        if (read.orientation != null) Orientation.valueOf(read.orientation);
                        d.orientation = read.orientation != null ? read.orientation : d.orientation;
                        if (read.autoViewDistance != null) d.autoViewDistance = read.autoViewDistance;
                        else complete = false;
                        if (read.playerLimits != null) d.playerLimits = read.playerLimits;
                        else complete = false;
                        if (read.compat != null && java.util.List.of("auto", "on", "off").contains(read.compat)) d.compat = read.compat;
                        else complete = false;
                        if (read.welcomeSeen != null) d.welcomeSeen = read.welcomeSeen;
                        else complete = false;
                        if (read.keepShaders != null) d.keepShaders = read.keepShaders;
                        else complete = false;
                        if (read.soundOcclusion != null) d.soundOcclusion = read.soundOcclusion;
                        else complete = false;
                        if (read.soundPerPlayer != null) d.soundPerPlayer = read.soundPerPlayer;
                        else complete = false;
                        if (read.adaptivePerformance != null) d.adaptivePerformance = read.adaptivePerformance;
                        else complete = false;
                        if (read.savingMode != null) d.savingMode = read.savingMode;
                        else complete = false;
                        if (read.language != null && java.util.List.of("auto", "es", "en").contains(read.language)) d.language = read.language;
                        else complete = false;
                        if (read.separators != null) d.separators = read.separators;
                        else complete = false;
                        if (read.sleepNotice != null) d.sleepNotice = read.sleepNotice;
                        else complete = false;
                        if (read.spanMonitors != null) d.spanMonitors = read.spanMonitors;
                        else complete = false;
                        if (read.borderlessFullscreen != null) d.borderlessFullscreen = read.borderlessFullscreen;
                        else complete = false;
                        if (read.ownTargets != null) d.ownTargets = read.ownTargets;
                        else complete = false;
                        if (read.extraWindows != null) d.extraWindows = read.extraWindows;
                        else complete = false;
                        if (read.targetFps != null) d.targetFps = Math.max(15, Math.min(240, read.targetFps));
                        else complete = false;
                        if (read.padLostLeaveSeconds != null) d.padLostLeaveSeconds = Math.max(0, read.padLostLeaveSeconds);
                        else complete = false;
                        if (read.askPlayers != null) d.askPlayers = read.askPlayers;
                        else complete = false;
                        if (read.friendlyFire != null) d.friendlyFire = read.friendlyFire;
                        else complete = false;
                        if (read.p1Keyboard != null) d.p1Keyboard = read.p1Keyboard;
                        else complete = false;
                        if (read.mapQuadrant != null) d.mapQuadrant = read.mapQuadrant;
                        else complete = false;
                        if (read.deathNotice != null) d.deathNotice = read.deathNotice;
                        else complete = false;
                        if (read.farWarning != null) d.farWarning = Math.max(0, Math.min(1000, read.farWarning));
                        else complete = false;
                        if (read.worldOrientation != null) d.worldOrientation = read.worldOrientation;
                        else complete = false;
                        if (read.promptStyle != null && java.util.Arrays.asList(PROMPT_STYLES).contains(read.promptStyle)) d.promptStyle = read.promptStyle;
                    }
                } catch (IOException | RuntimeException e) {
                    ConsolePad.LOGGER.warn("No se pudo leer {} ({}); valores por defecto", path, e.toString());
                    d = new Data();
                }
            }
            data = d;
            if (!complete) save(); // deja el archivo con todas las claves para poder editarlo a mano
        }
        return d;
    }

    private static void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(data(), writer);
            }
        } catch (IOException | RuntimeException e) {
            ConsolePad.LOGGER.warn("No se pudo guardar {}: {}", path, e.toString());
        }
    }

    /** Pruebas: fuerza la distancia de vision automatica sin tocar el archivo (null = lo que diga split.json). */
    public static volatile Boolean autoViewDistanceOverride;

    /** Distancia de vision automatica segun los jugadores ({@link PerfLimits}); se apaga con "autoViewDistance": false en split.json. */
    public static boolean autoViewDistance() {
        Boolean o = autoViewDistanceOverride;
        return o != null ? o : data().autoViewDistance;
    }

    /** Pruebas: fuerza los limites por jugador sin tocar el archivo (null = lo que diga split.json). */
    public static volatile Boolean playerLimitsOverride;

    /** Limites por jugador (distancia de entidades, lluvia) con 3 o 4 jugadores ({@link PerfLimits}); se apagan con "playerLimits": false en split.json. */
    public static boolean playerLimits() {
        Boolean o = playerLimitsOverride;
        return o != null ? o : data().playerLimits;
    }

    /** Modo compatibilidad con Controlify: "auto" (activo si esta instalado), "on" o "off" (editando "compat" en split.json). */
    public static String compat() {
        return data().compat;
    }

    /** Verdadero si no se deben apagar los shaders de Iris al jugar varios (por defecto falso: con shaders la pantalla dividida sale rota). */
    /** Los mobs suenan mas bajo si hay bloques entre ellos y el jugador 1 (opcion "soundOcclusion" de split.json). */
    public static boolean soundOcclusion() {
        return data().soundOcclusion;
    }

    /** Cada sonido lo oye el jugador local mas cercano (los de los extra se mueven al oyente de P1; opcion "soundPerPlayer" de split.json). */
    public static boolean soundPerPlayer() {
        return data().soundPerPlayer;
    }

    /** Regulador de rendimiento automatico con varios jugadores (opcion "adaptivePerformance" de split.json). */
    public static boolean adaptivePerformance() {
        return data().adaptivePerformance;
    }

    /** Idioma de los textos del mod: "auto" (el del juego: espanol o ingles), "es" o "en" (opcion "language" de split.json). */
    public static String language() {
        return data().language;
    }

    /** Linea de color entre las regiones de los jugadores (opcion "separators" de split.json). */
    public static boolean separators() {
        return data().separators;
    }

    public static void setSeparators(boolean on) {
        data().separators = on;
        save();
    }

    /** Una ventana para todos los monitores, un monitor por jugador (opcion "spanMonitors" de split.json). */
    public static boolean spanMonitors() {
        return data().spanMonitors;
    }

    public static void setSpanMonitors(boolean on) {
        data().spanMonitors = on;
        save();
    }

    /** Pantalla completa sin bordes con F11 (opcion "borderlessFullscreen" de split.json). */
    public static boolean borderlessFullscreen() {
        return data().borderlessFullscreen;
    }

    public static void setBorderlessFullscreen(boolean on) {
        data().borderlessFullscreen = on;
        save();
    }

    /** Imagen propia por jugador (opcion "ownTargets" de split.json). */
    public static boolean ownTargets() {
        return data().ownTargets;
    }

    public static void setOwnTargets(boolean on) {
        data().ownTargets = on;
        save();
    }

    /** Una ventana propia para cada jugador extra (opcion "extraWindows" de split.json). */
    public static boolean extraWindows() {
        return data().extraWindows;
    }

    public static void setExtraWindows(boolean on) {
        data().extraWindows = on;
        save();
    }

    /** Aviso de quien duerme y quien falta (opcion "sleepNotice" de split.json). */
    public static boolean sleepNotice() {
        return data().sleepNotice;
    }

    public static void setSleepNotice(boolean on) {
        data().sleepNotice = on;
        save();
    }

    public static void setLanguage(String lang) {
        data().language = lang;
        save();
    }

    /** Modo ahorro: con varios jugadores se empieza ya en el nivel 2 del regulador (menos distancia, entidades y particulas), pase lo que pase con los FPS. */
    public static boolean savingMode() {
        return data().savingMode;
    }

    public static void setSavingMode(boolean on) {
        data().savingMode = on;
        AdaptivePerf.savingChanged(on);
        save();
    }

    /** Cooperativo: si los jugadores locales se hacen dano entre si ("friendlyFire" de split.json; no por defecto). */
    public static boolean friendlyFire() {
        return data().friendlyFire;
    }

    public static void setFriendlyFire(boolean on) {
        data().friendlyFire = on;
        save();
    }

    /** El jugador 1 usa teclado y raton y los mandos pasan a P2 a P4 ("p1Keyboard"; no por defecto). */
    public static boolean mapQuadrant() {
        return data().mapQuadrant;
    }

    public static void setMapQuadrant(boolean on) {
        data().mapQuadrant = on;
        save();
    }

    public static boolean p1Keyboard() {
        return data().p1Keyboard;
    }

    public static void setP1Keyboard(boolean on) {
        data().p1Keyboard = on;
        save();
        dev.consolepad.ConsolePad.PADS.applyP1Keyboard(on);
    }

    /** Aviso para todos cuando muere un jugador local ("deathNotice"; si por defecto). */
    public static boolean deathNotice() {
        return data().deathNotice;
    }

    public static void setDeathNotice(boolean on) {
        data().deathNotice = on;
        save();
    }

    /** Distancia (bloques) a la que un companero lejos genera un aviso; 0 = nunca ("farWarning"; 150 por defecto). */
    public static int farWarning() {
        return data().farWarning;
    }

    public static void setFarWarning(int blocks) {
        data().farWarning = Math.max(0, Math.min(1000, blocks));
        save();
    }

    /** FPS objetivo del regulador automatico ("targetFps" de split.json, entre 15 y 240). */
    public static int targetFps() {
        return data().targetFps;
    }

    /** Segundos que un jugador extra puede estar sin mando antes de salir de la partida (0 = nunca; "padLostLeaveSeconds" de split.json). */
    public static int padLostLeaveSeconds() {
        return data().padLostLeaveSeconds;
    }

    /** Preguntar cuantos jugadores son al entrar en un mundo con varios mandos ("askPlayers" de split.json). */
    public static boolean askPlayers() {
        return data().askPlayers;
    }

    public static void setAskPlayers(boolean on) {
        data().askPlayers = on;
        save();
    }

    /** Reparto de pantalla guardado para un mundo (null si no se ha tocado en ese mundo). */
    public static Orientation worldOrientation(String level) {
        String v = level == null ? null : data().worldOrientation.get(level);
        try {
            return v == null ? null : Orientation.valueOf(v);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static void forgetWorldOrientation(String level) {
        if (data().worldOrientation.remove(level) != null) save();
    }

    public static void rememberWorldOrientation(String level, Orientation o) {
        if (level == null || level.isEmpty()) return;
        data().worldOrientation.put(level, o.name());
        save();
    }

    public static boolean keepShaders() {
        return data().keepShaders;
    }

    /** Pruebas: la bienvenida ya se mostro. */
    public static boolean welcomeSeen() {
        return data().welcomeSeen;
    }

    public static void setWelcomeSeen(boolean seen) {
        data().welcomeSeen = seen;
        save();
    }

    public static Orientation orientation() {
        return Orientation.valueOf(data().orientation);
    }

    public static void setOrientation(Orientation o) {
        data().orientation = o.name();
        save();
    }

    public static void toggleOrientation() {
        setOrientation(orientation() == Orientation.SIDE_BY_SIDE ? Orientation.STACKED : Orientation.SIDE_BY_SIDE);
    }

    /** Estilo de los iconos de botones, igual para todos los jugadores; se cambia editando "promptStyle" en split.json. */
    public static String promptStyle() {
        return data().promptStyle;
    }
}
