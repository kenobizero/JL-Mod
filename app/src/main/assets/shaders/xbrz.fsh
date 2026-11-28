// xBRZ-style pixel-art upscaler (single pass, GLSL ES 1.00).
//
// Simplified xBRZ: for every output pixel the nearest source corner is examined
// (E = source pixel, F/H = its two neighbours towards that corner, I = the diagonal).
// If F and H are alike while E and I differ, a diagonal edge passes through the corner,
// and the corner region is blended towards F/H with an anti-aliased edge.
// It is not a bit-exact port of the reference xBRZ algorithm (no multi-pass 2x..6x kernels).
//
// Uniforms set by the emulator: u_texelDelta = 1 / source size, u_pixelDelta = 1 / screen size.
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

uniform sampler2D sampler0;
uniform vec2 u_texelDelta;
uniform vec2 u_pixelDelta;
varying vec2 v_texcoord0;

const float EQ_THRESHOLD = 0.0;
const float DOMINANT = 3.6;      // xBRZ "dominantDirectionThreshold"-like bias

vec3 fetch(vec2 texel) {
    return texture2D(sampler0, texel * u_texelDelta).rgb;
}

// perceptual colour distance (YCbCr weighted, as in xBRZ)
float dist(vec3 a, vec3 b) {
    vec3 d = a - b;
    float y = dot(d, vec3(0.2627, 0.6780, 0.0593));
    float cb = (d.b - y) * 0.5 / (1.0 - 0.0593);
    float cr = (d.r - y) * 0.5 / (1.0 - 0.2627);
    return sqrt(y * y + cb * cb + cr * cr);
}

void main() {
    vec2 t = v_texcoord0 / u_texelDelta;
    vec2 base = floor(t);
    vec2 center = base + 0.5;
    vec2 f = t - base;

    // direction towards the nearest corner of the source pixel
    vec2 s = vec2(f.x > 0.5 ? 1.0 : -1.0, f.y > 0.5 ? 1.0 : -1.0);
    vec2 q = abs(f - 0.5);

    vec3 e = fetch(center);
    vec3 fC = fetch(center + vec2(s.x, 0.0));
    vec3 hC = fetch(center + vec2(0.0, s.y));
    vec3 iC = fetch(center + s);

    // the two pixels behind E (used to keep real lines from being rounded off)
    vec3 eBackX = fetch(center - vec2(s.x, 0.0));
    vec3 eBackY = fetch(center - vec2(0.0, s.y));

    float dEI = dist(e, iC);
    float dFH = dist(fC, hC);
    float dEF = dist(e, fC);
    float dEH = dist(e, hC);

    // strength of the diagonal that would cut this corner off E
    float cornerCut = dFH * DOMINANT;
    // strength of the competing edges around E
    float keep = dEI + dist(e, eBackX) * 0.5 + dist(e, eBackY) * 0.5;

    vec3 result = e;
    if (dEI > EQ_THRESHOLD && dFH < dEI && dFH * DOMINANT < dEI + keep) {
        // anti-aliased width in source-pixel units (about one output pixel)
        float w = max(u_pixelDelta.x / u_texelDelta.x, u_pixelDelta.y / u_texelDelta.y) * 0.75;
        w = clamp(w, 0.02, 0.25);
        float cover = smoothstep(0.5 - w, 0.5 + w, q.x + q.y);
        vec3 other = dEF <= dEH ? fC : hC;
        // when F and H are alike, mixing both is more faithful than taking one
        other = mix(other, 0.5 * (fC + hC), step(dFH, 0.02));
        result = mix(e, other, cover);
    }
    gl_FragColor = vec4(result, 1.0);
}
