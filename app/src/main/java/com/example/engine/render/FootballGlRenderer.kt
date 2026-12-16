package com.example.engine.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.model.CameraMode
import com.example.data.model.GraphicsQuality
import com.example.data.model.HairStyle
import com.example.data.model.LightingMode
import com.example.data.model.Stadium
import com.example.data.model.TeamDatabase
import com.example.data.model.WeatherMode
import com.example.engine.math.Math3D
import com.example.engine.sim.AnimState
import com.example.engine.sim.FootballSimulation
import com.example.engine.sim.MatchPhase
import com.example.engine.sim.PlayerSim
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FootballGlRenderer(
    private val simulation: FootballSimulation,
    @Volatile var cameraMode: CameraMode,
    @Volatile var graphicsQuality: GraphicsQuality,
    @Volatile var weatherMode: WeatherMode
) : GLSurfaceView.Renderer {

    private var program = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uColorLoc = 0
    private var uLightDirLoc = 0
    private var uLightColorLoc = 0
    private var uAmbientLoc = 0
    private var uUvOffsetLoc = 0
    private var uUseTexLoc = 0
    private var aPosLoc = 0
    private var aNormalLoc = 0
    private var aUvLoc = 0

    private lateinit var pitchMesh: GlMesh
    private lateinit var cubeMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var ringMesh: GlMesh
    private lateinit var discMesh: GlMesh

    private var whiteTex = 0
    private var pitchTex = 0
    private var ballTex = 0
    private var netTex = 0
    private var ledTex = 0

    private val stadium: Stadium = TeamDatabase.getStadium(simulation.config.stadiumId)

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Smooth camera state
    private var camX = 0f
    private var camY = 26f
    private var camZ = 42f
    private var lookX = 0f
    private var lookY = 0f
    private var lookZ = 0f
    private var animTimeSec = 0f
    private var lastFrameNs = System.nanoTime()

    // Rain particle positions (x, y, z)
    private val rainDrops = FloatArray(180 * 3)

    init {
        val rand = Random(7)
        for (i in 0 until 180) {
            rainDrops[i * 3] = (rand.nextFloat() - 0.5f) * 110f
            rainDrops[i * 3 + 1] = rand.nextFloat() * 26f
            rainDrops[i * 3 + 2] = (rand.nextFloat() - 0.5f) * 76f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val sky = when (stadium.lighting) {
            LightingMode.DAYLIGHT -> Triple(0.32f, 0.62f, 0.92f)
            LightingMode.SUNSET -> Triple(0.38f, 0.24f, 0.34f)
            LightingMode.NIGHT -> Triple(0.03f, 0.05f, 0.10f)
        }
        GLES30.glClearColor(sky.first, sky.second, sky.third, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        program = compileProgram()
        uMvpLoc = GLES30.glGetUniformLocation(program, "uMvp")
        uModelLoc = GLES30.glGetUniformLocation(program, "uModel")
        uColorLoc = GLES30.glGetUniformLocation(program, "uColor")
        uLightDirLoc = GLES30.glGetUniformLocation(program, "uLightDir")
        uLightColorLoc = GLES30.glGetUniformLocation(program, "uLightColor")
        uAmbientLoc = GLES30.glGetUniformLocation(program, "uAmbient")
        uUvOffsetLoc = GLES30.glGetUniformLocation(program, "uUvOffset")
        uUseTexLoc = GLES30.glGetUniformLocation(program, "uUseTex")
        aPosLoc = GLES30.glGetAttribLocation(program, "aPos")
        aNormalLoc = GLES30.glGetAttribLocation(program, "aNormal")
        aUvLoc = GLES30.glGetAttribLocation(program, "aUv")

        pitchMesh = MeshBuilder.createGroundPlane(58.5f, 39.0f)
        cubeMesh = MeshBuilder.createUnitCube()
        sphereMesh = MeshBuilder.createSphere(12, 18)
        ringMesh = MeshBuilder.createRing()
        discMesh = MeshBuilder.createDisc()

        whiteTex = ProceduralTextures.createWhitePixelTexture()
        pitchTex = ProceduralTextures.createPitchTexture(stadium.grassPattern, graphicsQuality)
        ballTex = ProceduralTextures.createFootballTexture()
        netTex = ProceduralTextures.createNetTexture()
        ledTex = ProceduralTextures.createLedAdTexture()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 1.0f, 320f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
        lastFrameNs = nowNs
        animTimeSec += dt

        simulation.step(dt)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(program)

        val replay = simulation.getCurrentReplayFrame()
        val bx = replay?.ballX ?: simulation.ball.x
        val by = replay?.ballY ?: simulation.ball.y
        val bz = replay?.ballZ ?: simulation.ball.z

        updateCamera(bx, by, bz, dt)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        setStadiumLighting()

        // 1. Pitch
        GLES30.glUniform1f(uUseTexLoc, 1f)
        GLES30.glUniform2f(uUvOffsetLoc, 0f, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pitchTex)
        drawMesh(pitchMesh, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f)

        // 2. Stadium Architecture, LED Boards, Floodlights, Scoreboard & Crowd
        drawStadiumEnvironment()

        // 3. Goals, Rippling Nets & Corner Flags
        drawGoalsAndFlags()

        // 4. Shadows & Selection Rings
        drawShadowsAndRings(bx, bz)

        // 5. All 22 Articulated 3D Players
        val hPrimary = argbToRgb(simulation.homeTeam.primaryColorArgb)
        val hSec = argbToRgb(simulation.homeTeam.secondaryColorArgb)
        val aPrimary = argbToRgb(simulation.awayTeam.awayPrimaryArgb)
        val aSec = argbToRgb(simulation.awayTeam.awaySecondaryArgb)

        for (p in simulation.players) {
            if (p.redCard) continue
            val px = replay?.playerXs?.get(p.index) ?: p.x
            val py = replay?.playerYs?.get(p.index) ?: p.y
            val pz = replay?.playerZs?.get(p.index) ?: p.z
            val pFacing = replay?.playerFacings?.get(p.index) ?: p.facing
            val pAnim = if (replay != null) AnimState.entries[replay.playerAnims[p.index]] else p.animState

            val isGk = p.index == 0 || p.index == 11
            val jersey = when {
                isGk && p.isHome -> Triple(0.15f, 0.85f, 0.45f)
                isGk && !p.isHome -> Triple(0.95f, 0.65f, 0.1f)
                p.isHome -> hPrimary
                else -> aPrimary
            }
            val shorts = if (p.isHome) hSec else aSec
            drawArticulatedPlayer(p, px, py, pz, pFacing, pAnim, jersey, shorts)
        }

        // 6. 3D Geodesic Football
        GLES30.glUniform1f(uUseTexLoc, 1f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ballTex)
        drawMesh(
            sphereMesh,
            bx, by, bz,
            simulation.ball.rotZ, simulation.ball.rotX, 0f,
            FootballSimulation.BALL_RADIUS, FootballSimulation.BALL_RADIUS, FootballSimulation.BALL_RADIUS,
            1f, 1f, 1f, 1f
        )

        // 7. Weather effects (Rain / Mist)
        if (weatherMode == WeatherMode.RAIN) {
            drawWeatherRain(dt)
        }
    }

    private fun updateCamera(bx: Float, by: Float, bz: Float, dt: Float) {
        val activeCam = when (simulation.phase) {
            MatchPhase.GOAL_CELEBRATION -> CameraMode.CELEBRATION
            MatchPhase.GOAL_REPLAY -> CameraMode.GOAL_REPLAY
            else -> cameraMode
        }

        val targetCamX: Float
        val targetCamY: Float
        val targetCamZ: Float
        val targetLookX: Float
        val targetLookY: Float
        val targetLookZ: Float

        when (activeCam) {
            CameraMode.BROADCAST -> {
                targetCamX = bx * 0.72f
                targetCamY = 23.5f
                targetCamZ = 38.0f + bz * 0.35f
                targetLookX = bx * 0.92f
                targetLookY = 0.6f
                targetLookZ = bz * 0.65f
            }
            CameraMode.WIDE -> {
                targetCamX = bx * 0.48f
                targetCamY = 33.0f
                targetCamZ = 48.0f
                targetLookX = bx * 0.7f
                targetLookY = 0f
                targetLookZ = bz * 0.4f
            }
            CameraMode.DYNAMIC -> {
                targetCamX = bx * 0.85f - 8f
                targetCamY = 17.5f
                targetCamZ = 27.0f + bz * 0.45f
                targetLookX = bx
                targetLookY = 0.8f
                targetLookZ = bz * 0.8f
            }
            CameraMode.PLAYER_FOLLOW -> {
                val p = simulation.players[simulation.p1ControlledIdx]
                targetCamX = p.x - 11f
                targetCamY = 9.5f
                targetCamZ = p.z + 14f
                targetLookX = (p.x + bx) * 0.5f
                targetLookY = 1.0f
                targetLookZ = (p.z + bz) * 0.5f
            }
            CameraMode.GOAL_REPLAY -> {
                val angle = animTimeSec * 0.8f
                targetCamX = bx + cos(angle) * 12f
                targetCamY = 6.2f
                targetCamZ = bz + sin(angle) * 12f
                targetLookX = bx
                targetLookY = by + 0.6f
                targetLookZ = bz
            }
            CameraMode.CELEBRATION -> {
                val scorer = simulation.players.getOrNull(simulation.ball.lastTouchIndex) ?: simulation.players[9]
                val orbit = animTimeSec * 1.4f
                targetCamX = scorer.x + cos(orbit) * 6.5f
                targetCamY = 3.2f
                targetCamZ = scorer.z + sin(orbit) * 6.5f
                targetLookX = scorer.x
                targetLookY = 1.2f
                targetLookZ = scorer.z
            }
        }

        val smooth = (dt * 5.5f).coerceAtMost(1f)
        camX = Math3D.lerp(camX, targetCamX, smooth)
        camY = Math3D.lerp(camY, targetCamY, smooth)
        camZ = Math3D.lerp(camZ, targetCamZ, smooth)
        lookX = Math3D.lerp(lookX, targetLookX, smooth)
        lookY = Math3D.lerp(lookY, targetLookY, smooth)
        lookZ = Math3D.lerp(lookZ, targetLookZ, smooth)
    }

    private fun setStadiumLighting() {
        when (stadium.lighting) {
            LightingMode.DAYLIGHT -> {
                GLES30.glUniform3f(uLightDirLoc, 0.35f, 0.88f, 0.32f)
                GLES30.glUniform3f(uLightColorLoc, 1.0f, 0.97f, 0.90f)
                GLES30.glUniform3f(uAmbientLoc, 0.45f, 0.48f, 0.50f)
            }
            LightingMode.SUNSET -> {
                GLES30.glUniform3f(uLightDirLoc, -0.55f, 0.55f, 0.45f)
                GLES30.glUniform3f(uLightColorLoc, 1.0f, 0.72f, 0.48f)
                GLES30.glUniform3f(uAmbientLoc, 0.36f, 0.30f, 0.34f)
            }
            LightingMode.NIGHT -> {
                GLES30.glUniform3f(uLightDirLoc, 0.25f, 0.92f, 0.28f)
                GLES30.glUniform3f(uLightColorLoc, 0.92f, 0.96f, 1.0f)
                GLES30.glUniform3f(uAmbientLoc, 0.34f, 0.38f, 0.44f)
            }
        }
    }

    private fun drawStadiumEnvironment() {
        GLES30.glUniform1f(uUseTexLoc, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTex)

        // 4 Stadium Stand Tiers
        drawMesh(cubeMesh, 0f, 6.5f, -52f, 0f, 0f, 0f, 132f, 13f, 16f, 0.14f, 0.18f, 0.24f, 1f)
        drawMesh(cubeMesh, 0f, 6.5f, 52f, 0f, 0f, 0f, 132f, 13f, 16f, 0.12f, 0.16f, 0.22f, 1f)
        drawMesh(cubeMesh, -72f, 6.5f, 0f, 0f, 0f, 0f, 16f, 13f, 94f, 0.14f, 0.18f, 0.24f, 1f)
        drawMesh(cubeMesh, 72f, 6.5f, 0f, 0f, 0f, 0f, 16f, 13f, 94f, 0.14f, 0.18f, 0.24f, 1f)

        // Roof canopy overhangs
        drawMesh(cubeMesh, 0f, 15.2f, -49f, 0f, 0f, 0f, 136f, 1.2f, 14f, 0.18f, 0.22f, 0.28f, 1f)
        drawMesh(cubeMesh, -69f, 15.2f, 0f, 0f, 0f, 0f, 14f, 1.2f, 98f, 0.18f, 0.22f, 0.28f, 1f)
        drawMesh(cubeMesh, 69f, 15.2f, 0f, 0f, 0f, 0f, 14f, 1.2f, 98f, 0.18f, 0.22f, 0.28f, 1f)

        // Giant Stadium Scoreboard above North Stand (-Z)
        drawMesh(cubeMesh, 0f, 16.5f, -45f, 0f, 0f, 0f, 22f, 6.5f, 1.2f, 0.05f, 0.08f, 0.14f, 1f)
        drawMesh(cubeMesh, -4.5f, 16.5f, -44.2f, 0f, 0f, 0f, 5f, 4.2f, 0.3f, 0.0f, 0.9f, 0.45f, 1f)
        drawMesh(cubeMesh, 4.5f, 16.5f, -44.2f, 0f, 0f, 0f, 5f, 4.2f, 0.3f, 1.0f, 0.76f, 0.03f, 1f)

        // 4 Towering Floodlight Pylons
        val pylonCoords = arrayOf(-62f to -42f, 62f to -42f, -62f to 42f, 62f to 42f)
        for ((px, pz) in pylonCoords) {
            drawMesh(cubeMesh, px, 14f, pz, 0f, 0f, 0f, 1.6f, 28f, 1.6f, 0.25f, 0.28f, 0.34f, 1f)
            drawMesh(cubeMesh, px, 27.5f, pz, 0f, 0f, 0f, 5.5f, 2.2f, 2.5f, 0.95f, 0.98f, 1.0f, 1f)
        }

        // Animated Spectators jumping on North & End Stands
        val crowdRows = graphicsQuality.crowdDensity.coerceIn(1, 5)
        val c1 = argbToRgb(stadium.crowdPrimaryArgb)
        val c2 = argbToRgb(stadium.crowdSecondaryArgb)
        val stepX = (11 - crowdRows).coerceAtLeast(4).toFloat()
        var x = -54f
        while (x <= 54f) {
            for (r in 0 until 3) {
                val jump = abs(sin((animTimeSec * (3f + simulation.crowdExcitement * 7f) + x * 0.4f + r).toDouble())).toFloat() *
                        (0.25f + simulation.crowdExcitement * 0.95f)
                val col = if (((x.toInt() + r) and 1) == 0) c1 else c2
                drawMesh(
                    cubeMesh,
                    x, 2.6f + r * 2.2f + jump, -43.5f - r * 2.5f,
                    0f, 0f, 0f,
                    1.1f, 1.4f, 0.9f,
                    col.first, col.second, col.third, 1f
                )
            }
            x += stepX
        }

        // Animated Scrolling LED Perimeter Advertising Boards
        GLES30.glUniform1f(uUseTexLoc, 1f)
        GLES30.glUniform2f(uUvOffsetLoc, (animTimeSec * 0.08f) % 1f, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ledTex)
        drawMesh(cubeMesh, 0f, 0.65f, -37.2f, 0f, 0f, 0f, 108f, 1.2f, 0.35f, 1f, 1f, 1f, 1f)
        drawMesh(cubeMesh, -56.2f, 0.65f, 0f, 0f, 0f, 0f, 0.35f, 1.2f, 70f, 1f, 1f, 1f, 1f)
        drawMesh(cubeMesh, 56.2f, 0.65f, 0f, 0f, 0f, 0f, 0.35f, 1.2f, 70f, 1f, 1f, 1f, 1f)
        GLES30.glUniform2f(uUvOffsetLoc, 0f, 0f)
    }

    private fun drawGoalsAndFlags() {
        GLES30.glUniform1f(uUseTexLoc, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTex)
        val gx = FootballSimulation.PITCH_HALF_LEN
        val gw = FootballSimulation.GOAL_HALF_WID
        val gh = FootballSimulation.GOAL_HEIGHT
        val depth = 2.4f

        for (side in floatArrayOf(-1f, 1f)) {
            val x = gx * side
            // Left & right goalposts + crossbar
            drawMesh(cubeMesh, x, gh * 0.5f, -gw, 0f, 0f, 0f, 0.18f, gh, 0.18f, 0.96f, 0.97f, 0.99f, 1f)
            drawMesh(cubeMesh, x, gh * 0.5f, gw, 0f, 0f, 0f, 0.18f, gh, 0.18f, 0.96f, 0.97f, 0.99f, 1f)
            drawMesh(cubeMesh, x, gh, 0f, 0f, 0f, 0f, 0.18f, 0.18f, gw * 2f + 0.18f, 0.96f, 0.97f, 0.99f, 1f)
            // Back support stanchions
            drawMesh(cubeMesh, x + side * depth, gh * 0.5f, -gw, 0f, 0f, 0f, 0.1f, gh, 0.1f, 0.8f, 0.82f, 0.85f, 1f)
            drawMesh(cubeMesh, x + side * depth, gh * 0.5f, gw, 0f, 0f, 0f, 0.1f, gh, 0.1f, 0.8f, 0.82f, 0.85f, 1f)
        }

        // Translucent 3D Goal Nets with Goal-Impact Ripple!
        GLES30.glUniform1f(uUseTexLoc, 1f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, netTex)
        for (side in floatArrayOf(-1f, 1f)) {
            val x = gx * side
            val ripple = if (side < 0) simulation.netRippleLeft else simulation.netRippleRight
            val wave = sin((animTimeSec * 22f).toDouble()).toFloat() * ripple * 0.35f
            // Back net
            drawMesh(cubeMesh, x + side * depth + side * wave, gh * 0.5f, 0f, 0f, 0f, 0f, 0.06f, gh, gw * 2f, 1f, 1f, 1f, 0.72f)
            // Top net
            drawMesh(cubeMesh, x + side * depth * 0.5f, gh + abs(wave) * 0.3f, 0f, 0f, 0f, 0f, depth, 0.05f, gw * 2f, 1f, 1f, 1f, 0.65f)
            // Side nets
            drawMesh(cubeMesh, x + side * depth * 0.5f, gh * 0.5f, -gw, 0f, 0f, 0f, depth, gh, 0.05f, 1f, 1f, 1f, 0.65f)
            drawMesh(cubeMesh, x + side * depth * 0.5f, gh * 0.5f, gw, 0f, 0f, 0f, depth, gh, 0.05f, 1f, 1f, 1f, 0.65f)
        }

        // 4 Animated Waving Corner Flags
        GLES30.glUniform1f(uUseTexLoc, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTex)
        val corners = arrayOf(-gx to -34f, -gx to 34f, gx to -34f, gx to 34f)
        for ((cx, cz) in corners) {
            drawMesh(cubeMesh, cx, 0.75f, cz, 0f, 0f, 0f, 0.06f, 1.5f, 0.06f, 0.95f, 0.95f, 0.95f, 1f)
            val flutter = sin((animTimeSec * 7f + cx).toDouble()).toFloat() * 0.25f
            drawMesh(cubeMesh, cx + 0.22f, 1.35f, cz, flutter, 0f, 0f, 0.45f, 0.28f, 0.04f, 1f, 0.76f, 0.03f, 1f)
        }
    }

    private fun drawShadowsAndRings(bx: Float, bz: Float) {
        GLES30.glUniform1f(uUseTexLoc, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTex)

        // Ball ground shadow
        drawMesh(discMesh, bx, 0.02f, bz, 0f, 0f, 0f, 0.34f, 1f, 0.34f, 0.03f, 0.06f, 0.04f, 0.55f)

        // Player shadows + P1 / P2 selection indicators
        for (p in simulation.players) {
            if (p.redCard) continue
            drawMesh(discMesh, p.x, 0.02f, p.z, 0f, 0f, 0f, 0.46f, 1f, 0.46f, 0.03f, 0.06f, 0.04f, 0.45f)
            if (p.index == simulation.p1ControlledIdx) {
                drawMesh(ringMesh, p.x, 0.03f, p.z, 0f, 0f, 0f, 0.85f, 1f, 0.85f, 0f, 0.92f, 0.46f, 0.92f)
            } else if (p.index == simulation.p2ControlledIdx &&
                (simulation.config.mode == com.example.data.model.GameMode.LOCAL_2P ||
                 simulation.config.mode == com.example.data.model.GameMode.ONLINE_HOST ||
                 simulation.config.mode == com.example.data.model.GameMode.ONLINE_GUEST)
            ) {
                drawMesh(ringMesh, p.x, 0.03f, p.z, 0f, 0f, 0f, 0.85f, 1f, 0.85f, 0f, 0.90f, 1.0f, 0.92f)
            }
        }
    }

    private fun drawArticulatedPlayer(
        p: PlayerSim,
        px: Float,
        py: Float,
        pz: Float,
        facing: Float,
        anim: AnimState,
        jersey: Triple<Float, Float, Float>,
        shorts: Triple<Float, Float, Float>
    ) {
        val skin = argbToRgb(p.attr.skinColorArgb)
        val hair = argbToRgb(p.attr.hairColorArgb)
        val boots = argbToRgb(p.attr.bootColorArgb)

        val fx = sin(facing.toDouble()).toFloat()
        val fz = cos(facing.toDouble()).toFloat()
        val rx = fz // right vector perpendicular to facing
        val rz = -fx

        val stride = when (anim) {
            AnimState.IDLE -> 0f
            AnimState.WALK -> sin(p.animPhase.toDouble()).toFloat() * 0.35f
            AnimState.RUN, AnimState.DRIBBLE -> sin(p.animPhase.toDouble()).toFloat() * 0.65f
            AnimState.SPRINT -> sin(p.animPhase.toDouble()).toFloat() * 0.92f
            AnimState.SHOOT, AnimState.PASS -> 0.95f
            AnimState.CELEBRATE -> sin(p.animPhase.toDouble()).toFloat() * 0.5f
            else -> 0.25f
        }

        val bodyPitch = when (anim) {
            AnimState.SPRINT -> 0.22f
            AnimState.SLIDE_TACKLE -> 1.15f
            AnimState.FALL -> 1.35f
            AnimState.GK_DIVE_LEFT -> 0f
            AnimState.GK_DIVE_RIGHT -> 0f
            else -> 0.05f
        }
        val bodyRoll = when (anim) {
            AnimState.GK_DIVE_LEFT -> -1.1f
            AnimState.GK_DIVE_RIGHT -> 1.1f
            else -> 0f
        }
        val baseLift = when (anim) {
            AnimState.HEADER -> 0.55f
            AnimState.CELEBRATE -> abs(sin(p.animPhase.toDouble())).toFloat() * 0.35f
            AnimState.SLIDE_TACKLE, AnimState.FALL -> -0.55f
            AnimState.GK_DIVE_LEFT, AnimState.GK_DIVE_RIGHT -> 0.35f
            else -> abs(stride) * 0.06f
        }

        val yOff = py + baseLift

        // Torso (Jersey)
        drawMesh(cubeMesh, px, yOff + 1.08f, pz, facing, bodyPitch, bodyRoll, 0.44f, 0.56f, 0.26f, jersey.first, jersey.second, jersey.third, 1f)
        // Shorts
        drawMesh(cubeMesh, px, yOff + 0.72f, pz, facing, bodyPitch * 0.5f, bodyRoll, 0.40f, 0.24f, 0.25f, shorts.first, shorts.second, shorts.third, 1f)

        // Head
        drawMesh(sphereMesh, px, yOff + 1.56f, pz, facing, 0f, 0f, 0.16f, 0.19f, 0.16f, skin.first, skin.second, skin.third, 1f)

        // Hair style geometry
        when (p.attr.hairStyle) {
            HairStyle.SHORT_FADE -> drawMesh(sphereMesh, px, yOff + 1.63f, pz, facing, 0f, 0f, 0.165f, 0.12f, 0.165f, hair.first, hair.second, hair.third, 1f)
            HairStyle.CURLY_AFRO -> drawMesh(sphereMesh, px, yOff + 1.66f, pz, facing, 0f, 0f, 0.21f, 0.18f, 0.21f, hair.first, hair.second, hair.third, 1f)
            HairStyle.SPIKY -> drawMesh(cubeMesh, px, yOff + 1.72f, pz, facing, 0f, 0f, 0.18f, 0.14f, 0.22f, hair.first, hair.second, hair.third, 1f)
            HairStyle.LONG_FLOW -> drawMesh(cubeMesh, px - fx * 0.08f, yOff + 1.58f, pz - fz * 0.08f, facing, 0f, 0f, 0.26f, 0.26f, 0.24f, hair.first, hair.second, hair.third, 1f)
        }

        // Left & Right Arms
        val armSwing = if (anim == AnimState.CELEBRATE) -2.4f else stride * 0.85f
        drawMesh(cubeMesh, px + rx * 0.28f, yOff + 1.06f, pz + rz * 0.28f, facing, -armSwing, 0f, 0.12f, 0.46f, 0.12f, skin.first, skin.second, skin.third, 1f)
        drawMesh(cubeMesh, px - rx * 0.28f, yOff + 1.06f, pz - rz * 0.28f, facing, armSwing, 0f, 0.12f, 0.46f, 0.12f, skin.first, skin.second, skin.third, 1f)

        // Left & Right Legs + Socks + Football Boots
        val legAngleL = stride
        val legAngleR = if (anim == AnimState.SHOOT || anim == AnimState.PASS) -1.1f else -stride
        drawMesh(cubeMesh, px + rx * 0.12f + fx * legAngleL * 0.16f, yOff + 0.36f, pz + rz * 0.12f + fz * legAngleL * 0.16f, facing, legAngleL, 0f, 0.14f, 0.52f, 0.14f, shorts.first, shorts.second, shorts.third, 1f)
        drawMesh(cubeMesh, px - rx * 0.12f + fx * legAngleR * 0.16f, yOff + 0.36f, pz - rz * 0.12f + fz * legAngleR * 0.16f, facing, legAngleR, 0f, 0.14f, 0.52f, 0.14f, shorts.first, shorts.second, shorts.third, 1f)

        // Football Boots
        drawMesh(cubeMesh, px + rx * 0.12f + fx * legAngleL * 0.24f, yOff + 0.08f, pz + rz * 0.12f + fz * legAngleL * 0.24f, facing, legAngleL * 0.5f, 0f, 0.15f, 0.12f, 0.26f, boots.first, boots.second, boots.third, 1f)
        drawMesh(cubeMesh, px - rx * 0.12f + fx * legAngleR * 0.24f, yOff + 0.08f, pz - rz * 0.12f + fz * legAngleR * 0.24f, facing, legAngleR * 0.5f, 0f, 0.15f, 0.12f, 0.26f, boots.first, boots.second, boots.third, 1f)
    }

    private fun drawWeatherRain(dt: Float) {
        GLES30.glUniform1f(uUseTexLoc, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTex)
        for (i in 0 until 180) {
            rainDrops[i * 3 + 1] -= dt * 28f
            if (rainDrops[i * 3 + 1] < 0f) rainDrops[i * 3 + 1] = 24f
            drawMesh(
                cubeMesh,
                rainDrops[i * 3], rainDrops[i * 3 + 1], rainDrops[i * 3 + 2],
                0f, 0f, 0.12f,
                0.03f, 0.85f, 0.03f,
                0.72f, 0.85f, 1.0f, 0.42f
            )
        }
    }

    private fun drawMesh(
        mesh: GlMesh,
        tx: Float, ty: Float, tz: Float,
        ry: Float, rx: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        Math3D.setModelTransform(modelMatrix, tx, ty, tz, ry, rx, rz, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColorLoc, r, g, b, a)
        mesh.draw(aPosLoc, aNormalLoc, aUvLoc)
    }

    private fun argbToRgb(argb: Long): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return Triple(r, g, b)
    }

    private fun compileProgram(): Int {
        val vs = """
            #version 300 es
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uUvOffset;
            in vec3 aPos;
            in vec3 aNormal;
            in vec2 aUv;
            out vec3 vNormal;
            out vec2 vUv;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vNormal = mat3(uModel) * aNormal;
                vUv = aUv + uUvOffset;
            }
        """.trimIndent()
        val fs = """
            #version 300 es
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uUseTex;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uAmbient;
            in vec3 vNormal;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec3 n = normalize(vNormal);
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                vec3 lit = uAmbient + uLightColor * diff * 0.85;
                vec4 texCol = mix(vec4(1.0), texture(uTex, vUv), uUseTex);
                vec4 base = texCol * uColor;
                fragColor = vec4(base.rgb * lit, base.a);
            }
        """.trimIndent()

        fun loadShader(type: Int, src: String): Int {
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
            return s
        }
        val vShader = loadShader(GLES30.GL_VERTEX_SHADER, vs)
        val fShader = loadShader(GLES30.GL_FRAGMENT_SHADER, fs)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vShader)
        GLES30.glAttachShader(prog, fShader)
        GLES30.glLinkProgram(prog)
        return prog
    }
}
