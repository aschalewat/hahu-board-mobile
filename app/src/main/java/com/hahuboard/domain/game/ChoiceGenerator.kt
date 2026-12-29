package com.hahuboard.domain.game

import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.FidelChart
import kotlin.random.Random

/** Builds the multiple-choice options for a letter: the right sound plus look-alike distractors. */
object ChoiceGenerator {

    /**
     * Returns [count] distinct sound keys in random order, one of which is the target's.
     * Distractors come from letters of the same consonant family or vowel order first, because those
     * are the ones learners confuse, then from the rest of the pool, then from the whole chart.
     */
    fun choices(target: Fidel, pool: List<Fidel>, count: Int, random: Random): List<String> {
        require(count >= 2) { "need at least two choices" }
        val keys = LinkedHashSet<String>()
        keys.add(target.soundKey)

        val similar = ArrayList<Fidel>()
        val others = ArrayList<Fidel>()
        for (f in pool) {
            if (f.soundKey == target.soundKey) continue
            val sameFamily = f.block == target.block && f.row == target.row
            if (sameFamily || f.order == target.order) similar.add(f) else others.add(f)
        }
        val similarShuffled = similar.shuffled(random)
        val othersShuffled = others.shuffled(random)

        val similarWanted = maxOf(1, (count - 1) / 2)
        for (f in similarShuffled) {
            if (keys.size > similarWanted) break
            keys.add(f.soundKey)
        }
        for (f in othersShuffled) {
            if (keys.size >= count) break
            keys.add(f.soundKey)
        }
        for (f in similarShuffled) {
            if (keys.size >= count) break
            keys.add(f.soundKey)
        }
        for (f in FidelChart.all().shuffled(random)) {
            if (keys.size >= count) break
            keys.add(f.soundKey)
        }
        return keys.toList().shuffled(random)
    }
}
