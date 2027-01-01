#version 330
#extension GL_ARB_separate_shader_objects : require

// Das Handy, die Hand und die Spielwelten auf dem Handy. Die Kamera steht im Ursprung.

uniform sampler2D Sampler0;

layout(std140) uniform Scene {
    mat4 ViewProj;
    mat4 Model;
    vec4 Light;
    vec4 Ambient;
    vec4 Sun;
    vec4 Fog;
    vec4 Extra;
};

layout(location = 0) in vec3 point;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec2 uv;
layout(location = 3) in vec4 tint;
layout(location = 4) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

// Gedachtes Studio um das Handy: dunkler Boden, heller Himmel, zwei Leuchten.
vec3 studio(vec3 d, float blur) {
    vec3 c = mix(vec3(0.03, 0.035, 0.05), vec3(0.34, 0.38, 0.50), smoothstep(-0.6, 0.9, d.y));
    float key = dot(d, normalize(vec3(-0.45, 0.78, 0.44)));
    float side = dot(d, normalize(vec3(0.86, 0.12, 0.50)));
    c += vec3(1.0, 0.98, 0.95) * smoothstep(0.93 - blur, 0.96 + blur * 0.1, key) * (1.15 - blur);
    c += vec3(0.42, 0.50, 0.95) * smoothstep(0.90 - blur, 0.99, side) * 0.7;
    return c;
}

vec4 display(vec2 at) {
    // Vier versetzte Abtastungen je Bildpunkt: die Oberflaeche ist feiner aufgeloest als sie am Ende zu sehen ist.
    vec2 dx = dFdx(at);
    vec2 dy = dFdy(at);
    vec4 c = texture(Sampler0, at + dx * 0.125 + dy * 0.375);
    c += texture(Sampler0, at - dx * 0.125 - dy * 0.375);
    c += texture(Sampler0, at + dx * 0.375 - dy * 0.125);
    c += texture(Sampler0, at - dx * 0.375 + dy * 0.125);
    return c * 0.25;
}

void main() {
    int k = int(kind.x + 0.5);
    vec3 n = normalize(normal);
    vec3 v = normalize(point);

    if (k == 7) {
        // Lichthof (kind.y = 0) oder weicher Schatten (kind.y = 1); uv laeuft von der Mitte bis +-1
        float far = Fog.w > 0.0 ? clamp((-point.z - Extra.x) / max(Extra.y - Extra.x, 0.001), 0.0, 1.0) * Fog.w : 0.0;
        float a = clamp(1.0 - length(uv), 0.0, 1.0);
        a = a * a * (3.0 - 2.0 * a) * tint.a * (1.0 - far * far);
        fragColor = vec4(tint.rgb * a, a * kind.y);
        return;
    }

    if (k == 0 || k == 1 || k == 6) {
        // 0 = mit Textur (Haut), 1 = nur Farbe, 6 = Block, der in der Ferne nicht flimmert
        vec4 c = tint;
        if (k == 0) {
            c *= texture(Sampler0, uv);
            if (c.a < 0.1) {
                discard;
            }
        } else if (k == 6) {
            c *= display(uv);
        }
        float sun = max(dot(n, Sun.xyz), 0.0);
        float fill = max(dot(n, vec3(-Sun.x, 0.3, -Sun.z)), 0.0) * 0.25;
        vec3 lit = c.rgb * (Ambient.rgb + Light.rgb * (sun * Sun.w + fill));
        lit += c.rgb * kind.y;
        float fog = Fog.w > 0.0 ? clamp((-point.z - Extra.x) / max(Extra.y - Extra.x, 0.001), 0.0, 1.0) * Fog.w : 0.0;
        fragColor = vec4(mix(lit, Fog.rgb, fog * fog), 1.0) * c.a;
        return;
    }

    if (k == 5) {
        // Leuchtet selbst, mit Nebel in der Ferne
        float fog = Fog.w > 0.0 ? clamp((-point.z - Extra.x) / max(Extra.y - Extra.x, 0.001), 0.0, 1.0) * Fog.w : 0.0;
        fragColor = vec4(mix(tint.rgb, Fog.rgb, fog * fog), 1.0) * tint.a;
        return;
    }

    vec3 r = reflect(v, n);
    float facing = clamp(-dot(v, n), 0.0, 1.0);
    float rim = pow(1.0 - facing, 5.0);
    vec3 world = Light.rgb;

    if (k == 2) {
        // Metall: kind.y = Rauheit
        vec3 c = tint.rgb * (studio(r, 0.10 + kind.y) * 1.35 + 0.10) + rim * 0.25;
        fragColor = vec4(c * world, 1.0);
        return;
    }

    if (k == 3) {
        // Glas auf farbigem Grund: kind.y = Tiefe des Verlaufs
        vec3 base = tint.rgb * (0.55 + 0.45 * smoothstep(-1.0, 1.0, n.y + r.y * 0.5));
        vec3 c = base * 0.8 + studio(r, 0.02 + kind.y) * mix(0.05, 0.55, rim);
        fragColor = vec4(c * world, 1.0);
        return;
    }

    // 4 = Bildschirm: leuchtet selbst (tint.a = Helligkeit), Ecken nach Extra.zw gerundet
    vec2 half_ = vec2(0.5, 0.5 * Extra.w);
    vec2 p = (uv - 0.5) * vec2(1.0, Extra.w);
    vec2 q = abs(p) - half_ + Extra.z;
    float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - Extra.z;
    float inside = clamp(0.5 - d / max(fwidth(d), 0.00001), 0.0, 1.0);
    // Ausserhalb der runden Ecken liegt das Glas des Gehaeuses, dort zeichnet der Bildschirm nichts.
    if (inside <= 0.0) {
        discard;
    }
    vec3 c = display(uv).rgb * tint.a + studio(r, 0.03) * mix(0.012, 0.35, rim) * world;
    fragColor = vec4(c, 1.0) * inside;
}
