@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.codetutor.samplehabittrackerapp

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.feature.retirement.RetireHabitViewModel
import com.codetutor.samplehabittrackerapp.feature.retirement.RetirementState
import com.codetutor.samplehabittrackerapp.navigation.Routes
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RetireHabitViewModelTest {
    private lateinit var fx: RepositoryFixture
    private lateinit var scope: CoroutineScope
    @Before fun setup() { Dispatchers.setMain(UnconfinedTestDispatcher()); fx = RepositoryFixture(ApplicationProvider.getApplicationContext()); scope = CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    @After fun close() { scope.cancel(); fx.close(); Dispatchers.resetMain() }
    private suspend fun create(): Long = (fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
    private fun vm(id: Long, repo: HabitRepository = fx.repository) = RetireHabitViewModel(SavedStateHandle(mapOf(Routes.ARG_HABIT_ID to id)), repo, CommandRunner(scope))
    private suspend fun waitUntil(predicate: () -> Boolean) = withTimeout(10_000) { while (!predicate()) delay(10) }

    @Test fun readFailureCanRetryAndNeverSubmits() = runBlocking {
        val id = create(); var fail = true; var calls = 0
        val repo = object : HabitRepository by fx.repository {
            override fun observeOverview() = if (fail) flow { throw IOException("read") } else fx.repository.observeOverview()
            override suspend fun confirmRetirement(habitId: Long): Boolean { calls++; return fx.repository.confirmRetirement(habitId) }
        }
        val vm = vm(id, repo)
        waitUntil { vm.state.value is RetirementState.ReadError }
        vm.confirm(); assertEquals(0, calls)
        fail = false; vm.retryRead()
        waitUntil { vm.state.value is RetirementState.Confirm }
        assertEquals("Meditation", (vm.state.value as RetirementState.Confirm).name)
    }

    @Test fun failedConfirmStaysAndRetryCommits() = runBlocking {
        val id = create(); var fail = true
        val repo = object : HabitRepository by fx.repository {
            override suspend fun confirmRetirement(habitId: Long): Boolean { if (fail) { fail = false; throw IOException("write") }; return fx.repository.confirmRetirement(habitId) }
        }
        val vm = vm(id, repo); waitUntil { vm.state.value is RetirementState.Confirm }
        vm.confirm()
        val failed = withTimeoutOrNull(3_000) { vm.state.first { (it as? RetirementState.Confirm)?.failed == true } }
        assertNotNull("a failed command must keep the dialog open with an error", failed)
        assertEquals(listOf("ACTIVE"), fx.strings("SELECT status FROM habits"))
        vm.confirm(); withTimeout(10_000) { vm.close.first() }
        assertEquals(listOf("PENDING_RETIREMENT"), fx.strings("SELECT status FROM habits"))
    }

    @Test fun unavailableClosesWithoutCommand() = runBlocking {
        val vm = vm(999)
        withTimeout(10_000) { vm.close.first() }
        assertTrue(fx.strings("SELECT status FROM habits").isEmpty())
    }
}
