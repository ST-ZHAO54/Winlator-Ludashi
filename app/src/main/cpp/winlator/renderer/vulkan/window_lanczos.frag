#version 450

// Separable Lanczos2 resampling (4x4 / 16 source texels).
// Intended as a high-quality spatial texture filter between bilinear and heavier upscalers.

layout(push_constant) uniform PC {
    float ndcX0;
    float ndcY0;
    float ndcX1;
    float ndcY1;
    int   useTexAlpha;
    float srcW;
    float srcH;
    float outW;
    float outH;
    int   effectId;
    float sharpness;
} pc;

layout(binding = 0) uniform sampler2D texSampler;
layout(location = 0) in vec2 fragTexCoord;
layout(location = 0) out vec4 outColor;

const float PI = 3.14159265358979323846;

float sinc(float x) {
    x = abs(x);
    if (x < 1e-5) return 1.0;
    float p = PI * x;
    return sin(p) / p;
}

float lanczos2(float x) {
    x = abs(x);
    if (x >= 2.0) return 0.0;
    return sinc(x) * sinc(x * 0.5);
}

vec4 loadSource(ivec2 p) {
    ivec2 size = textureSize(texSampler, 0);
    return texelFetch(texSampler, clamp(p, ivec2(0), size - ivec2(1)), 0);
}

void main() {
    vec2 srcSize = max(vec2(pc.srcW, pc.srcH), vec2(1.0));
    vec2 srcPos = fragTexCoord * srcSize - vec2(0.5);
    vec2 floored = floor(srcPos);
    ivec2 base = ivec2(floored);
    vec2 fracPart = srcPos - floored;
    ivec2 maxCoord = textureSize(texSampler, 0) - ivec2(1);

    float wx[4];
    float wy[4];
    float sumX = 0.0;
    float sumY = 0.0;
    for (int i = 0; i < 4; ++i) {
        float d = float(i - 1);
        float vx = lanczos2(d - fracPart.x);
        float vy = lanczos2(d - fracPart.y);
        wx[i] = vx;
        wy[i] = vy;
        sumX += vx;
        sumY += vy;
    }
    float invSumX = 1.0 / max(abs(sumX), 1e-6) * sign(sumX == 0.0 ? 1.0 : sumX);
    float invSumY = 1.0 / max(abs(sumY), 1e-6) * sign(sumY == 0.0 ? 1.0 : sumY);
    for (int i = 0; i < 4; ++i) {
        wx[i] *= invSumX;
        wy[i] *= invSumY;
    }

    vec4 accum = vec4(0.0);
    for (int j = 0; j < 4; ++j) {
        int cy = clamp(base.y + j - 1, 0, maxCoord.y);
        vec4 row = vec4(0.0);
        for (int i = 0; i < 4; ++i) {
            int cx = clamp(base.x + i - 1, 0, maxCoord.x);
            row += texelFetch(texSampler, ivec2(cx, cy), 0) * wx[i];
        }
        accum += row * wy[j];
    }

    vec4 color = accum;
    if (pc.useTexAlpha == 0) color.a = 1.0;
    outColor = clamp(color, 0.0, 1.0);
}
