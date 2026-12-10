#version 120

// ConsolePad Lite, terreno: viento en hojas y plantas y datos para la luz y las sombras. Sin estado entre fotogramas. cameraPosition y las matrices
// de Iris son las del jugador de cada pasada porque ConsolePad las hace actualizar en cada una (IrisCompat.beginPass).

#include "/lib/settings.glsl"
#include "/lib/wave.glsl"

attribute vec4 mc_Entity;
attribute vec4 mc_midTexCoord;

uniform float frameTimeCounter;
uniform vec4 consolepadPlayer;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying float viewDist;
varying vec3 feetPos;
varying vec3 viewNormal;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    glcolor = gl_Color;
    viewNormal = normalize(gl_NormalMatrix * gl_Normal);

    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    feetPos = (gbufferModelViewInverse * view).xyz;
    float amount = windAmount(mc_Entity.x, gl_MultiTexCoord0.y < mc_midTexCoord.y, lmcoord.y);
    if (amount > 0.0 && consolepadPlayer.x < 2.5) {
        feetPos += windOffset(feetPos + cameraPosition, amount, frameTimeCounter);
        view = gbufferModelView * vec4(feetPos, 1.0);
    }
    viewDist = length(view.xyz);
    gl_Position = gl_ProjectionMatrix * view;
    gl_FogFragCoord = viewDist;
}
