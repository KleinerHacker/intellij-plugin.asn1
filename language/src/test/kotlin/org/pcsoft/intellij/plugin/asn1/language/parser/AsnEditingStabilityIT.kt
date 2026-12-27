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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Integration test that types and edits the complete, valid sample of `AsnCompleteSyntax.asn` the way a user would in
 * the editor, to catch exceptions, parser error elements that spill beyond their own line or assignment, and broken
 * code completion caused by combinations that only occur while content is written or changed, not in the finished
 * text.
 *
 * It complements [AsnCompleteSyntaxTest] (the finished sample has to parse cleanly) and [AsnSemanticErrorsIT] (wrong
 * content has to stay tolerated): here every intermediate state while the valid sample is produced or changed has to
 * stay tolerant and responsive as well. A parser error is allowed while editing, but it MUST stay inside the smallest
 * enclosing assignment, or inside its own line if there is no such assignment - it must never spill into an
 * unrelated, untouched assignment or module. Two edits are legitimately wider than that, not a parser weakness: an
 * identifier or an upper case reference names a type or a value ASN.1 resolves module wide, so changing one is only
 * held to its whole module, not its own assignment; and breaking a comment's or a string's delimiter can
 * desynchronise the lexer until the next matching delimiter anywhere in the file, the same as in any other language,
 * so that case is only checked for exceptions and lost text, not for locality at all.
 */
class AsnEditingStabilityIT : BasePlatformTestCase() {
    private val sample: String by lazy {
        val resource = checkNotNull(javaClass.getResource(SAMPLE_PATH)) { "Missing test resource $SAMPLE_PATH" }
        resource.readText().replace("\r\n", "\n")
    }

    /** The smallest range within which a parser error caused by an edit at a given position is tolerated. */
    private data class Scope(val start: Int, val end: Int)

    private fun parse(text: String): PsiFile = PsiFileFactory.getInstance(project).createFileFromText("Sample.asn", AsnFileType, text)

    private fun errorsOf(file: PsiFile): List<PsiErrorElement> = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).toList()

    private fun lineRangeAt(text: String, offset: Int): Scope {
        val clamped = offset.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (clamped - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val end = text.indexOf('\n', clamped).let { if (it < 0) text.length else it }
        return Scope(start, end)
    }

    /**
     * The scope an edit at [offset] of [original] (before the edit) may disturb without the disturbance counting as a
     * leak: the whole module if the edited character belongs to a name (an `IDENTIFIER` or an `UPPER_REFERENCE`, see
     * the class KDoc), otherwise the nearest enclosing assignment, or the current line if there is neither.
     */
    private fun allowedScopeAt(original: PsiFile, offset: Int): Scope {
        if (original.textLength == 0) return Scope(0, 0)
        val leaf = original.findElementAt(offset.coerceIn(0, original.textLength - 1))
        val isNameRelated = leaf?.node?.elementType == AsnTypes.IDENTIFIER || leaf?.node?.elementType == AsnTypes.UPPER_REFERENCE
        var current: PsiElement? = leaf
        while (current != null && current !is PsiFile) {
            val type = current.node?.elementType
            if (type == AsnTypes.MODULE_DEFINITION || (!isNameRelated && type in ASSIGNMENT_TYPES)) {
                val range = current.textRange
                return Scope(range.startOffset, range.endOffset)
            }
            current = current.parent
        }
        return lineRangeAt(original.text, offset)
    }

    /**
     * Asserts that every parser error of [file] lies within [scope], whose end is shifted by [delta] (the change in
     * text length the edit caused), so the scope still matches the edited text.
     */
    private fun assertErrorsStayWithin(file: PsiFile, scope: Scope, delta: Int) {
        val leak = leakOf(file, scope, delta)
        assertNull(leak, leak)
    }

    /** Describes the parser errors of [file] outside of [scope] (see [assertErrorsStayWithin]), `null` if there are none. */
    private fun leakOf(file: PsiFile, scope: Scope, delta: Int): String? {
        val adjustedEnd = scope.end + delta
        val leaked = errorsOf(file).filter { it.textRange.startOffset < scope.start || it.textRange.endOffset > adjustedEnd }
        if (leaked.isEmpty()) return null
        return "error(s) leaked outside the allowed scope $scope (adjusted end $adjustedEnd): " + describe(leaked)
    }

    private fun describe(errors: List<PsiErrorElement>): String =
        errors.joinToString { "'${it.errorDescription}' at offset ${it.textOffset}" }

    /** Fails with every one of the collected [failures] at once, so a single run shows all of them. */
    private fun assertNoFailures(failures: List<String>) =
        assertTrue("${failures.size} failure(s):\n" + failures.joinToString("\n"), failures.isEmpty())

    private fun numberOffsets(file: PsiFile): List<Int> =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.NUMBER || it.node?.elementType == AsnTypes.REAL_NUMBER }
            .map { it.textOffset }

    private fun identifierOffsets(file: PsiFile): List<Int> =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.IDENTIFIER || it.node?.elementType == AsnTypes.UPPER_REFERENCE }
            .map { it.textOffset }

    /**
     * Use case: the complete, valid sample is typed from the first character to the last, as a user would, with a
     * completion request at every line break, space and brace along the way.
     * Expected: no exception is thrown, the text is never lost or duplicated, every completion request survives, and
     * no parser error ever reaches back into a line that was already finished before.
     */
    fun testTypingCompleteSampleStaysStable() {
        val cuts = (sample.indices.filter { sample[it] == '\n' || sample[it] == ' ' || sample[it] == '{' || sample[it] == '}' } + sample.length)
            .distinct().sorted()
        val failures = ArrayList<String>()
        for (cut in cuts) {
            val prefix = sample.substring(0, cut)
            myFixture.configureByText("Sample.asn", "$prefix<caret>")
            assertEquals(prefix, myFixture.file.text)

            myFixture.completeBasic()

            // A prefix ending in a line break and possibly some indentation has nothing real typed on the new line
            // yet, so the line still being finished is the one holding the last content, not an empty or merely
            // indented one after it. Comments are no content either, also an unfinished block comment over several
            // lines: the error of a still open module is reported in front of them, at the end of the last real line.
            val text = myFixture.file.text
            val lastContent = PsiTreeUtil.collectElements(myFixture.file) {
                it.firstChild == null && it.textLength > 0 && it !is PsiWhiteSpace && it !is PsiComment
            }.lastOrNull()
            val currentLineStart = lastContent?.let { text.lastIndexOf('\n', it.textRange.endOffset - 1) + 1 } ?: 0
            // An error element (an empty one for a missing or unexpected token) may start in the white space in front
            // of the token it is reported for, which can be the line break of the previous line, so the first
            // significant character at or behind its start decides.
            val leaked = errorsOf(myFixture.file).filter { error ->
                var start = error.textRange.startOffset
                while (start < text.length && text[start].isWhitespace()) start++
                start < currentLineStart
            }
            if (leaked.isNotEmpty()) {
                failures += "error(s) reach back into an already finished line at cut $cut: " + describe(leaked)
            }
        }
        assertNoFailures(failures)
    }

    /**
     * Use case: every single character position of the complete, valid sample is deleted on its own, one position at
     * a time, as the most fine grained edit possible.
     * Expected: no exception is thrown and no text is lost beyond the deleted character; outside comments, string and
     * binary string literals and the line break that ends a line comment, the resulting parser errors also stay
     * inside the scope described in the class KDoc.
     */
    fun testEveryCharacterSurvivesLocalEdit() {
        val original = parse(sample)
        val failures = ArrayList<String>()
        for (offset in sample.indices) {
            val leaf = original.findElementAt(offset)
            val deletesLineCommentBreak = offset > 0 && original.findElementAt(offset - 1)?.node?.elementType == AsnTypes.LINE_COMMENT
            val scope = allowedScopeAt(original, offset)
            val mutated = sample.removeRange(offset, offset + 1)
            val file = parse(mutated)
            assertEquals("character lost or duplicated elsewhere for deleted offset $offset", mutated, file.text)
            if (leaf?.node?.elementType !in NON_LOCAL_TOKENS && !deletesLineCommentBreak) {
                leakOf(file, scope, delta = -1)?.let { failures += "deleted '${sample[offset]}' at offset $offset: $it" }
            }
        }
        assertNoFailures(failures)
    }

    /**
     * Use case: every number literal of the sample - tag numbers, named bit and enumeration values, constraint
     * bounds, object identifier arcs and plain values - gets a digit appended, its last digit removed again (if more
     * than one remains) and a leading minus sign toggled, each as a real keystroke in the editor. This is the exact
     * class of edit (a number changed inside a tag) that was observed to break parsing or completion.
     * Expected: no exception is thrown by any of these edits, completion still responds, and the resulting parser
     * errors never reach beyond the enclosing assignment.
     */
    fun testEditingEveryNumberLiteral() {
        val original = parse(sample)
        val offsets = numberOffsets(original)
        assertTrue("no number literal found in the sample", offsets.isNotEmpty())
        for (offset in offsets) {
            val token = checkNotNull(original.findElementAt(offset))
            val start = offset
            val end = offset + token.textLength
            val scope = allowedScopeAt(original, offset)

            myFixture.configureByText("Sample.asn", sample.substring(0, end) + "<caret>" + sample.substring(end))
            myFixture.type("9")
            myFixture.completeBasic()
            assertErrorsStayWithin(myFixture.file, scope, delta = 1)

            if (token.textLength > 1) {
                myFixture.configureByText("Sample.asn", sample.substring(0, end) + "<caret>" + sample.substring(end))
                myFixture.performEditorAction(IdeActions.ACTION_EDITOR_BACKSPACE)
                myFixture.completeBasic()
                assertErrorsStayWithin(myFixture.file, scope, delta = -1)
            }

            myFixture.configureByText("Sample.asn", sample.substring(0, start) + "<caret>" + sample.substring(start))
            if (start > 0 && sample[start - 1] == '-') {
                myFixture.performEditorAction(IdeActions.ACTION_EDITOR_BACKSPACE)
                myFixture.completeBasic()
                assertErrorsStayWithin(myFixture.file, scope, delta = -1)
            } else {
                myFixture.type("-")
                myFixture.completeBasic()
                assertErrorsStayWithin(myFixture.file, scope, delta = 1)
            }
        }
    }

    /**
     * Use case: every identifier and upper case reference of the sample - every declared and every referenced type,
     * value, component and field name - gets a character appended and, if more than one character remains, its last
     * character removed again, each as a real keystroke in the editor.
     * Expected: no exception is thrown, completion still responds, and the resulting parser errors never reach
     * beyond the enclosing module (see the class KDoc for why a name is held to its module, not its own assignment).
     */
    fun testEditingEveryIdentifier() {
        val original = parse(sample)
        val offsets = identifierOffsets(original)
        assertTrue("no identifier found in the sample", offsets.isNotEmpty())
        for (offset in offsets) {
            val token = checkNotNull(original.findElementAt(offset))
            val end = offset + token.textLength
            val scope = allowedScopeAt(original, offset)

            myFixture.configureByText("Sample.asn", sample.substring(0, end) + "<caret>" + sample.substring(end))
            myFixture.type("x")
            myFixture.completeBasic()
            assertErrorsStayWithin(myFixture.file, scope, delta = 1)

            if (token.textLength > 1) {
                myFixture.configureByText("Sample.asn", sample.substring(0, end) + "<caret>" + sample.substring(end))
                myFixture.performEditorAction(IdeActions.ACTION_EDITOR_BACKSPACE)
                myFixture.completeBasic()
                assertErrorsStayWithin(myFixture.file, scope, delta = -1)
            }
        }
    }

    /**
     * Use case: a new component is typed into the deeply nested `address` component list of `person`, right before
     * its last component, and completion is requested right after the new component's type.
     * Expected: `OPTIONAL` and `DEFAULT` are offered for the new component, as for any other, and the resulting
     * parser errors never reach beyond `person`'s own assignment.
     */
    fun testEditingNestedComponentList() {
        val anchor = "street UTF8String,\n            number INTEGER"
        val offset = sample.indexOf(anchor)
        check(offset >= 0) { "anchor not found in the sample" }
        val insertAt = offset + "street UTF8String,\n            ".length
        val original = parse(sample)
        val scope = allowedScopeAt(original, insertAt)

        myFixture.configureByText("Sample.asn", sample.substring(0, insertAt) + "<caret>" + sample.substring(insertAt))
        myFixture.type("zip UTF8String ")
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings ?: emptyList()
        assertTrue("OPTIONAL missing after the new nested component: $items", items.contains("OPTIONAL"))
        assertTrue("DEFAULT missing after the new nested component: $items", items.contains("DEFAULT"))

        myFixture.type(",")
        assertErrorsStayWithin(myFixture.file, scope, delta = myFixture.file.textLength - sample.length)
    }

    /**
     * Use case: a new alternative is typed into the nested `polygon` CHOICE of `shape`, and completion is requested
     * right behind its type.
     * Expected: neither `OPTIONAL` nor `DEFAULT` is offered for the new alternative, exactly as X.680 forbids both
     * for any CHOICE alternative, proving the new text is recognized as a proper component and not swallowed into an
     * error; the resulting parser errors never reach beyond `shape`'s own assignment.
     */
    fun testEditingChoiceAlternative() {
        val anchor = "polygon CHOICE { triangle NULL, square INTEGER }"
        val offset = sample.indexOf(anchor)
        check(offset >= 0) { "anchor not found in the sample" }
        val insertAt = offset + "polygon CHOICE { triangle NULL, square INTEGER".length
        val original = parse(sample)
        val scope = allowedScopeAt(original, insertAt)

        myFixture.configureByText("Sample.asn", sample.substring(0, insertAt) + "<caret>" + sample.substring(insertAt))
        myFixture.type(", rectangle INTEGER")
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings ?: emptyList()
        assertFalse("OPTIONAL offered behind the new CHOICE alternative: $items", items.contains("OPTIONAL"))
        assertFalse("DEFAULT offered behind the new CHOICE alternative: $items", items.contains("DEFAULT"))

        assertErrorsStayWithin(myFixture.file, scope, delta = myFixture.file.textLength - sample.length)
    }

    /**
     * Use case: a whole new module is typed between the two existing last modules of the sample.
     * Expected: completion while typing the new module does not crash, and the resulting parser errors never reach
     * into the modules before or after the one being typed.
     */
    fun testEditingModuleBoundary() {
        val anchor = "END\n\nImplicit-Module"
        val offset = sample.indexOf(anchor)
        check(offset >= 0) { "anchor not found in the sample" }
        val insertAt = offset + "END\n\n".length
        val original = parse(sample)
        val scope = allowedScopeAt(original, insertAt)

        myFixture.configureByText("Sample.asn", sample.substring(0, insertAt) + "<caret>" + sample.substring(insertAt))
        myFixture.type("New-Module DEFINITIONS ::= BEGIN\n    x INTEGER ::= 1\nEND\n\n")
        myFixture.completeBasic()
        assertErrorsStayWithin(myFixture.file, scope, delta = myFixture.file.textLength - sample.length)
    }

    /**
     * Use case: the optional `[RESULT &Result, FALLBACK &Fallback]` group of `syntaxOperation`'s `WITH SYNTAX`
     * notation is deleted character by character, leaving `FALLBACK NULL` without its partner `RESULT BOOLEAN`.
     * Expected: no exception is thrown, completion still responds, and the resulting parser errors never reach
     * beyond `syntaxOperation`'s own assignment.
     */
    fun testEditingInformationObjectSyntax() {
        val anchor = "RESULT BOOLEAN, FALLBACK NULL"
        val anchorOffset = sample.indexOf(anchor)
        check(anchorOffset >= 0) { "anchor not found in the sample" }
        val removeStart = anchorOffset + "RESULT BOOLEAN".length
        val removeEnd = anchorOffset + anchor.length
        val original = parse(sample)
        val scope = allowedScopeAt(original, removeStart)

        myFixture.configureByText("Sample.asn", sample.substring(0, removeStart) + "<caret>" + sample.substring(removeStart))
        repeat(removeEnd - removeStart) { myFixture.performEditorAction(IdeActions.ACTION_EDITOR_DELETE) }
        myFixture.completeBasic()
        assertErrorsStayWithin(myFixture.file, scope, delta = myFixture.file.textLength - sample.length)
    }

    private companion object {
        const val SAMPLE_PATH = "/parsing/AsnCompleteSyntax.asn"

        val ASSIGNMENT_TYPES = setOf(
            AsnTypes.TYPE_ASSIGNMENT,
            AsnTypes.VALUE_ASSIGNMENT,
            AsnTypes.OBJECT_ASSIGNMENT,
            AsnTypes.OBJECT_SET_ASSIGNMENT,
            AsnTypes.CLASS_ASSIGNMENT,
        )
        val NON_LOCAL_TOKENS = setOf(
            AsnTypes.BLOCK_COMMENT, AsnTypes.LINE_COMMENT,
            AsnTypes.STRING_START, AsnTypes.STRING_TEXT, AsnTypes.STRING_ESCAPE, AsnTypes.STRING_END,
            AsnTypes.BINARY_START, AsnTypes.BINARY_TEXT, AsnTypes.BINARY_END,
        )
    }
}
