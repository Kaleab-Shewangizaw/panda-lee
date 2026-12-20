package com.kalx.sentinel.ui.voice

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalx.sentinel.data.voice.ListenState
import com.kalx.sentinel.data.voice.Speaker
import com.kalx.sentinel.data.voice.VoiceInput
import com.kalx.sentinel.di.AppContainer
import com.kalx.sentinel.domain.AppSearch
import com.kalx.sentinel.domain.TimerStatus
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.planner.Planner
import com.kalx.sentinel.domain.planner.PlannerTask
import com.kalx.sentinel.domain.planner.TaskCodec
import com.kalx.sentinel.domain.tools.Destination
import com.kalx.sentinel.domain.tools.EvalResult
import com.kalx.sentinel.domain.tools.Expression
import com.kalx.sentinel.domain.tools.Num
import com.kalx.sentinel.domain.voice.VoiceIntent
import com.kalx.sentinel.domain.voice.VoiceIntentParser
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class VoicePhase { READY, LISTENING, THINKING, ANSWERED, ERROR }

@Immutable
data class VoiceUi(
    val phase: VoicePhase = VoicePhase.READY,
    /** What SENTINEL heard (live while listening). */
    val heard: String = "",
    /** SENTINEL's answer, shown and (optionally) spoken. */
    val reply: String = "",
    val showExamples: Boolean = true,
)

/** Things only the UI can do: navigate, launch an app, ask for notifications. */
sealed interface VoiceEffect {
    data class Go(val destination: Destination) : VoiceEffect
    data class Launch(val app: AppEntry) : VoiceEffect
    data object TimerStarted : VoiceEffect
}

/**
 * Speak-to-command: listens with Android's speech recognizer, understands the
 * sentence with [VoiceIntentParser], does it, and answers in text and (if
 * enabled) out loud with the phone's text-to-speech. Everything runs on the
 * phone; SENTINEL itself sends nothing anywhere.
 */
class VoiceViewModel(private val container: AppContainer) : ViewModel() {

    private val input = VoiceInput(container.app)
    private val speaker = Speaker(container.app)

    private val _ui = MutableStateFlow(VoiceUi())
    val ui: StateFlow<VoiceUi> = _ui.asStateFlow()
    val level: StateFlow<Float> = input.level
    val onDevice: StateFlow<Boolean> = input.onDevice
    val speaking: StateFlow<Boolean> = speaker.speaking

    private val _effects = Channel<VoiceEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            input.partial.collect { p ->
                if (p.isNotEmpty() && _ui.value.phase == VoicePhase.LISTENING) _ui.value = _ui.value.copy(heard = p)
            }
        }
        viewModelScope.launch {
            input.state.collect { s ->
                if (s == ListenState.PROCESSING && _ui.value.phase == VoicePhase.LISTENING) _ui.value = _ui.value.copy(phase = VoicePhase.THINKING)
            }
        }
    }

    fun isAvailable(): Boolean = input.isAvailable()

    fun listen() {
        speaker.stop()
        _ui.value = VoiceUi(phase = VoicePhase.LISTENING, showExamples = false)
        input.start(
            onResult = { text -> handle(text) },
            onError = { message -> _ui.value = _ui.value.copy(phase = VoicePhase.ERROR, reply = message, showExamples = true) },
        )
    }

    /** Tap while listening: stop and use what was heard so far. */
    fun finishListening() = input.stop()

    fun cancel() {
        input.cancel()
        if (_ui.value.phase == VoicePhase.LISTENING || _ui.value.phase == VoicePhase.THINKING) _ui.value = VoiceUi()
    }

    /** Typed or tapped example: run it as if spoken. */
    fun handle(text: String) {
        _ui.value = _ui.value.copy(phase = VoicePhase.THINKING, heard = text, showExamples = false)
        viewModelScope.launch {
            val reply = try {
                perform(VoiceIntentParser.parse(text))
            } catch (e: Exception) {
                "Something went wrong doing that."
            }
            val help = reply == HELP
            _ui.value = _ui.value.copy(phase = VoicePhase.ANSWERED, reply = reply, showExamples = help)
            if (container.settings.settings.value.voiceReplies) speaker.speak(reply)
        }
    }

    private suspend fun perform(intent: VoiceIntent): String {
        val now = System.currentTimeMillis()
        return when (intent) {
            is VoiceIntent.Go -> {
                _effects.send(VoiceEffect.Go(intent.destination))
                "Opening ${intent.destination.label.lowercase(Locale.getDefault())}."
            }
            is VoiceIntent.OpenApp -> {
                val app = findApp(intent.name, strict = false)
                if (app != null) {
                    _effects.send(VoiceEffect.Launch(app))
                    "Opening ${app.label}."
                } else "I couldn't find an app called ${intent.name}."
            }
            is VoiceIntent.StartTimer -> {
                val minutes = intent.minutes ?: container.settings.current().timer.minutes
                container.timer.startWith(minutes)
                _effects.send(VoiceEffect.TimerStarted)
                "Starting a ${minutes}-minute focus timer. I'll let you know when it's done."
            }
            VoiceIntent.PauseTimer -> {
                val t = container.settings.current().timer
                if (t.status(now) == TimerStatus.RUNNING) {
                    container.timer.pause()
                    "Paused, with ${spokenDuration(t.remaining(now))} left."
                } else "The focus timer isn't running."
            }
            VoiceIntent.ResumeTimer -> {
                val t = container.settings.current().timer
                if (t.status(now) == TimerStatus.PAUSED) {
                    container.timer.resume()
                    "Resumed. ${spokenDuration(t.remaining(now))} to go."
                } else "There's no paused timer."
            }
            VoiceIntent.StopTimer -> {
                val t = container.settings.current().timer
                if (t.status(now) == TimerStatus.IDLE) "No timer is running." else {
                    container.timer.reset()
                    "Timer stopped."
                }
            }
            VoiceIntent.TimerStatus -> {
                val t = container.settings.current().timer
                when (t.status(now)) {
                    TimerStatus.RUNNING -> "${spokenDuration(t.remaining(now))} left in your focus session."
                    TimerStatus.PAUSED -> "Your timer is paused with ${spokenDuration(t.remaining(now))} left."
                    TimerStatus.FINISHED -> "Your last focus session is complete."
                    TimerStatus.IDLE -> "No timer is running. Say \"start a 25 minute timer\"."
                }
            }
            is VoiceIntent.AddTask -> {
                val title = TaskCodec.clean(intent.title)
                if (title.isBlank()) return "What's the task? Try \"add task call mom tomorrow at 5\"."
                container.settings.updateTasks { it + PlannerTask(id = now, title = title, date = intent.date, time = intent.time) }
                "Added \"$title\" ${spokenDay(intent.date)}${intent.time?.let { " at ${spokenTime(it)}" } ?: ""}."
            }
            is VoiceIntent.SetObjective -> {
                container.settings.setFocus(intent.text, LocalDate.now().toString())
                "Today's objective: ${intent.text}."
            }
            is VoiceIntent.Note -> {
                container.settings.appendNote(intent.text)
                "Noted in your scratchpad."
            }
            is VoiceIntent.Calculate -> when (val r = Expression.evaluate(intent.expression)) {
                is EvalResult.Value -> "That's ${formatNumber(r)}."
                is EvalResult.Error -> "I couldn't work that out."
            }
            is VoiceIntent.SetTheme -> {
                container.settings.setTheme(intent.theme)
                "Switched to the ${intent.theme.displayName} theme."
            }
            VoiceIntent.AskTime -> "It's ${spokenTime(LocalTime.now())}."
            VoiceIntent.AskDate -> "It's ${LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))}."
            VoiceIntent.AskBattery -> {
                val b = container.battery.current()
                if (b == null || b.levelPercent < 0) "I can't read the battery right now."
                else "Battery is at ${b.levelPercent} percent${if (b.status == com.kalx.sentinel.domain.model.ChargeStatus.CHARGING) " and charging" else ""}."
            }
            VoiceIntent.AskScreenTime -> {
                if (!container.usage.hasAccess()) {
                    _effects.send(VoiceEffect.Go(Destination.SCREEN_TIME))
                    "I need usage access to answer that. I've opened Screen time so you can allow it."
                } else {
                    val day = container.usage.today()
                    if (day == null || day.totalMs < 60_000) "Hardly any screen time so far today."
                    else {
                        val top = day.perApp.maxByOrNull { it.value }
                        val topName = top?.key?.let { container.apps.labelFor(it) }
                        val goal = container.settings.current().dailyGoalMinutes
                        buildString {
                            append("You've used your phone for ${spokenDuration(day.totalMs)} today")
                            if (topName != null && top.value >= 60_000) append(", most of it in $topName")
                            append(".")
                            if (goal > 0) {
                                val left = goal * 60_000L - day.totalMs
                                append(if (left > 0) " ${spokenDuration(left)} left of your goal." else " That's over your daily goal.")
                            }
                        }
                    }
                }
            }
            VoiceIntent.AskNextTask -> {
                val tasks = container.settings.tasks.first()
                val today = LocalDate.now()
                val open = Planner.forDay(tasks, today).count { !it.done }
                val next = Planner.next(tasks, today)
                when {
                    next == null -> "Nothing left on your list. Nice."
                    else -> "Next up: ${next.title}${next.time?.let { " at ${spokenTime(it)}" } ?: ""}." +
                        if (open > 1) " $open tasks open today." else ""
                }
            }
            VoiceIntent.Help -> HELP
            is VoiceIntent.Unknown -> {
                // A bare app name ("chrome", "you tube") opens that app.
                val app = findApp(intent.heard, strict = true)
                if (app != null) {
                    _effects.send(VoiceEffect.Launch(app))
                    "Opening ${app.label}."
                } else "Sorry, I don't know how to \"${intent.heard}\" yet. Say \"help\" for ideas."
            }
        }
    }

    /** Matches what the recogniser heard to an installed app, forgiving spaces ("you tube"). */
    private fun findApp(name: String, strict: Boolean): AppEntry? {
        val apps = container.apps.apps.value.orEmpty()
        val q = AppSearch.normalize(name)
        if (q.isEmpty()) return null
        val squashed = q.replace(" ", "")
        apps.firstOrNull { it.searchLabel.replace(" ", "") == squashed }?.let { return it }
        val ranked = apps.mapNotNull { a -> AppSearch.rank(a, q)?.let { a to it } }.sortedBy { it.second }
        val best = ranked.firstOrNull() ?: return null
        return if (!strict || best.second <= 1) best.first else null
    }

    private fun formatNumber(r: EvalResult.Value): String = r.integer?.toString() ?: when (val n = r.num) {
        is Num.D -> String.format(Locale.ROOT, "%.6f", n.v).trimEnd('0').trimEnd('.')
        is Num.I -> n.v.toString()
    }

    override fun onCleared() {
        input.cancel()
        speaker.shutdown()
    }

    companion object {
        const val HELP = "Try one of these, or just say an app's name."
        val Examples = listOf(
            "Open Chrome",
            "Start a 25 minute timer",
            "Add task call mom tomorrow at 5",
            "How much screen time today?",
            "Go to planner",
            "What's next?",
            "What's 12 times 7?",
            "Battery",
        )

        fun spokenDuration(ms: Long): String {
            val totalMin = ((ms + 30_000) / 60_000).toInt()
            if (totalMin < 1) return "less than a minute"
            val h = totalMin / 60
            val m = totalMin % 60
            val hs = if (h == 1) "1 hour" else "$h hours"
            val ms2 = if (m == 1) "1 minute" else "$m minutes"
            return when {
                h == 0 -> ms2
                m == 0 -> hs
                else -> "$hs $ms2"
            }
        }

        fun spokenTime(t: LocalTime): String = t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

        fun spokenDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
            today -> "for today"
            today.plusDays(1) -> "for tomorrow"
            else -> "for " + date.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
        }
    }
}
