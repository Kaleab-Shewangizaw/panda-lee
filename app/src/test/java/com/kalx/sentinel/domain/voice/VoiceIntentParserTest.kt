package com.kalx.sentinel.domain.voice

import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.domain.tools.Destination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class VoiceIntentParserTest {
    private val today = LocalDate.of(2026, 12, 20) // a Sunday
    private fun p(s: String) = VoiceIntentParser.parse(s, today)

    @Test
    fun timers() {
        assertEquals(VoiceIntent.StartTimer(25), p("Start a twenty five minute timer"))
        assertEquals(VoiceIntent.StartTimer(45), p("set a focus timer for forty-five minutes"))
        assertEquals(VoiceIntent.StartTimer(60), p("focus for an hour"))
        assertEquals(VoiceIntent.StartTimer(90), p("start a focus session for an hour and a half"))
        assertEquals(VoiceIntent.StartTimer(30), p("timer half an hour"))
        assertEquals(VoiceIntent.StartTimer(null), p("start the timer"))
        assertEquals(VoiceIntent.PauseTimer, p("pause the timer"))
        assertEquals(VoiceIntent.ResumeTimer, p("resume timer"))
        assertEquals(VoiceIntent.StopTimer, p("Hey Sentinel, cancel the timer please"))
        assertEquals(VoiceIntent.TimerStatus, p("how much time is left"))
    }

    @Test
    fun tasks() {
        assertEquals(VoiceIntent.AddTask("Call mom", today.plusDays(1), LocalTime.of(17, 0)), p("remind me to call mom tomorrow at 5 pm"))
        assertEquals(VoiceIntent.AddTask("Buy milk", today, null), p("add buy milk to my list"))
        assertEquals(VoiceIntent.AddTask("Review the pull request", today, LocalTime.of(9, 30)), p("add task review the pull request at 9:30 am"))
        assertEquals(VoiceIntent.AddTask("Gym", today.plusDays(1), null), p("add a task gym on monday"))
        assertEquals(VoiceIntent.AddTask("Standup", today, LocalTime.of(15, 0)), p("new task standup at three"))
    }

    @Test
    fun navigationAndApps() {
        assertEquals(VoiceIntent.Go(Destination.PLANNER), p("go to planner"))
        assertEquals(VoiceIntent.Go(Destination.SCREEN_TIME), p("show my screen time page"))
        assertEquals(VoiceIntent.Go(Destination.APPS), p("open apps"))
        assertEquals(VoiceIntent.OpenApp("chrome"), p("Open Chrome"))
        assertEquals(VoiceIntent.OpenApp("google maps"), p("launch google maps app"))
        assertEquals(VoiceIntent.Go(Destination.WIFI), p("open wifi settings"))
        assertEquals(VoiceIntent.Unknown("chrome"), p("chrome"))
    }

    @Test
    fun questionsMathAndMisc() {
        assertEquals(VoiceIntent.AskTime, p("what time is it"))
        assertEquals(VoiceIntent.AskDate, p("what's the date"))
        assertEquals(VoiceIntent.AskBattery, p("how much battery do I have"))
        assertEquals(VoiceIntent.AskScreenTime, p("how much screen time today"))
        assertEquals(VoiceIntent.AskNextTask, p("what's next"))
        assertEquals(VoiceIntent.Calculate("12*7"), p("what's twelve times seven"))
        assertEquals(VoiceIntent.Calculate("100/4"), p("calculate a hundred divided by 4"))
        assertEquals(VoiceIntent.SetObjective("Ship the release"), p("set my objective to ship the release"))
        assertEquals(VoiceIntent.Note("Buy a new charger"), p("take a note buy a new charger"))
        assertEquals(VoiceIntent.SetTheme(ThemeOption.PAPER), p("switch to light mode"))
        assertEquals(VoiceIntent.SetTheme(ThemeOption.AMBER), p("use the amber theme"))
        assertEquals(VoiceIntent.Help, p("what can I say"))
    }

    @Test
    fun helpers() {
        assertEquals("25 minute", VoiceIntentParser.wordsToNumbers("twenty five minute"))
        assertNull(VoiceIntentParser.toExpression("the weather"))
        assertEquals("sqrt(16)", VoiceIntentParser.toExpression("square root of sixteen"))
    }
}
