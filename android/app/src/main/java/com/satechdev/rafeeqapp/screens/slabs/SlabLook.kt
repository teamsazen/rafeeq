package com.satechdev.rafeeqapp.screens.slabs

/** How marble and the wall take the light. The slabs and the wall are drawn with the same words; [SLAB] marks a side of 9 as the wall. */
internal const val SLAB_VERTEX = """
layout(location = 0) in vec3 point;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec2 place;
layout(location = 3) in float side;
uniform mat4 view, sunView;
uniform vec4 turn; // y, z, cos, sin
out vec3 at, out_;
out vec2 spot;
out vec4 shade;
flat out int its;
vec3 turned(vec3 p) { return vec3(p.x, p.y * turn.z - p.z * turn.w, p.y * turn.w + p.z * turn.z); }
void main() {
    at = turned(point) + vec3(0.0, turn.xy);
    out_ = turned(normal);
    spot = place;
    its = int(side + 0.5);
    shade = sunView * vec4(at + out_ * 0.012, 1.0);
    gl_Position = view * vec4(at, 1.0);
}
"""

internal const val SHADOW_FRAGMENT = "void main() {}"

internal const val SLAB_FRAGMENT = """
precision highp sampler2DShadow;
in vec3 at, out_;
in vec2 spot;
in vec4 shade;
flat in int its;
uniform sampler2D front, back, white, green, wall, wallNormal, room;
uniform sampler2DShadow shadow;
uniform vec3 eye, sun, soft[9], gleamAt, tint;
uniform vec4 edges; // top, foot, left, right: green or not
uniform vec4 slabs[5]; // y, z, half the height as seen, how flat it lies
uniform float sunLight, roomLight, gleam;
out vec4 color;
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
float polish(float nv, float f0, float rough) {
    vec4 r = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
    float a = min(r.x * r.x, exp2(-9.28 * nv)) * r.x + r.y;
    vec2 ab = vec2(-1.04, 1.04) * a + r.zw;
    return f0 * ab.x + ab.y;
}
float lit() {
    vec3 p = shade.xyz / shade.w * 0.5 + 0.5;
    if (any(lessThan(p.xy, vec2(0.0))) || any(greaterThan(p.xy, vec2(1.0)))) return 1.0;
    float sum = 0.0;
    vec2 one = 1.7 / vec2(textureSize(shadow, 0));
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) sum += texture(shadow, vec3(p.xy + vec2(x, y) * one, p.z - 0.0012));
    return 1.0 - 0.95 * (1.0 - sum / 9.0);
}
// Where a slab lies on the wall, little of the room's light comes in.
float open_() {
    float o = 1.0;
    for (int i = 0; i < 5; i++) {
        vec2 d = abs(at.xy - vec2(0.0, slabs[i].x)) - vec2(1.81, slabs[i].z) + 0.03;
        float off = length(max(d, 0.0)) - 0.03 + min(max(d.x, d.y), 0.0);
        o *= 1.0 - 0.62 * slabs[i].w * exp(-max(off, 0.0) / 0.1);
    }
    return o;
}
void main() {
    vec3 n = normalize(out_), v = normalize(eye - at), base;
    float rough = 0.24, coat = 0.9, free = 1.0;
    if (its == 9) {
        base = texture(wall, spot).rgb * tint;
        vec3 b = texture(wallNormal, spot).rgb * 2.0 - 1.0;
        vec2 flips = 1.0 - 2.0 * mod(floor(spot), 2.0);
        n = normalize(vec3(b.xy * 0.5 * flips, b.z));
        rough = 0.9;
        coat = 0.0;
        free = open_();
    } else if (its < 2) {
        base = its == 0 ? texture(front, spot).rgb : texture(back, spot).rgb;
    } else {
        bool end = its > 3;
        vec2 uv = end ? vec2(spot.y * 0.24, spot.x * 0.04) : vec2(spot.x, spot.y * 0.04);
        base = edges[its - 2] > 0.5 ? texture(green, uv).rgb : texture(white, uv).rgb;
    }
    float nv = max(dot(n, v), 0.02);
    vec3 r = reflect(-v, n);
    vec3 light = base * around(n) * free + mirrored(r, rough * 6.0) * polish(nv, 0.04, rough) * free;
    float film = coat * polish(nv, 0.04, 0.06);
    vec3 l = normalize(sun - at), h = normalize(l + v);
    float nl = dot(n, l);
    float on = lit();
    vec3 top = mirrored(r, 0.4) * film;
    if (nl > 0.0) {
        float nh = dot(n, h), f = bounce(dot(v, h), 0.04);
        vec3 e = vec3(1.0, 0.975, 0.935) * sunLight * nl * on;
        light += e * (base + vec3(shine(nh, nv, nl, rough * rough) * f * PI));
        top += e * coat * min(shine(nh, nv, nl, 0.008) * f * PI, 12.0);
    }
    if (gleam > 0.0) {
        vec3 to = gleamAt - at;
        float far = length(to);
        l = to / far;
        h = normalize(l + v);
        nl = max(dot(n, l), 0.0);
        float e = gleam * nl * pow(clamp((3.2 - far) / 3.0, 0.0, 1.0), 2.0);
        light += e * (base + vec3(shine(dot(n, h), nv, nl, 0.3) * 0.04 * PI));
    }
    light = light * (1.0 - film) + top;
    // Bright light rolls off as on film.
    light = light * (1.0 + light * 0.06) / (1.0 + light * 0.28);
    color = vec4(mix(12.92 * light, 1.055 * pow(max(light, 0.0), vec3(1.0 / 2.4)) - 0.055, step(0.0031308, light)), 1.0);
}
"""
