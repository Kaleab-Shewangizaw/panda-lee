package com.kalx.sentinel.domain.planner

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.LocalTime

enum class TaskPriority(val label: String) { HIGH("High"), MEDIUM("Medium"), LOW("Low") }

@Immutable
data class PlannerTask(
    val id: Long,
    val title: String,
    val date: LocalDate,
    /** Optional scheduled time; tasks without one sit after timed tasks. */
    val time: LocalTime? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val done: Boolean = false,
)

/** Persists tasks as tab-separated lines (no database needed for a personal list). */
object TaskCodec {
    fun encode(tasks: List<PlannerTask>): String = tasks.joinToString("\n") { t ->
        listOf(
            t.id.toString(), t.date.toString(), t.time?.toString().orEmpty(),
            t.priority.name, if (t.done) "1" else "0", clean(t.title),
        ).joinToString("\t")
    }

    fun decode(raw: String?): List<PlannerTask> = raw.orEmpty().lineSequence().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < 6) return@mapNotNull null
        runCatching {
            PlannerTask(
                id = p[0].toLong(),
                date = LocalDate.parse(p[1]),
                time = p[2].takeIf { it.isNotEmpty() }?.let(LocalTime::parse),
                priority = TaskPriority.valueOf(p[3]),
                done = p[4] == "1",
                title = p.subList(5, p.size).joinToString(" "),
            )
        }.getOrNull()
    }.toList()

    fun clean(title: String): String = title.replace('\t', ' ').replace('\n', ' ').trim().take(140)
}

object Planner {
    private val order = compareBy<PlannerTask>({ it.done }, { it.time == null }, { it.time }, { it.priority.ordinal }, { it.id })

    fun forDay(tasks: List<PlannerTask>, day: LocalDate): List<PlannerTask> = tasks.filter { it.date == day }.sortedWith(order)

    /** Undone tasks after [day], soonest first. */
    fun upcoming(tasks: List<PlannerTask>, day: LocalDate): List<PlannerTask> =
        tasks.filter { it.date.isAfter(day) && !it.done }.sortedWith(compareBy<PlannerTask> { it.date }.then(order))

    /** Undone tasks from earlier days. */
    fun overdue(tasks: List<PlannerTask>, day: LocalDate): List<PlannerTask> =
        tasks.filter { it.date.isBefore(day) && !it.done }.sortedWith(compareBy<PlannerTask> { it.date }.then(order))

    /** What to do next: the first undone task today (overdue first). */
    fun next(tasks: List<PlannerTask>, day: LocalDate): PlannerTask? =
        overdue(tasks, day).firstOrNull() ?: forDay(tasks, day).firstOrNull { !it.done }
}
