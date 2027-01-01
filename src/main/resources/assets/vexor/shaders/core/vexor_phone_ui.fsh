#version 330
#extension GL_ARB_separate_shader_objects : require

// Alles auf dem Handybildschirm: Flaechen, Rahmen, Schatten, Schrift, Bilder und Ringe. Kanten entstehen aus Abstaenden
// und bleiben deshalb bei jeder Groesse glatt. Ausgabe mit vorverrechneter Deckkraft.

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 tint;
layout(location = 2) in vec2 local;
layout(location = 3) flat in vec4 shape;
layout(location = 4) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

const float TAU = 6.28318530718;

float roundBox(vec2 p, vec2 b, float r, float n) {
    vec2 q = abs(p) - b + r;
    vec2 m = max(q, 0.0);
    float corner = n > 2.01 ? pow(pow(m.x, n) + pow(m.y, n), 1.0 / n) : length(m);
    return min(max(q.x, q.y), 0.0) + corner - r;
}

float cover(float d) {
    return clamp(0.5 - d / max(fwidth(d), 0.0001), 0.0, 1.0);
}

float arc(vec2 p, float r, float w, float from, float to) {
    float mid = (from + to) * 0.5 * TAU;
    float open = (to - from) * 0.5 * TAU;
    vec2 dir = vec2(sin(mid), -cos(mid));
    vec2 side = vec2(cos(mid), sin(mid));
    vec2 q = vec2(abs(dot(p, side)), dot(p, dir));
    if (open >= 3.1414 || atan(q.x, q.y) <= open) {
        return abs(length(p) - r) - w * 0.5;
    }
    return length(q - r * vec2(sin(open), cos(open))) - w * 0.5;
}

void main() {
    int k = int(kind.x + 0.5);
    vec4 c = tint;
    float a = 1.0;

    if (k == 0) {
        a = cover(roundBox(local, shape.xy, shape.z, shape.w));
    } else if (k == 1) {
        float d = roundBox(local, shape.xy, shape.z, shape.w);
        a = cover(abs(d + kind.y * 0.5) - kind.y * 0.5);
    } else if (k == 2) {
        float d = roundBox(local, shape.xy, shape.z, 2.0);
        float s = clamp(0.5 - d / (2.0 * max(kind.y, 0.01)), 0.0, 1.0);
        a = s * s * (3.0 - 2.0 * s);
    } else if (k == 3) {
        a = texture(Sampler0, uv).r;
    } else if (k == 4) {
        c *= texture(Sampler0, uv);
        a = cover(roundBox(local, shape.xy, shape.z, shape.w));
    } else if (k == 5) {
        a = cover(arc(local, shape.x, shape.y, shape.z, shape.w));
    } else if (k == 6) {
        c.rgb *= texture(Sampler0, uv).rgb;
        a = cover(roundBox(local, shape.xy, shape.z, shape.w));
    } else if (k == 7) {
        // Fertiges Bild mit vorverrechneter Deckkraft (3D-Handy, Szenen).
        vec4 t = texture(Sampler0, uv);
        a = cover(roundBox(local, shape.xy, shape.z, shape.w)) * tint.a;
        fragColor = vec4(t.rgb * tint.rgb, t.a) * a;
        return;
    }

    a *= c.a;
    if (a <= 0.0) {
        discard;
    }
    fragColor = vec4(c.rgb * a, a);
}
