#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform float DepthScale;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 mist = vertexColor * ColorModulator;
    if (texCoord0.x < 0.0) {
        float slice = -texCoord0.x;
        float along = (2.0 * floor(slice) - 1.0) / 11.0 - 1.0;
        vec2 plane = vec2(4.0 * fract(slice) - 2.0, texCoord0.y);
        vec3 samplePosition = vec3(plane * sqrt(1.0 - along * along), along);
        float pattern = sin(dot(samplePosition, vec3(7.1, 3.8, 5.2)))
                      * sin(dot(samplePosition, vec3(-4.3, 8.0, 3.1)));
        float density = smoothstep(0.0, 0.43, 1.0 - length(samplePosition));
        mist.a = 1.0 - exp(-2.0 * mist.a * density);
        mist.rgb *= 1.0 + 0.028 * pattern;
    } else if (texCoord0.x >= 2.0) {
        float edge = smoothstep(128.0, 138.0, vertexColor.a * 255.0);
        mist.a = ColorModulator.a * edge;
        mist *= texture(Sampler0, texCoord0 - vec2(2.0, 0.0));
    } else {
        mist *= texture(Sampler0, texCoord0);
    }
    if (DepthScale > 0.0) {
        float surface = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r;
        // The depth buffer is linear in reciprocal distance. Fade over one block of clearance.
        float distanceToSmoke = 1.0 / gl_FragCoord.w;
        float depthGap = (surface - gl_FragCoord.z) * DepthScale;
        mist.a *= smoothstep(0.0, 1.0, depthGap * distanceToSmoke * (distanceToSmoke + 1.0));
    }
    fragColor = linear_fog(mist, vertexDistance, FogStart, FogEnd, FogColor);
}
