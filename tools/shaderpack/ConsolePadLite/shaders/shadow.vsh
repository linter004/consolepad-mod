#version 120

// ConsolePad Lite, paso de sombras. Iris lo dibuja en cada pasada de mundo, desde la camara del jugador de esa pasada, justo antes de usarlo:
// no queda nada de un fotograma (ni de un jugador) para el siguiente. Las hojas y plantas se mueven igual que en el terreno para que su sombra las siga.

#include "/lib/settings.glsl"
#include "/lib/wave.glsl"
#include "/lib/distort.glsl"

attribute vec4 mc_Entity;
attribute vec4 mc_midTexCoord;

uniform float frameTimeCounter;
uniform vec4 consolepadPlayer;
uniform vec3 cameraPosition;
uniform mat4 shadowModelView;
uniform mat4 shadowModelViewInverse;

varying vec2 texcoord;
varying vec4 glcolor;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    glcolor = gl_Color;
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    float sky = (gl_TextureMatrix[1] * gl_MultiTexCoord1).y;
    float amount = windAmount(mc_Entity.x, gl_MultiTexCoord0.y < mc_midTexCoord.y, sky);
    if (amount > 0.0 && consolepadPlayer.x < 2.5) {
        vec3 feet = (shadowModelViewInverse * view).xyz;
        feet += windOffset(feet + cameraPosition, amount, frameTimeCounter);
        view = shadowModelView * vec4(feet, 1.0);
    }
    gl_Position = gl_ProjectionMatrix * view;
    gl_Position.xyz = shadowDistort(gl_Position.xyz);
}
