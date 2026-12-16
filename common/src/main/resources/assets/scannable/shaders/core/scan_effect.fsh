#version 330

// vec4 for alignment.
layout(std140) uniform ScanEffect {
    mat4 invViewMat;
    mat4 invProjMat;
    vec4 cameraPos; // w: 1 if clip space depth is in [0, 1], 0 if it is in [-1, 1].
    vec4 centerAndRadius;
};

uniform sampler2D depthTexSampler;

in vec2 texCoord0;

out vec4 fragColor;

const float width = 10;
const float sharpness = 10;
const vec4 outerColor = vec4(0.8, 1.0, 0.9, 1.0);
const vec4 midColor = vec4(0.4, 0.5, 0.7, 1.0);
const vec4 innerColor = vec4(0.1, 0.4, 0.9, 1.0);
const vec4 scanlineColor = vec4(0.6, 1.0, 0.2, 1.0);

float scanlines() {
    return sin(gl_FragCoord.y)*0.5+0.5;
}

vec3 worldpos(float depth) {
    float z = cameraPos.w > 0.5 ? depth : depth * 2.0 - 1.0;
    vec4 clipSpacePosition = vec4(texCoord0 * 2.0 - 1.0, z, 1.0);
    vec4 viewSpacePosition = invProjMat * clipSpacePosition;
    viewSpacePosition /= viewSpacePosition.w;
    vec4 worldSpacePosition = invViewMat * viewSpacePosition;

    return cameraPos.xyz + worldSpacePosition.xyz;
}

void main() {
    vec4 color = vec4(0, 0, 0, 0);

    vec3 center = centerAndRadius.xyz;
    float radius = centerAndRadius.w;

    float depth = texture(depthTexSampler, texCoord0).r;
    vec3 pos = worldpos(depth);
    float dist = distance(pos, center);

    // Depth is reversed, the cleared depth (the sky) is 0.
    if (dist < radius && dist > radius - width && depth > 0) {
        float diff = 1.0 - (radius - dist)/width;
        vec4 edge = mix(midColor, outerColor, pow(diff, sharpness));
        color = mix(innerColor, edge, diff) + scanlines()*scanlineColor;
        color *= diff;
    }

    fragColor = color;
}
