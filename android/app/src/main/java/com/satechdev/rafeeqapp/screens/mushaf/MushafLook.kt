package com.satechdev.rafeeqapp.screens.mushaf

import com.satechdev.rafeeqapp.screens.gl.ROOM_LIGHT

internal const val BOOK_VERTEX = """
layout(location = 0) in vec3 point;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec2 place;
uniform mat4 view, sunView, lampView;
out vec3 at, out_;
out vec2 spot;
out vec4 sunShade, lampShade;
void main() {
    at = point;
    out_ = normal;
    spot = place;
    sunShade = sunView * vec4(point + normal * 0.008, 1.0);
    lampShade = lampView * vec4(point + normal * 0.012, 1.0);
    gl_Position = view * vec4(point, 1.0);
}
"""

internal const val CAST_VERTEX = """
layout(location = 0) in vec3 point;
uniform mat4 view;
void main() { gl_Position = view * vec4(point, 1.0); }
"""
internal const val CAST_FRAGMENT = "void main() {}"

/** All of the scene: wood, leather and gilt with their grain, the pages with their gold, and the ribbon. */
internal const val BOOK_FRAGMENT = """
precision highp sampler2DShadow;
in vec3 at, out_;
in vec2 spot;
in vec4 sunShade, lampShade;
uniform sampler2D picture, bumps, window;
uniform sampler2DShadow sunShadow, lampShadow;
uniform int kind; // 0 with a grain, 1 a page, 2 the ribbon
uniform vec3 stuff; // how rough, how much a metal, how deep its grain
uniform vec3 eye, sunAt, sunColor, lampAt, lampColor;
uniform vec4 gleam;
uniform float lattice, flatness, edge;
uniform vec2 screen;
out vec4 color;
$ROOM_LIGHT
float lit(sampler2DShadow map, vec4 shade, float wide) {
    vec3 p = shade.xyz / shade.w * 0.5 + 0.5;
    if (any(lessThan(p, vec3(0.0))) || any(greaterThan(p, vec3(1.0)))) return 1.0;
    // Each look is already of four neighbours.
    vec2 a = vec2(wide, 0.35 * wide) / vec2(textureSize(map, 0)), b = vec2(-a.y, a.x);
    p.z -= 0.0009;
    return 0.25 * (texture(map, vec3(p.xy + a, p.z)) + texture(map, vec3(p.xy - a, p.z)) + texture(map, vec3(p.xy + b, p.z)) + texture(map, vec3(p.xy - b, p.z)));
}
vec3 grained(vec3 n, vec3 b) {
    vec3 p = dFdx(at), q = dFdy(at), a = cross(q, n), c = cross(n, p);
    vec2 u = dFdx(spot), v = dFdy(spot);
    vec3 t = a * u.x + c * v.x, s = a * u.y + c * v.y;
    float k = inversesqrt(max(max(dot(t, t), dot(s, s)), 1e-12));
    return normalize((t * b.x - s * b.y) * k + n * b.z);
}
void main() {
    vec3 n = normalize(out_), v = normalize(eye - at), base;
    float rough = stuff.x, metal = stuff.y, open_ = 1.0;
    if (kind == 2) {
        base = vec3(0.33, 0.008, 0.019);
        if (dot(n, v) < 0.0) n = -n;
    } else {
        base = texture(picture, spot).rgb;
        if (kind == 1) {
            metal = texture(bumps, spot).r;
            rough = mix(0.95, 0.29, metal);
            // Little of the room comes in between the pages.
            open_ = 1.0 - 0.6 * (1.0 - 0.8 * flatness) * exp(-abs(at.x) / 0.045);
        } else {
            vec3 b = texture(bumps, spot).rgb * 2.0 - 1.0;
            b.xy *= stuff.z * (1.0 - 2.0 * mod(floor(spot), 2.0));
            n = grained(n, b);
            // Nor under the stand.
            if (at.y < -0.6) open_ = mix(0.35, 1.0, smoothstep(0.35, 1.5, length(at.xz / vec2(1.0, 0.95))));
            else open_ = mix(0.5, 1.0, smoothstep(-0.55, 0.0, at.y));
        }
    }
    vec3 f0 = mix(vec3(0.04), base, metal), dull = base * (1.0 - metal);
    float nv = max(dot(n, v), 0.02);
    vec2 g = gloss(nv, rough);
    vec3 light = (dull * around(n) + mirrored(reflect(-v, n), rough * 5.0) * (f0 * g.x + g.y)) * open_;
    // The sun, through the lattice of the window.
    vec3 l = normalize(sunAt - at), h = normalize(l + v);
    float nl = dot(n, l);
    if (nl > 0.0 && sunShade.w > 0.0) {
        vec2 p = sunShade.xy / sunShade.w;
        float cone = 1.0 - smoothstep(0.84, 1.0, length(p));
        if (cone > 0.0) {
            vec3 through = mix(vec3(1.0), texture(window, vec2(p.x, -p.y) * 0.5 + 0.5).rgb, lattice);
            float on = mix(0.06, 1.0, lit(sunShadow, sunShade, 1.9));
            light += sunColor * through * (cone * on * nl) * (dull + f0 * shine(dot(n, h), nv, nl, rough * rough) * PI);
        }
    }
    l = normalize(lampAt - at); h = normalize(l + v);
    nl = dot(n, l);
    if (nl > 0.0) {
        float cone = 1.0 - smoothstep(0.31, 1.0, length(lampShade.xy / lampShade.w));
        float on = mix(0.15, 1.0, lit(lampShadow, lampShade, 2.4));
        light += lampColor * (cone * on * nl) * (dull + f0 * shine(dot(n, h), nv, nl, rough * rough) * PI);
    }
    if (gleam.w > 0.0) {
        vec3 to = gleam.xyz - at;
        float far = length(to);
        l = to / far; h = normalize(l + v);
        nl = max(dot(n, l), 0.0);
        light += vec3(1.0, 0.76, 0.39) * gleam.w * nl * pow(clamp((1.6 - far) / 1.5, 0.0, 1.0), 2.0) * (dull + f0 * shine(dot(n, h), nv, nl, rough * rough) * PI);
    }
    vec3 c = seen(light);
    c = mix(vec3(dot(c, vec3(0.2126, 0.7152, 0.0722))), c, 1.04);
    c = mix(c, c * c * (3.0 - 2.0 * c), 0.12);
    // Darker to the edges of the screen.
    vec2 s = gl_FragCoord.xy / screen - 0.5;
    c *= 1.0 - edge * smoothstep(0.1, 0.75, length(s));
    c += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    color = vec4(c, 1.0);
}
"""

/** Dust in the window's light, each speck by its own number: it rises, turns a little and is gone. */
internal const val DUST_VERTEX = """
uniform mat4 view;
uniform float clock, much, large;
out float bright;
float some(float n) { return fract(sin(float(gl_VertexID) * 12.9898 + n * 78.233) * 43758.5453); }
void main() {
    float life = 5.0 + 3.0 * some(1.0), age = fract(clock / life + some(2.0)), t = age * life;
    vec3 way = normalize(vec3(0.1 + 0.9 * (some(3.0) - 0.5), 1.0, 0.1 + 0.9 * (some(4.0) - 0.5)));
    vec3 p = vec3((some(5.0) - 0.5) * 1.9, 0.25, (some(6.0) - 0.5) * 1.5) + way * (0.11 + 0.1 * some(7.0)) * t;
    p.x += 0.03 * sin(t * 1.3 + 6.0 * some(8.0));
    bright = smoothstep(0.0, 0.2, age) * (1.0 - smoothstep(0.55, 1.0, age)) * step(some(9.0), much);
    gl_Position = view * vec4(p, 1.0);
    gl_PointSize = large * (0.6 + 0.7 * some(10.0)) / gl_Position.w;
}
"""

internal const val DUST_FRAGMENT = """
in float bright;
out vec4 color;
void main() {
    float a = bright * (1.0 - smoothstep(0.15, 0.5, length(gl_PointCoord - 0.5)));
    color = vec4(vec3(1.0, 0.8, 0.46) * a * 0.9, a);
}
"""
