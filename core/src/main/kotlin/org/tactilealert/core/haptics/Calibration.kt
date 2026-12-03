package org.tactilealert.core.haptics

/** Stateful, answer-blind calibration. Trials contain only signals; the UI never displays the answer. */
class Calibration(private val random: kotlin.random.Random = kotlin.random.Random.Default) {
    enum class Stage { DETECT, RATIO, GAP, INTENSITY, DONE }
    var stage = Stage.DETECT; private set
    var pulse = 160L; private set
    var ratio = 2; private set
    var gap = 1; private set
    var trials = 0; private set
    private var successes = 0
    private var reversals = 0
    private var lastDetected: Boolean? = null
    private var minimum = 160L
    private var chosenRatio = 4
    private var chosenGap = 3
    var answer = 0; private set
    private val ratioScores = mutableMapOf<Int, Int>()
    fun stimulus(): List<Segment> {
        if (stage == Stage.DETECT) return listOf(Segment(pulse, 500, 220))
        if (stage == Stage.INTENSITY) {
            val levels = listOf(60, 150, 255).shuffled(random); answer = levels.indexOf(255)
            return levels.map { Segment(minimum.coerceAtLeast(90), 800, it) }
        }
        answer = random.nextInt(2)
        val u = minimum.coerceAtLeast(40)
        val pair = if (stage == Stage.RATIO) listOf(u, u * ratio) else listOf(u, u)
        if (stage == Stage.RATIO) return (if(answer == 0) pair.reversed() else pair).map { Segment(it, 800, 220) }
        val gaps = if (answer == 0) listOf(gap * u * 2, gap * u) else listOf(gap * u, gap * u * 2)
        return gaps.flatMap { listOf(Segment(u, it, 220), Segment(u, 800, 220)) }
    }
    fun respond(response: Int): Boolean {
        val correct = if(stage == Stage.DETECT) response == 1 else response == answer
        trials++
        when(stage) {
            Stage.DETECT -> {
                if (lastDetected != null && lastDetected != correct) reversals++
                lastDetected = correct
                if (correct) minimum = pulse
                pulse = (pulse + if(correct) -20 else 20).coerceIn(40, 300)
                if (reversals >= 3 || trials >= 10 || correct && pulse == 40L) { stage=Stage.RATIO; trials=0 }
            }
            Stage.RATIO -> {
                if (correct) successes++
                if (trials == 3) { ratioScores[ratio] = successes; successes=0; trials=0
                    if (ratio < 4) ratio++ else { chosenRatio=ratioScores.entries.firstOrNull { it.value == 3 }?.key ?: 4; stage=Stage.GAP } }
            }
            Stage.GAP -> {
                if(correct) successes++
                if(trials >= 3) { if(successes == 3 || gap == 4) { chosenGap=gap; stage=Stage.INTENSITY }; gap++; trials=0; successes=0 }
            }
            Stage.INTENSITY -> { if(correct) successes++; if(trials >= 3) stage=Stage.DONE }
            Stage.DONE -> Unit
        }
        return correct
    }
    fun recommendation() = Timing(unit=(minimum + 20).coerceIn(40,300), intensity=if(successes>=2) 8 else 10, longRatio=chosenRatio, intra=chosenGap)
    fun recommendedEncoding() = if(chosenRatio <= 3) Encoding.BRAILLE_SERIAL else Encoding.COUNT_CODE
}
