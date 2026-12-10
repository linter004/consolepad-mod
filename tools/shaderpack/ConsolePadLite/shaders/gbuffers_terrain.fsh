#version 120

// ConsolePad Lite, terreno: luz de antorchas mas calida y con un parpadeo suave, y luz dinamica del objeto que lleva el jugador en la mano (antorcha, linterna,
// lava...). Sin estado entre fotogramas. heldBlockLightValue es del jugador de cada pasada porque ConsolePad hace que Iris actualice sus valores en cada una
// (IrisCompat.beginPass); sin eso todos los jugadores verian la luz de la mano de P1.

#include "/lib/settings.glsl"
#include "/lib/distort.glsl"

#define TORCH_WARMTH 0.35 //[0.00 0.20 0.35 0.50 0.70]
#define TORCH_FLICKER
#define HELD_LIGHT
#define SOFT_LIGHT 0.70 //[0.00 0.20 0.35 0.50 0.60 0.70 0.85]

uniform sampler2D gtexture;
uniform sampler2D lightmap;
uniform float frameTimeCounter;
uniform int heldBlockLightValue;
uniform int heldBlockLightValue2;
// Ajustes de shader del jugador de esta vista (ConsolePad): x sombras (0 pack, 1 si, 2 no), y luz suave + 1 (0 pack), z saturacion, w jugador.
uniform vec4 consolepadPlayer;
uniform sampler2D shadowtex0;
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform vec3 shadowLightPosition;
uniform float sunAngle;
uniform mat4 gbufferModelViewInverse;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying float viewDist;
varying vec3 feetPos;
varying vec3 viewNormal;

#ifdef SHADOWS
// 1 = al sol, 0 = en sombra. El mapa de sombras es el de esta pasada (Iris lo dibuja desde la camara de cada jugador).
float sunVisibility(float NdotL) {
    if (NdotL <= 0.0) return 0.0;
    float dist = length(feetPos);
    if (dist > shadowDistance - 4.0) return 1.0;   // fuera del mapa: sin sombra, y se funde antes del borde
    // Un poco hacia la normal para que las caras no se den sombra a si mismas.
    vec3 worldNormal = mat3(gbufferModelViewInverse) * viewNormal;
    vec4 sp = shadowProjection * (shadowModelView * vec4(feetPos + worldNormal * (0.03 + dist * 0.004), 1.0));
    sp.xyz = shadowDistort(sp.xyz) * 0.5 + 0.5;
    float bias = 0.0004;
    float lit = 0.0;
#ifdef SHADOW_SOFT
    float px = 1.0 / float(shadowMapResolution);
    for (int i = -1; i <= 1; i++)
        for (int j = -1; j <= 1; j++)
            lit += step(sp.z - bias, texture2D(shadowtex0, sp.xy + vec2(i, j) * px).r);
    lit /= 9.0;
#else
    lit = step(sp.z - bias, texture2D(shadowtex0, sp.xy).r);
#endif
    float fade = clamp((shadowDistance - 4.0 - dist) / 12.0, 0.0, 1.0);
    return mix(1.0, lit, fade);
}
#endif

/* DRAWBUFFERS:0 */
void main() {
    // Luz suave: el sombreado de las caras y la oclusion ambiental (en glcolor) y la luz del mapa de luz se acercan a su raiz cuadrada,
    // asi las sombras son menos duras y los sitios oscuros no se quedan en negro. Sin estado: igual en todas las vistas.
    // Shader apagado para este jugador (consolepadPlayer.x = 3): todo como en vanilla.
    float on = consolepadPlayer.x > 2.5 ? 0.0 : 1.0;
    float soft = on * (consolepadPlayer.y > 0.5 ? consolepadPlayer.y - 1.0 : SOFT_LIGHT);
    vec4 shade = glcolor;
    shade.rgb = mix(shade.rgb, sqrt(shade.rgb), soft * 0.6);
    vec4 color = texture2D(gtexture, texcoord) * shade;
    if (color.a < 0.1) discard;

    vec2 lm = lmcoord;
    float block = clamp((lm.x - 0.03125) * 1.0667, 0.0, 1.0);   // 0..1 de luz de bloque
#ifdef HELD_LIGHT
    float held = float(max(heldBlockLightValue, heldBlockLightValue2));
    if (held > 0.0 && on > 0.5) {
        // Como la luz de verdad: baja un nivel por bloque de distancia.
        float h = clamp((held - viewDist) / 15.0, 0.0, 1.0);
        block = max(block, h);
        lm.x = max(lm.x, h * 0.9375 + 0.03125);
    }
#endif
    vec3 light = texture2D(lightmap, lm).rgb;
    light = mix(light, sqrt(light), soft);

    // Cuanto de la luz es de antorcha (y no del cielo): ahi va el tono naranja y el parpadeo.
    float sky = clamp((lmcoord.y - 0.03125) * 1.0667, 0.0, 1.0);
    float torch = block * block * (1.0 - sky * 0.8);
    float torchFx = torch * on;
#ifdef TORCH_FLICKER
    float f = sin(frameTimeCounter * 9.0) * 0.5 + sin(frameTimeCounter * 23.0 + 1.3) * 0.3 + sin(frameTimeCounter * 3.1) * 0.2;
    light *= 1.0 + f * 0.04 * torchFx;
#endif
    light = mix(light, light * vec3(1.25, 0.95, 0.62), torchFx * TORCH_WARMTH);

#ifdef SHADOWS
    // Solo se oscurece la luz del cielo (sol o luna): la de las antorchas no.
    float NdotL = dot(viewNormal, normalize(shadowLightPosition));
    float vis = sunVisibility(NdotL);
    float day = sunAngle < 0.5 ? 1.0 : 0.35;                    // de noche, sombras de luna mas flojas
    float dusk = clamp(min(sunAngle, 0.5 - sunAngle) * 20.0, 0.0, 1.0); // se apagan al amanecer y al anochecer
    if (sunAngle >= 0.5) dusk = clamp(min(sunAngle - 0.5, 1.0 - sunAngle) * 20.0, 0.0, 1.0);
    float own = consolepadPlayer.x > 1.5 ? 0.0 : 1.0;   // este jugador las ha quitado
    float dark = own * SHADOW_STRENGTH * (1.0 - vis) * sky * day * dusk * (1.0 - torch);
    light *= 1.0 - dark;
#endif
    color.rgb *= light;
    // Niebla lineal de vanilla (la que ConsolePad carga por jugador en cada pasada).
    float fog = clamp((gl_Fog.end - viewDist) / max(gl_Fog.end - gl_Fog.start, 0.001), 0.0, 1.0);
    color.rgb = mix(gl_Fog.color.rgb, color.rgb, fog);
    gl_FragData[0] = color;
}
