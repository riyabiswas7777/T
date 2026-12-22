package ayx.whatsapp

/**
 * Har UI string ki translation table (Raju order 2026-12-22:
 * har ek text ki language change, kuch missing nahi).
 * Key = English text khud, value = us bhasha me wahi text.
 * Template wale text me %s placeholder hai. WhatsAyX naam
 * kahin translate nahi hua. Har bhasha alag file me hai
 * (LangStringsRu.kt aadi) — ek badi map method-too-large
 * error deti thi. Ye files generated hain, haath se mat badlo.
 */
object LangStrings {
    val STRINGS: Map<String, Map<String, String>> by lazy { mapOf(
        "ru" to LangStringsRu.build(),
        "es" to LangStringsEs.build(),
        "id" to LangStringsId.build(),
        "ar" to LangStringsAr.build(),
        "pl" to LangStringsPl.build(),
        "de" to LangStringsDe.build(),
        "fa" to LangStringsFa.build(),
        "pt" to LangStringsPt.build(),
        "hi" to LangStringsHi.build(),
        "ur" to LangStringsUr.build(),
        "bn" to LangStringsBn.build(),
        "tr" to LangStringsTr.build(),
        "fr" to LangStringsFr.build(),
        "it" to LangStringsIt.build(),
        "zh" to LangStringsZh.build(),
        "ro" to LangStringsRo.build(),
        "nl" to LangStringsNl.build(),
    ) }
}
