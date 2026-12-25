package com.example.domain.reflection

import com.example.domain.prayer.CalendarDate

enum class ReflectionFocusArea(val labelAr: String) {
    PRAYER("الصلاة والخشوع"),
    PATIENCE_ANGER("الهدوء وضبط الغضب"),
    RELATIONSHIPS("العلاقة مع الناس والأسرة"),
    KINDNESS_CHARITY("أعمال الخير ومساعدة الآخرين"),
    HABITS_TIME("تنظيم الوقت والعادات اليومية"),
    GENERAL("تحسين عام ليومي"),
}

data class ReflectionQuestion(
    val id: String,
    val textAr: String,
    val suggestedFocusArea: ReflectionFocusArea,
    val contentTypeLabelAr: String = "سؤال تأملي",
)

data class WeeklyReflectionSummary(
    val daysUsedInWeek: Int,
    val topFocusAreas: List<Pair<ReflectionFocusArea, Int>>,
    val nextWeekGoals: List<Pair<String, String>>, // (dateIso, goalText)
)

/**
 * Curated offline library of 22 calm, gentle, non-accusatory daily reflection prompts.
 * Every prompt is strictly framed as a personal reflective question ("سؤال تأملي")
 * and never judges the user's piety or acceptance of worship.
 */
object ReflectionQuestionCatalog {
    val allQuestions: List<ReflectionQuestion> = listOf(
        ReflectionQuestion(
            id = "ref_q01",
            textAr = "هل حافظت على صلاتك اليوم؟",
            suggestedFocusArea = ReflectionFocusArea.PRAYER,
        ),
        ReflectionQuestion(
            id = "ref_q02",
            textAr = "هل قصّرت في حق أحد؟",
            suggestedFocusArea = ReflectionFocusArea.RELATIONSHIPS,
        ),
        ReflectionQuestion(
            id = "ref_q03",
            textAr = "هل جرحت شخصًا بكلمة؟",
            suggestedFocusArea = ReflectionFocusArea.RELATIONSHIPS,
        ),
        ReflectionQuestion(
            id = "ref_q04",
            textAr = "هل ساعدت شخصًا محتاجًا؟",
            suggestedFocusArea = ReflectionFocusArea.KINDNESS_CHARITY,
        ),
        ReflectionQuestion(
            id = "ref_q05",
            textAr = "هل استطعت التحكم في غضبك؟",
            suggestedFocusArea = ReflectionFocusArea.PATIENCE_ANGER,
        ),
        ReflectionQuestion(
            id = "ref_q06",
            textAr = "هل فعلت خيرًا دون انتظار مقابل؟",
            suggestedFocusArea = ReflectionFocusArea.KINDNESS_CHARITY,
        ),
        ReflectionQuestion(
            id = "ref_q07",
            textAr = "ما الشيء الذي تتمنى تحسينه غدًا؟",
            suggestedFocusArea = ReflectionFocusArea.GENERAL,
        ),
        ReflectionQuestion(
            id = "ref_q08",
            textAr = "ما اللحظة التي شعرت فيها بالسكينة أو الامتنان اليوم؟",
            suggestedFocusArea = ReflectionFocusArea.PRAYER,
        ),
        ReflectionQuestion(
            id = "ref_q09",
            textAr = "كيف كانت نبرة حديثك مع أقرب الناس إليك اليوم؟",
            suggestedFocusArea = ReflectionFocusArea.RELATIONSHIPS,
        ),
        ReflectionQuestion(
            id = "ref_q10",
            textAr = "هل منحت وقتك اليوم لما ينفعك فعلًا؟",
            suggestedFocusArea = ReflectionFocusArea.HABITS_TIME,
        ),
        ReflectionQuestion(
            id = "ref_q11",
            textAr = "هل هناك موقف تعاملت معه بصبر وتفخر بهدوئك فيه؟",
            suggestedFocusArea = ReflectionFocusArea.PATIENCE_ANGER,
        ),
        ReflectionQuestion(
            id = "ref_q12",
            textAr = "من الشخص الذي يستحق منك كلمة شكر أو رسالة لطيفة غدًا؟",
            suggestedFocusArea = ReflectionFocusArea.RELATIONSHIPS,
        ),
        ReflectionQuestion(
            id = "ref_q13",
            textAr = "ما العادة الصغيرة التي تود الاستمرار عليها هذا الأسبوع؟",
            suggestedFocusArea = ReflectionFocusArea.HABITS_TIME,
        ),
        ReflectionQuestion(
            id = "ref_q14",
            textAr = "هل وجدت وقتًا هادئًا للذكر أو قراءة شيء من القرآن اليوم؟",
            suggestedFocusArea = ReflectionFocusArea.PRAYER,
        ),
        ReflectionQuestion(
            id = "ref_q15",
            textAr = "هل هناك أمر يثقل صدرك يمكنك التسامح معه أو تركه بلطف؟",
            suggestedFocusArea = ReflectionFocusArea.PATIENCE_ANGER,
        ),
        ReflectionQuestion(
            id = "ref_q16",
            textAr = "ما أصغر خطوة عملية يمكنك البدء بها صباح الغد؟",
            suggestedFocusArea = ReflectionFocusArea.HABITS_TIME,
        ),
        ReflectionQuestion(
            id = "ref_q17",
            textAr = "هل التمست العذر لمن أخطأ في حقك اليوم أو خففت من حدة الحكم عليه؟",
            suggestedFocusArea = ReflectionFocusArea.PATIENCE_ANGER,
        ),
        ReflectionQuestion(
            id = "ref_q18",
            textAr = "ما النعمة البسيطة التي مرّت بك اليوم وتستحق أن تحمد الله عليها؟",
            suggestedFocusArea = ReflectionFocusArea.PRAYER,
        ),
        ReflectionQuestion(
            id = "ref_q19",
            textAr = "هل استمعت بإنصات حقيقي لشخص كان يحتاج أن يفضفض اليوم؟",
            suggestedFocusArea = ReflectionFocusArea.RELATIONSHIPS,
        ),
        ReflectionQuestion(
            id = "ref_q20",
            textAr = "ما اللفتة اللطيفة أو الخدمة اليسيرة التي يمكنك تقديمها غدًا دون عناء؟",
            suggestedFocusArea = ReflectionFocusArea.KINDNESS_CHARITY,
        ),
        ReflectionQuestion(
            id = "ref_q21",
            textAr = "ما أكثر ما شتّت تركيزك اليوم، وكيف يمكنك تقليله بلطف غدًا؟",
            suggestedFocusArea = ReflectionFocusArea.HABITS_TIME,
        ),
        ReflectionQuestion(
            id = "ref_q22",
            textAr = "لو أعدت عيش اليوم بهدوء أكبر، ما الموقف الواحد الذي كنت ستغير ردة فعلك فيه؟",
            suggestedFocusArea = ReflectionFocusArea.GENERAL,
        ),
    )

    private val byId: Map<String, ReflectionQuestion> = allQuestions.associateBy { it.id }

    fun findById(id: String): ReflectionQuestion? = byId[id]

    /**
     * Deterministically selects one calm question for a given date without repeating adjacent days,
     * including across month and year boundaries.
     */
    fun defaultForDate(dateIso: String): ReflectionQuestion {
        val parsed = CalendarDate.tryParseIso(dateIso)
        val index = if (parsed != null) {
            Math.floorMod(parsed.toJulianDayNumber(), allQuestions.size.toLong()).toInt()
        } else {
            val hash = dateIso.fold(0) { acc, ch -> (acc * 31 + ch.code) and 0x7FFFFFFF }
            hash % allQuestions.size
        }
        return allQuestions[index]
    }

    /**
     * Returns the next question in the library different from [currentId].
     */
    fun nextAfter(currentId: String): ReflectionQuestion {
        val idx = allQuestions.indexOfFirst { it.id == currentId }
        val nextIdx = if (idx < 0) 0 else (idx + 1) % allQuestions.size
        return allQuestions[nextIdx]
    }
}
