// Distorsion del mapa de sombras: mas resolucion cerca del jugador. La misma en el paso de sombras y al leerlas.
vec3 shadowDistort(vec3 p) {
    float f = length(p.xy) * 0.88 + 0.12;
    return vec3(p.xy / f, p.z * 0.25);
}
