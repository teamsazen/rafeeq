package com.satechdev.rafeeqapp.screens.slabs

import com.satechdev.rafeeqapp.screens.gl.ROOM_LIGHT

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
uniform sampler2D front, back, white, green, wall, wallNormal;
uniform sampler2DShadow shadow;
uniform vec3 eye, sun, gleamAt, tint;
uniform vec4 edges; // top, foot, left, right: green or not
uniform vec4 slabs[5]; // y, z, half the height as seen, how flat it lies
uniform float sunLight, gleam;
out vec4 color;
$ROOM_LIGHT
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
    color = vec4(seen(light), 1.0);
}
"""
