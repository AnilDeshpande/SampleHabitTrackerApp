package com.codetutor.samplehabittrackerapp.core.work

import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Admits immutable command inputs into the application-scoped runner. */
@Singleton
class ProgressCommands @Inject constructor(
    private val repository: HabitRepository,
    private val runner: CommandRunner,
) {
    fun saving(habitId: Long): Flow<Boolean> = runner.isBusy(saveKey(habitId))
    fun isSaving(habitId: Long): Boolean = runner.isBusyNow(saveKey(habitId))

    fun save(habitId: Long, occurrenceId: Long, rawText: String, locale: Locale): Submission<SaveProgressResult> =
        runner.submit(saveKey(habitId)) { repository.saveProgress(habitId, occurrenceId, rawText, locale) }

    fun acknowledging(habitId: Long): Flow<Boolean> = runner.isBusy(ackKey(habitId))

    fun acknowledge(habitId: Long, before: suspend () -> Unit = {}): Submission<Unit> =
        runner.submit(ackKey(habitId)) { before(); repository.acknowledgeMisses(habitId) }

    companion object {
        fun saveKey(habitId: Long) = "progress.save:$habitId"
        fun ackKey(habitId: Long) = "misses.ack:$habitId"
    }
}
