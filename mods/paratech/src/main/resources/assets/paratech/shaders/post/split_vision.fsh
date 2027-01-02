#version 150

// The Split Vision cognitohazard: each half of the screen is what the eye on that side sees, out of one wide picture.
// The same mapping as SplitVision.View.source in Java: change both.

uniform sampler2D InSampler;

uniform float Inner;
uniform float Outer;
uniform float Rise;
uniform float Wide;
uniform float High;
uniform float LeftYaw;
uniform float LeftPitch;
uniform float RightYaw;
uniform float RightPitch;
uniform float Split;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 screen = texCoord * 2.0 - 1.0;
    float side = screen.x < 0.0 ? -1.0 : 1.0;
    float across = abs(screen.x);
    float yaw = screen.x < 0.0 ? LeftYaw : RightYaw;
    float pitch = screen.x < 0.0 ? LeftPitch : RightPitch;

    float u = mix(Inner, Outer, across);
    float v = Rise * screen.y;
    float y = v * cos(pitch) + sin(pitch);
    float z = cos(pitch) - v * sin(pitch);
    float x = u * cos(yaw) + z * sin(yaw);
    float deep = z * cos(yaw) - u * sin(yaw);

    vec2 source = vec2(side * x / (deep * Wide), y / (deep * High));
    vec3 color = texture(InSampler, source * 0.5 + 0.5).rgb;
    // the bridge of the nose: a soft dark line where the two meet, over some of what is straight ahead (at 0.035)
    float line = Split * (1.0 - smoothstep(0.005, 0.045, across));
    fragColor = vec4(color * (1.0 - line), 1.0);
}
