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
 * Tests for [AsnObjectAnnotator] and the colors of objects: the rules of X.681 clause 11 the grammar does not check
 * (the class exists, the fields exist, are set once and the mandatory ones are set, a value field has a value and a type
 * field a type, the words of the `WITH SYNTAX` notation, the commas of the raw notation, `UNIQUE` values), and the
 * highlighting of the object name, its class and its fields.
 */
class AsnObjectAnnotatorTest : BasePlatformTestCase() {
    private val full = "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &Arg } " +
        "WITH SYNTAX { CODE &code [NAME &name] ARG &Arg }"

    private fun highlight(body: String): List<HighlightInfo> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")
        return myFixture.doHighlighting()
    }

    private fun errors(body: String): List<String> =
        highlight(body).filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun message(key: String, vararg args: Any) = AsnBundle.message(key, *args)

    /**
     * Use case: correct objects in the raw notation and in the notation of `WITH SYNTAX`, with and without the optional
     * field.
     * Expected: not a single error.
     */
    fun testCorrectObjects() {
        val body = "$full a OP ::= { &code 1, &name \"x\", &Arg INTEGER } b OP ::= { CODE 2 NAME \"y\" ARG INTEGER } " +
            "c OP ::= { CODE 3 ARG OCTET STRING }"

        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: a field that the class does not declare, and a field that is set twice.
     * Expected: both are reported, the unknown one with the color of an unresolved reference.
     */
    fun testUnknownAndDuplicateField() {
        assertTrue(errors("$full a OP ::= { &code 1, &other 2, &Arg INTEGER }").contains(message("annotator.object.field-unknown", "other")))
        assertTrue(errors("$full a OP ::= { &code 1, &code 2, &Arg INTEGER }").contains(message("annotator.object.field-duplicate", "code")))
    }

    /**
     * Use case: mandatory fields are left out; an optional field is left out.
     * Expected: every mandatory field is reported, the optional one is not.
     */
    fun testMissingMandatoryFields() {
        val found = errors("$full a OP ::= { &name \"x\" }")

        assertTrue(found.contains(message("annotator.object.field-missing", "code")))
        assertTrue(found.contains(message("annotator.object.field-missing", "Arg")))
        assertFalse(found.contains(message("annotator.object.field-missing", "name")))
    }

    /**
     * Use case: a value field without value and a type field without type, in both notations.
     * Expected: each is reported with its own message.
     */
    fun testValueAndTypeMissing() {
        assertTrue(errors("$full a OP ::= { &code, &Arg INTEGER }").contains(message("annotator.object.value-missing", "code")))
        assertTrue(errors("$full a OP ::= { &code 1, &Arg }").contains(message("annotator.object.type-missing", "Arg")))
        assertTrue(errors("$full a OP ::= { CODE ARG INTEGER }").contains(message("annotator.object.value-missing", "code")))
    }

    /**
     * Use case: an item that belongs to no field, a word the `WITH SYNTAX` list does not know, and the notation of
     * `WITH SYNTAX` for a class that has none.
     * Expected: each is reported with its own message.
     */
    fun testUnexpectedItems() {
        assertTrue(errors("$full a OP ::= { &code 1, &Arg INTEGER, 7 }").contains(message("annotator.object.item-unexpected")))
        assertTrue(errors("$full a OP ::= { CODE 1 BOGUS ARG INTEGER }").contains(message("annotator.object.word-unknown", "BOGUS")))
        assertTrue(errors("P ::= CLASS { &a INTEGER } b P ::= { A 1 }").contains(message("annotator.object.syntax-missing")))
    }

    /**
     * Use case: the settings of the raw notation lack a comma, or have one too many.
     * Expected: the missing and the superfluous comma are reported, a correct list is not.
     */
    fun testCommas() {
        assertTrue(errors("$full a OP ::= { &code 1 &Arg INTEGER }").contains(message("annotator.object.separator-missing")))
        assertTrue(errors("$full a OP ::= { &code 1,, &Arg INTEGER }").contains(message("annotator.object.comma-unexpected")))
        assertTrue(errors("$full a OP ::= { &code 1, &Arg INTEGER, }").contains(message("annotator.object.comma-unexpected")))
        assertFalse(errors("$full a OP ::= { &code 1, &Arg INTEGER }").any { it.contains("comma", true) })
    }

    /**
     * Use case: two objects of a class with the same value of the `UNIQUE` field, and with different values.
     * Expected: only the later object with the same value is reported.
     */
    fun testUniqueValue() {
        val same = errors("$full a OP ::= { CODE 1 ARG INTEGER } b OP ::= { CODE 1 ARG INTEGER }")
        val different = errors("$full a OP ::= { CODE 1 ARG INTEGER } b OP ::= { CODE 2 ARG INTEGER }")

        assertEquals(1, same.count { it == message("annotator.object.unique-duplicate", "code") })
        assertEquals(0, different.count { it == message("annotator.object.unique-duplicate", "code") })
    }

    /**
     * Use case: the value of a value field has another form than the type of the field, a nested body, a string for a
     * string field and a number for a number field.
     * Expected: only the string written for the number field is reported.
     */
    fun testValueAgainstFieldType() {
        val wrong = errors("$full a OP ::= { &code \"x\", &Arg INTEGER }")
        val right = errors("$full a OP ::= { &code 1, &name \"x\", &Arg INTEGER }")

        assertTrue(wrong.contains(message("annotator.object.value-type-mismatch", "code", "INTEGER")))
        assertEquals(0, right.count { it == message("annotator.object.value-type-mismatch", "code", "INTEGER") })
        assertEquals(0, right.count { it.startsWith("The value does not match") })
    }

    /**
     * Use case: an object that nothing refers to, and an object whose name is used as the value of another one.
     * Expected: only the first is shown as unused, as weak warning.
     */
    fun testUnusedObject() {
        val unused = message("annotator.object.unused", "a")
        val lonely = highlight("$full a OP ::= { CODE 1 ARG INTEGER }")
        val used = highlight("$full a OP ::= { CODE 1 ARG INTEGER } x INTEGER ::= a")

        assertTrue(lonely.any { it.severity == HighlightSeverity.WEAK_WARNING && it.description == unused })
        assertFalse(used.any { it.description == unused })
    }

    /**
     * Use case: an object of a class that another module declares, and two objects with the same name.
     * Expected: the unknown class and the duplicate name are reported.
     */
    fun testUnknownClassAndDuplicateName() {
        myFixture.configureByText(
            AsnFileType,
            "A DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } END B DEFINITIONS ::= BEGIN x OP ::= { code 1 } END",
        )
        val found = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

        assertTrue(found.contains(message("annotator.object.class-unknown", "OP")))
        assertTrue(
            errors("$full a OP ::= { CODE 1 ARG INTEGER } a OP ::= { CODE 2 ARG INTEGER }")
                .contains(message("annotator.value-assignment.name.duplicate")),
        )
    }

    /**
     * Use case: the colors of an object: its name, its class and its fields in the raw notation.
     * Expected: the name has the key of objects, the class that of classes, a value field that of a field and a type
     * field that of a class type field.
     */
    fun testColors() {
        val text = "M DEFINITIONS ::= BEGIN $full read OP ::= { &code 1, &Arg INTEGER } END"
        myFixture.configureByText(AsnFileType, text)
        val colors = myFixture.doHighlighting().filter { it.forcedTextAttributesKey != null }
            .map { text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey.externalName }
        val start = text.indexOf("read OP")

        assertTrue(colors.toString(), ("read" to "ASN1_OBJECT_NAME") in colors)
        assertTrue(colors.toString(), colors.any { it.first == "OP" && it.second == "ASN1_CLASS_NAME" })
        assertTrue(colors.toString(), ("code" to "ASN1_FIELD_NAME") in colors)
        assertTrue(colors.toString(), ("Arg" to "ASN1_TYPE_FIELD_NAME") in colors)
        assertTrue(start > 0)
    }

    /**
     * Use case: the object color key.
     * Expected: it is its own key (not the one of type fields) with the name `ASN1_OBJECT_NAME`.
     */
    fun testObjectKey() {
        assertEquals("ASN1_OBJECT_NAME", AsnSyntaxHighlighter.OBJECT_NAME.externalName)
        assertNotSame(AsnSyntaxHighlighter.TYPE_FIELD_NAME, AsnSyntaxHighlighter.OBJECT_NAME)
    }

    /**
     * Use case: the default look of an object name, in the bundled schemes of the light and the dark theme.
     * Expected: the key falls back to the name of a Java class (so the foreground is the one of a class in every
     * scheme), and both bundled files make it italic (`FONT_TYPE` 2) without a foreground of their own.
     */
    fun testObjectIsAnItalicClass() {
        assertSame(
            com.intellij.openapi.editor.DefaultLanguageHighlighterColors.CLASS_NAME,
            AsnSyntaxHighlighter.OBJECT_NAME.fallbackAttributeKey,
        )

        for (file in listOf("/colorSchemes/ASN1.xml", "/colorSchemes/ASN1Darcula.xml")) {
            val stream = AsnObjectAnnotatorTest::class.java.getResourceAsStream(file)
            assertNotNull(file, stream)
            val document = stream!!.use { javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
            val options = document.getElementsByTagName("option")
            val values = (0 until options.length).map { options.item(it) as org.w3c.dom.Element }
            val object_ = values.first { it.getAttribute("name") == "ASN1_OBJECT_NAME" }
            val inner = object_.getElementsByTagName("option")
            val names = (0 until inner.length).associate { (inner.item(it) as org.w3c.dom.Element).let { e -> e.getAttribute("name") to e.getAttribute("value") } }

            assertEquals(file, "2", names["FONT_TYPE"])
            assertFalse(file, names.containsKey("FOREGROUND"))
        }
    }
}
