#include <metal_stdlib>
using namespace metal;

struct Optics {
    float2 resolution;
    float4 cornerRadii;
    float refractionIndex, chromaticAberration, edgeBevelWidth;
    float2 lightDir, touchPos;
    float touchRipple;
    float4 glassTint;
    float noiseIntensity;
};

float distanceToRim(float2 point, float2 halfSize, float r) {
    float2 q = abs(point) - halfSize + r;
    return min(max(q.x, q.y), 0.0f) + length(max(q, 0.0f)) - r;
}

fragment half4 liquidGlass(float4 coord [[position]], texture2d<float> backdrop [[texture(0)]],
                           constant Optics &o [[buffer(0)]]) {
    constexpr sampler optical(coord::normalized, address::clamp_to_edge, filter::linear);
    float2 b = o.resolution * 0.5f;
    float r = min(o.cornerRadii.x, min(b.x,b.y));
    float2 p = coord.xy - b;
    float d = distanceToRim(p, b, r);
    if (d > 0) return half4(0);
    float2 e = float2(1,0);
    float2 n = normalize(float2(distanceToRim(p+e.xy,b,r) - distanceToRim(p-e.xy,b,r),
                                distanceToRim(p+e.yx,b,r) - distanceToRim(p-e.yx,b,r)) + 0.0001f);
    float bevel = smoothstep(-o.edgeBevelWidth,0.0f,d);
    float2 delta = coord.xy - o.touchPos;
    float ripple = sin(length(delta)*0.08f - o.touchRipple*12) * exp(-length(delta)*0.012f) * o.touchRipple;
    float2 uv = coord.xy - n * pow(bevel,1.85f) * o.edgeBevelWidth * o.refractionIndex * 18
                + normalize(delta+0.001f) * ripple * 6;
    float2 spread = n * o.chromaticAberration * bevel * 22;
    float3 col = float3(backdrop.sample(optical,(uv+spread)/o.resolution).r,
                        backdrop.sample(optical,uv/o.resolution).g,
                        backdrop.sample(optical,(uv-spread)/o.resolution).b);
    float a = dot(n, normalize(o.lightDir));
    float rim = smoothstep(-3.2f,-0.4f,d) * (pow(max(a,0.0f),2.2f) * 0.68f + max(-a,0.0f)*0.084f);
    float3 hash = fract(coord.xyx * 0.1031f);
    hash += dot(hash, hash.yzx + 33.33f);
    float grain = (fract((hash.x+hash.y)*hash.z)-0.5f)*o.noiseIntensity;
    col = mix(col, o.glassTint.rgb, o.glassTint.a) + rim + pow(bevel,3.0f)*(0.11f+0.14f*max(a,0.0f)) + grain;
    float coverage = 1.0f - smoothstep(-1.25f,0.0f,d);
    return half4(float4(saturate(col)*coverage,coverage));
}
