#version 330
#extension GL_ARB_separate_shader_objects : require

// hand_aura.fsh und motion_blur.fsh in einem Durchgang: erst die Hand ueber das Bild, dann mit dem letzten Bild mischen.
uniform sampler2D InSampler;
uniform sampler2D HistorySampler;
uniform sampler2D CaptureSampler;
uniform sampler2D HaloSampler;

layout(std140) uniform MotionBlurConfig {
    float Retention;
    float Seed;
};

layout(std140) uniform HandAuraConfig {
    vec4 Tint;
    vec4 Sheen;
    vec4 Shape;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const vec2 RAYS[8] = vec2[](
    vec2(1.0, 0.0), vec2(0.7071, 0.7071), vec2(0.0, 1.0), vec2(-0.7071, 0.7071),
    vec2(-1.0, 0.0), vec2(-0.7071, -0.7071), vec2(0.0, -1.0), vec2(0.7071, -0.7071)
);

vec4 handAndAura(vec4 hand, vec4 halo) {
    float phase = fract(dot(texCoord, vec2(0.45, -0.55)) - Shape.z);
    float glint = (1.0 - smoothstep(0.0, 0.06, abs(phase - 0.5))) * Sheen.a;
    vec3 tint = mix(Tint.rgb, Sheen.rgb, glint);

    float auraAlpha = Tint.a * (1.0 - exp(-3.4 * halo.a));
    vec4 aura = vec4(tint * auraAlpha, auraAlpha * 0.6);

    vec3 body = hand.rgb;
    if (hand.a > 0.0 && Shape.x > 0.0) {
        vec2 reach = Shape.y / vec2(textureSize(CaptureSampler, 0));
        float open = 0.0;
        for (int i = 0; i < 8; i++) {
            open += 1.0 - textureLod(CaptureSampler, texCoord + RAYS[i] * reach, 0.0).a;
        }
        float rim = smoothstep(0.0, 0.45, open * 0.125) * Shape.x;
        body = mix(body, tint * hand.a, rim * 0.7) + tint * hand.a * rim * 0.25;
    }

    return clamp(vec4(body, hand.a) + aura * (1.0 - hand.a), 0.0, 1.0);
}

void main() {
    vec4 now = texture(InSampler, texCoord);
    vec4 hand = texture(CaptureSampler, texCoord);
    vec4 halo = texture(HaloSampler, texCoord);
    if (hand.a > 0.0 || halo.a > 0.0) {
        vec4 over = handAndAura(hand, halo);
        now.rgb = min(over.rgb + now.rgb * (1.0 - over.a), 1.0);
    }

    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy + Seed, vec2(0.06711056, 0.00583715))));
    vec3 history = texture(HistorySampler, texCoord).rgb + (noise - 0.5) / (255.0 * Retention);
    fragColor = vec4(mix(now.rgb, clamp(history, 0.0, 1.0), Retention), now.a);
}