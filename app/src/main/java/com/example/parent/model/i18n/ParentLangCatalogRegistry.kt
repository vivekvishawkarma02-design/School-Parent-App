package com.example.parent.model.i18n

import com.example.parent.model.ParentRegionalLanguageRegistry

/**
 * Runtime 13-language translation lookup registry for Parent App Kotlin UI strings & templates.
 */
object ParentLangCatalogRegistry {

    private val pairMaps = HashMap<String, Map<String, String>>(16)
    private val enMaps = HashMap<String, Map<String, String>>(16)
    private val loaded = HashSet<String>(16)

    @Synchronized
    private fun ensureLoaded(code: String) {
        if (code in loaded) return
        loaded.add(code)
        val raw = loadGeneratedParentLangPack(code)
        if (raw.isEmpty()) return
        pairMaps[code] = raw
        val byEn = HashMap<String, String>(raw.size)
        for ((k, v) in raw) {
            val sep = k.indexOf("|||")
            if (sep > 0 && v.isNotBlank()) {
                byEn.putIfAbsent(k.substring(0, sep), v)
            }
        }
        enMaps[code] = byEn
    }

    fun translate(langCode: String, hindi: String, english: String): String {
        val code = ParentRegionalLanguageRegistry.normalizeCode(langCode)
        if (code == "en") return english
        if (code == "hi") return hindi
        ParentModulesTranslations.lookup(code, english)?.let { if (it.isNotBlank()) return it }
        ParentRemainingTranslations.lookup(code, english)?.let { if (it.isNotBlank()) return it }
        ensureLoaded(code)
        pairMaps[code]?.get("$english|||$hindi")?.let { if (it.isNotBlank()) return it }
        enMaps[code]?.get(english)?.let { if (it.isNotBlank()) return it }
        return english
    }
}

fun parentUiStr(isHindi: Boolean, hindi: String, english: String): String {
    val active = ParentRegionalLanguageRegistry.activeLanguageCode.value
    return when {
        active == "en" -> if (isHindi) hindi else english
        active == "hi" -> hindi
        else -> ParentLangCatalogRegistry.translate(active, hindi, english)
    }
}

fun parentUiFmt(isHindi: Boolean, hindiTpl: String, englishTpl: String, vararg args: Any?): String {
    var s = parentUiStr(isHindi, hindiTpl, englishTpl)
    for (i in args.indices) {
        s = s.replace("{$i}", args[i]?.toString().orEmpty())
    }
    return s
}

/** Picks dynamic Firestore bilingual fields without blanking out when one language is absent. */
fun localizedField(isHindi: Boolean, hi: String?, en: String?): String {
    val cleanHi = hi?.trim().orEmpty()
    val cleanEn = en?.trim().orEmpty()
    return if (isHindi) cleanHi.ifBlank { cleanEn } else cleanEn.ifBlank { cleanHi }
}
