package com.gympr.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.gympr.app.data.LocalStore
import com.gympr.app.data.TokenStore
import com.gympr.app.navigation.GymprNavGraph
import com.gympr.app.network.*
import com.gympr.app.ui.theme.GymprTheme
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReviewFlowTest {
    @get:Rule val ui = createComposeRule()

    private fun awaitText(label: String) {
        ui.waitUntil(20000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun loginRemindersDelayedHistoryAndLogout() {
        val id = UUID.randomUUID().toString()
        val user = UserDto(id, "Tester", "tester@example.test", "MEMBER")
        val exercise = ExerciseDto("lift", "Deadlift", unit = "WEIGHT_KG")
        val history = java.util.concurrent.LinkedBlockingQueue<Continuation<List<PrRecordDto>>>()
        val api = Proxy.newProxyInstance(ApiService::class.java.classLoader, arrayOf(ApiService::class.java)) {
            proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args[0]
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "Test API"
                "login" -> AuthResponse("test", user, "refresh", "2100-01-01T00:00:00Z")
                "getExercises" -> listOf(exercise)
                "getMyMemberships", "getLeaderboard" -> emptyList<Any>()
                "getProgress" -> ProgressDto(league = LeagueDto("GOLD", "Gold"))
                "getPrHistory" -> {
                    @Suppress("UNCHECKED_CAST")
                    history.add(args.last() as Continuation<List<PrRecordDto>>)
                    COROUTINE_SUSPENDED
                }
                "logout" -> Unit
                else -> error("Unexpected request: " + method.name)
            }
        } as ApiService
        ui.setContent { GymprTheme { GymprNavGraph(api) } }
        awaitText("Welcome back")
        ui.onNodeWithText("New here? Create an account").performClick()
        val password = SemanticsMatcher.keyIsDefined(SemanticsProperties.Password)
        ui.onNode(password).assertExists()
        ui.onNodeWithText("Log in", substring = true).performClick()
        ui.onNodeWithText("Email").performTextInput(user.email)
        ui.onNode(password).performTextInput("test-password")
        ui.onNodeWithText("Log in").performClick()
        awaitText("Tester")
        ui.onNodeWithContentDescription("Notifications and reminders").performClick()
        awaitText("Save reminder")
        ui.onNodeWithText("Progress").performClick()
        ui.waitUntil(20000) { history.isNotEmpty() }
        ui.onNodeWithText("No records yet", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Your records").assertDoesNotExist()
        assertEquals(1, history.size)
        history.remove().resume(listOf(PrRecordDto("record", exercise.id, value = 105.0, exercise = exercise)))
        awaitText("105 kg")
        ui.onNodeWithText("Home").performClick()
        awaitText("Tester")
        ui.onNodeWithText("Progress").performClick()
        ui.waitUntil(20000) { history.isNotEmpty() }
        history.remove().resumeWithException(java.io.IOException("offline"))
        awaitText("Try again")
        ui.onNodeWithText("No records yet", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Try again").performClick()
        ui.waitUntil(20000) { history.isNotEmpty() }
        history.remove().resume(emptyList())
        awaitText("No records yet. Set your first PR to start climbing the leagues.")
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Log out").performClick()
        awaitText("Welcome back")
        ui.onNode(password).assertExists()
        assertNull(TokenStore.handle.value)
    }

    @Test
    fun offlineDataSurvivesReopenOnlyForSameAccount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val account = UUID.randomUUID().toString()
        val first = LocalStore(context, account)
        first.setWater("2026-10-01", 3)
        val second = LocalStore(context, UUID.randomUUID().toString())
        assertTrue(second.water.first().isEmpty())
        assertEquals(3, LocalStore(context, account).water.first().single().glasses)
    }
}
