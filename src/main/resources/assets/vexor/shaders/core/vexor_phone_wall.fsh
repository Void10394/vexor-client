#version 330
#extension GL_ARB_separate_shader_objects : require

// Eigene Hintergrundbilder des Handys, gerechnet statt gespeichert. uv: x von links, y von unten.
// tint = Leitfarbe, shape = zweite Farbe + Zeit, kind.x = Motiv, kind.y = Seitenverhaeltnis.
// Motiv 100 und mehr: weichgezeichnete Kopie von Sampler0 (fuer mattes Glas).

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 tint;
layout(location = 2) in vec2 local;
layout(location = 3) flat in vec4 shape;
layout(location = 4) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        s += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 7.3;
        a *= 0.5;
    }
    return s;
}

// Nur grobe, weiche Schwankung: feine Anteile saehen in grossen Verlaeufen wie Kanten aus.
float soft(vec2 p) {
    return 0.62 * noise(p) + 0.28 * noise(p * 1.9 + 5.2) + 0.10 * noise(p * 3.7 + 9.7);
}

float spot(vec2 p, vec2 at, float size) {
    vec2 d = (p - at) / size;
    return exp(-dot(d, d));
}

void main() {
    int style = int(kind.x + 0.5);
    vec3 one = tint.rgb;
    vec3 two = shape.rgb;
    float time = shape.a;
    vec2 p = vec2(uv.x, uv.y * kind.y);

    if (style >= 100) {
        // Weichzeichnen ueber einen grossen Kreis, bei halber Aufloesung reicht das fuer Glas.
        vec3 sum = vec3(0.0);
        float weight = 0.0;
        float reach = 0.085;
        for (int i = 0; i < 48; i++) {
            float t = (float(i) + 0.5) / 48.0;
            float ang = float(i) * 2.39996;
            vec2 o = vec2(cos(ang), sin(ang) / kind.y) * sqrt(t) * reach;
            float w = 1.0 - t * 0.7;
            sum += textureLod(Sampler0, clamp(uv + o, 0.002, 0.998), 0.0).rgb * w;
            weight += w;
        }
        fragColor = vec4(sum / weight, 1.0);
        return;
    }

    vec3 c;
    if (style == 0) {
        // Void: tiefes Dunkel mit zwei Lichtschleiern
        float f = soft(p * 1.5 + vec2(time * 0.03, 0.0));
        c = vec3(0.018, 0.020, 0.040);
        c += one * spot(p + f * 0.35, vec2(0.15, 1.75), 0.75) * 0.85;
        c += two * spot(p - f * 0.30, vec2(1.0, 0.95), 0.70) * 0.65;
        c += mix(one, two, 0.5) * spot(p + f * 0.2, vec2(0.25, 0.1), 0.55) * 0.35;
    } else if (style == 1) {
        // Aurora: Vorhaenge ueber Bergen
        float sky = uv.y;
        c = mix(vec3(0.02, 0.03, 0.07), vec3(0.01, 0.012, 0.03), sky);
        for (int i = 0; i < 3; i++) {
            float fi = float(i);
            float wave = 0.62 + 0.10 * fi + 0.10 * sin(p.x * (3.0 + fi) + fi * 2.1 + time * 0.10) + 0.05 * noise(vec2(p.x * 6.0, fi));
            float band = exp(-pow((sky - wave) * (9.0 - fi * 1.5), 2.0)) * (0.7 + 0.5 * noise(vec2(p.x * 22.0, fi * 3.0 + time * 0.1)));
            c += mix(one, two, fi * 0.45) * band * 0.65;
        }
        float stars = step(0.9965, hash(floor(p * 260.0)));
        c += vec3(stars) * 0.6 * sky;
        for (int i = 0; i < 3; i++) {
            float fi = float(i);
            float ridge = 0.10 + 0.09 * (2.0 - fi) + 0.14 * fbm(vec2(p.x * (2.2 + fi * 1.3) + fi * 11.0, 1.0)) - 0.03;
            c = mix(c, mix(vec3(0.05, 0.07, 0.13), vec3(0.008, 0.01, 0.02), fi * 0.5) + one * 0.03, smoothstep(ridge + 0.002, ridge - 0.002, sky));
        }
    } else if (style == 2) {
        // Kristall: gebrochene Flaechen
        vec2 g = p * 3.2;
        float best = 9.0;
        float second = 9.0;
        vec2 cell = vec2(0.0);
        vec2 base = floor(g);
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec2 o = base + vec2(x, y);
                vec2 at = o + vec2(hash(o), hash(o + 41.7));
                float d = length(g - at);
                if (d < best) {
                    second = best;
                    best = d;
                    cell = o;
                } else if (d < second) {
                    second = d;
                }
            }
        }
        float shade = hash(cell + 3.1);
        float fall = smoothstep(0.0, 1.0, uv.y);
        c = mix(two, one, clamp(shade * 0.7 + fall * 0.5, 0.0, 1.0)) * (0.16 + 0.55 * shade * fall);
        c += one * smoothstep(0.07, 0.0, second - best) * 0.35;
        c += vec3(0.02, 0.02, 0.05);
    } else if (style == 3) {
        // Duenen: weiche Wellen von hell nach dunkel
        c = mix(one * 0.95 + 0.05, two * 0.30, smoothstep(0.0, 1.0, 1.0 - uv.y));
        for (int i = 0; i < 6; i++) {
            float fi = float(i);
            float ridge = 0.78 - fi * 0.135 + 0.05 * sin(p.x * (2.2 + fi * 0.5) + fi * 1.9) + 0.03 * sin(p.x * 5.1 - fi);
            float m = smoothstep(ridge + 0.004, ridge - 0.004, uv.y);
            vec3 dune = mix(one, two * 0.18, (fi + 1.0) / 6.0) * (0.75 + 0.6 * smoothstep(ridge - 0.16, ridge, uv.y));
            c = mix(c, dune, m);
        }
    } else if (style == 4) {
        // Raster: Blick ueber eine leuchtende Ebene
        float h = 0.46;
        c = mix(vec3(0.02, 0.015, 0.05), two * 0.35, smoothstep(h + 0.45, h, uv.y));
        float sun = length((p - vec2(0.5, (h + 0.12) * kind.y)) * vec2(1.0, 1.0));
        float cut = step(0.35, fract((uv.y - h) * 34.0)) * step(uv.y, h + 0.12) + step(h + 0.12, uv.y);
        c = mix(c, mix(one, two, (uv.y - h) * 4.0), smoothstep(0.262, 0.255, sun) * clamp(cut, 0.0, 1.0) * step(h, uv.y));
        if (uv.y < h) {
            float z = 0.09 / (h - uv.y);
            vec2 q = vec2((uv.x - 0.5) * z * 11.0, z * 7.0 + time * 0.25);
            vec2 e = abs(fract(q) - 0.5);
            float line = max(smoothstep(0.44, 0.5, e.x), smoothstep(0.44, 0.5, e.y));
            c = vec3(0.015, 0.012, 0.04) + one * line * smoothstep(1.8, 0.15, z) * 0.9 + two * 0.18 * smoothstep(0.0, 1.0, uv.y / h);
        }
    } else {
        // Ruhig: einfacher Verlauf mit feinem Korn
        c = mix(two * 0.22, one * 0.62, smoothstep(0.0, 1.0, uv.y * 0.8 + uv.x * 0.2));
    }

    // Korn gegen Streifen in dunklen Verlaeufen
    c += (hash(gl_FragCoord.xy) - 0.5) / 160.0;
    fragColor = vec4(max(c, 0.0), 1.0);
}
