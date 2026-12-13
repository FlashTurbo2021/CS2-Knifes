#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0; // размытое покрытие силуэта
uniform sampler2D Sampler1; // резкое покрытие (alpha силуэта)

layout(location = 3) in vec2 texCoord0;
layout(location = 0) in vec4 tint;

layout(location = 0) out vec4 fragColor;

// Мягкое свечение по краю: из размытого покрытия вычитаем резкое — остаётся
// только ореол СНАРУЖИ модели. Тинтуем и отдаём с аддитивным блендом.
void main() {
    float blurred = texture(Sampler0, texCoord0).r;
    float sharp = texture(Sampler1, texCoord0).a;
    float edge = clamp(blurred - sharp, 0.0, 1.0);
    float a = edge * tint.a;
    if (a <= 0.001) discard;
    fragColor = vec4(tint.rgb, a);
}
