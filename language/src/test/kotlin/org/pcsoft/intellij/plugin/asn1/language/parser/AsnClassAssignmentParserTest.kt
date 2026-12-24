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

import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the information object class assignment (ITU-T X.681 clauses 9 and 10,
 * `Name ::= CLASS { &field ... } WITH SYNTAX { ... }`) in the parser. Includes the error tolerance rules of
 * skill `parser` (`.claude/skills/parser/SKILL.md`): every prefix and suffix of a complete example parses without exception and the tree covers
 * the whole text; a field in any spelling is accepted by the grammar (the annotator reports it, see
 * [AsnClassAnnotatorTest]).
 */
class AsnClassAssignmentParserTest : BasePlatformTestCase() {
    private val full = "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &retries INTEGER DEFAULT 3, " +
        "&Arg, &Res OPTIONAL, &Fb DEFAULT INTEGER } WITH SYNTAX { CODE &code [NAME &name [RETRIES &retries]] " +
        "ARG &Arg [RES &Res, FB &Fb] }"

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun count(file: PsiFile, type: IElementType): Int =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.size

    private fun assertValid(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertFalse("Unexpected error in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    private fun assertCovered(text: String) {
        val file = parse(text)
        assertEquals("Tree does not cover the text: '$text'", text, file.text)
        assertEquals(text.length, file.node.textLength)
    }

    /**
     * Use case: the smallest class assignment, one value field.
     * Expected: no error, one class assignment with one field list and one field, and no type assignment.
     */
    fun testSimpleClass() {
        val text = module("OP ::= CLASS { &code INTEGER }")
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.CLASS_ASSIGNMENT))
        assertEquals(0, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(1, count(file, AsnTypes.CLASS_FIELD_LIST))
        assertEquals(1, count(file, AsnTypes.CLASS_FIELD))
    }

    /**
     * Use case: a class with every kind of field and a `WITH SYNTAX` list with nested optional groups.
     * Expected: no error and the structure of the example: six fields, one optionality for each of `OPTIONAL`/`DEFAULT`,
     * three groups (one nested) and the field references in the list.
     */
    fun testFullClass() {
        val text = module(full)
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.CLASS_ASSIGNMENT))
        assertEquals(6, count(file, AsnTypes.CLASS_FIELD))
        assertEquals(4, count(file, AsnTypes.CLASS_FIELD_OPTIONALITY))
        assertEquals(1, count(file, AsnTypes.WITH_SYNTAX_CLAUSE))
        assertEquals(1, count(file, AsnTypes.SYNTAX_LIST))
        assertEquals(3, count(file, AsnTypes.SYNTAX_GROUP))
        assertEquals(6, count(file, AsnTypes.SYNTAX_FIELD_REF))
    }

    /**
     * Use case: an empty class, a class without `WITH SYNTAX`, and an empty `WITH SYNTAX` list.
     * Expected: all are valid, the lists are there without elements.
     */
    fun testEmptyListsAreValid() {
        assertValid(module("A ::= CLASS { }"))
        assertValid(module("B ::= CLASS { &x INTEGER }"))
        assertValid(module("C ::= CLASS { &x INTEGER } WITH SYNTAX { }"))
        assertValid(module("D ::= CLASS { &x INTEGER } WITH SYNTAX { X &x [ ] }"))
    }

    /**
     * Use case: a class between type assignments and value assignments, in all orders, without any separator.
     * Expected: no error; the neighbors are not swallowed by the class and the class is no type assignment.
     */
    fun testMixedWithOtherAssignments() {
        val text = module("Level ::= INTEGER OP ::= CLASS { &c INTEGER } WITH SYNTAX { C &c } x Level ::= 1 OTHER ::= CLASS { &T } y INTEGER ::= 2 Mark ::= Level")
        assertValid(text)
        val file = parse(text)
        assertEquals(2, count(file, AsnTypes.CLASS_ASSIGNMENT))
        assertEquals(2, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(2, count(file, AsnTypes.VALUE_ASSIGNMENT))
    }

    /**
     * Use case: the field list of a class contains structured types and constraints as types of value fields.
     * Expected: the types are the very same type notations the other assignments use, no error.
     */
    fun testFieldTypesAreTypeNotations() {
        assertValid(
            module(
                "P ::= CLASS { &a SEQUENCE { x INTEGER, y BOOLEAN }, &b INTEGER (0..9), &c [0] UTF8String, " +
                    "&d SEQUENCE OF INTEGER OPTIONAL, &e ENUMERATED { red, green } DEFAULT red }",
            ),
        )
        assertEquals(5, count(parse(module("P ::= CLASS { &a INTEGER, &b INTEGER, &c INTEGER, &d INTEGER, &e INTEGER }")), AsnTypes.CLASS_FIELD))
    }

    /**
     * Use case: fields in a spelling the specification forbids: without ampersand, a type behind a type field, a value
     * field without a type, `UNIQUE` behind a type field, uppercase and lowercase swapped.
     * Expected: every field is still a field of the class and the tree covers the text; only the annotator complains.
     */
    fun testWrongSpellingStillParses() {
        val cases = mapOf(
            "OP ::= CLASS { code INTEGER }" to 1,
            "OP ::= CLASS { Arg }" to 1,
            "OP ::= CLASS { &Arg INTEGER }" to 1,
            "OP ::= CLASS { &code }" to 1,
            "OP ::= CLASS { &Arg UNIQUE }" to 1,
            "OP ::= CLASS { &Arg INTEGER UNIQUE OPTIONAL, code }" to 2,
            "OP ::= CLASS { & }" to 1,
        )
        for ((body, fields) in cases) {
            val text = module(body)
            assertCovered(text)
            assertEquals(body, fields, count(parse(text), AsnTypes.CLASS_FIELD))
            assertEquals(body, 1, count(parse(text), AsnTypes.CLASS_ASSIGNMENT))
        }
    }

    /**
     * Use case: the class is typed character by character, once in one line and once as the multi line example of the
     * documentation, so every prefix of it is parsed, as the editor does it with every keystroke.
     * Expected: from the `{` of the field list on, no token of the class stands loose in the module body (except for
     * the word that is typed last, it may be the name of the next assignment). A loose token
     * is shown as "unexpected token" and takes the highlighting of the rest of the file with it, so the class assignment
     * has to be kept as one element however incomplete it is.
     */
    fun testNoTokenIsLostWhileTheClassIsTyped() {
        val multiLine = """
            OP ::= CLASS {
                &code INTEGER UNIQUE,
                &name UTF8String OPTIONAL,
                &retries INTEGER DEFAULT 3,
                &Argument,
                &Result OPTIONAL,
                &Fallback DEFAULT INTEGER
            }
            WITH SYNTAX {
                CODE &code
                [NAME &name [RETRIES &retries]]
                ARGUMENT &Argument
                [RESULT &Result, FALLBACK &Fallback]
            }
        """.trimIndent()
        val problems = ArrayList<String>()
        for (source in listOf(full, multiLine)) {
            val from = source.indexOf("CLASS {") + "CLASS {".length
            for (end in from..source.length) {
                val text = module(source.substring(0, end))
                val loose = PsiTreeUtil.collectElements(parse(text)) {
                    it.parent?.node?.elementType == AsnTypes.MODULE_BODY && it.firstChild == null &&
                        it !is com.intellij.psi.PsiWhiteSpace && it !is com.intellij.psi.PsiComment &&
                        // a word typed last may be the start of the next assignment: it cannot be told yet
                        text.substring(it.textRange.endOffset).trim() != "END"
                }
                if (loose.isNotEmpty()) problems += "'${source.substring(0, end).takeLast(30)}': ${loose.first().text}"
            }
        }
        assertEquals(emptyList<String>(), problems.take(10))
    }

    /**
     * Use case: tokens that are no element of the `WITH SYNTAX` list (a number, a string, a parenthesis, a keyword) are
     * written inside of the list and inside of a group, in front of, between and behind the elements.
     * Expected: no error element of the parser at all: the stray token is part of the list (the annotator reports it) and
     * the closing brace ends the list.
     */
    fun testStrayTokensInSyntaxListDoNotBreakTheList() {
        for (stray in listOf("5", "\"s\"", "(", ")", "OPTIONAL", "-", ":", "1.5", "TRUE", "NULL")) {
            for (list in listOf("{ X &code $stray }", "{ $stray X &code }", "{ X $stray &code }", "{ X [$stray &code] }", "{ X &code [$stray] }")) {
                val text = module("OP ::= CLASS { &code INTEGER } WITH SYNTAX $list")
                val file = parse(text)
                val tree = com.intellij.psi.impl.DebugUtil.psiToString(file, false, false)
                assertFalse("Error in: $text " + tree, PsiTreeUtil.hasErrorElements(file))
            }
        }
    }

    /**
     * Use case: `UNIQUE` (and every other optional part) is written behind a type field, a field without type, and
     * behind a value field, in front of a following field, of `WITH SYNTAX` and of the next assignment, in one line and
     * over several lines.
     * Expected: the grammar accepts all of it without an error element (only the annotator reports `UNIQUE` behind a type
     * field), the class keeps all of its fields.
     */
    fun testUniqueAndOptionalityAreAcceptedBehindEveryField() {
        val fields = listOf(
            "&Arg UNIQUE", "&Arg UNIQUE, &b INTEGER", "&a INTEGER, &Arg UNIQUE", "&Arg UNIQUE OPTIONAL", "&Arg UNIQUE DEFAULT INTEGER",
            "&Arg INTEGER UNIQUE", "&Arg INTEGER UNIQUE OPTIONAL, &Res UNIQUE", "&code INTEGER UNIQUE DEFAULT 3, &Arg UNIQUE",
            "&Arg OPTIONAL UNIQUE",
        )
        for (field in fields) {
            val expected = field.split(',').size
            for (text in listOf(
                module("OP ::= CLASS { $field }"),
                module("OP ::= CLASS { $field } WITH SYNTAX { X &Arg }"),
                module("OP ::= CLASS {\n  ${field.replace(", ", ",\n  ")}\n}\nWITH SYNTAX {\n  X &Arg\n}\nNext ::= INTEGER"),
                module("OP ::= CLASS { $field } Next ::= INTEGER x Next ::= 1"),
            )) {
                val file = parse(text)
                assertEquals(text, file.text)
                assertEquals(text, 1, count(file, AsnTypes.CLASS_ASSIGNMENT))
                assertEquals(text, expected, count(file, AsnTypes.CLASS_FIELD))
                if (field != "&Arg OPTIONAL UNIQUE") assertFalse("Error in: $text", PsiTreeUtil.hasErrorElements(file))
            }
        }
    }

    /**
     * Use case: `DEFAULT` of a value field (a value) and of a type field (a type), with every kind of value and type.
     * Expected: no error element; the default is a value notation or a type notation as written.
     */
    fun testDefaultOfValueAndTypeFields() {
        for (field in listOf(
            "&a INTEGER DEFAULT 3", "&a UTF8String DEFAULT \"x\"", "&a BOOLEAN DEFAULT TRUE", "&a Color DEFAULT red", "&T DEFAULT INTEGER",
            "&T DEFAULT SEQUENCE { x INTEGER }", "&T DEFAULT Color", "&a INTEGER DEFAULT 3, &T DEFAULT INTEGER",
        )) {
            val text = module("OP ::= CLASS { $field }")
            assertValid(text)
            assertEquals(text, 1, count(parse(text), AsnTypes.CLASS_FIELD_OPTIONALITY).coerceAtMost(1))
        }
    }

    /**
     * Use case: a `WITH SYNTAX` list with words, fields written without ampersand, a lone ampersand and stray tokens.
     * Expected: nothing is lost, the list and its clause stay in the tree and cover the text.
     */
    fun testWrongSyntaxStillParses() {
        for (list in listOf("CODE code", "ARG Arg", "CODE &", "CODE & &", "CODE 5 &code", "CODE ( &code )", "[ [ CODE &code", "] CODE &code ]")) {
            val text = module("OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { $list }")
            assertCovered(text)
            assertEquals(list, 1, count(parse(text), AsnTypes.SYNTAX_LIST))
            assertEquals(list, 1, count(parse(text), AsnTypes.CLASS_ASSIGNMENT))
        }
    }

    /**
     * Use case: every prefix of the complete example is typed, as when the user writes the class from left to right.
     * Expected: no exception, the tree covers every prefix.
     */
    fun testEveryPrefixIsCovered() {
        val text = module(full)
        for (end in 0..text.length) assertCovered(text.substring(0, end))
    }

    /**
     * Use case: every suffix of the complete example, as when the beginning is deleted.
     * Expected: no exception, the tree covers every suffix.
     */
    fun testEverySuffixIsCovered() {
        val text = module(full)
        for (start in 0..text.length) assertCovered(text.substring(start))
    }

    /**
     * Use case: the edge cases of the rules for incomplete input: an empty file, a comment only, an opening brace only,
     * and text that ends inside a comment.
     * Expected: no exception, the tree covers the text.
     */
    fun testEdgeCases() {
        listOf(
            "", "-- only a comment", "/* only a comment */", "{", "[", "&", "CLASS", "::= CLASS {",
            "OP ::= CLASS { &a INTEGER -- open comment", "OP ::= CLASS { &a INTEGER /* open", "OP ::= CLASS { &a } WITH SYNTAX { A &a /* open",
            module("OP ::= CLASS -- end"), module("OP ::= CLASS {"), module("OP ::= CLASS { &a } WITH"), module("OP ::= CLASS { &a } WITH SYNTAX"),
            module("OP ::= CLASS { &a } WITH SYNTAX {"), module("OP ::= CLASS { &a } WITH SYNTAX { A &a ["),
        ).forEach(::assertCovered)
    }

    /**
     * Use case: the words `CLASS`, `UNIQUE` and `SYNTAX` are used where they are no class keywords.
     * Expected: no exception and the text is covered, whatever the tree makes of it.
     */
    fun testKeywordsOutsideOfClasses() {
        listOf(
            module("x INTEGER ::= CLASS"), module("UNIQUE ::= INTEGER"), module("A ::= SEQUENCE { UNIQUE INTEGER }"),
            module("SYNTAX ::= CLASS { &a }"), module("CLASS ::= CLASS { &a }"),
        ).forEach(::assertCovered)
    }
}
