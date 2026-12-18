package com.team1032.sehat5

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Rule 4 / COMPLIANCE §2 guard: no user-facing string may name a disease or claim to diagnose.
 * Scans every strings.xml (English and Hindi). The one allowed use is the disclaimer itself,
 * which says it is "not a diagnosis".
 */
class NoDiagnosisLanguageTest {
    private val banned = listOf(
        "diagnos", "dementia", "alzheimer", "depression", "depressed", "hearing loss", "deaf", "sarcopenia",
        "frailty", "disease", "disorder", "medical device", "clinically", "detects",
        "डिमेंशिया", "अल्ज़ाइमर", "अवसाद", "डिप्रेशन", "बहरापन", "बीमारी", "रोग", "बहरे",
    )
    // The disclaimer negates the word; that is the wording COMPLIANCE asks for.
    private val allowed = listOf("not a diagnosis", "निदान नहीं")

    @Test
    fun noDiagnosisWordsInAnyString() {
        // Every strings*.xml, e.g. Neerav's strings_sensing.xml too.
        val files = File("src/main/res").walkTopDown().filter { it.name.startsWith("strings") && it.extension == "xml" }.toList()
        assertTrue("no strings.xml found", files.isNotEmpty())
        val hits = files.flatMap { f ->
            Regex("<string[^>]*name=\"([^\"]+)\"[^>]*>(.*?)</string>|<item[^>]*>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
                .findAll(f.readText())
                .map { (it.groupValues[1].ifEmpty { "item" }) to (it.groupValues[2] + it.groupValues[3]) }
                .flatMap { (name, text) ->
                    var t = text.lowercase()
                    allowed.forEach { t = t.replace(it, "") }
                    banned.filter { it in t }.map { "${f.parentFile.name}/$name: '$it'" }
                }
                .toList()
        }
        assertTrue("Diagnosis language found:\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
