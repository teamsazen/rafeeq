package com.satechdev.rafeeqapp.screens.lanterns

import com.satechdev.rafeeqapp.screens.gl.ROOM_LIGHT

/** The lanterns, all drawn at once: where each hangs and how large it is, how it swings, and how it burns. */
internal const val LANTERN_VERTEX = """
layout(location = 0) in vec3 point;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec2 place;
layout(location = 3) in float side;
uniform mat4 view;
uniform vec4 hooks[30]; // x, y, size, how near (not yet to come)
uniform vec4 swings[30]; // away, aside, burn
out vec3 at, out_;
out vec2 spot;
out float glass;
flat out vec2 state; // burn, near
void main() {
    vec4 h = hooks[gl_InstanceID], s = swings[gl_InstanceID];
    vec2 c = cos(s.xy), k = sin(s.xy);
    mat3 away = mat3(1.0, 0.0, 0.0, 0.0, c.x, -k.x, 0.0, k.x, c.x);
    mat3 aside = mat3(c.y, k.y, 0.0, -k.y, c.y, 0.0, 0.0, 0.0, 1.0);
    mat3 turn = aside * away;
    at = turn * point * h.z + vec3(h.xy, 0.0);
    out_ = turn * normal;
    spot = place;
    glass = side;
    state = vec2(s.z, h.w);
    gl_Position = view * vec4(at, 1.0);
}
"""

internal const val LANTERN_FRAGMENT = """
in vec3 at, out_;
in vec2 spot;
in float glass;
flat in vec2 state;
uniform sampler2D dark, flame;
uniform vec3 eye;
out vec4 color;
$ROOM_LIGHT
void main() {
    vec3 n = normalize(out_), v = normalize(eye - at), base, f0, glow;
    float rough;
    if (glass > 0.5) {
        base = texture(dark, spot).rgb;
        f0 = vec3(0.04);
        rough = 0.12;
        glow = texture(flame, spot).rgb * 1.3;
    } else {
        vec3 brass = vec3(0.507, 0.285, 0.107);
        base = brass * 0.05;
        f0 = mix(vec3(0.04), brass, 0.95);
        rough = 0.38;
        glow = vec3(0.787, 0.214, 0.033) * 0.13;
    }
    float nv = max(dot(n, v), 0.02);
    vec2 g = gloss(nv, rough);
    vec3 light = base * around(n) + mirrored(reflect(-v, n), rough * 6.0) * (f0 * g.x + g.y);
    // The moon.
    vec3 l = normalize(vec3(-3.0, 4.0, 5.0)), h = normalize(l + v);
    float nl = max(dot(n, l), 0.0);
    light += vec3(0.604, 0.75, 1.0) * 0.42 * nl * (base + f0 * shine(dot(n, h), nv, max(nl, 0.02), rough * rough) * PI);
    light += glow * state.x;
    light *= pow(0.55 + 0.45 * state.y, 2.2) * vec3(0.91, 0.956, 1.0);
    color = vec4(seen(light), 1.0);
}
"""

/** The sky, the cords and the numbers: pictures as they are. */
internal const val PICTURE_VERTEX = """
layout(location = 0) in vec3 point;
layout(location = 2) in vec2 place;
uniform mat4 view;
uniform vec3 shift;
out vec2 spot;
void main() {
    spot = place;
    gl_Position = view * vec4(point + shift, 1.0);
}
"""

internal const val PICTURE_FRAGMENT = """
in vec2 spot;
uniform sampler2D picture;
uniform vec4 tint; // all of its colour where it has any
out vec4 color;
void main() {
    vec3 c = mix(texture(picture, spot).rgb, tint.rgb, tint.a);
    // So fine a shade would show its steps.
    float grain = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    color = vec4(c + grain / 255.0, 1.0);
}
"""

internal const val NUMBER_VERTEX = """
layout(location = 0) in vec3 point;
layout(location = 2) in vec2 place;
uniform mat4 view;
uniform vec4 hooks[30], marks[30]; // marks: how strong, how far chosen
out vec2 spot;
flat out vec2 mark;
void main() {
    int i = gl_InstanceID;
    spot = (vec2(i % 10, i / 10) + place) / vec2(10.0, 6.0);
    mark = marks[i].xy;
    gl_Position = view * vec4(point + vec3(hooks[i].x, hooks[i].y - 1.05, 0.1), 1.0);
}
"""

internal const val NUMBER_FRAGMENT = """
in vec2 spot;
flat in vec2 mark;
uniform sampler2D picture;
out vec4 color;
void main() { color = mix(texture(picture, spot) * mark.x, texture(picture, spot + vec2(0.0, 0.5)), mark.y); }
"""
