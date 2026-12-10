## English

**ConsolePad 0.16.4-beta** — one window per player, much better shaders for split screen, a new action wheel, player settings redone, and many fixes for big modpacks. Replaces 0.16.1-beta.

**What's new**

- **Extra windows (optional, off by default):** in General > Video, "Own window for each player". Each extra player gets their own window showing their part (world, HUD and menus), while the main window shows only player 1. Works with 2, 3 and 4 players. New windows open in 16:9 (two thirds of the monitor width), or maximized on a free monitor if you have more than one. Each window you add costs a little performance, so leave it off if you don't need it.
- **Borderless F11:** F11 (and the video option) now gives a borderless window over the whole monitor instead of exclusive full screen, so you can switch away freely. It can be turned off in the settings.
- **One monitor per player (optional):** one borderless window across all your monitors, one monitor per player. Only tested with a single monitor so far.
- **No black line between players** by default (it can still be turned back on).
- **New action wheel:** a dark-blue ring with a blue highlight and soft fade-in, with General and Co-op tabs on LB/RB. B cancels the wheel without dropping anything.
- **Map in the co-op wheel:** opens the map in the player's own part of the screen. A places a marker, X removes the nearest one (up to 8 markers per player). Everybody sees the markers on the big map, the minimap and the companion bar.
- **Player settings redone:** a window-style screen with a side bar of 4 tabs (Game, General, Accessibility, Controls), toggles, sliders and sub-pages (Video, Shaders, Controller, More settings). It works the same for players 1 to 4. Per player you can set game mode; difficulty, simulation distance, Open to LAN, audio, resource packs and mouse and keyboard are shared and only player 1 can change them. The pause menu, "Remove player", "Assign controllers", Profile and player count use the same window look.
- **Inventories with the controller:** LS jumps between the recipe list (or the creative item list) and your inventory and remembers where you were; LT/RT open or close the recipe book and move between creative categories and inventory; Y drops the item on the cursor; the right stick turns recipe pages. The help bar shows what each button does. Tested by the automatic test only.
- **ConsolePad Lite shader pack:**
  - **Shadows** in the 4 views, softer at night and fading at dawn and dusk.
  - **Leaves, grass and plants sway in the wind**, and their shadows follow them.
  - **Warm, flickering torch light**, and the light of the item in your hand.
  - **Shader settings per player** (Screen and performance): shadows on or off, soft light, saturation, or **shader off for one player** (the others keep theirs). Only shadows can be removed per player: if the pack has them off, a single player cannot turn them on.
  - The hand and held-item light of players 2 to 4 are now each player's own. Shadow performance has not been measured yet.
- **Sodium 0.8 and Iris:** the image of 2 or more players no longer comes out stretched with Sodium 0.8.x.
- **Particle Rain:** rain particles now fall around every player, not only around player 1.
- **Pick Up Notifier:** pick-up notices of players 2 to 4 no longer appear on player 1's screen, and the HUD of players 2 to 4 no longer disappears when you pick something up with extra windows on.

**Fixes**

- **Entity Culling:** other players' bodies now move their legs and kick up dust when running when seen from another player's view (before they looked like they were floating). ConsolePad switches the mod's tick culling off while there are extra players.
- **LambDynamicLights:** a torch held by players 2 to 4 now lights up their own view (before only player 1's did).
- **Sodium:** the item in the hand of players 2 to 4 no longer follows the one in player 1's hand.
- **Extra windows:** player 2's inventory no longer freezes, and player 1's image no longer looks stretched, when the windows are on, even with large modpacks.
- **Dying as player 2 to 4:** the death screen now always opens again if it was closed or missing, so you can respawn (also if a player joins already dead).
- **Players 2 to 4:** the sprint toggle is released when you let go of the stick, and crafting with A now places the recipe under the cursor directly, so other mods can't intercept it.
- **Two games from the same folder:** if another Minecraft is already open from the same folder, ConsolePad shows a notice (it was a cause of very low FPS).
- **Smoother other players and mobs with big modpacks:** improvements to Entity Culling and Sodium compatibility, not yet checked by playing in every case.
- **Stretched HUD with big modpacks:** with extra windows on, some mods could stretch the HUD of player 1 and push player 2's out of place; this is now corrected.

Requires Minecraft 1.21.1, NeoForge 21.1.x and Java 21. Put `consolepad-0.16.4-beta.jar` in `mods` and remove older versions. Beta limits as in 0.11.0: local worlds only, rumble needs XInput (Windows), not tested with real PlayStation or Switch controllers or the real Controlify mod. Not tested: extra windows over several real monitors, shaders together with extra windows. The updated ConsolePad Lite shader pack is included.

SHA-256 of the jar: `0ebc4f9e5957b2117bef2d54df8e903ca613235f26534462a9f3bae005b26ea7`  
SHA-256 of ConsolePadLite.zip: `9bab173bebbba34a6e6a8ce3f4d7cf5157d70a5c703fecb027bf4f375d2c2365`

Not affiliated with Mojang, Microsoft or the Iris team. Button icons: "Free Input Prompts" by JulioCacko (CC0).

## Español

**ConsolePad 0.16.4-beta** — una ventana por jugador, shaders mucho mejores para la pantalla dividida, una rueda de acciones nueva, ajustes del jugador rehechos y muchos arreglos para modpacks grandes. Sustituye a la 0.16.1-beta.

**Novedades**

- **Ventanas extra (opcional, apagada por defecto):** en General > Video, «Ventana propia para cada jugador». Cada jugador extra tiene su propia ventana con su parte (mundo, HUD y menús), y la ventana principal muestra solo al jugador 1. Funciona con 2, 3 y 4 jugadores. Las ventanas nuevas se abren en 16:9 (dos tercios del ancho del monitor), o maximizadas en un monitor libre si tienes más de uno. Cada ventana extra cuesta un poco de rendimiento: déjala apagada si no la necesitas.
- **F11 sin bordes:** F11 (y la opción de vídeo) ahora da una ventana sin bordes sobre todo el monitor, en vez de pantalla completa exclusiva, y puedes cambiar de ventana sin problema. Se puede desactivar en los ajustes.
- **Un monitor por jugador (opcional):** una ventana sin bordes sobre todos tus monitores, un monitor por jugador. Solo probado con un monitor por ahora.
- **Sin línea negra entre jugadores** por defecto (se puede volver a encender).
- **Rueda de acciones nueva:** anillo azul marino con resalte azul y entrada suave, con pestañas General y Cooperativo en LB/RB. B cancela la rueda sin soltar nada.
- **Mapa en la rueda cooperativa:** abre el mapa en la parte de pantalla del propio jugador. A pone un marcador, X quita el más cercano (hasta 8 por jugador). Todos ven los marcadores en el mapa grande, el minimapa y la barra de compañeros.
- **Ajustes del jugador rehechos:** pantalla en forma de ventana con barra lateral de 4 pestañas (Juego, General, Accesibilidad, Controles), interruptores, deslizadores y subpáginas (Vídeo, Shaders, Mando, Más ajustes). Es igual para los jugadores 1 a 4. Por jugador se elige el modo de juego; la dificultad, la distancia de simulación, Abrir a LAN, el audio, los paquetes de recursos y el ratón y teclado son de todos y solo los cambia el jugador 1. El menú de pausa, «Sacar jugador», «Asignar mandos», Perfil y número de jugadores usan el mismo aspecto de ventana.
- **Inventarios con mando:** LS salta entre la lista de recetas (o de objetos del creativo) y tu inventario y recuerda dónde estabas; LT/RT abren o cierran el libro de recetas y mueven entre categorías del creativo e inventario; Y suelta el objeto del cursor; el stick derecho pasa las páginas de recetas. La barra de ayuda dice qué hace cada botón. Probado solo con la prueba automática.
- **Pack de shaders ConsolePad Lite:**
  - **Sombras** en las 4 vistas, más suaves de noche y que se apagan al amanecer y al anochecer.
  - **Hojas, hierba y plantas se mueven con el viento**, y sus sombras las siguen.
  - **Luz cálida y con parpadeo en las antorchas**, y luz del objeto que llevas en la mano.
  - **Ajustes de shader por jugador** (Pantalla y rendimiento): sombras sí o no, luz suave, saturación, o **shader apagado para un jugador** (los demás conservan el suyo). Por jugador solo se pueden quitar las sombras: si el pack las tiene apagadas, un solo jugador no puede encenderlas.
  - La mano y la luz del objeto en mano de los jugadores 2 a 4 son ahora de cada jugador. El rendimiento de las sombras aún no se ha medido.
- **Sodium 0.8 e Iris:** la imagen con 2 o más jugadores ya no sale estirada con Sodium 0.8.x.
- **Particle Rain:** las partículas de lluvia caen ahora alrededor de cada jugador, no solo del jugador 1.
- **Pick Up Notifier:** los avisos de recoger objetos de los jugadores 2 a 4 ya no salen en la pantalla del jugador 1, y el HUD de los jugadores 2 a 4 ya no desaparece al recoger algo con ventanas extra.

**Arreglos**

- **Entity Culling:** los cuerpos de los demás jugadores ahora mueven las piernas y levantan polvo al correr vistos desde la pantalla de otro jugador (antes parecían flotar). ConsolePad apaga el recorte de ticks del mod mientras haya jugadores extra.
- **LambDynamicLights:** una antorcha en la mano de los jugadores 2 a 4 ahora ilumina su propia vista (antes solo la del jugador 1).
- **Sodium:** el objeto en la mano de los jugadores 2 a 4 ya no copia al del jugador 1.
- **Ventanas extra:** el inventario del jugador 2 ya no se queda congelado y la imagen del jugador 1 ya no sale estirada con las ventanas encendidas, tampoco con modpacks grandes.
- **Morir como jugador 2 a 4:** la pantalla de muerte se vuelve a abrir siempre si se cerró o no salió, para poder reaparecer (también si un jugador entra ya muerto).
- **Jugadores 2 a 4:** el sprint conmutado se suelta al soltar el stick, y fabricar con A coloca directamente la receta bajo el cursor, así otros mods no pueden interceptarlo.
- **Dos juegos de la misma carpeta:** si ya hay otro Minecraft abierto desde la misma carpeta, ConsolePad lo avisa con una notificación (era una causa de FPS muy bajos).
- **Otros jugadores y mobs más fluidos con modpacks grandes:** mejoras en la compatibilidad con Entity Culling y Sodium, sin comprobar jugando en todos los casos.
- **Arreglo:** con un pack grande, algún mod podía cambiar la proyección de la pantalla y estirar el HUD con ventanas extra; ya está corregido.

Requiere Minecraft 1.21.1, NeoForge 21.1.x y Java 21. Pon `consolepad-0.16.4-beta.jar` en `mods` y quita las versiones anteriores. Límites de la beta como en la 0.11.0: solo mundos locales, la vibración necesita XInput (Windows), sin probar con mandos reales de PlayStation o Switch ni con el Controlify real. Sin probar: ventanas extra sobre varios monitores reales y shaders junto con ventanas extra. El pack de shaders ConsolePad Lite actualizado va también aquí.

SHA-256 del jar: `0ebc4f9e5957b2117bef2d54df8e903ca613235f26534462a9f3bae005b26ea7`  
SHA-256 de ConsolePadLite.zip: `9bab173bebbba34a6e6a8ce3f4d7cf5157d70a5c703fecb027bf4f375d2c2365`

No afiliado a Mojang, Microsoft ni al equipo de Iris. Iconos de botones: «Free Input Prompts» de JulioCacko (CC0).
