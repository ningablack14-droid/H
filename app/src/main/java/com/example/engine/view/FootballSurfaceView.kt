package com.example.engine.view

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.data.model.CameraMode
import com.example.data.model.GraphicsQuality
import com.example.data.model.WeatherMode
import com.example.engine.render.FootballGlRenderer
import com.example.engine.sim.FootballSimulation

class FootballSurfaceView(
    context: Context,
    simulation: FootballSimulation,
    initialCamera: CameraMode,
    initialQuality: GraphicsQuality,
    initialWeather: WeatherMode
) : GLSurfaceView(context) {

    private val renderer: FootballGlRenderer

    init {
        setEGLContextClientVersion(3)
        renderer = FootballGlRenderer(
            simulation = simulation,
            cameraMode = initialCamera,
            graphicsQuality = initialQuality,
            weatherMode = initialWeather
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        applyAdaptiveResolution(initialQuality)
    }

    fun updateSettings(cameraMode: CameraMode, quality: GraphicsQuality, weather: WeatherMode) {
        renderer.cameraMode = cameraMode
        renderer.graphicsQuality = quality
        renderer.weatherMode = weather
        applyAdaptiveResolution(quality)
    }

    private fun applyAdaptiveResolution(quality: GraphicsQuality) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay?.getRealMetrics(metrics)
        val w = metrics.widthPixels.coerceAtLeast(1280)
        val h = metrics.heightPixels.coerceAtLeast(720)
        val scale = quality.renderScale
        if (scale < 0.99f) {
            holder.setFixedSize((w * scale).toInt(), (h * scale).toInt())
        } else {
            holder.setSizeFromLayout()
        }
    }
}
