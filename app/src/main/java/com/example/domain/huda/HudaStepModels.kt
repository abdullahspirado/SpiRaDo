package com.example.domain.huda

enum class HudaCommitmentLevel(
    val dailyCount: Int,
    val labelAr: String,
    val descriptionAr: String,
) {
    LIGHT(
        dailyCount = 1,
        labelAr = "خفيف",
        descriptionAr = "خطوة واحدة يوميًا لبداية هادئة ومستمرة",
    ),
    MEDIUM(
        dailyCount = 2,
        labelAr = "متوسط",
        descriptionAr = "خطوتان يوميًا بتوازن لطيف بين الجوانب المختلفة",
    ),
    INTENSIVE(
        dailyCount = 3,
        labelAr = "مكثف",
        descriptionAr = "٣ خطوات يوميًا متنوعة للارتقاء المستمر",
    ),
}

enum class HudaStepCategory(
    val labelAr: String,
    val shortLabelAr: String,
) {
    FAITH("خطوات إيمانية", "إيمانية"),
    ETHICS("خطوات أخلاقية", "أخلاقية"),
    SOCIAL("خطوات اجتماعية", "اجتماعية"),
    CHARITY("أعمال الخير", "أعمال الخير"),
    HABITS("تحسين العادات الشخصية", "العادات الشخصية"),
}

enum class HudaStepStatus(val labelAr: String) {
    PENDING("قيد التنفيذ"),
    COMPLETED("تم التنفيذ"),
    POSTPONED("مؤجلة للغد"),
    SKIPPED("متجاوزة بهدوء"),
}

data class HudaStepDefinition(
    val id: String,
    val category: HudaStepCategory,
    val titleAr: String,
    val descriptionAr: String,
    val contentTypeLabelAr: String = "اقتراح سلوكي عملي",
)

data class HudaProgressSummary(
    val totalCompletedAllTime: Int,
    val todayCompleted: Int,
    val todayActiveTotal: Int,
    val weeklyCompleted: Int,
    val weeklyTotal: Int,
    val weeklyPercent: Int,
    val monthlyCompleted: Int,
    val monthlyTotal: Int,
    val monthlyPercent: Int,
    val encouragementAr: String,
)

/**
 * Curated, pre-reviewed offline library of practical everyday steps across 5 categories.
 * Every item is explicitly framed as a practical behavioral suggestion ("اقتراح سلوكي عملي")
 * requiring no financial means or special circumstances, with zero fabricated religious texts.
 */
object HudaStepCatalog {
    val allSteps: List<HudaStepDefinition> = listOf(
        // --- 1. خطوات إيمانية (FAITH) ---
        HudaStepDefinition(
            id = "faith_01",
            category = HudaStepCategory.FAITH,
            titleAr = "تلاوة صفحة واحدة بتمهّل وتدبّر",
            descriptionAr = "اختر صفحة من المصحف واقرأها بهدوء تام مع استشعار معانيها دون استعجال.",
        ),
        HudaStepDefinition(
            id = "faith_02",
            category = HudaStepCategory.FAITH,
            titleAr = "دقيقتان للذكر الهادئ بعد صلاة مكتوبة",
            descriptionAr = "امنح نفسك دقيقتين بعد إحدى الصلوات اليوم للجلوس بسكينة والانشغال بالذكر قبل النهوض.",
        ),
        HudaStepDefinition(
            id = "faith_03",
            category = HudaStepCategory.FAITH,
            titleAr = "تخصيص دعاء صادق لمن تحب في ظهر الغيب",
            descriptionAr = "اذكر ثلاثة أشخاص من أهلك أو أصدقائك أو من يمر بضيق وادعُ لهم بخير صادق.",
        ),
        HudaStepDefinition(
            id = "faith_04",
            category = HudaStepCategory.FAITH,
            titleAr = "الاستعداد المبكر لصلاة واحدة اليوم",
            descriptionAr = "توضأ قبل الأذان بخمس دقائق لصلاة تختارها لتبدأها بحضور قلب وطمأنينة.",
        ),
        HudaStepDefinition(
            id = "faith_05",
            category = HudaStepCategory.FAITH,
            titleAr = "شكر الله على ثلاث نعم يومية معتادة",
            descriptionAr = "توقّف لحظة لتتأمل ثلاث نعم حاضرة في يومك وتحمد الله عليها بقلب ممتن.",
        ),
        HudaStepDefinition(
            id = "faith_06",
            category = HudaStepCategory.FAITH,
            titleAr = "المحافظة على أذكار الصباح أو المساء",
            descriptionAr = "اختر وقتًا ثابتًا اليوم لقراءة ما تيسّر لك من الأذكار اليومية بطمأنينة.",
        ),

        // --- 2. خطوات أخلاقية (ETHICS) ---
        HudaStepDefinition(
            id = "ethics_01",
            category = HudaStepCategory.ETHICS,
            titleAr = "التوقف عشر ثوانٍ قبل الرد عند الانزعاج",
            descriptionAr = "إذا شعرت بالضيق أو الغضب اليوم، تنفّس بهدوء وأجّل ردّك عشر ثوانٍ لتختار كلمة ألطف.",
        ),
        HudaStepDefinition(
            id = "ethics_02",
            category = HudaStepCategory.ETHICS,
            titleAr = "صيام اللسان عن الغيبة اليوم",
            descriptionAr = "إذا ذُكر غائب في حديث، غيّر المسار بلطف أو اذكر عنه خيرًا تعرفه.",
        ),
        HudaStepDefinition(
            id = "ethics_03",
            category = HudaStepCategory.ETHICS,
            titleAr = "العفو عن هفوة بسيطة من أحدهم",
            descriptionAr = "تجاوز عن خطأ غير مقصود صدر بحقك اليوم، واختَر راحة قلبك وحسن الظن.",
        ),
        HudaStepDefinition(
            id = "ethics_04",
            category = HudaStepCategory.ETHICS,
            titleAr = "تحرّي الصدق الكامل حتى في الأعذار الصغيرة",
            descriptionAr = "راقب عباراتك اليوم وتجنب المبالغة أو التبريرات غير الدقيقة في مواقفك اليومية.",
        ),
        HudaStepDefinition(
            id = "ethics_05",
            category = HudaStepCategory.ETHICS,
            titleAr = "الإنصات باهتمام دون مقاطعة",
            descriptionAr = "في حوار واحد على الأقل اليوم، أنصت للمتحدث حتى ينهي كلامه كاملًا باحترام واهتمام.",
        ),
        HudaStepDefinition(
            id = "ethics_06",
            category = HudaStepCategory.ETHICS,
            titleAr = "التحلي بالصبر في موقف انتظار يومي",
            descriptionAr = "استثمر لحظة انتظار في الطريق أو العمل بالهدوء أو الذكر بدل التذمر والاستعجال.",
        ),

        // --- 3. خطوات اجتماعية (SOCIAL) ---
        HudaStepDefinition(
            id = "social_01",
            category = HudaStepCategory.SOCIAL,
            titleAr = "رسالة اطمئنان دافئة لأحد الأقارب",
            descriptionAr = "تواصل برسالة قصيرة أو اتصال لطيف مع قريب لم تتحدث معه منذ فترة للاطمئنان عليه.",
        ),
        HudaStepDefinition(
            id = "social_02",
            category = HudaStepCategory.SOCIAL,
            titleAr = "مبادرة برّ ولطف نحو الوالدين أو كبار العائلة",
            descriptionAr = "اسأل عن حالهما أو قدّم خدمة بسيطة تدخل السرور على قلبيهما اليوم، أو ادعُ لهما.",
        ),
        HudaStepDefinition(
            id = "social_03",
            category = HudaStepCategory.SOCIAL,
            titleAr = "شكر شخص يؤدي عمله بصمت",
            descriptionAr = "وجّه كلمة شكر صادقة ومبتسمة لشخص يخدمك في المنزل أو العمل أو الطريق.",
        ),
        HudaStepDefinition(
            id = "social_04",
            category = HudaStepCategory.SOCIAL,
            titleAr = "الابتسامة وإلقاء السلام بحرارة",
            descriptionAr = "بادر بالسلام والابتسامة الهادئة مع من تلتقي بهم اليوم من أسرتك أو زملائك.",
        ),
        HudaStepDefinition(
            id = "social_05",
            category = HudaStepCategory.SOCIAL,
            titleAr = "كلمة تقدير صادقة لأحد أفراد أسرتك",
            descriptionAr = "عبّر بوضوح لشخص قريب منك عن صفة جميلة أو جهد تقدّره فيه.",
        ),
        HudaStepDefinition(
            id = "social_06",
            category = HudaStepCategory.SOCIAL,
            titleAr = "الاطمئنان على صديق يمر بفترة انشغال أو تعب",
            descriptionAr = "أرسل رسالة قصيرة تُشعره بأنك تتذكره بخير دون أن تُثقل عليه برد طويل.",
        ),

        // --- 4. أعمال الخير (CHARITY) ---
        HudaStepDefinition(
            id = "charity_01",
            category = HudaStepCategory.CHARITY,
            titleAr = "مساعدة عملية ميسّرة لأحد من حولك",
            descriptionAr = "خفّف عبئًا بسيطًا عن فرد في المنزل أو زميل في العمل دون أن يُطلب منك.",
        ),
        HudaStepDefinition(
            id = "charity_02",
            category = HudaStepCategory.CHARITY,
            titleAr = "إماطة أذى أو ترتيب مكان مشترك",
            descriptionAr = "أزل شيئًا يعيق الطريق أو رتّب مساحة مشتركة تترك المكان أفضل مما وجدته.",
        ),
        HudaStepDefinition(
            id = "charity_03",
            category = HudaStepCategory.CHARITY,
            titleAr = "إدخال السرور على قلب طفل أو مسنّ",
            descriptionAr = "خصّص بضع دقائق لمحادثة لطيفة أو تشجيع يبهج قلب شخص قريب منك.",
        ),
        HudaStepDefinition(
            id = "charity_04",
            category = HudaStepCategory.CHARITY,
            titleAr = "تخصيص صدقة يسيرة أو نافعة مما تيسّر",
            descriptionAr = "ساهم بخير يسير حسب استطاعتك — ولو بكلمة طيبة أو مشاركة نافعة أو عون معنوي.",
        ),
        HudaStepDefinition(
            id = "charity_05",
            category = HudaStepCategory.CHARITY,
            titleAr = "تقديم معلومة أو نصيحة نافعة لمن يحتاجها",
            descriptionAr = "ساعد شخصًا في أمر تتقنه بوقت قصير وبلطف دون انتظار مقابل.",
        ),
        HudaStepDefinition(
            id = "charity_06",
            category = HudaStepCategory.CHARITY,
            titleAr = "الرفق بالكائنات وحسن التعامل مع البيئة",
            descriptionAr = "وفّر ماءً لطائر أو نبتة، أو تجنّب الإسراف في الماء والطعام طوال اليوم.",
        ),

        // --- 5. تحسين العادات الشخصية (HABITS) ---
        HudaStepDefinition(
            id = "habits_01",
            category = HudaStepCategory.HABITS,
            titleAr = "كتابة أهم ثلاث أولويات قبل الانشغال بالهاتف",
            descriptionAr = "حدّد ثلاث مهام واضحة ليومك لتمنح وقتك بركةً وتركيزًا أكبر.",
        ),
        HudaStepDefinition(
            id = "habits_02",
            category = HudaStepCategory.HABITS,
            titleAr = "نصف ساعة هادئة بعيدًا عن الشاشات",
            descriptionAr = "أبعد الهاتف لمدة ثلاثين دقيقة اليوم واقضِها في القراءة أو الجلوس مع أهلك أو التأمل.",
        ),
        HudaStepDefinition(
            id = "habits_03",
            category = HudaStepCategory.HABITS,
            titleAr = "ترتيب ركن واحد في غرفتك أو مكتبك",
            descriptionAr = "خصّص خمس دقائق لتنظيم مساحة صغيرة حولك لتمنح ذهنك صفاءً وهدوءًا.",
        ),
        HudaStepDefinition(
            id = "habits_04",
            category = HudaStepCategory.HABITS,
            titleAr = "تقليل عادة تشتّت وقتك اليوم",
            descriptionAr = "لاحظ عادة صغيرة تستهلك وقتك دون فائدة، وقلّلها بمقدار يسير اليوم بخطوة واقعية.",
        ),
        HudaStepDefinition(
            id = "habits_05",
            category = HudaStepCategory.HABITS,
            titleAr = "الاستعداد لنوم هادئ ومبكر نسبيًا",
            descriptionAr = "أغلق المنبهات المشتّتة قبل النوم بخمس عشرة دقيقة لتستيقظ بنشاط لصلاة الفجر.",
        ),
        HudaStepDefinition(
            id = "habits_06",
            category = HudaStepCategory.HABITS,
            titleAr = "خمس دقائق لمراجعة يومك بهدوء",
            descriptionAr = "اجلس مع نفسك قبل نهاية اليوم لتشكر الله على ما تيسّر وتنوي خطوة أجمل لغدك.",
        ),
    )

    private val byId: Map<String, HudaStepDefinition> = allSteps.associateBy { it.id }

    fun findById(id: String): HudaStepDefinition? = byId[id]

    fun byCategory(category: HudaStepCategory): List<HudaStepDefinition> =
        allSteps.filter { it.category == category }
}
