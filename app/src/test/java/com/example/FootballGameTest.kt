package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.FootballAudioEngine
import com.example.data.model.Formation
import com.example.data.model.GameMode
import com.example.data.model.MatchConfig
import com.example.data.model.TeamDatabase
import com.example.data.model.TrainingDrill
import com.example.engine.sim.FootballSimulation
import com.example.engine.sim.MatchPhase
import com.example.engine.sim.PlayerControlInput
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MenuDestination
import com.example.ui.theme.UltimateFootballTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FootballGameTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches Ultimate Football`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Ultimate Football", context.getString(R.string.app_name))
    }

    @Test
    fun `local 2 player simultaneous inputs move both players independently`() {
        val audio = FootballAudioEngine().apply { enabled = false }
        val sim = FootballSimulation(
            config = MatchConfig(mode = GameMode.LOCAL_2P),
            matchDurationRealMinutes = 4,
            audioEngine = audio
        )
        val p1StartX = sim.players[sim.p1ControlledIdx].x
        val p2StartX = sim.players[sim.p2ControlledIdx].x

        sim.updateP1Input(PlayerControlInput(moveX = 1f, moveY = 0f, sprint = true))
        sim.updateP2Input(PlayerControlInput(moveX = -1f, moveY = 0.5f, sprint = true))

        repeat(20) { sim.step(0.016f) }

        assertTrue("P1 should advance right", sim.players[sim.p1ControlledIdx].x > p1StartX + 0.5f)
        assertTrue("P2 should advance left simultaneously", sim.players[sim.p2ControlledIdx].x < p2StartX - 0.5f)
    }

    @Test
    fun `ball physics scores goal and increments home score`() {
        val audio = FootballAudioEngine().apply { enabled = false }
        val sim = FootballSimulation(
            config = MatchConfig(mode = GameMode.SINGLE_PLAYER),
            matchDurationRealMinutes = 4,
            audioEngine = audio
        )
        sim.ball.ownerIndex = -1
        sim.ball.pickupLockTimer = 1.0f
        sim.ball.x = FootballSimulation.PITCH_HALF_LEN - 0.5f
        sim.ball.y = 1.0f
        sim.ball.z = 0f
        sim.ball.vx = 25f
        sim.ball.vy = 0f
        sim.ball.vz = 0f

        repeat(15) { sim.step(0.016f) }

        assertEquals(1, sim.homeScore)
        assertEquals(MatchPhase.GOAL_CELEBRATION, sim.phase)
    }

    @Test
    fun `substitutions and training drills work cleanly`() {
        val audio = FootballAudioEngine().apply { enabled = false }
        val sim = FootballSimulation(
            config = MatchConfig(mode = GameMode.TRAINING, trainingDrill = TrainingDrill.PENALTY_TRAINING),
            matchDurationRealMinutes = 4,
            audioEngine = audio
        )
        assertEquals(41.5f, sim.ball.x, 0.2f)
        val subName = sim.substitutePlayer(isHome = true, playerIndexOnPitch = 9)
        assertNotEquals(null, subName)
    }

    @Test
    fun `custom team creation expands TeamDatabase`() {
        val initialCount = TeamDatabase.teams.size
        val custom = TeamDatabase.addCustomTeam("Cairo Eagles", "CAI", 0xFFD32F2F, 0xFFFFFFFF, Formation.F_4_3_3)
        assertEquals(initialCount + 1, TeamDatabase.teams.size)
        assertEquals("CAI", custom.shortName)
    }

    @Test
    fun `main menu displays all primary football modes and navigates`() {
        var navigatedTo: MenuDestination? = null
        composeRule.setContent {
            UltimateFootballTheme {
                MainMenuScreen(
                    isGuest = true,
                    profile = null,
                    careerLevel = 1,
                    pendingInvitesCount = 0,
                    onNavigate = { navigatedTo = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_play").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_local_2p").assertIsDisplayed().performClick()
        assertEquals(MenuDestination.LOCAL_TWO_PLAYER, navigatedTo)
    }
}
