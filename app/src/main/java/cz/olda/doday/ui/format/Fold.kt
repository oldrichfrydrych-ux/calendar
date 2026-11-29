package cz.olda.doday.ui.format

import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")

/**
 * Accents stripped and folded to lower case, so "Zítra", "zitra" and "ZÍTRA" are one word.
 *
 * Folding keeps the string the same length — decomposing and dropping the combining marks only
 * removes characters that were not there before — so a span found in the folded text points at
 * the same characters in what Olda typed. The quick-add parser depends on that.
 *
 * One copy, because three places now compare Czech words this way: the quick-add parser, the
 * icon table, and a goal matched against the titles in his calendar. Three copies that drifted
 * would mean a goal counting an event whose icon it does not share.
 */
fun String.folded(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .lowercase()
