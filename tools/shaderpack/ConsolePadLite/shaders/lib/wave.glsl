// Viento para hojas y plantas. Sin estado: solo posicion en el mundo y reloj, igual en cada vista y en el paso de sombras.
// mc_Entity: 10001 hojas, 10002 plantas bajas, 10003/10004 mitad de abajo/arriba de plantas de dos bloques (block.properties).
vec3 windOffset(vec3 world, float amount, float time) {
    float t = time * 1.6;
    float a = world.x * 0.7 + world.z * 0.5 + world.y * 0.3;
    vec3 off;
    off.x = sin(t + a) * 0.6 + sin(t * 2.3 + a * 1.7) * 0.4;
    off.z = cos(t * 0.9 + a * 1.3) * 0.6 + sin(t * 1.9 + a * 0.6) * 0.4;
    off.y = sin(t * 1.4 + a * 2.1) * 0.3;
    return off * amount * WAVE_STRENGTH;
}

float windAmount(float id, bool top, float skyLight) {
    float amount = 0.0;
#ifdef WAVING_LEAVES
    if (id == 10001.0) amount = 0.10;
#endif
#ifdef WAVING_PLANTS
    if (id == 10002.0 && top) amount = 0.12;
    // Plantas de dos bloques: el borde de arriba de la mitad de abajo y el de abajo de la de arriba se mueven igual y no se separan.
    if (id == 10003.0 && top) amount = 0.06;
    if (id == 10004.0) amount = top ? 0.12 : 0.06;
#endif
    // Menos movimiento en sitios oscuros y cerrados (cuevas): el viento llega con la luz del cielo.
    return amount * (0.35 + 0.65 * clamp(skyLight * 1.1 - 0.1, 0.0, 1.0));
}
