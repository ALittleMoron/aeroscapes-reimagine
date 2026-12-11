#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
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
    } else {
        mist *= texture(Sampler0, texCoord0);
    }
    fragColor = linear_fog(mist, vertexDistance, FogStart, FogEnd, FogColor);
}
