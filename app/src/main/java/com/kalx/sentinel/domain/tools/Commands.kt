package com.kalx.sentinel.domain.tools

import com.kalx.sentinel.domain.model.ThemeOption

/** Places a command can take the user: launcher layers or Android settings screens. */
enum class Destination(val label: String) {
    HOME("Home"),
    APPS("Applications"),
    SCREEN_TIME("Screen time"),
    ACTIVITY("Activity"),
    PLANNER("Planner"),
    TOOLBOX("Toolbox"),
    CALCULATOR("Calculator"),
    SCRATCHPAD("Scratchpad"),
    DEVELOPER("Developer tool"),
    TIME("Time tool"),
    CODEC("Encode tool"),
    MONITOR("System monitor"),
    LAUNCHER_SETTINGS("Launcher settings"),
    ARRANGE("Arrange priority apps"),
    // Android system screens
    WIFI("Wi-Fi settings"),
    BLUETOOTH("Bluetooth settings"),
    DEVELOPER_OPTIONS("Developer options"),
    DISPLAY("Display settings"),
    BATTERY("Battery usage"),
    SOUND("Sound settings"),
    ANDROID_SETTINGS("Android settings"),
    ALARMS("Alarms"),
}

/** Something the command palette can do. The UI layer decides how to perform it. */
sealed interface Command {
    data class Calculate(val expression: String, val result: EvalResult.Value, val preferBase: Int = 10) : Command
    data class Invalid(val message: String) : Command
    data class StartTimer(val minutes: Int) : Command
    data class AddNote(val text: String) : Command
    data class SetFocus(val text: String) : Command
    data class AddTask(val title: String) : Command
    data class Copy(val title: String, val value: String) : Command
    data class Open(val destination: Destination) : Command
    data class SetTheme(val theme: ThemeOption) : Command
    /** Completes the prompt with a keyword (shown while the user is still typing one). */
    data class Suggest(val spec: CommandSpec) : Command
    data object Help : Command
}

data class CommandSpec(val keyword: String, val usage: String, val description: String, val takesArgument: Boolean = false)

/**
 * Parses the palette prompt. Plain words are also matched against app names by
 * the caller; this only handles commands and arithmetic.
 */
object CommandParser {

    private val openTargets = mapOf(
        "home" to Destination.HOME, "apps" to Destination.APPS,
        "screentime" to Destination.SCREEN_TIME, "usage" to Destination.SCREEN_TIME,
        "activity" to Destination.ACTIVITY, "planner" to Destination.PLANNER, "tasks" to Destination.PLANNER,
        "tools" to Destination.TOOLBOX, "toolbox" to Destination.TOOLBOX,
        "calc" to Destination.CALCULATOR, "notes" to Destination.SCRATCHPAD, "scratch" to Destination.SCRATCHPAD,
        "dev" to Destination.DEVELOPER, "time" to Destination.TIME, "codec" to Destination.CODEC,
        "monitor" to Destination.MONITOR, "top" to Destination.MONITOR,
        "settings" to Destination.LAUNCHER_SETTINGS, "arrange" to Destination.ARRANGE,
        "wifi" to Destination.WIFI, "bt" to Destination.BLUETOOTH, "bluetooth" to Destination.BLUETOOTH,
        "devopts" to Destination.DEVELOPER_OPTIONS, "display" to Destination.DISPLAY,
        "battery" to Destination.BATTERY, "sound" to Destination.SOUND,
        "android" to Destination.ANDROID_SETTINGS, "alarms" to Destination.ALARMS,
    )

    val specs: List<CommandSpec> = listOf(
        CommandSpec("=", "= <expr>", "Calculate: 0xFF & 0b1010, 2**10, (3+4)*2", true),
        CommandSpec("hex", "hex <expr>", "Convert to hexadecimal", true),
        CommandSpec("bin", "bin <expr>", "Convert to binary", true),
        CommandSpec("oct", "oct <expr>", "Convert to octal", true),
        CommandSpec("timer", "timer <minutes>", "Start the focus timer", true),
        CommandSpec("focus", "focus <text>", "Set today's objective", true),
        CommandSpec("task", "task <text>", "Add a task for today", true),
        CommandSpec("note", "note <text>", "Append a line to the scratchpad", true),
        CommandSpec("uuid", "uuid", "Copy a random UUID"),
        CommandSpec("token", "token [bytes]", "Copy a random hex token"),
        CommandSpec("epoch", "epoch [seconds]", "Copy the Unix time, or convert one", true),
        CommandSpec("b64", "b64 <text>", "Base64-encode and copy", true),
        CommandSpec("unb64", "unb64 <text>", "Base64-decode and copy", true),
        CommandSpec("url", "url <text>", "URL-encode and copy", true),
        CommandSpec("sha256", "sha256 <text>", "SHA-256 hash and copy", true),
        CommandSpec("md5", "md5 <text>", "MD5 hash and copy", true),
        CommandSpec("theme", "theme <name>", "Switch theme: " + ThemeOption.entries.joinToString { it.displayName.lowercase() }, true),
        CommandSpec("tools", "tools", "Open the toolbox"),
        CommandSpec("calc", "calc", "Programmer calculator"),
        CommandSpec("notes", "notes", "Open the scratchpad"),
        CommandSpec("dev", "dev", "ADB status, IP address, build info"),
        CommandSpec("time", "time", "Epoch, UTC and world clocks"),
        CommandSpec("codec", "codec", "Base64, URL, hashes"),
        CommandSpec("monitor", "monitor", "Memory, storage and battery"),
        CommandSpec("home", "home", "Go to the Home page"),
        CommandSpec("apps", "apps", "Go to Applications"),
        CommandSpec("screentime", "screentime", "Today's screen time and app limits"),
        CommandSpec("activity", "activity", "Recent activity and device status"),
        CommandSpec("planner", "planner", "Today's tasks and schedule"),
        CommandSpec("settings", "settings", "Launcher settings"),
        CommandSpec("arrange", "arrange", "Arrange priority apps"),
        CommandSpec("wifi", "wifi", "Android Wi-Fi settings"),
        CommandSpec("bt", "bt", "Android Bluetooth settings"),
        CommandSpec("devopts", "devopts", "Android developer options"),
        CommandSpec("display", "display", "Android display settings"),
        CommandSpec("battery", "battery", "Android battery usage"),
        CommandSpec("android", "android", "Android settings"),
        CommandSpec("help", "help", "List every command"),
    )

    fun parse(raw: String, nowMillis: Long = System.currentTimeMillis()): List<Command> {
        val query = raw.trim()
        if (query.isEmpty()) return emptyList()
        if (query.startsWith("=")) return listOf(calculate(query.drop(1), 10))

        val keyword = query.substringBefore(' ').lowercase()
        val arg = query.substringAfter(' ', "").trim()

        val exact: Command? = when (keyword) {
            "hex" -> if (arg.isEmpty()) null else calculate(arg, 16)
            "bin" -> if (arg.isEmpty()) null else calculate(arg, 2)
            "oct" -> if (arg.isEmpty()) null else calculate(arg, 8)
            "dec" -> if (arg.isEmpty()) null else calculate(arg, 10)
            "timer" -> arg.toIntOrNull()?.takeIf { it in 1..600 }?.let { Command.StartTimer(it) }
                ?: if (arg.isEmpty()) null else Command.Invalid("Minutes must be 1–600")
            "focus" -> arg.takeIf { it.isNotEmpty() }?.let { Command.SetFocus(it) }
            "note" -> arg.takeIf { it.isNotEmpty() }?.let { Command.AddNote(it) }
            "task" -> arg.takeIf { it.isNotEmpty() }?.let { Command.AddTask(it) }
            "uuid" -> Command.Copy("UUID", Codec.uuid())
            "token" -> {
                val bytes = arg.toIntOrNull()?.coerceIn(4, 64) ?: 16
                Command.Copy("${bytes * 8}-bit token", Codec.token(bytes))
            }
            "epoch" -> if (arg.isEmpty()) Command.Copy("Unix time", (nowMillis / 1000).toString()) else epoch(arg)
            "b64" -> arg.takeIf { it.isNotEmpty() }?.let { Command.Copy("Base64", Codec.apply(com.kalx.sentinel.domain.tools.CodecOp.BASE64_ENCODE, it)!!) }
            "unb64" -> arg.takeIf { it.isNotEmpty() }?.let { a ->
                Codec.base64Decode(a)?.let { Command.Copy("Decoded", it) } ?: Command.Invalid("Not valid Base64")
            }
            "url" -> arg.takeIf { it.isNotEmpty() }?.let { Command.Copy("URL-encoded", Codec.apply(CodecOp.URL_ENCODE, it)!!) }
            "sha256" -> arg.takeIf { it.isNotEmpty() }?.let { Command.Copy("SHA-256", Codec.hash("SHA-256", it)) }
            "md5" -> arg.takeIf { it.isNotEmpty() }?.let { Command.Copy("MD5", Codec.hash("MD5", it)) }
            "theme" -> ThemeOption.entries.firstOrNull { it.displayName.equals(arg, ignoreCase = true) }?.let { Command.SetTheme(it) }
            "help", "?" -> Command.Help
            else -> if (arg.isEmpty()) openTargets[keyword]?.let { Command.Open(it) } else null
        }

        val results = mutableListOf<Command>()
        if (exact != null) results += exact
        if (keyword == "theme" && exact == null) {
            ThemeOption.entries.filter { it.displayName.lowercase().startsWith(arg.lowercase()) }
                .forEach { results += Command.SetTheme(it) }
        }
        if (exact == null && Expression.looksLikeMath(query)) {
            val calc = calculate(query, 10)
            if (calc is Command.Calculate) results += calc
        }
        if (!query.contains(' ')) {
            specs.filter { it.keyword != keyword && it.keyword.startsWith(keyword) && keyword.isNotEmpty() && it.keyword != "=" }
                .take(4)
                .forEach { results += Command.Suggest(it) }
        }
        return results
    }

    private fun calculate(expr: String, base: Int): Command = when (val r = Expression.evaluate(expr)) {
        is EvalResult.Value -> Command.Calculate(expr.trim(), r, base)
        is EvalResult.Error -> Command.Invalid(r.message)
    }

    private fun epoch(arg: String): Command {
        val n = arg.replace("_", "").toLongOrNull() ?: return Command.Invalid("Not a number")
        // 13+ digits are milliseconds
        val millis = if (kotlin.math.abs(n) >= 100_000_000_000L) n else n * 1000
        val iso = java.time.Instant.ofEpochMilli(millis).toString()
        return Command.Copy("ISO-8601 (UTC)", iso)
    }
}
