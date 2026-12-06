#include <metal_stdlib>
using namespace metal;

struct BerryUniforms {
    float time;
    float lutIntensity;
    float bloomIntensity;
    float grainIntensity;
    float vignetteIntensity;
    float lightLeakIntensity;
    int lightLeakType;
    float exposure;
    float contrast;
    float warmth;
    float tint;
    int flipX;
    float resolutionX;
    float resolutionY;
    float uvScaleX;
    float uvScaleY;
};

struct VertexOut {
    float4 position [[position]];
    float2 outUV;
    float2 texCoord;
};

vertex VertexOut berryVertexShader(
    uint vertexID [[vertex_id]],
    constant BerryUniforms &uniforms [[buffer(0)]]
) {
    // Triangle strip: bottom-left, bottom-right, top-left, top-right
    const float2 positions[4] = {
        float2(-1.0, -1.0),
        float2( 1.0, -1.0),
        float2(-1.0,  1.0),
        float2( 1.0,  1.0)
    };
    // Top-left (0, 0) to bottom-right (1, 1)
    const float2 uvs[4] = {
        float2(0.0, 1.0),
        float2(1.0, 1.0),
        float2(0.0, 0.0),
        float2(1.0, 0.0)
    };

    float2 uv = uvs[vertexID];
    float sampleX = (uniforms.flipX != 0) ? (1.0 - uv.x) : uv.x;
    float2 croppedUV = float2(
        (sampleX - 0.5) * uniforms.uvScaleX + 0.5,
        (uv.y - 0.5) * uniforms.uvScaleY + 0.5
    );

    VertexOut out;
    out.position = float4(positions[vertexID], 0.0, 1.0);
    out.outUV = uv;
    out.texCoord = croppedUV;
    return out;
}

static float4 sampleLUT(texture2d<float> lut, sampler s, float4 color) {
    float4 c = clamp(color, 0.0, 1.0);
    float blueColor = c.b * 63.0;

    float2 quad1;
    quad1.y = floor(floor(blueColor) / 8.0);
    quad1.x = floor(blueColor) - (quad1.y * 8.0);

    float2 quad2;
    quad2.y = floor(ceil(blueColor) / 8.0);
    quad2.x = ceil(blueColor) - (quad2.y * 8.0);

    float2 texPos1;
    texPos1.x = (quad1.x * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * c.r);
    texPos1.y = (quad1.y * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * c.g);

    float2 texPos2;
    texPos2.x = (quad2.x * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * c.r);
    texPos2.y = (quad2.y * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * c.g);

    float4 newColor1 = lut.sample(s, texPos1);
    float4 newColor2 = lut.sample(s, texPos2);

    return mix(newColor1, newColor2, fract(blueColor));
}

static float randNoise(float2 co, float t) {
    float d = dot(co + float2(t * 0.031, t * 0.071), float2(12.9898, 78.233));
    return fract(metal::precise::sin(d) * 43758.5453);
}

static float3 calculateDreamyBloom(texture2d<float> tex, sampler s, float2 uv, float2 res) {
    float2 texel = 2.5 / res;
    float3 bloom = float3(0.0);

    bloom += max(float3(0.0), tex.sample(s, uv + float2(-texel.x, -texel.y)).rgb - 0.45) * 0.09;
    bloom += max(float3(0.0), tex.sample(s, uv + float2(0.0, -texel.y)).rgb - 0.45) * 0.12;
    bloom += max(float3(0.0), tex.sample(s, uv + float2(texel.x, -texel.y)).rgb - 0.45) * 0.09;

    bloom += max(float3(0.0), tex.sample(s, uv + float2(-texel.x, 0.0)).rgb - 0.45) * 0.12;
    bloom += max(float3(0.0), tex.sample(s, uv).rgb - 0.45) * 0.16;
    bloom += max(float3(0.0), tex.sample(s, uv + float2(texel.x, 0.0)).rgb - 0.45) * 0.12;

    bloom += max(float3(0.0), tex.sample(s, uv + float2(-texel.x, texel.y)).rgb - 0.45) * 0.09;
    bloom += max(float3(0.0), tex.sample(s, uv + float2(0.0, texel.y)).rgb - 0.45) * 0.12;
    bloom += max(float3(0.0), tex.sample(s, uv + float2(texel.x, texel.y)).rgb - 0.45) * 0.09;

    return bloom;
}

static float3 getLightLeak(float2 uv, int type) {
    if (type == 0) {
        return float3(0.0);
    }
    float3 leak = float3(0.0);
    if (type == 1) {
        float dist = distance(uv, float2(1.0, 0.0));
        float mask = smoothstep(0.85, 0.1, dist);
        leak = float3(1.0, 0.45, 0.25) * mask * 0.8;
    } else if (type == 2) {
        float streak = smoothstep(0.4, 0.0, abs(uv.x - 0.15 + sin(uv.y * 3.0) * 0.05));
        leak = mix(float3(1.0, 0.2, 0.5), float3(1.0, 0.7, 0.1), uv.y) * streak * 0.75;
    } else if (type == 3) {
        float mask = smoothstep(0.6, 0.0, 1.0 - uv.y);
        leak = float3(1.0, 0.6, 0.2) * mask * 0.7;
    }
    return leak;
}

fragment float4 berryFragmentShader(
    VertexOut in [[stage_in]],
    texture2d<float> mainTexture [[texture(0)]],
    texture2d<float> lutTexture [[texture(1)]],
    constant BerryUniforms &uniforms [[buffer(0)]]
) {
    constexpr sampler linearClamp(coord::normalized, address::clamp_to_edge, filter::linear);

    float4 baseColor = mainTexture.sample(linearClamp, in.texCoord);
    float3 col = baseColor.rgb;

    // 1. Exposure & White Balance
    col *= (1.0 + uniforms.exposure);
    col.r += uniforms.warmth;
    col.b -= uniforms.warmth;
    col.g += uniforms.tint;
    col = clamp(col, 0.0, 1.0);

    // 2. 3D Color LUT lookup
    float4 lutColor = sampleLUT(lutTexture, linearClamp, float4(col, 1.0));
    col = mix(col, lutColor.rgb, uniforms.lutIntensity);

    // 3. Dreamy Light Bloom
    if (uniforms.bloomIntensity > 0.0) {
        float2 res = float2(uniforms.resolutionX, uniforms.resolutionY);
        float3 bloom = calculateDreamyBloom(mainTexture, linearClamp, in.texCoord, res);
        col += bloom * uniforms.bloomIntensity * float3(1.08, 1.02, 1.05);
    }

    // 4. Contrast
    col = (col - 0.5) * uniforms.contrast + 0.5;
    col = clamp(col, 0.0, 1.0);

    // 5. Light Leaks
    if (uniforms.lightLeakIntensity > 0.0 && uniforms.lightLeakType > 0) {
        float3 leak = getLightLeak(in.outUV, uniforms.lightLeakType);
        col += leak * uniforms.lightLeakIntensity;
    }

    // 6. Dynamic Film Grain (Luma-weighted)
    if (uniforms.grainIntensity > 0.0) {
        float luma = dot(col, float3(0.299, 0.587, 0.114));
        float grainMask = max(0.25, 1.0 - abs(luma - 0.5) * 1.8);
        float2 res = float2(uniforms.resolutionX, uniforms.resolutionY);
        float n = (randNoise(in.outUV * res * 0.5, uniforms.time) - 0.5) * 2.0;
        col += n * uniforms.grainIntensity * grainMask;
    }

    // 7. Retro Vignette
    if (uniforms.vignetteIntensity > 0.0) {
        float2 vigCoord = in.outUV - float2(0.5);
        float dist = length(vigCoord);
        float vig = smoothstep(0.75, 0.45, dist * (1.0 + uniforms.vignetteIntensity * 0.8));
        col *= vig;
    }

    return float4(clamp(col, 0.0, 1.0), baseColor.a);
}
