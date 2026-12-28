package dev.focusforge.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class RoutineViewModel @Inject constructor(private val runner: RoutineRunner) : ViewModel() {
    /** Null while loading. */
    val routines: StateFlow<List<RoutineRow>?> =
        runner.routines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(routine: RoutineRow) {
        viewModelScope.launch { runner.save(routine) }
    }

    fun delete(routine: RoutineRow) {
        viewModelScope.launch { runner.delete(routine.id) }
    }

    fun addPlannedDay() {
        viewModelScope.launch { PLANNED_DAY.forEach { runner.save(it.copy(id = newId())) } }
    }

    fun wouldStartNow(routine: RoutineRow) = runner.wouldStartNow(routine)

    /** "Python and DSA, Tue 29 Dec, 6:00 AM", or null without routines. */
    fun nextLabel(routines: List<RoutineRow>): String? {
        val next = runner.next(routines) ?: return null
        return "${routines.first { it.id == next.routineId }.name}, ${dayAndTime(next.startMs)}"
    }

    companion object {
        /** The example study day in the development plan. */
        val PLANNED_DAY = listOf(
            RoutineRow("", "Python and DSA", RoutineRow.EVERY_DAY, 6 * 60, 8 * 60, StudyMode.STRICT),
            RoutineRow("", "LLM fundamentals", RoutineRow.EVERY_DAY, 20 * 60, 21 * 60, StudyMode.STRICT),
            RoutineRow("", "RAG implementation", RoutineRow.EVERY_DAY, 21 * 60, 22 * 60, StudyMode.STRICT),
        )

        fun newRoutine() = RoutineRow(newId(), "", RoutineRow.EVERY_DAY, 18 * 60, 19 * 60, StudyMode.STRICT)

        private fun newId() = UUID.randomUUID().toString()
    }
}
