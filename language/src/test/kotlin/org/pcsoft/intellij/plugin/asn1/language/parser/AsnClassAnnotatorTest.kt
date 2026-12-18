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

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnClassAnnotator] and the colors of class names and fields: the rules of X.681 clause 9.4 the grammar does
 * not check (ampersand, type of a value field, no type on a type field, `UNIQUE` only on value fields, unique names), the
 * `WITH SYNTAX` list that refers to the fields of its class, and the highlighting of value fields (like Java fields) and
 * type fields (like Java generic types).
 */
class AsnClassAnnotatorTest : BasePlatformTestCase() {
    private val full = "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &Arg, &Res OPTIONAL } " +
        "WITH SYNTAX { CODE &code [NAME &name] ARG &Arg [RES &Res] }"

    private fun highlight(body: String): List<HighlightInfo> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")
        return myFixture.doHighlighting()
    }

    private fun errors(body: String): List<String> =
        highlight(body).filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun colors(body: String): List<Pair<String, String>> {
        val text = "M DEFINITIONS ::= BEGIN $body END"
        return highlight(body).filter { it.forcedTextAttributesKey != null }
            .sortedBy { it.startOffset }
            .map { text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey.externalName }
    }

    private fun message(key: String, vararg args: Any) = AsnBundle.message(key, *args)

    /**
     * Use case: a correct class with value fields, type fields, `UNIQUE`, `OPTIONAL` and `WITH SYNTAX` with groups.
     * Expected: not a single error.
     */
    fun testCorrectClassHasNoError() {
        assertEquals(emptyList<String>(), errors(full))
        assertEquals(emptyList<String>(), errors("EMPTY ::= CLASS { }"))
        assertEquals(emptyList<String>(), errors("DEF ::= CLASS { &c INTEGER DEFAULT 3, &T DEFAULT INTEGER }"))
    }

    /**
     * Use case: a class that nobody uses, and its fields that no phrase of the syntax mentions.
     * Expected: no warning about an unused declaration, a class is a declaration for the outside.
     */
    fun testUnusedClassIsNotReported() {
        val unused = message("annotator.type-assignment.unused", "OP")
        val descriptions = highlight("OP ::= CLASS { &code INTEGER, &Arg }").mapNotNull { it.description }
        assertFalse(descriptions.toString(), descriptions.contains(unused))
        assertTrue(descriptions.toString(), descriptions.none { it.contains("never used") })
    }

    /**
     * Use case: every combination of the kind of a field (value or type), its ampersand, its type and `UNIQUE`.
     * Expected: exactly the errors the rules name: missing ampersand, a value field without a type, a type field with a
     * type and `UNIQUE` on a type field, nothing else.
     */
    fun testFieldMatrix() {
        for (valueField in listOf(true, false)) {
            for (ampersand in listOf(true, false)) {
                for (type in listOf(true, false)) {
                    for (unique in listOf(true, false)) {
                        val name = if (valueField) "code" else "Arg"
                        val field = (if (ampersand) "&" else "") + name + (if (type) " INTEGER" else "") + (if (unique) " UNIQUE" else "")
                        val expected = buildList {
                            if (!ampersand) add(message("annotator.class-field.ampersand-missing"))
                            if (valueField && !type) add(message("annotator.class-field.type-missing"))
                            if (!valueField && type) add(message("annotator.class-field.type-not-allowed"))
                            if (!valueField && unique) add(message("annotator.class-field.unique-not-allowed"))
                        }
                        assertEquals(field, expected.sorted(), errors("OP ::= CLASS { $field }").sorted())
                    }
                }
            }
        }
    }

    /**
     * Use case: two fields with the same name, also written once with and once without ampersand.
     * Expected: the second one is reported as duplicate, a field of another name is not.
     */
    fun testDuplicateFieldName() {
        val duplicate = message("annotator.class-field.name.duplicate")
        assertEquals(listOf(duplicate), errors("OP ::= CLASS { &code INTEGER, &code BOOLEAN }"))
        assertEquals(listOf(duplicate, message("annotator.class-field.ampersand-missing")).sorted(),
            errors("OP ::= CLASS { &code INTEGER, code BOOLEAN }").sorted())
        assertEquals(emptyList<String>(), errors("OP ::= CLASS { &code INTEGER, &other BOOLEAN }"))
    }

    /**
     * Use case: a `CLASS` without field list, and a `WITH SYNTAX` without list.
     * Expected: one error each, on the keyword.
     */
    fun testMissingLists() {
        assertEquals(listOf(message("annotator.class-assignment.field-list-missing")), errors("OP ::= CLASS"))
        assertEquals(
            listOf(message("annotator.class-assignment.syntax-list-missing")),
            errors("OP ::= CLASS { &a INTEGER } WITH SYNTAX"),
        )
    }

    /**
     * Use case: the `DEFAULT` of fields: a value that fits, a value of the wrong type, a type for a value field and a
     * value for a type field.
     * Expected: only the wrong ones are reported: a mismatch like at a component, a type where a value is due and a
     * value where a type is due.
     */
    fun testDefaultIsChecked() {
        val mismatch = message("annotator.value.type-mismatch")
        val valueExpected = message("annotator.class-field.default-value-expected")
        val typeExpected = message("annotator.class-field.default-type-expected")
        assertEquals(emptyList<String>(), errors("OP ::= CLASS { &a INTEGER DEFAULT 3, &b UTF8String DEFAULT \"x\", &c BOOLEAN DEFAULT TRUE }"))
        assertEquals(emptyList<String>(), errors("OP ::= CLASS { &T DEFAULT INTEGER, &U DEFAULT SEQUENCE { x INTEGER } }"))
        assertEquals(listOf(mismatch), errors("OP ::= CLASS { &a INTEGER DEFAULT \"text\" }"))
        assertEquals(listOf(mismatch), errors("OP ::= CLASS { &a BOOLEAN DEFAULT 3 }"))
        assertEquals(listOf(mismatch), errors("OP ::= CLASS { &a UTF8String UNIQUE DEFAULT 3 }"))
        assertEquals(listOf(valueExpected), errors("OP ::= CLASS { &a INTEGER DEFAULT INTEGER }"))
        assertEquals(listOf(typeExpected), errors("OP ::= CLASS { &T DEFAULT 3 }"))
        assertEquals(listOf(typeExpected), errors("OP ::= CLASS { &T DEFAULT \"x\" }"))
    }

    /**
     * Use case: the `WITH SYNTAX` list names fields without ampersand (value field and type field), unknown fields, a lone
     * ampersand and stray tokens.
     * Expected: the matching error for each, an unknown field is shown in red letters as well.
     */
    fun testSyntaxErrors() {
        val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX"
        assertEquals(listOf(message("annotator.syntax.ampersand-missing")), errors("$head { CODE code }"))
        assertEquals(listOf(message("annotator.syntax.ampersand-missing")), errors("$head { ARG Arg }"))
        assertEquals(listOf(message("annotator.syntax.field-unknown", "unknown")), errors("$head { X &unknown }"))
        assertEquals(listOf(message("annotator.syntax.field-name-missing")), errors("$head { X & }"))
        assertEquals(listOf(message("annotator.syntax.unexpected")), errors("$head { X &code 5 }"))
        assertEquals(emptyList<String>(), errors("$head { X &code, Y &Arg [Z &code] }"))
        assertEquals(emptyList<String>(), errors("$head { THE WORDS BEFORE &code }"))
    }

    /**
     * Use case: a field is named in the `WITH SYNTAX` list of another class only.
     * Expected: it does not resolve there, the list refers to its own class only.
     */
    fun testSyntaxRefersToOwnClassOnly() {
        val body = "A ::= CLASS { &one INTEGER } WITH SYNTAX { ONE &one } B ::= CLASS { &two INTEGER } WITH SYNTAX { TWO &one }"
        assertEquals(listOf(message("annotator.syntax.field-unknown", "one")), errors(body))
    }

    /**
     * Use case: a class and a type assignment with the same name, a class named like a builtin word.
     * Expected: the duplicate name is reported, the classes share the namespace of the type assignments.
     */
    fun testClassNameSharesNamespaceWithTypes() {
        assertTrue(errors("OP ::= INTEGER OP ::= CLASS { }").isNotEmpty())
        assertTrue(errors("OP ::= CLASS { } OP ::= CLASS { }").isNotEmpty())
        assertEquals(emptyList<String>(), errors("OP ::= CLASS { } OTHER ::= INTEGER"))
    }

    /**
     * Use case: the colors of the names inside a class.
     * Expected: a value field including its ampersand is colored like a field, a type field including its ampersand
     * like the type field key, the name of the class with the key of classes (not the one of types), in the declaration.
     */
    fun testColors() {
        val colored = colors("OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARG &Arg }")
        val field = AsnSyntaxHighlighter.FIELD_NAME.externalName
        val typeField = AsnSyntaxHighlighter.TYPE_FIELD_NAME.externalName
        // The declaration colors the ampersand and the name apart, the reference in WITH SYNTAX both as one.
        assertEquals(listOf("&", "code", "&code"), colored.filter { it.second == field }.map { it.first })
        assertEquals(listOf("&", "Arg", "&Arg"), colored.filter { it.second == typeField }.map { it.first })
        assertTrue(colored.contains("OP" to AsnSyntaxHighlighter.CLASS_NAME.externalName))
        assertFalse(colored.contains("OP" to AsnSyntaxHighlighter.TYPE_NAME.externalName))
    }

    /**
     * Use case: a class next to a type assignment, and an object that refers to the class.
     * Expected: the class name (declaration and reference in front of the object) has the key of classes, the type
     * assignment keeps the key of types; the class key is its own key that starts like the type key (the class name of
     * the language defaults) and is named `ASN1_CLASS_NAME`.
     */
    fun testClassKeyIsIndependentOfTypeKey() {
        val colored = colors("OP ::= CLASS { &code INTEGER } Level ::= INTEGER a OP ::= { &code 1 }")

        assertEquals(listOf("OP", "OP"), colored.filter { it.second == AsnSyntaxHighlighter.CLASS_NAME.externalName }.map { it.first })
        assertEquals(listOf("Level"), colored.filter { it.second == AsnSyntaxHighlighter.TYPE_NAME.externalName }.map { it.first })
        assertEquals("ASN1_CLASS_NAME", AsnSyntaxHighlighter.CLASS_NAME.externalName)
        assertNotSame(AsnSyntaxHighlighter.TYPE_NAME, AsnSyntaxHighlighter.CLASS_NAME)
        assertSame(
            com.intellij.openapi.editor.DefaultLanguageHighlighterColors.CLASS_NAME,
            AsnSyntaxHighlighter.CLASS_NAME.fallbackAttributeKey,
        )
    }

    /**
     * Use case: a field of the `WITH SYNTAX` list that the class does not declare.
     * Expected: it is shown in red letters (unresolved reference color), no field color.
     */
    fun testUnresolvedFieldIsRedLetters() {
        val colored = colors("OP ::= CLASS { &code INTEGER } WITH SYNTAX { X &missing }")
        assertTrue(colored.toString(), colored.any { it.second == AsnSyntaxHighlighter.UNRESOLVED_REFERENCE.externalName })
        assertFalse(colored.toString(), colored.any { it.first == "&missing" && it.second == AsnSyntaxHighlighter.FIELD_NAME.externalName })
    }
}
