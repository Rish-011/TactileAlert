package org.tactilealert.core.haptics

import kotlin.math.roundToInt

data class Segment(val onMs: Long, val offMs: Long, val amplitude: Int) {
    init { require(onMs >= 0 && offMs >= 0 && amplitude in 0..255) }
}
data class Timing(val unit: Long = 90, val intensity: Int = 8, val longRatio: Int = 3,
                  val intra: Int = 1, val symbol: Int = 3, val cell: Int = 5, val word: Int = 9) {
    init { require(unit in 40..1000 && intensity in 1..10 && longRatio in 2..4); require(listOf(intra,symbol,cell,word).all { it in 1..20 }) }
    val amplitude get() = (25 + (intensity - 1) * 230.0 / 9).roundToInt()
}
enum class Encoding { BRAILLE_SERIAL, BRAILLE_COLUMNS, MORSE, COUNT_CODE, CUSTOM }
data class Cell(val dots: Set<Int>) {
    val unicode: Char get() = (0x2800 + dots.sumOf { 1 shl (it - 1) }).toChar()
}
interface BrailleTranslator { fun translate(text: String, capitals: Boolean = false): List<Cell?> }
object EnglishBraille : BrailleTranslator {
    private fun cell(s: String) = Cell(s.map { it.digitToInt() }.toSet())
    val letters = ('a'..'z').zip(listOf("1","12","14","145","15","124","1245","125","24","245","13","123","134","1345","135","1234","12345","1235","234","2345","136","1236","2456","1346","13456","1356").map(::cell)).toMap()
    val number = cell("3456")
    val capital = cell("6")
    val digits = "1234567890".toList().zip(('a'..'j').map { letters.getValue(it) }).toMap()
    val punctuation = ",;:.?!'-".toList().zip(listOf("2","23","25","256","236","235","3","36").map(::cell)).toMap()
    override fun translate(text: String, capitals: Boolean): List<Cell?> = buildList {
        var numeric = false
        for (c in text) {
            if (c in digits) { if (!numeric) add(number); add(digits.getValue(c)); numeric = true }
            else {
                numeric = false
                when { c.isWhitespace() -> if (lastOrNull() != null) add(null)
                    c.lowercaseChar() in letters -> { if (capitals && c.isUpperCase()) add(capital); add(letters.getValue(c.lowercaseChar())) }
                    c in punctuation -> add(punctuation.getValue(c))
                }
            }
        }
    }
}
// Explicit unavailable translator: never invent language mappings.
object IndianBraille : BrailleTranslator {
    override fun translate(text: String, capitals: Boolean): List<Cell?> = error("Indian braille requires a validated liblouis integration")
}
interface Encoder { fun encode(text: String, timing: Timing = Timing()): List<Segment> }
class BrailleEncoder(private val columns: Boolean = false, private val translator: BrailleTranslator = EnglishBraille) : Encoder {
    override fun encode(text: String, timing: Timing): List<Segment> = buildList {
        val u = timing.unit; val a = timing.amplitude
        for (cell in translator.translate(text)) {
            if (cell == null) { add(Segment(0, timing.word * u, 0)); continue }
            if (!columns) {
                add(Segment(timing.longRatio * u, timing.intra * u, a))
                for (dot in 1..6) {
                    val gap = if (dot == 6) timing.cell * u else timing.intra * u
                    add(if (dot in cell.dots) Segment(u, gap, a) else Segment(0, u + gap, 0))
                }
            } else for (row in 1..3) {
                val gap = if (row == 3) timing.cell * u else timing.symbol * u
                val left = row in cell.dots; val right = row + 3 in cell.dots
                when {
                    left && right -> { add(Segment(u, timing.intra * u, a)); add(Segment(u, gap, a)) }
                    left -> add(Segment(u, gap, a))
                    right -> add(Segment(timing.longRatio * u, gap, a))
                    else -> add(Segment(0, u + gap, 0))
                }
            }
        }
    }
}
object MorseEncoder : Encoder {
    val table = ("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,?:;!'/-()@=".toList()).zip(listOf(
        ".-","-...","-.-.","-..",".","..-.","--.","....","..",".---","-.-",".-..","--","-.","---",".--.","--.-",".-.","...","-","..-","...-",".--","-..-","-.--","--..",
        "-----",".----","..---","...--","....-",".....","-....","--...","---..","----.",".-.-.-","--..--","..--..","---...","-.-.-.","-.-.--",".----.","-..-.","-....-","-.--.","-.--.-",".--.-.","-...-")).toMap()
    override fun encode(text: String, timing: Timing): List<Segment> = buildList {
        val words = text.uppercase().split(Regex("\\s+")).map { w -> w.mapNotNull { table[it] } }.filter { it.isNotEmpty() }
        words.forEachIndexed { wi, word -> word.forEachIndexed { ci, code -> code.forEachIndexed { si, c ->
            val gap = when { si < code.lastIndex -> 1; ci < word.lastIndex -> 3; wi < words.lastIndex -> 7; else -> 3 }
            add(Segment((if (c == '.') 1 else 3) * timing.unit, gap * timing.unit, timing.amplitude))
        } } }
    }
}
object CountEncoder : Encoder {
    override fun encode(text: String, timing: Timing): List<Segment> = buildList {
        val groups = Regex("[0-9]+").findAll(text).map { it.value }.toList()
        groups.forEachIndexed { gi, group -> group.forEachIndexed { di, c ->
            val n = c.digitToInt(); val count = if (n == 0) 1 else n
            repeat(count) { index -> add(Segment((if (n == 0) 3 else 1) * timing.unit,
                if (index < count - 1) timing.unit else if (di == group.lastIndex && gi < groups.lastIndex) 1200 else 600, timing.amplitude)) }
        } }
    }
}
class CustomEncoder(val pattern: List<Segment>) : Encoder {
    init { require(pattern.isNotEmpty() && pattern.size <= 64 && pattern.all { it.onMs in 40..5000 && it.offMs in 0..5000 && it.amplitude in 1..255 }); require(pattern.sumOf { it.onMs + it.offMs } <= 60_000) }
    override fun encode(text: String, timing: Timing) = pattern.map { it.copy(amplitude = timing.amplitude) }
}
fun encoder(kind: Encoding, custom: List<Segment> = listOf(Segment(90, 180, 255), Segment(270, 450, 255))): Encoder = when(kind) {
    Encoding.BRAILLE_SERIAL -> BrailleEncoder(); Encoding.BRAILLE_COLUMNS -> BrailleEncoder(true)
    Encoding.MORSE -> MorseEncoder; Encoding.COUNT_CODE -> CountEncoder; Encoding.CUSTOM -> CustomEncoder(custom)
}
data class Waveform(val timings: LongArray, val amplitudes: IntArray)
fun waveform(segments: List<Segment>, amplitudeControl: Boolean): Waveform {
    val times = mutableListOf(0L); val amps = mutableListOf(0)
    segments.forEach { s ->
        if (s.onMs > 0) { times += s.onMs; amps += if (s.amplitude == 0) 0 else if (amplitudeControl) s.amplitude else -1 }
        if (s.offMs > 0) { times += s.offMs; amps += 0 }
    }
    return Waveform(times.toLongArray(), amps.toIntArray())
}
object Signatures {
    val names = listOf("single", "double", "triple", "heartbeat", "hum", "staccato", "rising", "falling")
    fun get(index: Int, amplitude: Int = 220): List<Segment> = when(index.coerceIn(0,7)) {
        0 -> listOf(Segment(180, 200, amplitude))
        1 -> List(2) { Segment(100, 160, amplitude) }
        2 -> List(3) { Segment(70, 130, amplitude) }
        3 -> listOf(Segment(100, 70, amplitude), Segment(200, 350, amplitude))
        4 -> listOf(Segment(700, 200, amplitude))
        5 -> List(5) { Segment(50, 90, amplitude) }
        6 -> listOf(Segment(60, 100, amplitude), Segment(120, 100, amplitude), Segment(240, 200, amplitude))
        else -> listOf(Segment(240, 100, amplitude), Segment(120, 100, amplitude), Segment(60, 200, amplitude))
    }
}
