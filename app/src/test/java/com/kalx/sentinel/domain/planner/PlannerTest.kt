package com.kalx.sentinel.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PlannerTest {
    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun `codec round-trips and survives tabs and newlines in titles`() {
        val tasks = listOf(
            PlannerTask(1, "Write\treport\nnow", today, LocalTime.of(9, 30), TaskPriority.HIGH, done = false),
            PlannerTask(2, "Call", today.plusDays(1), null, TaskPriority.LOW, done = true),
        )
        val decoded = TaskCodec.decode(TaskCodec.encode(tasks))
        assertEquals("Write report now", decoded[0].title)
        assertEquals(tasks[0].copy(title = "Write report now"), decoded[0])
        assertEquals(tasks[1], decoded[1])
    }

    @Test
    fun `codec skips corrupt lines`() {
        assertEquals(1, TaskCodec.decode("garbage\n5\t2026-12-20\t\tMEDIUM\t0\tOk\nx\tbad-date\t\tLOW\t0\tNo").size)
        assertEquals(0, TaskCodec.decode(null).size)
    }

    @Test
    fun `day order is undone first, then timed, then by priority`() {
        val tasks = listOf(
            PlannerTask(1, "untimed low", today, null, TaskPriority.LOW),
            PlannerTask(2, "late", today, LocalTime.of(15, 0)),
            PlannerTask(3, "early", today, LocalTime.of(8, 0)),
            PlannerTask(4, "done", today, LocalTime.of(7, 0), done = true),
            PlannerTask(5, "untimed high", today, null, TaskPriority.HIGH),
        )
        assertEquals(listOf("early", "late", "untimed high", "untimed low", "done"), Planner.forDay(tasks, today).map { it.title })
    }

    @Test
    fun `next prefers overdue, then today's first undone`() {
        val tasks = listOf(
            PlannerTask(1, "today", today, LocalTime.of(10, 0)),
            PlannerTask(2, "old", today.minusDays(2)),
            PlannerTask(3, "old done", today.minusDays(1), done = true),
            PlannerTask(4, "future", today.plusDays(1)),
        )
        assertEquals("old", Planner.next(tasks, today)?.title)
        assertEquals("today", Planner.next(tasks.filterNot { it.id == 2L }, today)?.title)
        assertNull(Planner.next(listOf(tasks[3]), today))
        assertEquals(listOf("future"), Planner.upcoming(tasks, today).map { it.title })
        assertEquals(listOf("old"), Planner.overdue(tasks, today).map { it.title })
    }
}
