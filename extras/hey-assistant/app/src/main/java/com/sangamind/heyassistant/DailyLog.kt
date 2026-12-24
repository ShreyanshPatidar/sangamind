package com.sangamind.heyassistant

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Grams of protein, carbs and fat, and calories. */
data class Macros(val p: Double, val c: Double, val f: Double, val kcal: Double) {
    operator fun plus(o: Macros) = Macros(p + o.p, c + o.c, f + o.f, kcal + o.kcal)
    operator fun times(k: Double) = Macros(p * k, c * k, f * k, kcal * k)
    companion object { val ZERO = Macros(0.0, 0.0, 0.0, 0.0) }
}

/** One logged line: a meal or a set. */
sealed class Entry {
    abstract val text: String
    data class Food(override val text: String, val items: List<Pair<String, Double>>, val macros: Macros) : Entry()
    data class Lift(override val text: String, val exercise: String, val weightKg: Double, val reps: Int, val sets: Int, val seconds: Int) : Entry()
}

/**
 * Turns what you say into a log entry. Food is matched against a small table of everyday Indian
 * and gym foods with typical-portion macros (estimates, not lab values); lifts are read as
 * "exercise, weight, reps, sets". Pure Kotlin, so it is unit-tested.
 */
object Parser {
    private data class Food(val names: List<String>, val unit: String, val per: Macros, val per100g: Boolean = false)

    private val FOODS = listOf(
        Food(listOf("roti", "rotis", "chapati", "chapatis", "phulka", "phulkas"), "roti", Macros(3.0, 18.0, 3.0, 110.0)),
        Food(listOf("paratha", "parathas"), "paratha", Macros(5.0, 36.0, 9.0, 250.0)),
        Food(listOf("rice", "chawal"), "bowl", Macros(4.0, 42.0, 0.5, 190.0)),
        Food(listOf("dal", "daal", "dhal"), "bowl", Macros(9.0, 20.0, 4.0, 150.0)),
        Food(listOf("rajma"), "bowl", Macros(10.0, 25.0, 5.0, 180.0)),
        Food(listOf("chole", "chana", "chickpeas"), "bowl", Macros(10.0, 30.0, 7.0, 220.0)),
        Food(listOf("sabzi", "sabji", "vegetable", "vegetables"), "bowl", Macros(3.0, 12.0, 6.0, 110.0)),
        Food(listOf("paneer"), "100 g", Macros(18.0, 4.0, 20.0, 265.0), per100g = true),
        Food(listOf("egg white", "egg whites"), "white", Macros(3.6, 0.2, 0.0, 17.0)),
        Food(listOf("egg", "eggs", "anda", "omelette", "omelet"), "egg", Macros(6.0, 0.6, 5.0, 72.0)),
        Food(listOf("chicken"), "100 g", Macros(27.0, 0.0, 4.0, 150.0), per100g = true),
        Food(listOf("fish"), "100 g", Macros(22.0, 0.0, 5.0, 135.0), per100g = true),
        Food(listOf("milk", "doodh"), "glass", Macros(8.0, 12.0, 8.0, 150.0)),
        Food(listOf("curd", "dahi", "yogurt", "yoghurt"), "bowl", Macros(5.0, 7.0, 6.0, 100.0)),
        Food(listOf("lassi"), "glass", Macros(6.0, 25.0, 6.0, 180.0)),
        Food(listOf("banana", "bananas", "kela"), "banana", Macros(1.3, 27.0, 0.4, 105.0)),
        Food(listOf("apple", "apples"), "apple", Macros(0.5, 25.0, 0.3, 95.0)),
        Food(listOf("oats", "oatmeal"), "40 g", Macros(5.0, 27.0, 3.0, 150.0)),
        Food(listOf("peanut butter"), "spoon", Macros(4.0, 3.0, 8.0, 95.0)),
        Food(listOf("peanuts", "mungfali"), "handful", Macros(7.0, 5.0, 14.0, 170.0)),
        Food(listOf("almonds", "badam"), "10", Macros(2.5, 2.0, 5.0, 70.0)),
        Food(listOf("whey", "protein shake", "protein"), "scoop", Macros(24.0, 3.0, 1.5, 120.0)),
        Food(listOf("sattu"), "scoop", Macros(6.0, 18.0, 2.0, 120.0)),
        Food(listOf("bread", "toast"), "slice", Macros(3.0, 13.0, 1.0, 75.0)),
        Food(listOf("poha"), "plate", Macros(5.0, 45.0, 8.0, 270.0)),
        Food(listOf("upma"), "plate", Macros(6.0, 40.0, 9.0, 260.0)),
        Food(listOf("idli", "idlis"), "idli", Macros(2.0, 8.0, 0.4, 40.0)),
        Food(listOf("dosa", "dosas"), "dosa", Macros(4.0, 28.0, 6.0, 170.0)),
        Food(listOf("soya", "soya chunks"), "50 g", Macros(26.0, 16.0, 0.3, 170.0)),
        Food(listOf("sprouts"), "bowl", Macros(7.0, 15.0, 1.0, 100.0)),
        Food(listOf("samosa", "samosas"), "samosa", Macros(4.0, 24.0, 12.0, 250.0)),
        Food(listOf("ghee"), "spoon", Macros(0.0, 0.0, 5.0, 45.0)),
    )

    private val EXERCISES = listOf(
        "incline bench", "decline bench", "bench press", "bench", "incline press", "chest press", "shoulder press",
        "overhead press", "military press", "squat", "squats", "deadlift", "deadlifts", "romanian deadlift", "rdl",
        "row", "rows", "lat pulldown", "pulldown", "pull up", "pull ups", "pullup", "pullups", "chin up", "chin ups",
        "dip", "dips", "curl", "curls", "hammer curl", "pushdown", "pushdowns", "push down", "overhead extension",
        "extension", "extensions", "fly", "flies", "flyes", "cable fly", "lateral raise", "lateral raises",
        "lunge", "lunges", "leg press", "leg curl", "leg extension", "calf raise", "calf raises", "shrug", "shrugs",
        "push up", "push ups", "pushup", "pushups", "handstand", "plank", "skull crusher", "skull crushers",
    )

    private val NUMBER_WORDS = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0,
        "six" to 6.0, "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0,
        "twelve" to 12.0, "fifteen" to 15.0, "twenty" to 20.0, "half" to 0.5, "couple" to 2.0,
    )

    /** "bench 80 for 8", "3 sets of 10 dips", "four rotis and dal" → an entry, or null if nothing matched. */
    fun parse(said: String): Entry? {
        val t = said.lowercase().replace(Regex("[^a-z0-9. ]"), " ").replace(Regex("\\s+"), " ").trim()
        if (t.isEmpty()) return null
        return lift(t, said) ?: food(t, said)
    }

    private fun lift(t: String, said: String): Entry.Lift? {
        val ex = EXERCISES.filter { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(t) }.maxByOrNull { it.length } ?: return null
        val weight = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:kg|kgs|kilo|kilos)").find(t)?.groupValues?.get(1)?.toDouble()
        val sets = Regex("(\\d+|${NUMBER_WORDS.keys.joinToString("|")})\\s*sets?").find(t)?.groupValues?.get(1)?.let(::num)?.toInt() ?: 1
        val seconds = Regex("(\\d+)\\s*(?:seconds|second|secs|sec)").find(t)?.groupValues?.get(1)?.toInt() ?: 0
        val reps = Regex("(?:for|x|times|of)\\s*(\\d+)").find(t)?.groupValues?.get(1)?.toInt()
            ?: Regex("(\\d+)\\s*(?:reps|rep|times)").find(t)?.groupValues?.get(1)?.toInt()
        // "bench 80 for 8": a bare number before "for" is the weight.
        val bareWeight = weight ?: Regex("\\b(\\d+(?:\\.\\d+)?)\\s+(?:for|x)\\s+\\d+").find(t)?.groupValues?.get(1)?.toDouble()
        val r = reps ?: if (seconds == 0 && bareWeight == null) Regex("\\b(\\d+)\\b").find(t)?.groupValues?.get(1)?.toInt() else null
        // An exercise name with no weight, reps or time isn't worth logging.
        if ((bareWeight ?: 0.0) == 0.0 && (r ?: 0) == 0 && seconds == 0) return null
        return Entry.Lift(said.trim(), title(ex), bareWeight ?: 0.0, r ?: 0, sets, seconds)
    }

    private fun food(t: String, said: String): Entry.Food? {
        val items = mutableListOf<Pair<String, Double>>()
        var total = Macros.ZERO
        var rest = " $t "
        // Longest names first so "peanut butter" wins over "peanuts", "egg whites" over "egg".
        val names = FOODS.flatMap { f -> f.names.map { it to f } }.sortedByDescending { it.first.length }
        for ((name, f) in names) {
            val m = Regex("(?:(\\d+(?:\\.\\d+)?|${NUMBER_WORDS.keys.joinToString("|")})\\s+(?:(grams?|g|gm|bowls?|plates?|glass(?:es)?|scoops?|spoons?|slices?|pieces?|cups?)\\s+(?:of\\s+)?)?)?\\b${Regex.escape(name)}\\b")
                .find(rest) ?: continue
            val n = m.groupValues[1].takeIf { it.isNotEmpty() }?.let(::num) ?: 1.0
            val grams = m.groupValues[2].startsWith("g")
            val qty = if (f.per100g) (if (grams) n / 100.0 else if (m.groupValues[1].isEmpty()) 1.0 else n) else n
            items += f.names.first() to qty
            total += f.per * qty
            rest = rest.replaceRange(m.range, " ")
        }
        return if (items.isEmpty()) null else Entry.Food(said.trim(), items, total)
    }

    private fun num(s: String) = s.toDoubleOrNull() ?: NUMBER_WORDS[s] ?: 1.0
    private fun title(s: String) = s.split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}

/** The log on disk: one JSON line per entry in the app's private storage. Never leaves the phone. */
object DailyLog {
    data class Saved(val at: Long, val entry: Entry)

    private fun file(ctx: Context) = File(ctx.filesDir, "daily-log.jsonl")

    fun add(ctx: Context, e: Entry, at: Long = System.currentTimeMillis()) {
        file(ctx).appendText(toJson(e, at).toString() + "\n")
    }

    fun all(ctx: Context): List<Saved> = runCatching {
        file(ctx).readLines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching { fromJson(JSONObject(line)) }
                .onFailure { android.util.Log.w("HeyAssistant", "unreadable log line: $line", it) }
                .getOrNull()
        }
    }.getOrDefault(emptyList())

    fun today(ctx: Context): List<Saved> {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        return all(ctx).filter { it.at >= start }
    }

    fun remove(ctx: Context, at: Long) {
        val keep = all(ctx).filter { it.at != at }
        file(ctx).writeText(keep.joinToString("") { toJson(it.entry, it.at).toString() + "\n" })
    }

    /** The most recent earlier set of the same exercise, to beat this time. */
    fun lastBefore(ctx: Context, exercise: String, before: Long): Entry.Lift? =
        all(ctx).filter { it.at < before }.mapNotNull { it.entry as? Entry.Lift }.lastOrNull { it.exercise == exercise }

    private fun toJson(e: Entry, at: Long) = JSONObject().apply {
        put("at", at); put("text", e.text)
        when (e) {
            is Entry.Food -> {
                put("kind", "food")
                put("items", org.json.JSONArray(e.items.map { org.json.JSONArray(listOf(it.first, it.second)) }))
                put("p", e.macros.p); put("c", e.macros.c); put("f", e.macros.f); put("kcal", e.macros.kcal)
            }
            is Entry.Lift -> {
                put("kind", "lift"); put("ex", e.exercise); put("kg", e.weightKg); put("reps", e.reps)
                put("sets", e.sets); put("secs", e.seconds)
            }
        }
    }

    private fun fromJson(o: JSONObject): Saved {
        val text = o.getString("text")
        val e = if (o.getString("kind") == "food") {
            val arr = o.getJSONArray("items")
            Entry.Food(text, (0 until arr.length()).map { arr.getJSONArray(it).let { a -> a.getString(0) to a.getDouble(1) } },
                Macros(o.getDouble("p"), o.getDouble("c"), o.getDouble("f"), o.getDouble("kcal")))
        } else Entry.Lift(text, o.getString("ex"), o.getDouble("kg"), o.getInt("reps"), o.getInt("sets"), o.optInt("secs"))
        return Saved(o.getLong("at"), e)
    }
}
