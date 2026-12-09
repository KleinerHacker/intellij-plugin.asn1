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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.psi.PsiElement

/**
 * Support for character strings (`"..."`) that span more than one line. X.680 clause 11.14.1: a line break in a
 * `cstring` and the spacing characters directly in front of and behind it are no part of the string, so
 * `"first line<newline>    second line"` is the string `first linesecond line`.
 */
object AsnStringSupport {
    /**
     * A line break with the spaces and tabs around it, which are ignored in the value of the string.
     */
    private val LINE_BREAK_WITH_SPACING = Regex("[ \\t]*[\\r\\n]+[ \\t]*")

    /**
     * Whether [stringValue] is a complete character string (with its closing quote) that contains a line break.
     * An unterminated string is not reported, it is reported as incomplete already.
     */
    fun isMultiLine(stringValue: PsiElement): Boolean {
        val node = stringValue.node ?: return false
        if (node.findChildByType(AsnTypes.STRING_END) == null) return false
        return generateSequence(node.firstChildNode) { it.treeNext }
            .any { it.elementType == AsnTypes.STRING_TEXT && it.text.any { char -> char == '\n' || char == '\r' } }
    }

    /**
     * The text of a string written in one line: every line break with the spacing around it removed, so the value of
     * the string stays exactly the same.
     */
    fun joined(text: String): String = LINE_BREAK_WITH_SPACING.replace(text, "")
}
