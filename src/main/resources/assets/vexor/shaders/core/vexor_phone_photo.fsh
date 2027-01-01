#version 330
#extension GL_ARB_separate_shader_objects : require

// Fotolabor des Handys.
// kind.x = 0: entwickeln - Zuschnitt, sauberes Skalieren, Filter (tint.r * 255 = Nummer), runde Ecken
// kind.x = 1: fuer den Film verpacken - RGB nach NV12, vier Bytes je Bildpunkt; shape = Breite und Hoehe des Films
// kind.x = 2: Film zeigen - NV12 nach RGB; shape = Breite, Hoehe, Zeilenlaenge, Zeile der ersten Farbwerte

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 tint;
layout(location = 2) in vec2 local;
layout(location = 3) flat in vec4 shape;
layout(location = 4) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// Vergroessern: Catmull-Rom haelt Kanten scharf, ohne Treppen zu zeigen.
vec3 enlarge(vec2 p, vec2 size) {
    vec2 at = p * size;
    vec2 c = floor(at - 0.5) + 0.5;
    vec2 f = at - c;
    vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
    vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
    vec2 w3 = f * f * (-0.5 + 0.5 * f);
    vec2 w12 = w1 + w2;
    vec2 t0 = (c - 1.0) / size;
    vec2 t3 = (c + 2.0) / size;
    vec2 t12 = (c + w2 / w12) / size;
    vec3 s = texture(Sampler0, vec2(t0.x, t0.y)).rgb * (w0.x * w0.y);
    s += texture(Sampler0, vec2(t12.x, t0.y)).rgb * (w12.x * w0.y);
    s += texture(Sampler0, vec2(t3.x, t0.y)).rgb * (w3.x * w0.y);
    s += texture(Sampler0, vec2(t0.x, t12.y)).rgb * (w0.x * w12.y);
    s += texture(Sampler0, vec2(t12.x, t12.y)).rgb * (w12.x * w12.y);
    s += texture(Sampler0, vec2(t3.x, t12.y)).rgb * (w3.x * w12.y);
    s += texture(Sampler0, vec2(t0.x, t3.y)).rgb * (w0.x * w3.y);
    s += texture(Sampler0, vec2(t12.x, t3.y)).rgb * (w12.x * w3.y);
    s += texture(Sampler0, vec2(t3.x, t3.y)).rgb * (w3.x * w3.y);
    return clamp(s, 0.0, 1.0);
}

// Verkleinern: Mittelwert ueber die ganze Flaeche, damit nichts flimmert.
vec3 shrink(vec2 p, vec2 size, vec2 way) {
    ivec2 n = clamp(ivec2(ceil(way)), ivec2(1), ivec2(8));
    vec2 reach = way / size;
    vec3 s = vec3(0.0);
    for (int y = 0; y < n.y; y++) {
        for (int x = 0; x < n.x; x++) {
            vec2 o = (vec2(x, y) + 0.5) / vec2(n) - 0.5;
            s += texture(Sampler0, p + o * reach).rgb;
        }
    }
    return s / float(n.x * n.y);
}

vec3 look(vec3 c, int id, vec2 spot, float edge) {
    float l = dot(c, LUMA);
    if (id == 1) {
        // Lebendig: matte Farben bekommen mehr, satte kaum.
        float sat = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
        c = mix(vec3(l), c, 1.0 + 0.62 * (1.0 - sat));
        c = clamp(c, 0.0, 1.0);
        c = mix(c, c * c * (3.0 - 2.0 * c), 0.38);
    } else if (id == 2) {
        // Warm: goldene Stunde.
        c = mix(c, c * c * (3.0 - 2.0 * c), 0.18);
        c = c * vec3(1.09, 1.0, 0.82) + vec3(0.035, 0.014, -0.006) * (1.0 - l);
    } else if (id == 3) {
        // Kuehl: klar und blau.
        c = mix(vec3(l), c, 0.88);
        c = c * vec3(0.88, 0.99, 1.12) + vec3(-0.006, 0.006, 0.024) * (1.0 - l);
        c = mix(c, c * c * (3.0 - 2.0 * c), 0.15);
    } else if (id == 4) {
        // Schwarzweiss mit kraeftigem Himmel und tiefem Schwarz.
        float g = dot(c, vec3(0.42, 0.50, 0.08));
        c = vec3(mix(g, smoothstep(0.03, 0.95, g), 0.65));
    } else if (id == 5) {
        // Retro: verblasst, warm, mit Korn und dunklen Ecken.
        c = mix(vec3(l), c, 0.70);
        c = c * vec3(1.0, 0.93, 0.78) * 0.88 + vec3(0.095, 0.070, 0.082);
        c *= 1.0 - 0.34 * smoothstep(0.45, 1.05, edge);
        c += (hash(floor(spot) + kind.y * 61.7) - 0.5) * 0.055;
    } else if (id == 6) {
        // Nacht: hebt nur das Dunkle an, Lichter bleiben stehen.
        float lifted = pow(l, 0.58);
        float gain = min(3.4, lifted / max(l, 0.004));
        c = mix(c * gain, c, smoothstep(0.35, 0.95, l));
        c = mix(vec3(dot(c, LUMA)), c, 0.92) + vec3(0.0, 0.004, 0.014);
    }
    return clamp(c, 0.0, 1.0);
}

float box(vec2 p, vec2 half_, float r) {
    vec2 q = abs(p) - half_ + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void develop() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    // So viele Bildpunkte der Vorlage kommen auf einen neuen, auch bei gedrehtem Handy.
    vec2 way = vec2(length(vec2(dFdx(uv.x), dFdy(uv.x))), length(vec2(dFdx(uv.y), dFdy(uv.y)))) * size;
    vec3 c = max(way.x, way.y) < 1.12 ? enlarge(uv, size) : shrink(uv, size, way);
    c = look(c, int(tint.r * 255.0 + 0.5), local, length(local / shape.xy) * 0.7071 * 1.4142);
    float a = tint.a;
    if (shape.z > 0.0) {
        float d = box(local, shape.xy, shape.z);
        a *= clamp(0.5 - d / max(fwidth(d), 1.0E-4), 0.0, 1.0);
    }
    fragColor = vec4(c * a, a);
}

// ---------------------------------------------------------------- Film

vec3 point(ivec2 p, ivec2 size) {
    // Die Vorlage ist ein bezeichnetes Ziel: ihre erste Zeile liegt unten.
    p = clamp(p, ivec2(0), size - 1);
    return texelFetch(Sampler0, ivec2(p.x, size.y - 1 - p.y), 0).rgb;
}

float bright(vec3 c) {
    return 16.0 / 255.0 + 219.0 / 255.0 * dot(c, LUMA);
}

void pack() {
    ivec2 size = ivec2(shape.xy);
    ivec2 o = ivec2(uv * vec2(shape.x * 0.25, shape.y * 1.5));
    if (o.y < size.y) {
        int x = o.x * 4;
        fragColor = vec4(
            bright(point(ivec2(x, o.y), size)),
            bright(point(ivec2(x + 1, o.y), size)),
            bright(point(ivec2(x + 2, o.y), size)),
            bright(point(ivec2(x + 3, o.y), size))
        );
        return;
    }

    ivec2 c = ivec2(o.x * 4, (o.y - size.y) * 2);
    vec4 result = vec4(0.0);
    for (int i = 0; i < 2; i++) {
        ivec2 p = c + ivec2(i * 2, 0);
        vec3 m = (point(p, size) + point(p + ivec2(1, 0), size) + point(p + ivec2(0, 1), size) + point(p + ivec2(1, 1), size)) * 0.25;
        float y = dot(m, LUMA);
        vec2 uvPair = 128.0 / 255.0 + 224.0 / 255.0 * vec2((m.b - y) / 1.8556, (m.r - y) / 1.5748);
        if (i == 0) {
            result.xy = uvPair;
        } else {
            result.zw = uvPair;
        }
    }
    fragColor = result;
}

vec2 chroma(ivec2 p, ivec2 most) {
    p = clamp(p, ivec2(0), most);
    int row = int(shape.w) + p.y;
    return vec2(texelFetch(Sampler0, ivec2(p.x * 2, row), 0).r, texelFetch(Sampler0, ivec2(p.x * 2 + 1, row), 0).r);
}

void unpack() {
    ivec2 at = ivec2(uv * shape.xy);
    float y = texelFetch(Sampler0, min(at, ivec2(shape.xy) - 1), 0).r;
    vec2 p = uv * shape.xy * 0.5 - 0.5;
    ivec2 c = ivec2(floor(p));
    vec2 f = p - vec2(c);
    ivec2 most = ivec2(shape.xy) / 2 - 1;
    vec2 color = mix(
        mix(chroma(c, most), chroma(c + ivec2(1, 0), most), f.x),
        mix(chroma(c + ivec2(0, 1), most), chroma(c + ivec2(1, 1), most), f.x),
        f.y
    );
    y = (y - 16.0 / 255.0) * 255.0 / 219.0;
    color = (color - 128.0 / 255.0) * 255.0 / 224.0;
    float r = y + 1.5748 * color.y;
    float b = y + 1.8556 * color.x;
    float g = (y - LUMA.r * r - LUMA.b * b) / LUMA.g;
    fragColor = vec4(clamp(vec3(r, g, b), 0.0, 1.0), 1.0);
}

void main() {
    if (kind.x < 0.5) {
        develop();
    } else if (kind.x < 1.5) {
        pack();
    } else {
        unpack();
    }
}
