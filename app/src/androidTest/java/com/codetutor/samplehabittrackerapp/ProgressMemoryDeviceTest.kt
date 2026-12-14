package com.codetutor.samplehabittrackerapp

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressMemoryDeviceTest {
    private lateinit var fx: RepositoryFixture
    @Before fun setUp() { fx = RepositoryFixture(InstrumentationRegistry.getInstrumentation().targetContext) }
    @After fun tearDown() { fx.close() }
    private fun run(scenario: suspend (RepositoryFixture) -> Unit) = runBlocking {
        scenario(fx)
        val db = fx.provider.get().openHelper.writableDatabase
        val sqlite = db.query("SELECT sqlite_version()").use { it.moveToFirst(); it.getString(0) }
        val journal = db.query("PRAGMA journal_mode").use { it.moveToFirst(); it.getString(0) }
        Log.i("SqlEvidence", "progress-memory: api=${Build.VERSION.SDK_INT} sqlite=$sqlite journal_mode=$journal")
        Unit
    }
    @Test fun progressReplacementAndLateSave() = run(ProgressScenarios::replacesTotalAndRejectsLateSaveAfterCommittingCatchUp)
    @Test fun acknowledgementScope() = run(ProgressScenarios::acknowledgeIsScopedAndKeepsHistoryAndPoints)
}
