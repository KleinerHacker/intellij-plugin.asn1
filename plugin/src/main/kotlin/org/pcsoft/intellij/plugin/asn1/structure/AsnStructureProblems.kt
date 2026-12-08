/*
 * Copyright (c) KleinerHacker alias Pfeiffer C Soft 2026.
 * This work is licensed under the Apache License, Version 2.0.
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, this software is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and limitations.
 */

package org.pcsoft.intellij.plugin.asn1.structure

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.impl.DocumentMarkupModel
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile

/** How severe the problems of a node are, in ascending order. */
enum class AsnStructureSeverity { WARNING, ERROR }

/**
 * The errors and warnings the editor currently shows for [file]. Weak warnings, e.g. unused declarations, are left
 * out: they would mark almost every node.
 */
class AsnStructureProblems(private val file: PsiFile) {
    private class Problem(val highlighter: RangeHighlighter, val severity: AsnStructureSeverity)

    @Volatile
    private var problems: List<Problem>? = null

    /** The highest severity of the problems starting within one of [ranges], or `null` if there is none. */
    fun severityOf(ranges: List<TextRange>): AsnStructureSeverity? =
        (problems ?: collect().also { problems = it })
            .filter { problem -> problem.highlighter.isValid && ranges.any { it.holds(problem.highlighter) } }
            .maxOfOrNull { it.severity }

    /** Reads the problems again and answers whether they differ from the ones known so far. */
    fun refresh(): Boolean {
        val previous = signatureOf(problems.orEmpty())
        val current = collect()
        problems = current
        return signatureOf(current) != previous
    }

    private fun signatureOf(problems: List<Problem>): List<Triple<Int, Int, AsnStructureSeverity>> =
        problems.filter { it.highlighter.isValid }
            .map { Triple(it.highlighter.startOffset, it.highlighter.endOffset, it.severity) }
            .sortedWith(compareBy({ it.first }, { it.second }, { it.third }))

    private fun collect(): List<Problem> {
        if (!file.isValid) return emptyList()
        val document = PsiDocumentManager.getInstance(file.project).getCachedDocument(file) ?: return emptyList()
        val markup = DocumentMarkupModel.forDocument(document, file.project, false) ?: return emptyList()
        return markup.allHighlighters.mapNotNull { highlighter ->
            val severity = HighlightInfo.fromRangeHighlighter(highlighter)?.severity ?: return@mapNotNull null
            when {
                severity >= HighlightSeverity.ERROR -> Problem(highlighter, AsnStructureSeverity.ERROR)
                severity >= HighlightSeverity.WARNING -> Problem(highlighter, AsnStructureSeverity.WARNING)
                else -> null
            }
        }
    }

    /** An empty problem, e.g. a missing token at the end of the file, may sit right behind the range. */
    private fun TextRange.holds(highlighter: RangeHighlighter): Boolean {
        val start = highlighter.startOffset
        return start in startOffset until endOffset || (start == endOffset && highlighter.endOffset == start)
    }
}
