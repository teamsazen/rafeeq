package com.satechdev.rafeeqapp.screens.gl

/** How a thing takes the light of the room around it ([RoomLight]) and of a lamp, in the shaders' own words. */
internal const val ROOM_LIGHT = """
uniform sampler2D room;
uniform vec3 soft[9];
uniform float roomLight;
const float PI = 3.14159265;

vec3 around(vec3 n) {
    vec3 s = soft[0] * 0.282095 + 0.488603 * (soft[1] * n.y + soft[2] * n.z + soft[3] * n.x)
        + 1.092548 * (soft[4] * n.x * n.y + soft[5] * n.y * n.z + soft[7] * n.x * n.z)
        + soft[6] * 0.315392 * (3.0 * n.z * n.z - 1.0) + soft[8] * 0.546274 * (n.x * n.x - n.y * n.y);
    return max(s, 0.0) * roomLight;
}
vec3 mirrored(vec3 d, float blur) {
    vec2 uv = vec2(atan(d.x, -d.z) / (2.0 * PI) + 0.5, acos(clamp(d.y, -1.0, 1.0)) / PI);
    return textureLod(room, uv, blur).rgb * roomLight;
}
// The highlight of a light on a polish [a] rough.
float shine(float nh, float nv, float nl, float a) {
    float a2 = a * a, d = nh * nh * (a2 - 1.0) + 1.0, k = a * 0.5;
    return a2 / (PI * d * d) * 0.25 / ((nv * (1.0 - k) + k) * (nl * (1.0 - k) + k));
}
float bounce(float vh, float f0) { return f0 + (1.0 - f0) * pow(1.0 - vh, 5.0); }
// How much of the room a polish shows.
vec2 gloss(float nv, float rough) {
    vec4 r = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
    float a = min(r.x * r.x, exp2(-9.28 * nv)) * r.x + r.y;
    return vec2(-1.04, 1.04) * a + r.zw;
}
float polish(float nv, float f0, float rough) { vec2 g = gloss(nv, rough); return f0 * g.x + g.y; }
// Light as a screen shows it; what is bright rolls off as on film.
vec3 seen(vec3 light) {
    light = light * (1.0 + light * 0.06) / (1.0 + light * 0.28);
    return mix(12.92 * light, 1.055 * pow(max(light, 0.0), vec3(1.0 / 2.4)) - 0.055, step(0.0031308, light));
}
"""
