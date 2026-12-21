package com.pocket.tune.ui.effect

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import kotlin.math.cos
import kotlin.math.sin

class BgEffectPainter(
    val isOs3: Boolean = true
) {
    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private var _runtimeShader: Any? = null
    private var _brush: Brush? = null

    @get:RequiresApi(Build.VERSION_CODES.TIRAMISU)
    val runtimeShader: RuntimeShader
        get() {
            if (_runtimeShader == null) {
                val shaderCode = if (isOs3) OS3_BG_FRAG else OS2_BG_FRAG
                val shader = RuntimeShader(shaderCode)
                initStaticUniforms(shader)
                _runtimeShader = shader
            }
            return _runtimeShader as RuntimeShader
        }

    val brush: Brush
        get() {
            if (_brush == null && isSupported) {
                _brush = ShaderBrush(runtimeShader)
            }
            return _brush ?: Brush.verticalGradient(listOf())
        }

    private val resolution = FloatArray(2)
    private val bound = FloatArray(4)
    private val pointsAnimBuffer = FloatArray(8)
    private var animTime = Float.NaN
    private var isDarkCached: Boolean? = null
    private var deviceTypeCached: DeviceType? = null
    private var presetApplied = false
    private var deviceType = DeviceType.PHONE

    companion object {
        private const val U_TRANSLATE_Y = 0f
        private const val U_ALPHA_MULTI = 1f
        private const val U_NOISE_SCALE = 1.5f
        private const val U_POINT_RADIUS_MULTI = 1f
        private const val U_ALPHA_OFFSET = 0.1f
        private const val U_SHADOW_OFFSET = 0.01f
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun initStaticUniforms(shader: RuntimeShader) {
        shader.setFloatUniform("uTranslateY", U_TRANSLATE_Y)
        shader.setFloatUniform("uNoiseScale", U_NOISE_SCALE)
        shader.setFloatUniform("uPointRadiusMulti", U_POINT_RADIUS_MULTI)
        shader.setFloatUniform("uAlphaMulti", U_ALPHA_MULTI)
        if (isOs3) {
            shader.setFloatUniform("uAlphaOffset", U_ALPHA_OFFSET)
            shader.setFloatUniform("uShadowOffset", U_SHADOW_OFFSET)
        }
    }

    fun updateResolution(width: Float, height: Float) {
        if (!isSupported) return
        if (resolution[0] == width && resolution[1] == height) return
        resolution[0] = width
        resolution[1] = height
        runtimeShader.setFloatUniform("uResolution", resolution)
    }

    fun updateAnimTime(time: Float) {
        if (!isSupported) return
        if (animTime == time) return
        animTime = time
        runtimeShader.setFloatUniform("uAnimTime", animTime)

        if (!isOs3) {
            val preset = BgEffectConfig.get(deviceType, isDarkCached ?: false, isOs3)
            val offset = preset.pointOffset
            var i = 0
            while (i < 4) {
                val srcX = preset.points[i * 3]
                val srcY = preset.points[i * 3 + 1]
                val animX = srcX + sin(time + srcY) * offset
                val animY = srcY + cos(time + animX) * offset
                pointsAnimBuffer[i * 2] = animX
                pointsAnimBuffer[i * 2 + 1] = animY
                i++
            }
            runtimeShader.setFloatUniform("uPointsAnim", pointsAnimBuffer)
        }
    }

    fun updateColors(colors: FloatArray) {
        if (!isSupported) return
        runtimeShader.setFloatUniform("uColors", colors)
    }

    fun updatePresetIfNeeded(logoHeight: Float, height: Float, width: Float, isDark: Boolean) {
        if (!isSupported) return
        if (presetApplied && isDarkCached == isDark && deviceTypeCached == deviceType) return
        updateBound(logoHeight, height, width)
        applyPreset(isDark)
        isDarkCached = isDark
        deviceTypeCached = deviceType
        presetApplied = true
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun applyPreset(isDark: Boolean) {
        val preset = BgEffectConfig.get(deviceType, isDark, isOs3)
        runtimeShader.setFloatUniform("uPoints", preset.points)
        runtimeShader.setFloatUniform("uLightOffset", preset.lightOffset)
        runtimeShader.setFloatUniform("uSaturateOffset", preset.saturateOffset)
        runtimeShader.setFloatUniform("uBound", bound)
        if (isOs3) {
            runtimeShader.setFloatUniform("uPointOffset", preset.pointOffset)
            runtimeShader.setFloatUniform("uShadowColorMulti", preset.shadowColorMulti)
            runtimeShader.setFloatUniform("uShadowColorOffset", preset.shadowColorOffset)
            runtimeShader.setFloatUniform("uShadowNoiseScale", preset.shadowNoiseScale)
        }
    }

    private fun updateBound(logoHeight: Float, totalHeight: Float, totalWidth: Float) {
        val heightRatio = logoHeight / totalHeight
        if (totalWidth <= totalHeight) {
            bound[0] = 0f
            bound[1] = 1f - heightRatio
            bound[2] = 1f
            bound[3] = heightRatio
        } else {
            val aspectRatio = totalWidth / totalHeight
            val contentCenterY = 1f - heightRatio / 2f
            bound[0] = 0f
            bound[1] = contentCenterY - aspectRatio / 2f
            bound[2] = 1f
            bound[3] = aspectRatio
        }
    }
}
