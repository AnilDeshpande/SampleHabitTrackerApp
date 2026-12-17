package com.codetutor.samplehabittrackerapp

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith

/**
 * The shared repository and guard scenarios on a file-backed WAL database with the platform SQLite.
 * Passing on API 24 (SQLite 3.9) is the minimum-API evidence the LLD requires; every test logs
 * the API level and sqlite_version() under the SqlEvidence tag.
 */
@RunWith(AndroidJUnit4::class)
class RepositoryDeviceTest {
    @Test fun reviewObservesSelectedHabitAndFinalization() = run(RepositoryScenarios::reviewObservesSelectedHabitAndFinalization)
    @Test fun reviewReflectsForegroundCatchUp() = run(RepositoryScenarios::reviewReflectsForegroundCatchUp)
    @Test fun reviewBecomesUnavailableWhenHabitIsNoLongerActive() = run(RepositoryScenarios::reviewBecomesUnavailableWhenHabitIsNoLongerActive)
    @get:Rule val testName = TestName()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var fileName: String
    private lateinit var fx: RepositoryFixture

    @Before fun setUp() {
        fileName = "device-${testName.methodName}.db"
        context.deleteDatabase(fileName)
        fx = RepositoryFixture(context, fileName)
    }

    @After fun tearDown() {
        fx.close()
        context.deleteDatabase(fileName)
    }

    private fun record() = runBlocking {
        val sql = fx.provider.get().openHelper.writableDatabase
        val version = sql.query("SELECT sqlite_version()").use { it.moveToFirst(); it.getString(0) }
        val journal = sql.query("PRAGMA journal_mode").use { it.moveToFirst(); it.getString(0) }
        Log.i("SqlEvidence", "${testName.methodName}: api=${Build.VERSION.SDK_INT} sqlite=$version journal_mode=$journal")
    }

    private fun run(scenario: suspend (RepositoryFixture) -> Unit) {
        runBlocking { scenario(fx) }
        record()
    }

    @Test fun undoAndExpiryRaceAtDeadline() = runBlocking {
        val created = fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created
        fx.repository.confirmRetirement(created.habitId)
        fx.clock.instant = fx.clock.instant.plusMillis(10_000)
        val other = RepositoryFixture(context, fileName, fx.clock)
        try {
            coroutineScope {
                val undo = async(Dispatchers.IO) { fx.repository.undoRetirement(created.habitId) }
                val expiry = async(Dispatchers.IO) { other.repository.reconcile() }
                assertFalse(undo.await())
                expiry.await()
            }
            assertEquals(listOf("RETIRED"), fx.strings("SELECT status FROM habits"))
            assertEquals(listOf("CANCELLED"), fx.strings("SELECT status FROM occurrences"))
        } finally { other.close() }
        record()
        Unit
    }

    @Test fun retirementSuppressesOnlyOwnUnsentEvents() = run(RepositoryScenarios::retirementSuppressesOnlyOwnUnsentEvents)
    @Test fun retirementConfirmAndUndo() = run(RepositoryScenarios::retirementConfirmAndUndo)
    @Test fun retirementLateUndoSettles() = run(RepositoryScenarios::retirementLateUndoSettles)
    @Test fun undoAfterPeriodEndFinalizesOnce() = run(RepositoryScenarios::undoAfterPeriodEndFinalizesOnce)
    @Test fun createsDailyHabitAndOpensItsFirstPeriod() = run(RepositoryScenarios::createsDailyHabitAndOpensItsFirstPeriod)
    @Test fun reconcileIsIdempotent() = run(RepositoryScenarios::reconcileIsIdempotent)
    @Test fun rejectsInvalidAndDuplicateInputWithoutSaving() = run(RepositoryScenarios::rejectsInvalidAndDuplicateInputWithoutSaving)
    @Test fun weeklyCreatedOnSundayWaitsThenOpensOnMonday() = run(RepositoryScenarios::weeklyCreatedOnSundayWaitsThenOpensOnMonday)
    @Test fun customHabitShowsNoOccurrenceOnAnUnselectedDay() = run(RepositoryScenarios::customHabitShowsNoOccurrenceOnAnUnselectedDay)
    @Test fun missFinalizesWithAnOutboxEventAndNoPointsAtZero() = run(RepositoryScenarios::missFinalizesWithAnOutboxEventAndNoPointsAtZero)
    @Test fun successFinalizesWithTenPoints() = run(RepositoryScenarios::successFinalizesWithTenPoints)
    @Test fun consecutiveMissesDeductRoundedUpPercentOfTheBalance() = run(RepositoryScenarios::consecutiveMissesDeductRoundedUpPercentOfTheBalance)
    @Test fun catchUpAfterALongAbsenceFinalizesEveryElapsedPeriodOnce() = run(RepositoryScenarios::catchUpAfterALongAbsenceFinalizesEveryElapsedPeriodOnce)
    @Test fun gateIncrementsOncePerGatedTransactionAndRollsBackWithIt() = run(RepositoryScenarios::gateIncrementsOncePerGatedTransactionAndRollsBackWithIt)
    @Test fun badgeIsAwardedOnceAfterEighteenSuccessfulDays() = run(RepositoryScenarios::badgeIsAwardedOnceAfterEighteenSuccessfulDays)
    @Test fun nextBoundaryFollowsPeriodEndsStartsAndDeadlines() = run(RepositoryScenarios::nextBoundaryFollowsPeriodEndsStartsAndDeadlines)
    @Test fun expiredRetirementCancelsTheFrozenPeriodWithoutScoring() = run(RepositoryScenarios::expiredRetirementCancelsTheFrozenPeriodWithoutScoring)
    @Test fun overviewReEmitsAfterACommittedChange() = run(RepositoryScenarios::overviewReEmitsAfterACommittedChange)

    @Test fun everyGuardTriggerExistsAfterOpen() = run(GuardScenarios::everyGuardTriggerExistsAfterOpen)
    @Test fun everyGuardHasItsCanonicalDefinition() = run { GuardScenarios.everyGuardHasItsCanonicalDefinition(it) }
    @Test fun habitGuards() = run(GuardScenarios::habitGuards)
    @Test fun occurrenceGuards() = run(GuardScenarios::occurrenceGuards)
    @Test fun balanceAndForeignKeyGuards() = run(GuardScenarios::balanceAndForeignKeyGuards)
}
