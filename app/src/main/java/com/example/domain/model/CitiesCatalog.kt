package com.example.domain.model

object CitiesCatalog {
    val allCities: List<CityInfo> = listOf(
        CityInfo("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, 277.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityInfo("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6112, 608.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityInfo("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, 612.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityInfo("jeddah", "جدة", "السعودية", 21.4858, 39.1925, 12.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityInfo("dammam", "الدمام", "السعودية", 26.4207, 50.0888, 10.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityInfo("cairo", "القاهرة", "مصر", 30.0444, 31.2357, 23.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, 5.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("giza", "الجيزة", "مصر", 30.0131, 31.2089, 19.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("mansoura", "المنصورة", "مصر", 31.0409, 31.3785, 15.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("aswan", "أسوان", "مصر", 24.0889, 32.8998, 85.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("dubai", "دبي", "الإمارات", 25.2048, 55.2708, 5.0, "Asia/Dubai", CalculationMethod.DUBAI),
        CityInfo("abudhabi", "أبوظبي", "الإمارات", 24.4539, 54.3773, 6.0, "Asia/Dubai", CalculationMethod.DUBAI),
        CityInfo("doha", "الدوحة", "قطر", 25.2854, 51.5310, 10.0, "Asia/Qatar", CalculationMethod.QATAR),
        CityInfo("kuwait", "مدينة الكويت", "الكويت", 29.3759, 47.9774, 16.0, "Asia/Kuwait", CalculationMethod.KUWAIT),
        CityInfo("manama", "المنامة", "البحرين", 26.2285, 50.5860, 10.0, "Asia/Bahrain", CalculationMethod.UMM_AL_QURA),
        CityInfo("muscat", "مسقط", "عُمان", 23.5880, 58.3829, 69.0, "Asia/Muscat", CalculationMethod.UMM_AL_QURA),
        CityInfo("amman", "عمّان", "الأردن", 31.9454, 35.9284, 773.0, "Asia/Amman", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("jerusalem", "القدس", "فلسطين", 31.7683, 35.2137, 754.0, "Asia/Jerusalem", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("beirut", "بيروت", "لبنان", 33.8938, 35.5018, 40.0, "Asia/Beirut", CalculationMethod.EGYPTIAN),
        CityInfo("damascus", "دمشق", "سوريا", 33.5138, 36.2765, 680.0, "Asia/Damascus", CalculationMethod.EGYPTIAN),
        CityInfo("baghdad", "بغداد", "العراق", 33.3152, 44.3661, 34.0, "Asia/Baghdad", CalculationMethod.EGYPTIAN),
        CityInfo("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, 2250.0, "Asia/Aden", CalculationMethod.UMM_AL_QURA),
        CityInfo("khartoum", "الخرطوم", "السودان", 15.5007, 32.5599, 381.0, "Africa/Khartoum", CalculationMethod.EGYPTIAN),
        CityInfo("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, 27.0, "Africa/Casablanca", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("rabat", "الرباط", "المغرب", 34.0209, -6.8416, 53.0, "Africa/Casablanca", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, 120.0, "Africa/Algiers", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("tunis", "تونس", "تونس", 36.8065, 10.1815, 4.0, "Africa/Tunis", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("tripoli", "طرابلس", "ليبيا", 32.8872, 13.1913, 81.0, "Africa/Tripoli", CalculationMethod.EGYPTIAN),
        CityInfo("nouakchott", "نواكشوط", "موريتانيا", 18.0735, -15.9582, 7.0, "Africa/Nouakchott", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, 40.0, "Europe/Istanbul", CalculationMethod.TURKEY),
        CityInfo("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, 11.0, "Europe/London", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("paris", "باريس", "فرنسا", 48.8566, 2.3522, 35.0, "Europe/Paris", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("berlin", "برلين", "ألمانيا", 52.5200, 13.4050, 34.0, "Europe/Berlin", CalculationMethod.MUSLIM_WORLD_LEAGUE),
        CityInfo("newyork", "نيويورك", "الولايات المتحدة", 40.7128, -74.0060, 10.0, "America/New_York", CalculationMethod.ISNA),
        CityInfo("toronto", "تورونتو", "كندا", 43.6532, -79.3832, 76.0, "America/Toronto", CalculationMethod.ISNA),
        CityInfo("kualalumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, 66.0, "Asia/Kuala_Lumpur", CalculationMethod.SINGAPORE),
        CityInfo("jakarta", "جاكرتا", "إندونيسيا", -6.2088, 106.8456, 8.0, "Asia/Jakarta", CalculationMethod.SINGAPORE),
        CityInfo("karachi", "كراتشي", "باكستان", 24.8607, 67.0011, 8.0, "Asia/Karachi", CalculationMethod.KARACHI),
        CityInfo("sydney", "سيدني", "أستراليا", -33.8688, 151.2093, 19.0, "Australia/Sydney", CalculationMethod.MUSLIM_WORLD_LEAGUE),

        // --- أحياء ومناطق القاهرة ---
        CityInfo("cairo_first_settlement", "التجمع الأول", "مصر", 30.0496, 31.4383, 210.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_third_settlement", "التجمع الثالث", "مصر", 29.9922, 31.4335, 225.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_fifth_settlement", "التجمع الخامس", "مصر", 30.0074, 31.4913, 240.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_nasr_city", "مدينة نصر", "مصر", 30.0511, 31.3656, 110.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_maadi", "المعادي", "مصر", 29.9602, 31.2569, 32.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_zamalek", "الزمالك", "مصر", 30.0609, 31.2197, 21.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_heliopolis", "مصر الجديدة", "مصر", 30.0866, 31.3225, 58.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_shubra", "شبرا", "مصر", 30.0826, 31.2449, 22.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_helwan", "حلوان", "مصر", 29.8414, 31.3008, 46.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_shorouk", "الشروق", "مصر", 30.1218, 31.6060, 215.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_rehab", "الرحاب", "مصر", 30.0609, 31.4945, 220.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_mokattam", "المقطم", "مصر", 30.0156, 31.2981, 180.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_obour", "العبور", "مصر", 30.2283, 31.4799, 105.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_badr", "مدينة بدر", "مصر", 30.1380, 31.7155, 210.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),
        CityInfo("cairo_new_capital", "العاصمة الإدارية", "مصر", 30.0131, 31.7376, 285.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القاهرة"),

        // --- أحياء ومناطق الإسكندرية ---
        CityInfo("alex_smouha", "سموحة", "مصر", 31.2156, 29.9420, 8.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_miami", "ميامي", "مصر", 31.2653, 29.9886, 6.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_agami", "العجمي", "مصر", 31.0956, 29.7606, 9.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_borg_el_arab", "برج العرب", "مصر", 30.8962, 29.5750, 42.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_sidi_gaber", "سيدي جابر", "مصر", 31.2206, 29.9410, 7.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_montaza", "المنتزه", "مصر", 31.2886, 30.0159, 6.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),
        CityInfo("alex_stanley", "ستانلي", "مصر", 31.2356, 29.9489, 5.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الإسكندرية"),

        // --- أحياء ومناطق الجيزة ---
        CityInfo("giza_6_october", "6 أكتوبر", "مصر", 29.9285, 30.9188, 170.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_sheikh_zayed", "الشيخ زايد", "مصر", 30.0444, 30.9766, 155.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_dokki", "الدقي", "مصر", 30.0385, 31.2121, 21.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_mohandessin", "المهندسين", "مصر", 30.0609, 31.2011, 21.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_haram", "الهرم", "مصر", 29.9870, 31.1325, 28.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_faisal", "فيصل", "مصر", 30.0078, 31.1745, 24.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),
        CityInfo("giza_hadayek_ahram", "حدائق الأهرام", "مصر", 29.9692, 31.0942, 65.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الجيزة"),

        // --- محافظات ومدن مصرية أخرى ---
        CityInfo("egypt_tanta", "طنطا", "مصر", 30.7865, 31.0004, 14.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الغربية"),
        CityInfo("egypt_mahalla", "المحلة الكبرى", "مصر", 30.9706, 31.1669, 13.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الغربية"),
        CityInfo("egypt_zagazig", "الزقازيق", "مصر", 30.5877, 31.5020, 13.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الشرقية"),
        CityInfo("egypt_10th_ramadan", "العاشر من رمضان", "مصر", 30.3065, 31.7414, 118.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "الشرقية"),
        CityInfo("egypt_banha", "بنها", "مصر", 30.4660, 31.1848, 15.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القليوبية"),
        CityInfo("egypt_shubra_kheima", "شبرا الخيمة", "مصر", 30.1286, 31.2422, 18.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "القليوبية"),
        CityInfo("egypt_portsaid", "بورسعيد", "مصر", 31.2653, 32.3019, 3.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_ismailia", "الإسماعيلية", "مصر", 30.5965, 32.2715, 13.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_suez", "السويس", "مصر", 29.9668, 32.5498, 10.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_damietta", "دمياط", "مصر", 31.4175, 31.8144, 4.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_damanhur", "دمنهور", "مصر", 31.0341, 30.4682, 8.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "البحيرة"),
        CityInfo("egypt_kafr_sheikh", "كفر الشيخ", "مصر", 31.1107, 30.9388, 10.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_shibin_kom", "شبين الكوم", "مصر", 30.5503, 31.0106, 15.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "المنوفية"),
        CityInfo("egypt_faiyum", "الفيوم", "مصر", 29.3084, 30.8428, 25.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_beni_suef", "بني سويف", "مصر", 29.0661, 31.0994, 32.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_minya", "المنيا", "مصر", 28.1099, 30.7503, 44.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_assiut", "أسيوط", "مصر", 27.1809, 31.1837, 56.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_sohag", "سوهاج", "مصر", 26.5569, 31.6948, 63.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_qena", "قنا", "مصر", 26.1551, 32.7160, 74.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_luxor", "الأقصر", "مصر", 25.6872, 32.6396, 82.0, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityInfo("egypt_hurghada", "الغردقة", "مصر", 27.2579, 33.8116, 14.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "البحر الأحمر"),
        CityInfo("egypt_sharm_el_sheikh", "شرم الشيخ", "مصر", 27.9158, 34.3300, 35.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "جنوب سيناء"),
        CityInfo("egypt_marsa_matrouh", "مرسى مطروح", "مصر", 31.3543, 27.2373, 18.0, "Africa/Cairo", CalculationMethod.EGYPTIAN, "مطروح"),

        // --- أحياء ومناطق في مدن عربية كبرى ---
        CityInfo("riyadh_olaya", "العليا", "السعودية", 24.6949, 46.6844, 615.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "الرياض"),
        CityInfo("riyadh_narjis", "النرجس", "السعودية", 24.8414, 46.6373, 625.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "الرياض"),
        CityInfo("riyadh_malaz", "الملز", "السعودية", 24.6660, 46.7370, 598.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "الرياض"),
        CityInfo("riyadh_suwaidi", "السويدي", "السعودية", 24.5931, 46.6789, 608.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "الرياض"),
        CityInfo("jeddah_obhur", "أبحر الشمالية", "السعودية", 21.7510, 39.0920, 8.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "جدة"),
        CityInfo("jeddah_hamra", "الحمراء", "السعودية", 21.5227, 39.1628, 10.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "جدة"),
        CityInfo("jeddah_salamah", "السلامة", "السعودية", 21.5844, 39.1489, 14.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "جدة"),
        CityInfo("makkah_aziziyah", "العزيزية", "السعودية", 21.4046, 39.8733, 295.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "مكة المكرمة"),
        CityInfo("makkah_sharai", "الشرائع", "السعودية", 21.4712, 39.9612, 330.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "مكة المكرمة"),
        CityInfo("madinah_quba", "قباء", "السعودية", 24.4393, 39.6173, 614.0, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "المدينة المنورة"),
        CityInfo("dubai_deira", "ديرة", "الإمارات", 25.2712, 55.3273, 5.0, "Asia/Dubai", CalculationMethod.DUBAI, "دبي"),
        CityInfo("dubai_jumeirah", "جميرا", "الإمارات", 25.1975, 55.2439, 5.0, "Asia/Dubai", CalculationMethod.DUBAI, "دبي"),
        CityInfo("dubai_marina", "دبي مارينا", "الإمارات", 25.0805, 55.1403, 6.0, "Asia/Dubai", CalculationMethod.DUBAI, "دبي"),
        CityInfo("amman_abdoun", "عبدون", "الأردن", 31.9469, 35.8878, 860.0, "Asia/Amman", CalculationMethod.MUSLIM_WORLD_LEAGUE, "عمّان"),
        CityInfo("amman_sweileh", "صويلح", "الأردن", 32.0235, 35.8424, 980.0, "Asia/Amman", CalculationMethod.MUSLIM_WORLD_LEAGUE, "عمّان"),
    )

    fun findById(id: String): CityInfo? = allCities.firstOrNull { it.id == id }

    fun search(query: String): List<CityInfo> {
        val normalizedQuery = normalizeArabic(query)
        if (normalizedQuery.isEmpty()) return allCities
        return allCities.filter { city ->
            normalizeArabic(city.nameAr).contains(normalizedQuery, ignoreCase = true) ||
                normalizeArabic(city.countryAr).contains(normalizedQuery, ignoreCase = true) ||
                (city.governorateAr != null &&
                    normalizeArabic(city.governorateAr).contains(normalizedQuery, ignoreCase = true))
        }
    }

    fun normalizeArabic(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                // Arabic diacritics (harakat, shadda, sukun, tanwin, superscript alif) & tatweel
                in '\u064B'..'\u065F', '\u0670', '\u0640' -> continue
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
