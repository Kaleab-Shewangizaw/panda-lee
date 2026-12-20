package com.kalx.sentinel.domain.voice

import com.kalx.sentinel.domain.model.ThemeOption
import com.kalx.sentinel.domain.tools.Destination
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** What a spoken sentence asks for. Pure data: the UI layer performs it. */
sealed interface VoiceIntent {
    data class OpenApp(val name: String) : VoiceIntent
    data class Go(val destination: Destination) : VoiceIntent
    data class StartTimer(val minutes: Int?) : VoiceIntent
    data object PauseTimer : VoiceIntent
    data object ResumeTimer : VoiceIntent
    data object StopTimer : VoiceIntent
    data object TimerStatus : VoiceIntent
    data class AddTask(val title: String, val date: LocalDate, val time: LocalTime?) : VoiceIntent
    data class SetObjective(val text: String) : VoiceIntent
    data class Note(val text: String) : VoiceIntent
    data class Calculate(val expression: String) : VoiceIntent
    data class SetTheme(val theme: ThemeOption) : VoiceIntent
    data object AskTime : VoiceIntent
    data object AskDate : VoiceIntent
    data object AskBattery : VoiceIntent
    data object AskScreenTime : VoiceIntent
    data object AskNextTask : VoiceIntent
    data object Help : VoiceIntent
    data class Unknown(val heard: String) : VoiceIntent
}

/**
 * Turns everyday phrasing into a [VoiceIntent]. Handles the ways people
 * actually say things ("set a twenty five minute timer", "remind me to call
 * mom tomorrow at 5 pm", "what's twelve times seven"), not a fixed grammar.
 */
object VoiceIntentParser {

    private val pages = listOf(
        Regex("\\b(home( page| screen)?)\\b") to Destination.HOME,
        Regex("\\b(apps|applications|app list|app library)\\b") to Destination.APPS,
        Regex("\\b(screen ?time|usage)\\b") to Destination.SCREEN_TIME,
        Regex("\\b(activity|system monitor)\\b") to Destination.ACTIVITY,
        Regex("\\b(planner|tasks|to ?do( list)?|my list)\\b") to Destination.PLANNER,
        Regex("\\b(tools|toolbox)\\b") to Destination.TOOLBOX,
        Regex("\\b(calculator)\\b") to Destination.CALCULATOR,
        Regex("\\b(scratch ?pad|notes)\\b") to Destination.SCRATCHPAD,
        Regex("\\b(sentinel|launcher) settings\\b") to Destination.LAUNCHER_SETTINGS,
        Regex("\\b(wi-?fi)( settings)?\\b") to Destination.WIFI,
        Regex("\\bbluetooth( settings)?\\b") to Destination.BLUETOOTH,
        Regex("\\balarms?\\b") to Destination.ALARMS,
    )

    fun parse(raw: String, today: LocalDate = LocalDate.now()): VoiceIntent {
        val text = normalize(raw)
        if (text.isEmpty()) return VoiceIntent.Unknown(raw)

        // ---- explicit navigation to a page wins over questions ("show my screen time page")
        Regex("^(open|go to|show( me)?|take me to|switch to|bring up) (the |my )?(.+?)( app| page| screen)?$").find(text)?.let { m ->
            val target = m.groupValues[4].trim()
            pages.firstOrNull { (re, _) -> re.matches(target) }?.let { return VoiceIntent.Go(it.second) }
        }

        // ---- questions
        if (Regex("\\b(what can (i|you) (say|do)|help|commands)\\b").containsMatchIn(text) && text.split(' ').size <= 6) return VoiceIntent.Help
        if (Regex("^(what('s| is) the time|what time is it|time)$|\\bwhat time is it\\b").containsMatchIn(text)) return VoiceIntent.AskTime
        if (Regex("\\b(what('s| is) (the |today's )?date|what day is (it|today)|today's date)\\b").containsMatchIn(text)) return VoiceIntent.AskDate
        if (Regex("\\bbattery\\b").containsMatchIn(text) && !text.startsWith("open")) return VoiceIntent.AskBattery
        if (Regex("\\b(how (much|long).*(screen ?time|phone|used|using)|screen ?time today|my screen ?time)\\b").containsMatchIn(text)) return VoiceIntent.AskScreenTime
        if (Regex("\\b(what('s| is) next|next task|what (do i have|are my tasks|is on my list)|my tasks today)\\b").containsMatchIn(text)) return VoiceIntent.AskNextTask
        if (Regex("\\b(how (much|long).*(left|remaining)|time left)\\b").containsMatchIn(text)) return VoiceIntent.TimerStatus

        // ---- timer
        val timerWord = Regex("\\b(timer|focus|pomodoro|session)\\b").containsMatchIn(text)
        if (timerWord) {
            when {
                Regex("^(pause|hold)\\b").containsMatchIn(text) -> return VoiceIntent.PauseTimer
                Regex("^(resume|continue|unpause)\\b").containsMatchIn(text) -> return VoiceIntent.ResumeTimer
                Regex("^(stop|cancel|reset|end|clear)\\b").containsMatchIn(text) -> return VoiceIntent.StopTimer
            }
            if (Regex("^(start|set|begin|run|give me|let's|lets|i want)\\b|\\bfor\\b|\\bminute|\\bhour|^\\d").containsMatchIn(text) || text.startsWith("timer")) {
                return VoiceIntent.StartTimer(durationMinutes(text))
            }
        }

        // ---- objective / note / task
        Regex("^(set )?(my |today's |todays )?(objective|focus|goal for today|main goal)( for today)?( is| to)? (.+)$").find(text)?.let {
            return VoiceIntent.SetObjective(clean(it.groupValues.last()))
        }
        Regex("^(take a note|make a note|note|write down|jot down)( that)? (.+)$").find(text)?.let {
            return VoiceIntent.Note(clean(it.groupValues.last()))
        }
        val taskTitle = Regex("^(?:add (?:a )?(?:task|to ?do)(?: to)?|new task|create (?:a )?task|remind me to|i need to) (.+)$").find(text)?.groupValues?.get(1)
            ?: Regex("^add (.+) to (?:my )?(?:tasks|task list|list|planner|to ?do list)$").find(text)?.groupValues?.get(1)
        if (taskTitle != null) return task(taskTitle, today)

        // ---- maths
        Regex("^(what('s| is)|calculate|compute|how much is) (.+)$").find(text)?.let { m ->
            toExpression(m.groupValues[3])?.let { return VoiceIntent.Calculate(it) }
        }

        // ---- theme
        Regex("\\b(theme|mode)\\b").find(text)?.let {
            if (Regex("\\blight\\b").containsMatchIn(text)) return VoiceIntent.SetTheme(ThemeOption.PAPER)
            if (Regex("\\bdark\\b").containsMatchIn(text)) return VoiceIntent.SetTheme(ThemeOption.GRAPHITE)
            ThemeOption.entries.firstOrNull { o -> text.contains(o.displayName.lowercase()) }?.let { o -> return VoiceIntent.SetTheme(o) }
        }

        // ---- navigation and apps
        val open = Regex("^(open|launch|start|run|go to|show( me)?|switch to|take me to|bring up) (the |my )?(.+)$").find(text)
        val target = open?.groupValues?.last()?.removeSuffix(" app")?.removeSuffix(" page")?.trim() ?: text
        pages.firstOrNull { (re, _) -> re.matches(target) }?.let { return VoiceIntent.Go(it.second) }
        if (open != null && target.isNotEmpty()) return VoiceIntent.OpenApp(target)
        pages.firstOrNull { (re, _) -> re.containsMatchIn(text) && text.split(' ').size <= 3 }?.let { return VoiceIntent.Go(it.second) }
        // A bare app name ("chrome") is treated as "open chrome" by the caller if it matches an app.
        return VoiceIntent.Unknown(raw.trim())
    }

    // ---------------------------------------------------------------- helpers

    fun normalize(raw: String): String = raw.lowercase()
        .replace(Regex("[,.!?]"), " ")
        .replace(Regex("^(hey |ok |okay )?(sentinel )?(please |can you |could you |would you )?"), "")
        .replace(Regex(" please$"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun clean(s: String) = s.trim().replaceFirstChar { it.uppercase() }

    private val units = mapOf(
        "zero" to 0, "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
    )
    private val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)

    /** "twenty five" → "25", "forty-five" → "45", "a hundred" → "100". */
    fun wordsToNumbers(text: String): String {
        val words = text.replace('-', ' ').replace(Regex("\\ba hundred\\b"), "one hundred").split(' ')
        val out = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            val w = words[i]
            val t = tens[w]
            val u = units[w]
            when {
                t != null -> {
                    val next = words.getOrNull(i + 1)?.let { units[it] }
                    if (next != null && next in 1..9) { out += (t + next).toString(); i += 2 } else { out += t.toString(); i++ }
                }
                w == "hundred" && out.lastOrNull()?.toIntOrNull() != null -> { out[out.lastIndex] = (out.last().toInt() * 100).toString(); i++ }
                // "a"/"an" become 1 only before a unit word ("an hour", "a minute").
                u != null && (w != "a" && w != "an" || words.getOrNull(i + 1)?.let { it.startsWith("hour") || it.startsWith("minute") } == true) -> { out += u.toString(); i++ }
                else -> { out += w; i++ }
            }
        }
        return out.joinToString(" ")
    }

    /** Minutes in "25 minute timer", "an hour and a half", "half an hour", or null. */
    fun durationMinutes(text: String): Int? {
        if (Regex("\\bhalf an? hour\\b").containsMatchIn(text)) return 30
        val t = wordsToNumbers(text)
        var total = 0
        var found = false
        Regex("(\\d+(?:\\.\\d+)?) ?(hours?|hrs?|h)\\b").find(t)?.let { total += (it.groupValues[1].toDouble() * 60).toInt(); found = true }
        if (found && Regex("\\band a half\\b").containsMatchIn(t)) total += 30
        Regex("(\\d+) ?(minutes?|mins?|m)\\b").find(t)?.let { total += it.groupValues[1].toInt(); found = true }
        if (!found) Regex("\\b(\\d+)\\b").find(t)?.let { total = it.groupValues[1].toInt(); found = true }
        return if (found && total in 1..600) total else null
    }

    private fun task(rawTitle: String, today: LocalDate): VoiceIntent {
        var title = " $rawTitle "
        var date = today
        var time: LocalTime? = null

        fun take(re: Regex, use: (MatchResult) -> Unit) {
            re.find(title)?.let { use(it); title = title.replaceRange(it.range, " ") }
        }
        take(Regex(" (for |on )?tomorrow ")) { date = today.plusDays(1) }
        take(Regex(" (for |on )?today | tonight ")) { if (it.value.contains("tonight") && time == null) time = LocalTime.of(20, 0) }
        take(Regex(" (on |next |this )?(monday|tuesday|wednesday|thursday|friday|saturday|sunday) ")) { m ->
            val dow = DayOfWeek.valueOf(m.groupValues[2].uppercase())
            var d = today.plusDays(1)
            while (d.dayOfWeek != dow) d = d.plusDays(1)
            date = d
        }
        val numbered = wordsToNumbers(title.trim())
        title = " $numbered "
        take(Regex(" (at|by) (\\d{1,2})(?::| )?(\\d{2})? ?(a\\.?m\\.?|p\\.?m\\.?|in the morning|in the afternoon|in the evening|o'clock)? ")) { m ->
            var h = m.groupValues[2].toInt()
            val min = m.groupValues[3].toIntOrNull() ?: 0
            val suffix = m.groupValues[4]
            if ((suffix.startsWith("p") || suffix.contains("afternoon") || suffix.contains("evening")) && h < 12) h += 12
            if (suffix.startsWith("a") && h == 12) h = 0
            // A bare "at 5" during working hours most likely means 5 pm.
            if (suffix.isEmpty() && h in 1..7) h += 12
            if (h in 0..23 && min in 0..59) time = LocalTime.of(h, min)
        }
        take(Regex(" (in the )?(morning) ")) { if (time == null) time = LocalTime.of(9, 0) }
        take(Regex(" (in the )?(afternoon) ")) { if (time == null) time = LocalTime.of(14, 0) }
        take(Regex(" (in the )?(evening) ")) { if (time == null) time = LocalTime.of(18, 0) }
        val clean = title.replace(Regex("\\s+"), " ").trim().removePrefix("to ").trim()
        return if (clean.isEmpty()) VoiceIntent.Unknown(rawTitle) else VoiceIntent.AddTask(clean(clean), date, time)
    }

    /** "12 times 7" → "12*7", "a hundred divided by 4" → "100/4", "5 squared" → "5**2"; null if not maths. */
    fun toExpression(phrase: String): String? {
        var t = " " + wordsToNumbers(phrase) + " "
        val ops = listOf(
            " multiplied by " to "*", " times " to "*", " x " to "*", " divided by " to "/", " over " to "/",
            " plus " to "+", " minus " to "-", " to the power of " to "**", " squared " to "**2 ", " cubed " to "**3 ",
            " percent of " to "/100*", " mod " to "%",
        )
        ops.forEach { (w, s) -> t = t.replace(w, " $s ") }
        t = t.replace(Regex("square root of (\\d+(?:\\.\\d+)?)"), "sqrt($1)")
        val expr = t.replace(" ", "")
        return if (Regex("^[0-9.()+\\-*/%sqrt]+$").matches(expr) && Regex("\\d").containsMatchIn(expr) && Regex("[+\\-*/%]|sqrt").containsMatchIn(expr)) expr else null
    }
}
