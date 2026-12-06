package com.berryfilm.gl

import android.opengl.GLES20
import android.util.Log

object GLShaderUtil {
    private const val TAG = "BerryFilmGL"

    /**
     * Checks if highp float precision is supported in fragment shaders.
     */
    fun hasHighpSupport(): Boolean {
        val range = IntArray(2)
        val precision = IntArray(1)
        GLES20.glGetShaderPrecisionFormat(GLES20.GL_FRAGMENT_SHADER, GLES20.GL_HIGH_FLOAT, range, 0, precision, 0)
        val supported = precision[0] > 0
        if (!supported) {
            Log.w(TAG, "Device lacks highp float precision in fragment shader, falling back to mediump")
        }
        return supported
    }

    /**
     * Shared vertex shader source.
     * Applies aspect-fill center crop, horizontal mirroring (for front camera),
     * and the SurfaceTexture transform matrix.
     */
    val VERTEX_SHADER_SOURCE = """
        attribute vec4 a_Position;
        attribute vec2 a_TexCoord;
        varying vec2 v_TexCoord;
        varying vec2 v_ScreenCoord;
        uniform mat4 u_TexMatrix;
        uniform vec2 u_CropScale;
        uniform int u_FlipX;

        void main() {
            vec2 coord = a_TexCoord;
            if (u_FlipX != 0) {
                coord.x = 1.0 - coord.x;
            }
            // Aspect-fill center crop around (0.5, 0.5)
            coord = (coord - vec2(0.5)) * u_CropScale + vec2(0.5);
            
            // Map to camera/texture space via transform matrix
            v_TexCoord = (u_TexMatrix * vec4(coord, 0.0, 1.0)).xy;
            v_ScreenCoord = a_TexCoord;
            gl_Position = a_Position;
        }
    """.trimIndent()

    /**
     * Shared fragment shader body ported verbatim from webgl-engine.js and Section A3,
     * including debug stages 0 to 4.
     */
    private val FRAGMENT_SHADER_BODY = """
        varying vec2 v_TexCoord;
        varying vec2 v_ScreenCoord;
        uniform sampler2D u_LutTexture;

        uniform float u_Time;
        uniform float u_LutIntensity;
        uniform float u_BloomIntensity;
        uniform float u_GrainIntensity;
        uniform float u_VignetteIntensity;
        uniform float u_LightLeakIntensity;
        uniform int u_LightLeakType;
        uniform float u_Exposure;
        uniform float u_Contrast;
        uniform float u_Warmth;
        uniform float u_Tint;
        uniform vec2 u_Resolution;
        uniform int u_DebugStage; // 0=full, 1=raw source, 2=LUT texture, 3=magenta, 4=LUT only

        // 3D Color LUT lookup (512x512 = 8x8 blocks of 64x64)
        vec4 sampleLUT(sampler2D lut, vec4 color) {
            color = clamp(color, 0.0, 1.0);
            float blueColor = color.b * 63.0;

            vec2 quad1;
            quad1.y = floor(floor(blueColor) / 8.0);
            quad1.x = floor(blueColor) - (quad1.y * 8.0);

            vec2 quad2;
            quad2.y = floor(ceil(blueColor) / 8.0);
            quad2.x = ceil(blueColor) - (quad2.y * 8.0);

            vec2 texPos1;
            texPos1.x = (quad1.x * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * color.r);
            texPos1.y = (quad1.y * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * color.g);

            vec2 texPos2;
            texPos2.x = (quad2.x * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * color.r);
            texPos2.y = (quad2.y * 0.125) + (0.5 / 512.0) + ((0.125 - 1.0 / 512.0) * color.g);

            vec4 newColor1 = texture2D(lut, texPos1);
            vec4 newColor2 = texture2D(lut, texPos2);

            return mix(newColor1, newColor2, fract(blueColor));
        }

        // High precision pseudo-random noise for Dynamic Film Grain
        float rand(vec2 co, float t) {
            return fract(sin(dot(co + vec2(t * 0.031, t * 0.071), vec2(12.9898, 78.233))) * 43758.5453);
        }

        // Soft Dreamy Bloom 9-tap sampling directly on u_MainTexture
        // (GLSL ES 1.00 forbids passing samplerExternalOES as a function argument)
        vec3 calculateDreamyBloom(vec2 uv, vec2 res) {
            vec2 texel = 2.5 / res;
            vec3 bloom = vec3(0.0);
            
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(-texel.x, -texel.y)).rgb - 0.45) * 0.09;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(0.0, -texel.y)).rgb - 0.45) * 0.12;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(texel.x, -texel.y)).rgb - 0.45) * 0.09;

            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(-texel.x, 0.0)).rgb - 0.45) * 0.12;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv).rgb - 0.45) * 0.16;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(texel.x, 0.0)).rgb - 0.45) * 0.12;

            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(-texel.x, texel.y)).rgb - 0.45) * 0.09;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(0.0, texel.y)).rgb - 0.45) * 0.12;
            bloom += max(vec3(0.0), texture2D(u_MainTexture, uv + vec2(texel.x, texel.y)).rgb - 0.45) * 0.09;

            return bloom;
        }

        // Procedural Vintage Light Leak
        vec3 getLightLeak(vec2 uv, int type) {
            if (type == 0) return vec3(0.0);
            vec3 leak = vec3(0.0);

            if (type == 1) { // Top-right corner (Warm Red & Peach)
                float dist = distance(uv, vec2(1.0, 0.0));
                float mask = smoothstep(0.85, 0.1, dist);
                leak = vec3(1.0, 0.45, 0.25) * mask * 0.8;
            } else if (type == 2) { // Left vertical streak (Magenta to Amber)
                float streak = smoothstep(0.4, 0.0, abs(uv.x - 0.15 + sin(uv.y * 3.0) * 0.05));
                leak = mix(vec3(1.0, 0.2, 0.5), vec3(1.0, 0.7, 0.1), uv.y) * streak * 0.75;
            } else if (type == 3) { // Golden bottom horizon
                float mask = smoothstep(0.6, 0.0, 1.0 - uv.y);
                leak = vec3(1.0, 0.6, 0.2) * mask * 0.7;
            }
            return leak;
        }

        void main() {
            // Stage 3: Solid Magenta (checks geometry, viewport, and surface compositing)
            if (u_DebugStage == 3) {
                gl_FragColor = vec4(1.0, 0.0, 1.0, 1.0);
                return;
            }

            // Stage 2: Output LUT texture only (checks LUT texture upload and unit 1)
            if (u_DebugStage == 2) {
                gl_FragColor = vec4(texture2D(u_LutTexture, v_ScreenCoord).rgb, 1.0);
                return;
            }

            vec4 baseColor = texture2D(u_MainTexture, v_TexCoord);
            vec3 col = baseColor.rgb;

            // Stage 1: Output raw source texture only (no LUT, no effects)
            if (u_DebugStage == 1) {
                gl_FragColor = vec4(col, 1.0);
                return;
            }

            // Stage 4: Source texture with only LUT lookup
            if (u_DebugStage == 4) {
                vec4 lutColor = sampleLUT(u_LutTexture, vec4(col, 1.0));
                gl_FragColor = vec4(lutColor.rgb, 1.0);
                return;
            }

            // Stage 0: Full pipeline
            // 1. Exposure and white balance
            col *= (1.0 + u_Exposure);
            col.r += u_Warmth;
            col.b -= u_Warmth;
            col.g += u_Tint;
            col = clamp(col, 0.0, 1.0);

            // 2. 3D Color LUT lookup
            vec4 lutColor = sampleLUT(u_LutTexture, vec4(col, 1.0));
            col = mix(col, lutColor.rgb, u_LutIntensity);

            // 3. Dreamy Light Bloom
            if (u_BloomIntensity > 0.0) {
                vec3 bloom = calculateDreamyBloom(v_TexCoord, u_Resolution);
                col += bloom * u_BloomIntensity * vec3(1.08, 1.02, 1.05);
            }

            // 4. Contrast
            col = (col - 0.5) * u_Contrast + 0.5;
            col = clamp(col, 0.0, 1.0);

            // 5. Light Leaks (screen-aligned)
            if (u_LightLeakIntensity > 0.0 && u_LightLeakType > 0) {
                vec3 leak = getLightLeak(v_ScreenCoord, u_LightLeakType);
                col += leak * u_LightLeakIntensity;
            }

            // 6. Dynamic Film Grain (screen-aligned, luma-weighted)
            if (u_GrainIntensity > 0.0) {
                float luma = dot(col, vec3(0.299, 0.587, 0.114));
                float grainMask = 1.0 - abs(luma - 0.5) * 1.8;
                grainMask = max(0.25, grainMask);
                float n = (rand(v_ScreenCoord * u_Resolution * 0.5, u_Time) - 0.5) * 2.0;
                col += n * u_GrainIntensity * grainMask;
            }

            // 7. Retro Vignette (screen-aligned)
            if (u_VignetteIntensity > 0.0) {
                vec2 vigCoord = v_ScreenCoord - vec2(0.5);
                float dist = length(vigCoord);
                float vig = smoothstep(0.75, 0.45, dist * (1.0 + u_VignetteIntensity * 0.8));
                col *= vig;
            }

            // Always ensure output alpha is 1.0
            gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        }
    """.trimIndent()

    /**
     * Builds the fragment shader source for either OES or 2D textures.
     * Guaranteed strict GLSL ES compliance: #extension at absolute line 1,
     * typed sampler uniform declaration, and no samplerExternalOES as function arguments.
     */
    fun createFragmentShaderSource(isOes: Boolean, useHighp: Boolean = true): String {
        val precisionHeader = if (useHighp) {
            """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            precision mediump int;
            """.trimIndent()
        } else {
            "precision mediump float;\nprecision mediump int;"
        }

        val samplerDecl = if (isOes) {
            "uniform samplerExternalOES u_MainTexture;"
        } else {
            "uniform sampler2D u_MainTexture;"
        }

        return if (isOes) {
            "#extension GL_OES_EGL_image_external : require\n" +
            precisionHeader + "\n" +
            samplerDecl + "\n" +
            FRAGMENT_SHADER_BODY
        } else {
            precisionHeader + "\n" +
            samplerDecl + "\n" +
            FRAGMENT_SHADER_BODY
        }
    }

    fun compileShader(type: Int, source: String): Int {
        val typeName = if (type == GLES20.GL_VERTEX_SHADER) "VERTEX" else "FRAGMENT"
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) {
            Log.e(TAG, "Error creating $typeName shader: glGetError=${GLES20.glGetError()}")
            return 0
        }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        val infoLog = GLES20.glGetShaderInfoLog(shader)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compilation FAILED ($typeName):\n$infoLog\nShader Source (first 300 chars):\n${source.take(300)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        Log.i(TAG, "Shader compilation SUCCEEDED ($typeName, id=$shader). Info log: ${if (infoLog.isNullOrBlank()) "clean" else infoLog}")
        return shader
    }

    fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        if (vs == 0) return 0
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }

        val program = GLES20.glCreateProgram()
        if (program == 0) {
            Log.e(TAG, "Could not create GL program: glGetError=${GLES20.glGetError()}")
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            return 0
        }

        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        val infoLog = GLES20.glGetProgramInfoLog(program)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program linking FAILED (program $program):\n$infoLog")
            GLES20.glDeleteProgram(program)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            return 0
        }
        Log.i(TAG, "Program linking SUCCEEDED (program $program). Info log: ${if (infoLog.isNullOrBlank()) "clean" else infoLog}")

        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }
}
