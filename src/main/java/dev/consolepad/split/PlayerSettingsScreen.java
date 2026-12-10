package dev.consolepad.split;

import dev.consolepad.ConsolePad;
import dev.consolepad.pad.ButtonLayouts;
import dev.consolepad.pad.LookControl;
import dev.consolepad.pad.PadSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Ajustes de un jugador (se guardan en el archivo de su slot): escala de interfaz, sensibilidad, campo de vision, zonas muertas, cursor,
 * ayuda de botones... Una lista de opciones que se pasa por paginas cuando no caben en su region; cada opcion cicla entre sus valores.
 */
public final class PlayerSettingsScreen extends PlayerMenuScreen {
    public static final int[] GUI_SCALES = {0, 1, 2, 3, 4};
    public static final int[] VIEW_DISTANCES = {0, 4, 6, 8, 10, 12, 16, 24};
    public static final int[] FOVS = {0, 60, 70, 80, 90, 100, 110};
    public static final float[] SPEEDS = {90f, 135f, 180f, 225f, 270f, 315f};
    public static final float[] DEADZONES = {0.05f, 0.10f, 0.15f, 0.20f, 0.25f, 0.30f, 0.35f};
    public static final int[] HUD_MARGINS = {0, 2, 4, 6, 8, 10};
    public static final float[] HUD_OPACITIES = {1f, 0.75f, 0.5f, 0.25f};
    public static final float[] TARGET_SLOWDOWNS = {1f, 0.8f, 0.6f, 0.45f};
    private static final String[] TARGET_NAMES = {"no", "suave", "media", "fuerte"};
    private static final String[] AUTO_JUMP_NAMES = {"como el juego", "sí", "no"};
    public static final float[] FOV_COMPS = {0f, 0.5f, 1f};
    private static final String[] FOV_COMP_NAMES = {"no", "media", "total"};
    public static final int[] DROP_RATES = {2, 4, 6, 10};
    private static final String[] DROP_RATE_NAMES = {"rápido", "medio", "lento", "muy lento"};
    public static final float[] BRIGHTNESSES = {-1f, 0f, 0.25f, 0.5f, 0.75f, 1f};
    public static final float[] SHADER_SOFTS = {-1f, 0f, 0.35f, 0.5f, 0.7f, 0.85f};
    public static final float[] SHADER_SATS = {-1f, 1f, 1.15f, 1.25f, 1.4f, 1.6f};
    public static final float[] VIBRATIONS = {0f, 0.4f, 0.7f, 1f};
    private static final String[] VIBRATION_NAMES = {"no", "suave", "normal", "fuerte"};
    public static final float[] AIM_SENS = {1f, 0.75f, 0.5f, 0.35f, 0.25f};
    public static final float[] CURSOR_SPEEDS = {250f, 350f, 450f, 550f, 700f, 850f, 1000f};

    private static final String[] ICON_STYLES = {"los de mi mando", "Xbox", "PlayStation", "Nintendo"};

    public static final int[] FAR_WARNINGS = {0, 64, 100, 150, 250, 500};

    /**
     * Perfil sencillo: ayudas de botones grandes, cursor que salta de casilla en casilla, teclado en pantalla al escribir, vibracion suave, un poco de ayuda
     * al apuntar y el nombre y la distancia de los companeros. Sirve para quien quiere menos cosas que ajustar (se puede cambiar cada una despues).
     * No toca la identidad (nombre ni color) ni la disposicion de botones.
     */
    public static void applyEasyProfile(PadSettings s) {
        s.showHints = true;
        s.bigHints = true;
        s.snapNav = true;
        s.autoKeyboard = true;
        s.vibration = 0.4f;
        s.targetSlowdown = 0.6f;
        s.aimSensitivity = 0.75f;
        s.showCompanions = true;
        s.showCompanionDistance = true;
        s.paperDoll = true;
        s.hudOpacity = 1f;
        s.hudMargin = 4;
        s.guiScale = 0;
    }

    private record Item(String id, Supplier<String> label, Runnable next, java.util.function.BooleanSupplier enabled) {
        Item(String id, Supplier<String> label, Runnable next) {
            this(id, label, next, () -> true);
        }
    }

    /** Deslizador: cuantas posiciones tiene, cual esta elegida y como se elige una. */
    private record SliderSpec(int count, java.util.function.IntSupplier index, java.util.function.IntConsumer set) {}

    private final java.util.Map<String, SliderSpec> sliders = new java.util.HashMap<>();

    /** Categorias de los ajustes (cada una empieza en pagina nueva) y que opciones lleva cada una. */
    /** Pruebas: el texto de todas las opciones (de todas las paginas) y los titulos de las categorias, en el idioma activo. */
    public java.util.List<String> labelsForTest() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Item it : items) out.add(it.label().get());
        for (String[] cat : CATEGORIES) out.add(I18n.tr(cat[0]));
        return out;
    }

    /** Pruebas: la opcion esta en alguna categoria (no cae en "Otras"). */
    public boolean hasItemForTest(String id) {
        for (String[] cat : CATEGORIES) for (int k = 1; k < cat.length; k++) if (cat[k].equals(id)) return true;
        return false;
    }

    private static final String CAT_GAME = I18n.tr("Juego"), CAT_GENERAL = I18n.tr("General"), CAT_ACCESS = I18n.tr("Accesibilidad"),
            CAT_CONTROLS = I18n.tr("Controles"), SUB_VIDEO = I18n.tr("Vídeo"), SUB_SHADERS = I18n.tr("Shaders"), SUB_PAD = I18n.tr("Mando"),
            SUB_MORE = I18n.tr("Más ajustes"), CAT_OTHER = I18n.tr("Otras");

    /** Las cuatro pestanas de la barra lateral (como los ajustes de Minecraft for Windows) y las subpaginas, que se abren desde una fila de su pestana. */
    private static final String[][] CATEGORIES = {
            {CAT_GAME, "gameMode", "difficulty", "guiScale", "fov", "viewDist", "simDist"},
            {CAT_GENERAL, "openLan", "video", "audio", "resourcePacks", "shaders", "more"},
            {CAT_ACCESS, "hints", "bigHints", "toggleHolds", "reduceEffects", "lowHealthFlash", "targetSlowdown", "autoKeyboard", "autoJump"},
            {CAT_CONTROLS, "controller", "sens", "mouseKeyboard"},
            {SUB_VIDEO, "brightness", "showHud", "showHand", "hudOpacity", "hudMargin", "showFps", "fovComp", "playerColors", "separators", "borderlessFullscreen", "spanMonitors", "extraWindows", "savingMode",
                    "mapQuadrant", "showCoords", "showMinimap", "showDirection", "paperDoll", "language"},
            {SUB_SHADERS, "shaderOff", "shaderShadows", "shaderSoft", "shaderSat"},
            {SUB_PAD, "sensY", "lookCurve", "aimSens", "invertY", "lookDead", "moveDead", "cursorSpeed", "snapNav", "layout", "sneakMode", "sprintMode",
                    "attackMode", "doubleTap", "dropRate", "iconStyle", "vibration", "vibDamage", "vibActions", "vibWorld", "assignPads", "wheel", "p1Keyboard"},
            {SUB_MORE, "name", "labelColor", "profile", "easyProfile", "copySource", "copyDo", "reset", "friendlyFire", "deathNotice", "farWarning",
                    "showCompanions", "companionDistance", "bedMarker", "sleepNotice"},
    };

    /** Pestana de la que cuelga cada subpagina ("<" vuelve a ella y en la barra lateral se marca ella). */
    private static final java.util.Map<String, String> PARENTS = java.util.Map.of(SUB_VIDEO, CAT_GENERAL, SUB_SHADERS, CAT_GENERAL, SUB_MORE, CAT_GENERAL,
            SUB_PAD, CAT_CONTROLS, CAT_OTHER, CAT_GAME);

    private record Page(String category, int part, int parts, List<Item> items) {}

    private final List<Page> pages = new ArrayList<>();
    /** Accion de "valor anterior" (X) de las opciones que ciclan entre varios valores; las demas hacen lo mismo que A. */
    private final java.util.Map<String, Runnable> prevActions = new java.util.HashMap<>();

    /** Boton de una opcion: A la avanza, X (clic derecho) la devuelve al valor anterior. */
    private static class StepButton extends Button {
        private final Runnable back;

        StepButton(int x, int y, int w, int h, Component text, OnPress press, Runnable back) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
            this.back = back;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (button == 1 && this.active && this.visible && this.clicked(mx, my)) {
                this.playDownSound(Minecraft.getInstance().getSoundManager());
                back.run();
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }
    }

    private final Screen parent;
    private final List<Item> items = new ArrayList<>();
    private final java.util.Map<String, Button> buttons = new java.util.HashMap<>();
    private net.minecraft.client.gui.components.AbstractWidget back, prev, nextPage;
    private int page;
    /** Aun no se ha elegido categoria (se ven las opciones de la primera). */
    private boolean inMenu = true;
    /** Jugador del que se copian los ajustes (por defecto el siguiente al propio). */
    private int copySource;
    private boolean resetArmed;

    public PlayerSettingsScreen(int slot, Screen parent) {
        super(slot, I18n.lit("Ajustes del jugador " + (slot + 1)));
        this.parent = parent;
        this.copySource = nextOther(slot);
    }

    /** El siguiente jugador (0 a 3) distinto del propio. */
    private int nextOther(int from) {
        int n = (from + 1) % dev.consolepad.pad.PadManager.MAX_PLAYERS;
        return n == slot ? (n + 1) % dev.consolepad.pad.PadManager.MAX_PLAYERS : n;
    }

    private static String dz(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    public static float nextFloat(float[] options, float current) {
        int idx = 0;
        float best = Float.MAX_VALUE;
        for (int k = 0; k < options.length; k++) {
            float d = Math.abs(options[k] - current);
            if (d < best) {
                best = d;
                idx = k;
            }
        }
        return options[(idx + 1) % options.length];
    }

    public static float prevFloat(float[] options, float current) {
        int idx = 0;
        float best = Float.MAX_VALUE;
        for (int k = 0; k < options.length; k++) {
            float d = Math.abs(options[k] - current);
            if (d < best) {
                best = d;
                idx = k;
            }
        }
        return options[(idx + options.length - 1) % options.length];
    }

    private static int prevInt(int[] options, int current) {
        int idx = 0;
        for (int k = 0; k < options.length; k++) if (options[k] == current) idx = k;
        return options[(idx + options.length - 1) % options.length];
    }

    private static int nextInt(int[] options, int current) {
        int idx = 0;
        for (int k = 0; k < options.length; k++) if (options[k] == current) idx = k;
        return options[(idx + 1) % options.length];
    }

    private static String targetName(float v) {
        int best = 0;
        for (int k = 0; k < TARGET_SLOWDOWNS.length; k++) if (Math.abs(TARGET_SLOWDOWNS[k] - v) < Math.abs(TARGET_SLOWDOWNS[best] - v)) best = k;
        return I18n.tr(TARGET_NAMES[best]);
    }

    private static String fovCompName(float v) {
        int best = 0;
        for (int k = 0; k < FOV_COMPS.length; k++) if (Math.abs(FOV_COMPS[k] - v) < Math.abs(FOV_COMPS[best] - v)) best = k;
        return I18n.tr(FOV_COMP_NAMES[best]);
    }

    private static String dropRateName(int v) {
        for (int k = 0; k < DROP_RATES.length; k++) if (DROP_RATES[k] == v) return I18n.tr(DROP_RATE_NAMES[k]);
        return I18n.tr(DROP_RATE_NAMES[0]);
    }

    private static String vibrationName(float v) {
        int best = 0;
        for (int k = 0; k < VIBRATIONS.length; k++) if (Math.abs(VIBRATIONS[k] - v) < Math.abs(VIBRATIONS[best] - v)) best = k;
        return I18n.tr(VIBRATION_NAMES[best]);
    }

    private static String languageName(String l) {
        return "es".equals(l) ? "Español" : "en".equals(l) ? "English" : I18n.tr("automático (el del juego)");
    }

    private static String nextLanguage(String l) {
        return "auto".equals(l) ? "es" : "es".equals(l) ? "en" : "auto";
    }

    private static String yesNo(boolean v) {
        return I18n.tr(v ? "sí" : "no");
    }

    private static String modeLabel(String name, boolean toggle, PadSettings s) {
        return name + ": " + (s.toggleHolds ? I18n.tr("alternar (accesibilidad)") : toggle ? "alternar" : "mantener");
    }

    public static final int[] SIM_DISTANCES = {5, 6, 8, 10, 12, 16, 24, 32};

    private static int nearest(float[] options, float v) {
        int best = 0;
        for (int k = 0; k < options.length; k++) if (Math.abs(options[k] - v) < Math.abs(options[best] - v)) best = k;
        return best;
    }

    private static int indexOf(int[] options, int v) {
        int best = 0;
        for (int k = 0; k < options.length; k++) if (Math.abs(options[k] - v) < Math.abs(options[best] - v)) best = k;
        return best;
    }

    /** Distancia de simulacion: es del juego (la usa el servidor integrado para todos). */
    private static void setSimulation(int v) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.simulationDistance().set(v);
        mc.options.save();
    }

    /** El jugador de este slot en el servidor integrado, o null (partida en un servidor de fuera o jugador aun sin entrar). */
    private net.minecraft.server.level.ServerPlayer serverPlayer() {
        Minecraft mc = Minecraft.getInstance();
        var srv = mc.getSingleplayerServer();
        if (srv == null) return null;
        net.minecraft.world.entity.player.Player p = slot == 0 ? mc.player : (SecondaryPlayers.context(slot) == null ? null : SecondaryPlayers.context(slot).player);
        return p == null ? null : srv.getPlayerList().getPlayer(p.getUUID());
    }

    private static String modeName(net.minecraft.world.level.GameType t) {
        return I18n.tr(switch (t) {
            case SURVIVAL -> "Supervivencia";
            case CREATIVE -> "Creativo";
            case ADVENTURE -> "Aventura";
            case SPECTATOR -> "Espectador";
        });
    }

    private String gameModeName() {
        var sp = serverPlayer();
        return sp == null ? I18n.tr("no disponible") : modeName(sp.gameMode.getGameModeForPlayer());
    }

    /** Cambia el modo de juego de este jugador (solo el suyo), en el hilo del servidor. */
    private void nextGameMode() {
        var sp = serverPlayer();
        if (sp == null) return;
        var next = net.minecraft.world.level.GameType.byId((sp.gameMode.getGameModeForPlayer().getId() + 1) % 4);
        sp.server.execute(() -> sp.setGameMode(next));
    }

    private boolean canChangeDifficulty() {
        Minecraft mc = Minecraft.getInstance();
        var srv = mc.getSingleplayerServer();
        return srv != null && !srv.getWorldData().isDifficultyLocked() && !srv.getWorldData().isHardcore();
    }

    private String difficultyName() {
        var srv = Minecraft.getInstance().getSingleplayerServer();
        if (srv == null) return I18n.tr("no disponible");
        return I18n.tr(switch (srv.getWorldData().getDifficulty()) {
            case PEACEFUL -> "Pacífica";
            case EASY -> "Fácil";
            case NORMAL -> "Normal";
            case HARD -> "Difícil";
        });
    }

    private void nextDifficulty() {
        var srv = Minecraft.getInstance().getSingleplayerServer();
        if (srv == null || !canChangeDifficulty()) return;
        var next = net.minecraft.world.Difficulty.byId((srv.getWorldData().getDifficulty().getId() + 1) % 4);
        srv.execute(() -> srv.setDifficulty(next, true));
    }

    private boolean lanOpen() {
        var srv = Minecraft.getInstance().getSingleplayerServer();
        return srv != null && srv.isPublished();
    }

    /** Abrir a LAN es de la partida: solo el jugador 1, y solo si aun no esta abierta. */
    private boolean lanOpenable() {
        return slot == 0 && Minecraft.getInstance().getSingleplayerServer() != null && !lanOpen();
    }

    /** Abre una subpagina (Video, Shaders, Mando, Mas ajustes) en su primera pagina. */
    private void openSub(String name) {
        for (int k = 0; k < pages.size(); k++) {
            if (pages.get(k).category().equals(name)) {
                page = k;
                inMenu = false;
                this.rebuildWidgets();
                return;
            }
        }
    }

    /** Pestana de la barra lateral de una categoria (ella misma o la de la que cuelga la subpagina). */
    private static String tabOf(String category) {
        return PARENTS.getOrDefault(category, category);
    }

    private void buildItems() {
        items.clear();
        PadSettings s = settings();
        items.add(new Item("guiScale", () -> I18n.tr("GUI: ") + (s.guiScale <= 0 ? I18n.tr("automática") : String.valueOf(s.guiScale)),
                () -> s.guiScale = nextInt(GUI_SCALES, s.guiScale)));
        items.add(new Item("sens", () -> I18n.tr("Sensibilidad: ") + Math.round(s.lookSpeed), () -> s.lookSpeed = nextFloat(SPEEDS, s.lookSpeed)));
        items.add(new Item("fov", () -> I18n.tr("Campo de visión: ") + (s.fov <= 0 ? I18n.tr("global") : String.valueOf(s.fov)), () -> s.fov = nextInt(FOVS, s.fov)));
        items.add(new Item("viewDist", () -> I18n.fmt("Renderizado: {0} (activa {1})", s.viewDistance <= 0 ? I18n.tr("global") : String.valueOf(s.viewDistance), PerfLimits.viewDistanceFor(slot, Minecraft.getInstance().options.renderDistance().get())), () -> s.viewDistance = nextInt(VIEW_DISTANCES, s.viewDistance)));
        items.add(new Item("moveDead", () -> I18n.tr("Zona muerta del movimiento: ") + dz(s.moveDeadzone), () -> s.moveDeadzone = nextFloat(DEADZONES, s.moveDeadzone)));
        items.add(new Item("lookDead", () -> I18n.tr("Zona muerta de la cámara: ") + dz(s.lookDeadzone), () -> s.lookDeadzone = nextFloat(DEADZONES, s.lookDeadzone)));
        items.add(new Item("sensY", () -> I18n.tr("Sensibilidad vertical: ") + Math.round(s.lookSpeedY()), () -> s.lookSpeedY = nextFloat(SPEEDS, s.lookSpeedY())));
        items.add(new Item("lookCurve", () -> I18n.tr("Curva de cámara: ") + I18n.tr(s.lookCurve.label), () -> s.lookCurve = LookControl.Curve.values()[(s.lookCurve.ordinal() + 1) % LookControl.Curve.values().length]));
        items.add(new Item("aimSens", () -> I18n.tr("Sensibilidad al apuntar: ") + Math.round(s.aimSensitivity * 100) + " %", () -> s.aimSensitivity = nextFloat(AIM_SENS, s.aimSensitivity)));
        items.add(new Item("targetSlowdown", () -> I18n.tr("Ayuda de apuntado: ") + targetName(s.targetSlowdown), () -> s.targetSlowdown = nextFloat(TARGET_SLOWDOWNS, s.targetSlowdown)));
        items.add(new Item("vibration", () -> I18n.tr("Vibración del mando: ") + vibrationName(s.vibration), () -> {
            s.vibration = nextFloat(VIBRATIONS, s.vibration);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220); // se nota al elegirla
        }));
        items.add(new Item("autoJump", () -> I18n.tr("Salto automático: ") + I18n.tr(AUTO_JUMP_NAMES[Math.max(0, Math.min(2, s.autoJump))]), () -> s.autoJump = (s.autoJump + 1) % 3));
        items.add(new Item("vibDamage", () -> I18n.tr("Vibración por daño: ") + vibrationName(s.vibDamage), () -> {
            s.vibDamage = nextFloat(VIBRATIONS, s.vibDamage);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.DAMAGE);
        }));
        items.add(new Item("vibActions", () -> I18n.tr("Vibración por acciones: ") + vibrationName(s.vibActions), () -> {
            s.vibActions = nextFloat(VIBRATIONS, s.vibActions);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.ACTION);
        }));
        items.add(new Item("vibWorld", () -> I18n.tr("Vibración del entorno: ") + vibrationName(s.vibWorld), () -> {
            s.vibWorld = nextFloat(VIBRATIONS, s.vibWorld);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.WORLD);
        }));
        items.add(new Item("dropRate", () -> I18n.tr("Repetir al soltar objetos: ") + dropRateName(s.dropInterval), () -> s.dropInterval = nextInt(DROP_RATES, s.dropInterval)));
        items.add(new Item("invertY", () -> I18n.tr("Invertir eje Y: ") + yesNo(s.invertY), () -> s.invertY = !s.invertY));
        items.add(new Item("doubleTap", () -> I18n.tr("Correr con doble toque: ") + yesNo(s.doubleTapSprint), () -> s.doubleTapSprint = !s.doubleTapSprint));
        items.add(new Item("cursorSpeed", () -> I18n.tr("Velocidad del cursor: ") + Math.round(s.cursorSpeed), () -> s.cursorSpeed = nextFloat(CURSOR_SPEEDS, s.cursorSpeed)));
        items.add(new Item("autoKeyboard", () -> I18n.tr("Teclado automático: ") + yesNo(s.autoKeyboard), () -> s.autoKeyboard = !s.autoKeyboard));
        items.add(new Item("snapNav", () -> I18n.tr("Cursor en menús: ") + (s.snapNav ? I18n.tr("por casillas") : I18n.tr("libre")), () -> s.snapNav = !s.snapNav));
        items.add(new Item("assignPads", () -> I18n.tr("Asignar mandos..."), () -> Minecraft.getInstance().setScreen(new PadAssignScreen(slot, this))));
        items.add(new Item("wheel", () -> I18n.tr("Rueda de acciones: ") + (s.wheel == null ? I18n.tr("la de todos") : I18n.tr("propia")) + "...", () -> Minecraft.getInstance().setScreen(new WheelEditorScreen(slot, this))));
        items.add(new Item("profile", () -> I18n.tr("Perfil: ") + (Profiles.of(slot) == null ? I18n.tr("ninguno") : Profiles.of(slot).name) + "...", () -> Minecraft.getInstance().setScreen(new ProfilesScreen(slot, this))));
        items.add(new Item("name", () -> I18n.tr("Nombre: ") + PlayerLabels.labelOf(slot), () -> Minecraft.getInstance().setScreen(new PlayerNameScreen(slot, this))));
        items.add(new Item("labelColor", () -> I18n.tr("Color de la etiqueta: ") + I18n.tr(PlayerLabels.COLOR_NAMES[s.labelColor % PlayerLabels.COLOR_NAMES.length]), () -> {
            s.labelColor = (s.labelColor + 1) % PlayerLabels.COLOR_NAMES.length;
            PlayerLabels.refreshAll(Minecraft.getInstance());
        }));
        items.add(new Item("fovComp", () -> I18n.tr("Compensar campo de visión: ") + fovCompName(s.fovComp), () -> s.fovComp = nextFloat(FOV_COMPS, s.fovComp)));
        items.add(new Item("brightness", () -> I18n.tr("Brillo: ") + (s.brightness < 0f ? I18n.tr("como el juego") : Math.round(s.brightness * 100) + " %"), () -> s.brightness = nextFloat(BRIGHTNESSES, s.brightness)));
        items.add(new Item("shaderOff", () -> I18n.tr("Shader: ") + (s.shaderOff ? I18n.tr("apagado") : I18n.tr("encendido")), () -> s.shaderOff = !s.shaderOff));
        items.add(new Item("shaderShadows", () -> I18n.tr("Shader: sombras: ") + (s.shaderShadows == 0 ? I18n.tr("como el pack") : yesNo(s.shaderShadows == 1)), () -> s.shaderShadows = (s.shaderShadows + 1) % 3));
        items.add(new Item("shaderSoft", () -> I18n.tr("Shader: luz suave: ") + (s.shaderSoft < 0f ? I18n.tr("como el pack") : String.format(java.util.Locale.ROOT, "%.2f", s.shaderSoft)), () -> s.shaderSoft = nextFloat(SHADER_SOFTS, s.shaderSoft)));
        items.add(new Item("shaderSat", () -> I18n.tr("Shader: saturación: ") + (s.shaderSaturation < 0f ? I18n.tr("como el pack") : String.format(java.util.Locale.ROOT, "%.2f", s.shaderSaturation)), () -> s.shaderSaturation = nextFloat(SHADER_SATS, s.shaderSaturation)));
        items.add(new Item("playerColors", () -> I18n.tr("Colores del jugador: ") + yesNo(s.playerColors), () -> s.playerColors = !s.playerColors));
        items.add(new Item("lowHealthFlash", () -> I18n.tr("Destello con poca vida: ") + yesNo(s.lowHealthFlash), () -> s.lowHealthFlash = !s.lowHealthFlash));
        items.add(new Item("borderlessFullscreen", () -> I18n.tr("Pantalla completa (F11) en ventana sin bordes: ") + yesNo(SplitSettings.borderlessFullscreen()), () -> SplitSettings.setBorderlessFullscreen(!SplitSettings.borderlessFullscreen())));
        items.add(new Item("extraWindows", () -> I18n.tr("Ventana propia para cada jugador (todos): ") + yesNo(SplitSettings.extraWindows()), () -> SplitSettings.setExtraWindows(!SplitSettings.extraWindows())));
        items.add(new Item("spanMonitors", () -> I18n.tr("Un monitor por jugador (todos): ") + yesNo(SplitSettings.spanMonitors()), () -> SplitSettings.setSpanMonitors(!SplitSettings.spanMonitors())));
        items.add(new Item("separators", () -> I18n.tr("Línea entre jugadores (todos): ") + yesNo(SplitSettings.separators()), () -> SplitSettings.setSeparators(!SplitSettings.separators())));
        items.add(new Item("sleepNotice", () -> I18n.tr("Aviso de quién duerme (todos): ") + yesNo(SplitSettings.sleepNotice()), () -> SplitSettings.setSleepNotice(!SplitSettings.sleepNotice())));
        items.add(new Item("language", () -> I18n.tr("Idioma de los menús: ") + languageName(SplitSettings.language()), () -> SplitSettings.setLanguage(nextLanguage(SplitSettings.language()))));
        items.add(new Item("savingMode", () -> I18n.tr("Modo ahorro (todos): ") + yesNo(SplitSettings.savingMode()), () -> SplitSettings.setSavingMode(!SplitSettings.savingMode())));
        items.add(new Item("hudMargin", () -> I18n.tr("Zona segura del HUD: ") + s.hudMargin + " %", () -> s.hudMargin = nextInt(HUD_MARGINS, s.hudMargin)));
        items.add(new Item("hudOpacity", () -> I18n.tr("Opacidad del HUD: ") + Math.round(s.hudOpacity * 100) + " %", () -> s.hudOpacity = nextFloat(HUD_OPACITIES, s.hudOpacity)));
        items.add(new Item("showHud", () -> I18n.tr("Mostrar HUD: ") + yesNo(s.showHud), () -> s.showHud = !s.showHud));
        items.add(new Item("showHand", () -> I18n.tr("Mostrar mano: ") + yesNo(s.showHand), () -> s.showHand = !s.showHand));
        items.add(new Item("layout", () -> I18n.tr("Disposición de botones: ") + ButtonLayouts.name(s), () -> ButtonLayouts.apply(s, ButtonLayouts.next(s))));
        items.add(new Item("sneakMode", () -> modeLabel(I18n.tr("Agacharse"), s.sneakToggle, s), () -> s.sneakToggle = !s.sneakToggle));
        items.add(new Item("sprintMode", () -> modeLabel(I18n.tr("Correr"), s.sprintToggle, s), () -> s.sprintToggle = !s.sprintToggle));
        items.add(new Item("attackMode", () -> modeLabel(I18n.tr("Atacar"), s.attackToggle, s), () -> s.attackToggle = !s.attackToggle));
        items.add(new Item("p1Keyboard", () -> I18n.tr("Jugador 1 juega con (todos): ") + (SplitSettings.p1Keyboard() ? I18n.tr("teclado y ratón") : I18n.tr("mando")), () -> SplitSettings.setP1Keyboard(!SplitSettings.p1Keyboard())));
        items.add(new Item("mapQuadrant", () -> I18n.tr("Mapa grande con 3 jugadores (todos): ") + yesNo(SplitSettings.mapQuadrant()), () -> SplitSettings.setMapQuadrant(!SplitSettings.mapQuadrant())));
        items.add(new Item("friendlyFire", () -> I18n.tr("Daño entre jugadores (todos): ") + yesNo(SplitSettings.friendlyFire()), () -> SplitSettings.setFriendlyFire(!SplitSettings.friendlyFire())));
        items.add(new Item("deathNotice", () -> I18n.tr("Aviso cuando muere alguien (todos): ") + yesNo(SplitSettings.deathNotice()), () -> SplitSettings.setDeathNotice(!SplitSettings.deathNotice())));
        items.add(new Item("farWarning", () -> I18n.tr("Aviso de compañero lejos (todos): ") + (SplitSettings.farWarning() == 0 ? I18n.tr("nunca") : SplitSettings.farWarning() + " " + I18n.tr("bloques")),
                () -> SplitSettings.setFarWarning(nextInt(FAR_WARNINGS, SplitSettings.farWarning()))));
        items.add(new Item("easyProfile", () -> I18n.tr("Aplicar perfil sencillo a este jugador"), () -> {
            applyEasyProfile(s);
            ConsolePad.PADS.saveSettings();
            this.rebuildWidgets();
        }));
        items.add(new Item("copySource", () -> I18n.tr("Copiar ajustes de: ") + PlayerLabels.labelOf(copySource), () -> copySource = nextOther(copySource)));
        items.add(new Item("copyDo", () -> I18n.tr("Copiar ahora a este jugador"), () -> {
            s.copyFrom(ConsolePad.PADS.slot(copySource).settings);
            ConsolePad.PADS.saveSettings();
            resetArmed = false;
            this.rebuildWidgets();
        }));
        items.add(new Item("reset", () -> resetArmed ? I18n.tr("¿Seguro? Pulsa otra vez para restablecer") : I18n.tr("Restablecer ajustes de fábrica"), () -> {
            if (!resetArmed) {
                resetArmed = true;
                return;
            }
            s.resetToDefaults();
            ConsolePad.PADS.saveSettings();
            resetArmed = false;
            this.rebuildWidgets();
        }));
        items.add(new Item("showMinimap", () -> I18n.tr("Minimapa: ") + yesNo(s.showMinimap), () -> s.showMinimap = !s.showMinimap));
        items.add(new Item("showCoords", () -> I18n.tr("Mostrar coordenadas: ") + yesNo(s.showCoords), () -> s.showCoords = !s.showCoords));
        items.add(new Item("paperDoll", () -> I18n.tr("Muñeco del jugador: ") + yesNo(s.paperDoll), () -> s.paperDoll = !s.paperDoll));
        items.add(new Item("bedMarker", () -> I18n.tr("Marcar mi cama: ") + yesNo(s.showBedMarker), () -> s.showBedMarker = !s.showBedMarker));
        items.add(new Item("companionDistance", () -> I18n.tr("Distancia del compañero: ") + yesNo(s.showCompanionDistance), () -> s.showCompanionDistance = !s.showCompanionDistance));
        items.add(new Item("showCompanions", () -> I18n.tr("Indicador del compañero: ") + yesNo(s.showCompanions), () -> s.showCompanions = !s.showCompanions));
        items.add(new Item("showDirection",() -> I18n.tr("Mostrar dirección: ") + yesNo(s.showDirection), () -> s.showDirection = !s.showDirection));
        items.add(new Item("showFps", () -> I18n.tr("Mostrar FPS: ") + yesNo(s.showFps), () -> s.showFps = !s.showFps));
        items.add(new Item("bigHints", () -> I18n.tr("Ayuda de botones grande: ") + yesNo(s.bigHints), () -> s.bigHints = !s.bigHints));
        items.add(new Item("reduceEffects", () -> I18n.tr("Menos efectos de pantalla: ") + yesNo(s.reduceEffects), () -> s.reduceEffects = !s.reduceEffects));
        items.add(new Item("toggleHolds", () -> I18n.tr("Mantener como alternar: ") + yesNo(s.toggleHolds), () -> s.toggleHolds = !s.toggleHolds));
        items.add(new Item("iconStyle", () -> I18n.tr("Iconos de botones: ") + I18n.tr(ICON_STYLES[Math.floorMod(s.iconStyle, ICON_STYLES.length)]), () -> s.iconStyle = (s.iconStyle + 1) % ICON_STYLES.length));
        items.add(new Item("hints", () -> I18n.tr("Ayuda de botones: ") + yesNo(s.showHints), () -> s.showHints = !s.showHints));
        Minecraft mcx = Minecraft.getInstance();
        boolean p1 = slot == 0;
        items.add(new Item("gameMode", () -> I18n.tr("Modo de juego: ") + gameModeName(), this::nextGameMode, () -> serverPlayer() != null));
        items.add(new Item("difficulty", () -> I18n.tr("Dificultad (todos): ") + difficultyName(), this::nextDifficulty, this::canChangeDifficulty));
        items.add(new Item("simDist", () -> I18n.tr("Simulación (todos): ") + mcx.options.simulationDistance().get(),
                () -> setSimulation(nextInt(SIM_DISTANCES, mcx.options.simulationDistance().get()))));
        items.add(new Item("openLan", () -> I18n.tr("Open LAN: ") + yesNo(lanOpen()), () -> {
            if (lanOpenable()) mcx.setScreen(new net.minecraft.client.gui.screens.ShareToLanScreen(this));
        }, this::lanOpenable));
        items.add(new Item("video", () -> I18n.tr("Vídeo..."), () -> openSub(SUB_VIDEO)));
        items.add(new Item("audio", () -> I18n.tr("Audio..."), () -> mcx.setScreen(new net.minecraft.client.gui.screens.options.SoundOptionsScreen(this, mcx.options)), () -> p1));
        items.add(new Item("resourcePacks", () -> I18n.tr("Paquete de recursos..."), () -> mcx.setScreen(new net.minecraft.client.gui.screens.packs.PackSelectionScreen(
                mcx.getResourcePackRepository(), repo -> {
                    mcx.options.updateResourcePacks(repo);
                    mcx.setScreen(this);
                }, mcx.getResourcePackDirectory(), Component.translatable("resourcePack.title"))), () -> p1));
        items.add(new Item("shaders", () -> I18n.tr("Shaders..."), () -> openSub(SUB_SHADERS)));
        items.add(new Item("more", () -> I18n.tr("Más ajustes..."), () -> openSub(SUB_MORE)));
        items.add(new Item("controller", () -> I18n.tr("Mando..."), () -> openSub(SUB_PAD)));
        items.add(new Item("mouseKeyboard", () -> I18n.tr("Mouse y teclado..."),
                () -> mcx.setScreen(new net.minecraft.client.gui.screens.options.controls.ControlsScreen(this, mcx.options)), () -> p1));
        sliders.clear();
        sliders.put("sens", new SliderSpec(SPEEDS.length, () -> nearest(SPEEDS, s.lookSpeed), k -> s.lookSpeed = SPEEDS[k]));
        sliders.put("fov", new SliderSpec(FOVS.length, () -> indexOf(FOVS, s.fov), k -> s.fov = FOVS[k]));
        sliders.put("simDist", new SliderSpec(SIM_DISTANCES.length, () -> indexOf(SIM_DISTANCES, mcx.options.simulationDistance().get()), k -> setSimulation(SIM_DISTANCES[k])));
        prevActions.clear();
        prevActions.put("simDist", () -> setSimulation(prevInt(SIM_DISTANCES, mcx.options.simulationDistance().get())));
        prevActions.put("guiScale", () -> s.guiScale = prevInt(GUI_SCALES, s.guiScale));
        prevActions.put("sens", () -> s.lookSpeed = prevFloat(SPEEDS, s.lookSpeed));
        prevActions.put("fov", () -> s.fov = prevInt(FOVS, s.fov));
        prevActions.put("viewDist", () -> s.viewDistance = prevInt(VIEW_DISTANCES, s.viewDistance));
        prevActions.put("moveDead", () -> s.moveDeadzone = prevFloat(DEADZONES, s.moveDeadzone));
        prevActions.put("lookDead", () -> s.lookDeadzone = prevFloat(DEADZONES, s.lookDeadzone));
        prevActions.put("sensY", () -> s.lookSpeedY = prevFloat(SPEEDS, s.lookSpeedY()));
        prevActions.put("lookCurve", () -> s.lookCurve = LookControl.Curve.values()[(s.lookCurve.ordinal() + LookControl.Curve.values().length - 1) % LookControl.Curve.values().length]);
        prevActions.put("targetSlowdown", () -> s.targetSlowdown = prevFloat(TARGET_SLOWDOWNS, s.targetSlowdown));
        prevActions.put("vibration", () -> {
            s.vibration = prevFloat(VIBRATIONS, s.vibration);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220);
        });
        prevActions.put("autoJump", () -> s.autoJump = (s.autoJump + 2) % 3);
        prevActions.put("fovComp", () -> s.fovComp = prevFloat(FOV_COMPS, s.fovComp));
        prevActions.put("vibDamage", () -> {
            s.vibDamage = prevFloat(VIBRATIONS, s.vibDamage);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.DAMAGE);
        });
        prevActions.put("vibActions", () -> {
            s.vibActions = prevFloat(VIBRATIONS, s.vibActions);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.ACTION);
        });
        prevActions.put("vibWorld", () -> {
            s.vibWorld = prevFloat(VIBRATIONS, s.vibWorld);
            dev.consolepad.pad.Rumble.pulse(slot, 0.6f, 0.6f, 220, dev.consolepad.pad.Rumble.Kind.WORLD);
        });
        prevActions.put("dropRate", () -> s.dropInterval = prevInt(DROP_RATES, s.dropInterval));
        prevActions.put("brightness", () -> s.brightness = prevFloat(BRIGHTNESSES, s.brightness));
        prevActions.put("shaderShadows", () -> s.shaderShadows = (s.shaderShadows + 2) % 3);
        prevActions.put("shaderSoft", () -> s.shaderSoft = prevFloat(SHADER_SOFTS, s.shaderSoft));
        prevActions.put("shaderSat", () -> s.shaderSaturation = prevFloat(SHADER_SATS, s.shaderSaturation));
        prevActions.put("aimSens", () -> s.aimSensitivity = prevFloat(AIM_SENS, s.aimSensitivity));
        prevActions.put("cursorSpeed", () -> s.cursorSpeed = prevFloat(CURSOR_SPEEDS, s.cursorSpeed));
        prevActions.put("hudMargin", () -> s.hudMargin = prevInt(HUD_MARGINS, s.hudMargin));
        prevActions.put("hudOpacity", () -> s.hudOpacity = prevFloat(HUD_OPACITIES, s.hudOpacity));
        prevActions.put("iconStyle", () -> s.iconStyle = (s.iconStyle + ICON_STYLES.length - 1) % ICON_STYLES.length);
        prevActions.put("labelColor", () -> {
            s.labelColor = (s.labelColor + PlayerLabels.COLOR_NAMES.length - 1) % PlayerLabels.COLOR_NAMES.length;
            PlayerLabels.refreshAll(Minecraft.getInstance());
        });
        buildPages();
    }

    // ---- Aspecto de los ajustes de Minecraft for Windows: cabecera clara con "<", barra lateral de categorias y filas con icono y control ----

    private static final int MARGIN = 4, HEADER_H = 18, PITCH_ROW = 19, ROW_HGT = 17;
    private static final int COL_HEADER = WinStyle.HEADER, COL_HEADER_EDGE = WinStyle.HEADER_EDGE, COL_FRAME = WinStyle.FRAME, COL_PANEL = WinStyle.BODY,
            COL_SIDE = WinStyle.SIDE, COL_DARK_TEXT = WinStyle.DARK_TEXT, COL_RULE = WinStyle.RULE, COL_ON = WinStyle.ON, COL_ON_EDGE = WinStyle.ON_EDGE;

    /** Opciones de si/no que se dibujan como interruptor (las demas que ciclan, como desplegable). */
    private static final java.util.Set<String> TOGGLES = java.util.Set.of("hints", "invertY", "doubleTap", "autoKeyboard", "playerColors", "lowHealthFlash",
            "separators", "spanMonitors", "borderlessFullscreen", "extraWindows", "sleepNotice", "savingMode", "showHud", "showHand", "mapQuadrant", "friendlyFire", "deathNotice", "showMinimap", "showCoords", "paperDoll",
            "bedMarker", "companionDistance", "showCompanions", "showDirection", "showFps", "bigHints", "reduceEffects", "toggleHolds", "shaderOff", "snapNav",
            "openLan");

    /** Icono (un objeto del juego) de cada pestana y subpagina. */
    private static final java.util.Map<String, net.minecraft.world.item.Item> CATEGORY_ICONS = java.util.Map.of(
            CAT_GAME, net.minecraft.world.item.Items.GRASS_BLOCK, CAT_GENERAL, net.minecraft.world.item.Items.COMPARATOR,
            CAT_ACCESS, net.minecraft.world.item.Items.TOTEM_OF_UNDYING, CAT_CONTROLS, net.minecraft.world.item.Items.LEVER,
            SUB_VIDEO, net.minecraft.world.item.Items.PAINTING, SUB_SHADERS, net.minecraft.world.item.Items.AMETHYST_SHARD,
            SUB_PAD, net.minecraft.world.item.Items.LEVER, SUB_MORE, net.minecraft.world.item.Items.NAME_TAG);

    private static net.minecraft.world.item.Item categoryIcon(String name) {
        return CATEGORY_ICONS.getOrDefault(name, net.minecraft.world.item.Items.CHEST);
    }

    /** Icono propio de algunas opciones; las demas llevan el de su categoria. */
    private static final java.util.Map<String, net.minecraft.world.item.Item> ITEM_ICONS = java.util.Map.ofEntries(
            java.util.Map.entry("fov", net.minecraft.world.item.Items.ENDER_EYE),
            java.util.Map.entry("gameMode", net.minecraft.world.item.Items.DIAMOND_PICKAXE),
            java.util.Map.entry("difficulty", net.minecraft.world.item.Items.ZOMBIE_HEAD),
            java.util.Map.entry("simDist", net.minecraft.world.item.Items.REPEATER),
            java.util.Map.entry("openLan", net.minecraft.world.item.Items.ENDER_PEARL),
            java.util.Map.entry("video", net.minecraft.world.item.Items.PAINTING),
            java.util.Map.entry("audio", net.minecraft.world.item.Items.JUKEBOX),
            java.util.Map.entry("resourcePacks", net.minecraft.world.item.Items.BOOKSHELF),
            java.util.Map.entry("shaders", net.minecraft.world.item.Items.AMETHYST_SHARD),
            java.util.Map.entry("more", net.minecraft.world.item.Items.NAME_TAG),
            java.util.Map.entry("controller", net.minecraft.world.item.Items.LEVER),
            java.util.Map.entry("sens", net.minecraft.world.item.Items.SPYGLASS),
            java.util.Map.entry("mouseKeyboard", net.minecraft.world.item.Items.STONE_BUTTON),
            java.util.Map.entry("aimSens", net.minecraft.world.item.Items.BOW),
            java.util.Map.entry("targetSlowdown", net.minecraft.world.item.Items.TARGET),
            java.util.Map.entry("invertY", net.minecraft.world.item.Items.ARROW),
            java.util.Map.entry("autoJump", net.minecraft.world.item.Items.RABBIT_FOOT),
            java.util.Map.entry("dropRate", net.minecraft.world.item.Items.DROPPER),
            java.util.Map.entry("sneakMode", net.minecraft.world.item.Items.CHAINMAIL_BOOTS),
            java.util.Map.entry("sprintMode", net.minecraft.world.item.Items.SUGAR),
            java.util.Map.entry("attackMode", net.minecraft.world.item.Items.IRON_SWORD),
            java.util.Map.entry("guiScale", net.minecraft.world.item.Items.ITEM_FRAME),
            java.util.Map.entry("viewDist", net.minecraft.world.item.Items.GRASS_BLOCK),
            java.util.Map.entry("brightness", net.minecraft.world.item.Items.GLOWSTONE_DUST),
            java.util.Map.entry("shaderOff", net.minecraft.world.item.Items.AMETHYST_SHARD),
            java.util.Map.entry("shaderShadows", net.minecraft.world.item.Items.AMETHYST_SHARD),
            java.util.Map.entry("shaderSoft", net.minecraft.world.item.Items.AMETHYST_SHARD),
            java.util.Map.entry("shaderSat", net.minecraft.world.item.Items.AMETHYST_SHARD),
            java.util.Map.entry("language", net.minecraft.world.item.Items.BOOK),
            java.util.Map.entry("savingMode", net.minecraft.world.item.Items.REDSTONE),
            java.util.Map.entry("showFps", net.minecraft.world.item.Items.CLOCK),
            java.util.Map.entry("showHand", net.minecraft.world.item.Items.IRON_PICKAXE),
            java.util.Map.entry("showCoords", net.minecraft.world.item.Items.COMPASS),
            java.util.Map.entry("showMinimap", net.minecraft.world.item.Items.MAP),
            java.util.Map.entry("paperDoll", net.minecraft.world.item.Items.ARMOR_STAND),
            java.util.Map.entry("bedMarker", net.minecraft.world.item.Items.RED_BED),
            java.util.Map.entry("friendlyFire", net.minecraft.world.item.Items.IRON_SWORD),
            java.util.Map.entry("deathNotice", net.minecraft.world.item.Items.SKELETON_SKULL),
            java.util.Map.entry("vibration", net.minecraft.world.item.Items.NOTE_BLOCK),
            java.util.Map.entry("vibDamage", net.minecraft.world.item.Items.NOTE_BLOCK),
            java.util.Map.entry("vibActions", net.minecraft.world.item.Items.NOTE_BLOCK),
            java.util.Map.entry("vibWorld", net.minecraft.world.item.Items.NOTE_BLOCK),
            java.util.Map.entry("wheel", net.minecraft.world.item.Items.CLOCK),
            java.util.Map.entry("reset", net.minecraft.world.item.Items.BARRIER));

    /** Alto libre para la ventana: hasta la barra de ayuda de botones. */
    private int availH() {
        return footerY() + ROW_H - 2;
    }

    /** Ventana centrada que no ocupa toda la region (se ve el juego alrededor), como los ajustes de Windows; en regiones pequenas casi llena. */
    private int winW() {
        return Math.max(Math.min(this.width - 8, 300), Math.min(520, Math.min(this.width - 8, Math.round(this.width * 0.84f))));
    }

    private int winH() {
        int avail = availH();
        return Math.max(Math.min(avail - 8, 190), Math.min(320, Math.min(avail - 8, Math.round(avail * 0.9f))));
    }

    private int winL() {
        return (this.width - winW()) / 2;
    }

    private int winR() {
        return winL() + winW();
    }

    private int winT() {
        return Math.max(4, (availH() - winH()) / 2);
    }

    private int bodyTop() {
        return winT() + HEADER_H;
    }

    /** Borde de abajo de la ventana. */
    private int bodyBottom() {
        return winT() + winH();
    }

    private int sideW() {
        return Math.max(70, Math.min(150, Math.round(winW() * 0.3f)));
    }

    private int contentX() {
        return winL() + sideW() + 2;
    }

    private int contentW() {
        return winR() - contentX();
    }

    private int rowsTop() {
        return bodyTop() + 17;
    }

    private int rowsPerPage() {
        return Math.max(2, (bodyBottom() - 3 - rowsTop()) / PITCH_ROW);
    }

    private int perPage() {
        return rowsPerPage();
    }

    /** Pasa a las opciones de la categoria `index` (su primera pagina). */
    public void openCategory(int index) {
        List<String> names = categoryNames();
        if (index >= 0 && index < names.size()) openSub(names.get(index));
    }

    public boolean inMenu() {
        return inMenu;
    }

    /** Reparte las opciones por categorias y cada categoria por paginas (una categoria nunca comparte pagina con otra). */
    private void buildPages() {
        pages.clear();
        int perPage = perPage();
        java.util.Set<String> placed = new java.util.HashSet<>();
        for (String[] cat : CATEGORIES) {
            List<Item> mine = new ArrayList<>();
            for (int k = 1; k < cat.length; k++) {
                for (Item it : items) {
                    if (it.id().equals(cat[k])) {
                        mine.add(it);
                        placed.add(it.id());
                    }
                }
            }
            int parts = Math.max(1, (mine.size() + perPage - 1) / perPage);
            for (int part = 0; part < parts; part++) {
                pages.add(new Page(cat[0], part, parts, new ArrayList<>(mine.subList(part * perPage, Math.min(mine.size(), (part + 1) * perPage)))));
            }
        }
        List<Item> rest = new ArrayList<>(); // una opcion sin categoria (nueva) no se pierde
        for (Item it : items) if (!placed.contains(it.id())) rest.add(it);
        if (!rest.isEmpty()) pages.add(new Page(CAT_OTHER, 0, 1, rest));
    }

    /** Nombres de las categorias, en orden, y la primera pagina de cada una. */
    private List<String> categoryNames() {
        List<String> names = new ArrayList<>();
        for (Page pg : pages) if (!names.contains(pg.category()) && !PARENTS.containsKey(pg.category())) names.add(pg.category());
        return names;
    }

    private net.minecraft.world.item.ItemStack iconOf(String id, String category) {
        net.minecraft.world.item.Item own = ITEM_ICONS.get(id);
        return new net.minecraft.world.item.ItemStack(own != null ? own : categoryIcon(category));
    }

    /** Dibuja un objeto de 16 px escalado a `size` con su esquina en (x, y). */
    private static void drawIcon(net.minecraft.client.gui.GuiGraphics g, net.minecraft.world.item.ItemStack stack, int x, int y, int size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        float k = size / 16f;
        g.pose().scale(k, k, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private static void bevel(net.minecraft.client.gui.GuiGraphics g, int x, int y, int w, int h, boolean selected, boolean hover) {
        WinStyle.bevel(g, x, y, w, h, selected, hover);
    }

    /** Fila de la barra lateral: icono y nombre de la categoria; la de la pagina actual, en azul. */
    private final class CategoryButton extends net.minecraft.client.gui.components.AbstractButton {
        final int index;
        final String name;

        CategoryButton(int x, int y, int w, int h, int index, String name) {
            super(x, y, w, h, I18n.lit(name));
            this.index = index;
            this.name = name;
        }

        @Override
        public void onPress() {
            openCategory(index);
        }

        @Override
        protected void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            boolean sel = name.equals(tabOf(category()));
            bevel(g, getX(), getY(), width, height, sel, isHoveredOrFocused());
            int icon = Math.min(16, height - 4);
            int tx = getX() + 4;
            if (width >= 60) {
                drawIcon(g, new net.minecraft.world.item.ItemStack(categoryIcon(name)), tx, getY() + (height - icon) / 2 - 1, icon);
                tx += icon + 5;
            }
            var font = Minecraft.getInstance().font;
            g.drawString(font, font.plainSubstrByWidth(name, getX() + width - 3 - tx), tx, getY() + (height - 9) / 2, COL_DARK_TEXT, false);
            if (isHoveredOrFocused() && !sel) g.renderOutline(getX(), getY(), width, height, 0xFFFFFFFF);
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
            this.defaultButtonNarrationText(out);
        }
    }

    /** Boton plano de la cabecera ("<") o de las flechas de pagina. */
    private final class GlyphButton extends net.minecraft.client.gui.components.AbstractButton {
        final String glyph;
        final Runnable action;
        final boolean light;

        GlyphButton(int x, int y, int w, int h, String glyph, boolean light, Runnable action) {
            super(x, y, w, h, I18n.lit(glyph));
            this.glyph = glyph;
            this.action = action;
            this.light = light;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            if (light) {
                if (isHoveredOrFocused()) g.fill(getX(), getY(), getX() + width, getY() + height, 0xFFB9BABD);
            } else {
                bevel(g, getX(), getY(), width, height, false, isHoveredOrFocused());
            }
            var font = Minecraft.getInstance().font;
            g.drawString(font, glyph, getX() + (width - font.width(glyph)) / 2 + 1, getY() + (height - 8) / 2, COL_DARK_TEXT, false);
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
            this.defaultButtonNarrationText(out);
        }
    }

    private enum Kind { TOGGLE, CHOICE, SLIDER, LINK, ACTION }

    /** Fila de una opcion: icono, nombre y su control a la derecha (interruptor, desplegable o flecha). Toda la fila se pulsa. */
    private final class RowButton extends StepButton {
        final Item item;
        final Kind kind;
        final net.minecraft.world.item.ItemStack icon;

        RowButton(int x, int y, int w, int h, Item item, OnPress press, Runnable back) {
            super(x, y, w, h, I18n.lit(item.label().get()), press, back);
            this.item = item;
            String label = item.label().get();
            this.kind = TOGGLES.contains(item.id()) ? Kind.TOGGLE : sliders.containsKey(item.id()) ? Kind.SLIDER
                    : label.endsWith("...") ? Kind.LINK : label.lastIndexOf(": ") > 0 ? Kind.CHOICE : Kind.ACTION;
            this.icon = iconOf(item.id(), category());
            this.active = item.enabled().getAsBoolean();
        }

        /** Zona del deslizador: {x0, x1} de la barra. */
        private int[] track() {
            int ctrlW = Math.max(50, Math.min(120, Math.round(width * 0.42f)));
            int right = getX() + width - 4;
            return new int[] {right - ctrlW, right - 38};
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (kind == Kind.SLIDER && button == 0 && this.active && this.visible && this.clicked(mx, my)) {
                int[] tr = track();
                if (mx >= tr[0] - 3 && mx <= tr[1] + 3) {
                    SliderSpec sp = sliders.get(item.id());
                    int k = (int) Math.round((Math.max(tr[0], Math.min(tr[1], mx)) - tr[0]) / (double) (tr[1] - tr[0]) * (sp.count() - 1));
                    sp.set().accept(k);
                    this.playDownSound(Minecraft.getInstance().getSoundManager());
                    this.setMessage(I18n.lit(item.label().get()));
                    return true;
                }
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        protected void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            var font = Minecraft.getInstance().font;
            int x = getX(), y = getY(), w = width, h = height;
            boolean hot = isHoveredOrFocused();
            g.fill(x, y, x + w, y + h, hot ? 0x40FFFFFF : 0x18000000);
            g.fill(x, y + h, x + w, y + h + 1, COL_RULE);
            if (hot) g.renderOutline(x, y, w, h, 0xFFFFFFFF);
            String label = item.label().get();
            String name = label, value = "";
            int cut = label.lastIndexOf(": ");
            if (kind != Kind.ACTION && cut > 0) {
                name = label.substring(0, cut);
                value = label.substring(cut + 2);
            }
            if (kind == Kind.LINK && value.endsWith("...")) value = value.substring(0, value.length() - 3);
            if (kind == Kind.LINK && cut <= 0) name = label.substring(0, label.length() - 3);
            int iconSize = Math.min(16, h - 3);
            drawIcon(g, icon, x + 3, y + (h - iconSize) / 2, iconSize);
            int tx = x + 3 + iconSize + 5;
            int ctrlW = kind == Kind.TOGGLE ? 26 : kind == Kind.CHOICE || kind == Kind.SLIDER ? Math.max(50, Math.min(120, Math.round(w * 0.42f))) : 0;
            int right = x + w - 4;
            int nameMax = (kind == Kind.CHOICE || kind == Kind.TOGGLE || kind == Kind.SLIDER ? right - ctrlW - 4 : right - 10) - tx;
            if (!this.active && (kind == Kind.LINK || kind == Kind.ACTION)) value = slot == 0 ? I18n.tr("no disponible") : I18n.tr("solo jugador 1");
            if (kind == Kind.LINK && !value.isEmpty()) nameMax = Math.max(nameMax / 2, nameMax - font.width(value) - 6);
            int ty = y + (h - 8) / 2;
            g.drawString(font, font.plainSubstrByWidth(name, Math.max(10, nameMax)), tx, ty, this.active ? 0xFFFFFFFF : 0xFF8A8A8E, this.active);
            switch (kind) {
                case TOGGLE -> {
                    boolean on = value.equals(I18n.tr("sí")) || value.equals(I18n.tr("encendido")) || value.equals(I18n.tr("por casillas"));
                    int tw = ctrlW, th = 11, tx0 = right - tw, ty0 = y + (h - th) / 2;
                    g.fill(tx0, ty0, tx0 + tw, ty0 + th, on ? COL_ON_EDGE : COL_FRAME);
                    g.fill(tx0 + 1, ty0 + 1, tx0 + tw - 1, ty0 + th - 1, on ? COL_ON : 0xFF59595C);
                    if (on) g.fill(tx0 + 5, ty0 + 3, tx0 + 6, ty0 + th - 3, 0xFFFFFFFF); // la rayita de "encendido" de Windows
                    int kw = 11, kx = on ? tx0 + tw - kw : tx0;
                    g.fill(kx, ty0 - 2, kx + kw, ty0 + th + 2, COL_FRAME);
                    g.fill(kx + 1, ty0 - 1, kx + kw - 1, ty0 + th + 1, 0xFFE0E0E2);
                    g.fill(kx + 1, ty0 + th - 1, kx + kw - 1, ty0 + th + 1, 0xFF9A9A9D);
                }
                case CHOICE -> {
                    int bx = right - ctrlW, bh = Math.min(15, h - 2), by = y + (h - bh) / 2;
                    bevel(g, bx, by, ctrlW, bh, false, hot);
                    int arrowX = bx + ctrlW - 10;
                    g.drawString(font, font.plainSubstrByWidth(value, arrowX - bx - 6), bx + 4, by + (bh - 8) / 2, COL_DARK_TEXT, false);
                    int ay = by + bh / 2 - 1; // flecha hacia abajo del desplegable
                    for (int k = 0; k < 3; k++) g.fill(arrowX + k, ay + k, arrowX + 6 - k, ay + k + 1, COL_DARK_TEXT);
                }
                case SLIDER -> {
                    SliderSpec sp = sliders.get(item.id());
                    int[] tr = track();
                    int cyy = y + h / 2;
                    g.fill(tr[0], cyy - 1, tr[1], cyy + 2, COL_FRAME);
                    g.fill(tr[0] + 1, cyy, tr[1] - 1, cyy + 1, 0xFF8E8F92);
                    int n = Math.max(2, sp.count());
                    int kx = tr[0] + Math.round((tr[1] - tr[0]) * Math.max(0, Math.min(n - 1, sp.index().getAsInt())) / (float) (n - 1)) - 3;
                    g.fill(kx, cyy - 6, kx + 7, cyy + 7, COL_FRAME);
                    g.fill(kx + 1, cyy - 5, kx + 6, cyy + 6, hot ? WinStyle.BTN_HI : WinStyle.BTN);
                    g.fill(kx + 1, cyy + 4, kx + 6, cyy + 6, WinStyle.BTN_LO);
                    String v = font.plainSubstrByWidth(value, 36);
                    g.drawString(font, v, right - font.width(v), ty, 0xFFFFFFFF, true);
                }
                case LINK, ACTION -> {
                    if (!value.isEmpty()) {
                        String v = font.plainSubstrByWidth(value, Math.max(10, right - 10 - tx - font.width(name) - 6));
                        g.drawString(font, v, right - 10 - font.width(v), ty, 0xFFB8B8BC, false);
                    }
                    g.drawString(font, ">", right - 5, ty, 0xFFFFFFFF, false);
                }
            }
        }
    }

    @Override
    protected boolean drawsTitle() {
        return false;
    }

    @Override
    protected void init() {
        buildItems();
        buttons.clear();
        int pageCount = pages.size();
        page = Math.max(0, Math.min(page, pageCount - 1));
        int top = bodyTop(), bottom = bodyBottom();
        back = addRenderableWidget(new GlyphButton(winL() + 1, winT() + 1, HEADER_H - 2, HEADER_H - 2, "<", true, this::backOrClose));
        // Barra lateral: una fila por categoria, del alto que quepa.
        List<String> names = categoryNames();
        int sideW = sideW();
        int avail = bottom - top - 6;
        int pitch = Math.max(12, Math.min(24, avail / Math.max(1, names.size())));
        int rowH = Math.max(11, pitch - 2);
        for (int k = 0; k < names.size(); k++) {
            addRenderableWidget(new CategoryButton(winL() + 3, top + 4 + k * pitch, sideW - 6, rowH, k, names.get(k)));
        }
        // Panel derecho: las opciones de la pagina actual.
        int cx = contentX() + 3, cw = contentW() - 6;
        List<Item> shown = pages.isEmpty() ? List.of() : pages.get(page).items();
        for (int k = 0; k < shown.size(); k++) {
            Item it = shown.get(k);
            Runnable prevAct = prevActions.getOrDefault(it.id(), it.next());
            Button b = addRenderableWidget(new RowButton(cx, rowsTop() + k * PITCH_ROW, cw, ROW_HGT, it, btn -> {
                it.next().run();
                if (Minecraft.getInstance().screen != this) return; // la opcion abrio otra pantalla
                btn.setMessage(I18n.lit(it.label().get()));
            }, () -> {
                prevAct.run();
                if (Minecraft.getInstance().screen != this) return;
                Button self = buttons.get(it.id());
                if (self != null) self.setMessage(I18n.lit(it.label().get()));
            }));
            buttons.put(it.id(), b);
        }
        prev = nextPage = null;
        Page pg = pages.isEmpty() ? null : pages.get(page);
        if (pg != null && pg.parts() > 1) {
            int ax = winR() - 3 - 12;
            nextPage = addRenderableWidget(new GlyphButton(ax, top + 2, 12, 12, ">", false, () -> tab(1)));
            prev = addRenderableWidget(new GlyphButton(ax - 14, top + 2, 12, 12, "<", false, () -> tab(-1)));
        }
    }

    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int l = winL(), r = winR(), t = winT(), top = bodyTop(), bottom = bodyBottom();
        g.fill(l - 1, t - 1, r + 1, bottom + 1, COL_FRAME);
        // cabecera clara con el titulo en oscuro
        g.fill(l, t, r, top - 1, COL_HEADER);
        g.fill(l, t, r, t + 1, WinStyle.BTN_TOP);
        g.fill(l, top - 2, r, top - 1, COL_HEADER_EDGE);
        String title = this.font.plainSubstrByWidth(this.title.getString(), r - l - 2 * HEADER_H);
        g.drawString(this.font, title, this.width / 2 - this.font.width(title) / 2, t + (HEADER_H - 8) / 2, COL_DARK_TEXT, false);
        // barra lateral y panel de contenido
        int sx = contentX() - 2;
        g.fill(l, top, sx, bottom, COL_SIDE);
        g.fill(sx, top, sx + 2, bottom, COL_FRAME);
        g.fill(sx + 2, top, r, bottom, COL_PANEL);
    }

    /** "<" de la cabecera: de una subpagina a su pestana; desde una pestana cierra los ajustes. */
    private void backOrClose() {
        String cat = category();
        if (PARENTS.containsKey(cat)) openSub(tabOf(cat));
        else this.onClose();
    }

    private void toMenu() {
        inMenu = true;
        this.rebuildWidgets();
    }

    private int pageCount() {
        return Math.max(1, pages.size());
    }

    @Override
    public boolean hintTabs() {
        return pageCount() > 1;
    }

    /** LB/RB: pagina anterior / siguiente (pasa de una categoria a la siguiente al acabar sus paginas). */
    @Override
    public void tab(int dir) {
        int pages = pageCount();
        if (pages < 2) return;
        page = Math.floorMod(page + dir, pages);
        inMenu = false;
        this.rebuildWidgets();
    }

    public int page() {
        return page;
    }

    /** Categoria de la pagina actual. */
    public String category() {
        return pages.isEmpty() ? "" : pages.get(Math.min(page, pages.size() - 1)).category();
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (pages.isEmpty()) return;
        Page pg = pages.get(Math.min(page, pages.size() - 1));
        float e = openProgress();
        graphics.pose().pushPose();
        graphics.pose().translate(0, (1 - e) * 10, 0);
        String head = pg.category() + (pg.parts() > 1 ? "  " + (pg.part() + 1) + "/" + pg.parts() : "");
        int hx = contentX() + 5, hy = bodyTop() + 5;
        int maxW = winR() - hx - (pg.parts() > 1 ? 34 : 4);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(head, maxW), hx, hy, 0xFFFFFFFF, true);
        graphics.fill(contentX() + 3, rowsTop() - 3, winR() - 3, rowsTop() - 2, 0xFF5A5A60);
        graphics.pose().popPose();
    }

    @Override
    public void onClose() {
        dev.consolepad.ConsolePad.PADS.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    /** Centro del boton de una opcion de la pagina actual, o {0, 0} si no esta en ella. */
    public int[] centerOf(String id) {
        Button b = buttons.get(id);
        return b == null ? new int[] {0, 0} : center(b);
    }

    /** Como centerOf, pero si la opcion esta en otra pagina pasa antes a esa pagina (para pruebas que no deben depender del alto de la ventana). */
    public int[] centerOnItsPage(String id) {
        if (!buttons.containsKey(id)) {
            for (int k = 0; k < pages.size(); k++) {
                for (Item it : pages.get(k).items()) {
                    if (it.id().equals(id)) {
                        page = k;
                        inMenu = false;
                        this.rebuildWidgets();
                        return centerOf(id);
                    }
                }
            }
        }
        return centerOf(id);
    }

    public int[] guiScaleCenter() {
        return centerOnItsPage("guiScale");
    }

    public int[] sensCenter() {
        return centerOnItsPage("sens");
    }

    public int[] fovCenter() {
        return centerOnItsPage("fov");
    }

    public int[] moveDeadCenter() {
        return centerOnItsPage("moveDead");
    }

    public int[] lookDeadCenter() {
        return centerOnItsPage("lookDead");
    }

    public int[] cursorSpeedCenter() {
        return centerOnItsPage("cursorSpeed");
    }

    public int[] snapNavCenter() {
        return centerOnItsPage("snapNav");
    }

    public int[] layoutCenter() {
        return centerOnItsPage("layout");
    }

    /** Pruebas: cuantos controles se salen del panel (fuera de la pantalla o por debajo de la barra de ayuda); 0 = bien colocado. */
    public int widgetsOutsideForTest() {
        int bad = 0;
        for (var r : this.renderables) {
            if (r instanceof net.minecraft.client.gui.components.AbstractWidget w
                    && (w.getX() < 0 || w.getY() < 0 || w.getX() + w.getWidth() > this.width || w.getY() + w.getHeight() > bodyBottom())) bad++;
        }
        return bad;
    }

    /** El "<" de la cabecera, que cierra los ajustes. */
    public int[] backCenter() {
        if (PARENTS.containsKey(category())) openSub(tabOf(category())); // las pruebas quieren el "<" que cierra
        return center(back);
    }
}
