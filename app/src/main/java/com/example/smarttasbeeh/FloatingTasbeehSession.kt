package com.example.smarttasbeeh

/**
 * Single dhikr entry displayed inside the floating tasbeeh auto-advancing group.
 */
data class FloatingTasbeehPhrase(
    val titleAr: String,
    val target: Int,
)

data class FloatingTasbeehTapResult(
    val goalReached: Boolean,
    val advancedToNext: Boolean,
    val groupCompleted: Boolean,
)

/**
 * Pure, testable session controller for the floating tasbeeh group:
 * - Every tap increments the current dhikr count toward its target.
 * - Reaching the exact target automatically advances to the next dhikr in the group with count = 0.
 * - Completing the last dhikr sets [isGroupCompleted] = true so the UI displays "خلصت أذكارك"
 *   with a restart button.
 */
class FloatingTasbeehSession(
    phrases: List<FloatingTasbeehPhrase>,
    initialIndex: Int = 0,
    initialCount: Int = 0,
    initialTargetOverride: Int? = null,
    initialGroupCompleted: Boolean = false,
) {
    val phrases: List<FloatingTasbeehPhrase> = if (phrases.isNotEmpty()) {
        phrases.map { it.copy(target = it.target.coerceAtLeast(1)) }
    } else {
        DEFAULT_PHRASES
    }

    var currentIndex: Int = initialIndex.coerceIn(0, this.phrases.lastIndex)
        private set

    var currentTarget: Int = (initialTargetOverride ?: this.phrases[currentIndex].target).coerceAtLeast(1)
        private set

    var isGroupCompleted: Boolean = initialGroupCompleted
        private set

    var currentCount: Int = if (initialGroupCompleted) {
        0
    } else {
        initialCount.coerceIn(0, (currentTarget - 1).coerceAtLeast(0))
    }
        private set

    val currentPhrase: FloatingTasbeehPhrase
        get() = phrases[currentIndex]

    val totalPhrases: Int
        get() = phrases.size

    fun onTap(): FloatingTasbeehTapResult {
        if (isGroupCompleted) {
            return FloatingTasbeehTapResult(
                goalReached = false,
                advancedToNext = false,
                groupCompleted = true,
            )
        }

        val nextCount = currentCount + 1
        if (nextCount >= currentTarget) {
            return if (currentIndex + 1 < phrases.size) {
                currentIndex += 1
                currentTarget = phrases[currentIndex].target
                currentCount = 0
                FloatingTasbeehTapResult(
                    goalReached = true,
                    advancedToNext = true,
                    groupCompleted = false,
                )
            } else {
                currentCount = 0
                isGroupCompleted = true
                FloatingTasbeehTapResult(
                    goalReached = true,
                    advancedToNext = false,
                    groupCompleted = true,
                )
            }
        }

        currentCount = nextCount
        return FloatingTasbeehTapResult(
            goalReached = false,
            advancedToNext = false,
            groupCompleted = false,
        )
    }

    fun resetCurrent() {
        isGroupCompleted = false
        currentCount = 0
    }

    fun setTarget(newTarget: Int) {
        currentTarget = newTarget.coerceAtLeast(1)
        if (currentCount >= currentTarget) {
            currentCount = 0
        }
    }

    fun restartGroup() {
        currentIndex = 0
        currentTarget = phrases[0].target
        currentCount = 0
        isGroupCompleted = false
    }

    companion object {
        val DEFAULT_PHRASES: List<FloatingTasbeehPhrase> = listOf(
            FloatingTasbeehPhrase("سبحان الله", 33),
            FloatingTasbeehPhrase("الحمد لله", 33),
            FloatingTasbeehPhrase("الله أكبر", 34),
            FloatingTasbeehPhrase("أستغفر الله", 33),
        )
    }
}
