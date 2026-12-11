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
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagClass
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagValue
import java.math.BigInteger

/**
 * Tests for [AsnTagSupport]: the parts of a tag, the effective mode under every tag default (ITU-T X.680 (07/2002)
 * clauses 12.2 and 30.6), redundancy, automatic tagging and the tags of types and component lists.
 */
class AsnTagSupportTest : BasePlatformTestCase() {
    private fun parse(body: String, header: String = ""): PsiFile =
        myFixture.configureByText(AsnFileType, "M DEFINITIONS $header::= BEGIN $body END")

    private fun elements(root: PsiElement, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(root) { it.node?.elementType == type }.toList()

    private fun tags(body: String, header: String = ""): List<PsiElement> = elements(parse(body, header), AsnTypes.TAG)

    private fun tag(body: String, header: String = ""): PsiElement = tags(body, header).first()

    private fun list(body: String, header: String = ""): PsiElement =
        elements(parse(body, header), AsnTypes.COMPONENT_TYPE_LIST).first()

    private fun value(tagClass: AsnTagClass, number: Long) = AsnTagValue(tagClass, BigInteger.valueOf(number))

    /**
     * Use case: the class, number and mode of written tags are read.
     * Expected: every part is found; a missing class is context-specific, a missing mode is `null`.
     */
    fun testPartsOfTag() {
        val application = tag("x [APPLICATION 5] IMPLICIT INTEGER ::= 1")
        assertEquals(AsnTagClass.APPLICATION, AsnTagSupport.classOf(application))
        assertEquals("APPLICATION", AsnTagSupport.classTokenOf(application)?.text)
        assertEquals(AsnTagMode.IMPLICIT, AsnTagSupport.writtenModeOf(application))
        assertEquals(value(AsnTagClass.APPLICATION, 5), AsnTagSupport.valueOf(application))

        val context = tag("x [3] INTEGER ::= 1")
        assertEquals(AsnTagClass.CONTEXT_SPECIFIC, AsnTagSupport.classOf(context))
        assertNull(AsnTagSupport.classTokenOf(context))
        assertNull(AsnTagSupport.writtenModeOf(context))
        assertEquals(BigInteger.valueOf(3), AsnTagSupport.numberOf(context))

        assertEquals(AsnTagClass.PRIVATE, AsnTagSupport.classOf(tag("x [PRIVATE 1] EXPLICIT INTEGER ::= 1")))
        assertEquals(AsnTagClass.UNIVERSAL, AsnTagSupport.classOf(tag("x [UNIVERSAL 1] INTEGER ::= 1")))
    }

    /**
     * Use case: tag numbers given as a negative literal, as a value reference and as something that cannot be read.
     * Expected: the literal and the value of an `INTEGER` assignment are read, everything else yields `null`.
     */
    fun testNumberOfTag() {
        val negative = tag("x [-4] INTEGER ::= 1")
        assertEquals(BigInteger.valueOf(-4), AsnTagSupport.numberOf(negative))
        assertTrue(AsnTagSupport.isNumberNegative(negative))
        assertEquals(BigInteger.valueOf(7), AsnTagSupport.numberOf(tag("n INTEGER ::= 7 x [n] INTEGER ::= 1")))
        assertNull(AsnTagSupport.numberOf(tag("x [unknown] INTEGER ::= 1")))
        assertNull(AsnTagSupport.numberOf(tag("b BOOLEAN ::= TRUE x [b] INTEGER ::= 1")))
        assertNull(AsnTagSupport.numberOf(tag("x [] INTEGER ::= 1")))
        assertFalse(AsnTagSupport.isNumberNegative(tag("x [] INTEGER ::= 1")))
    }

    /**
     * Use case: the tag default of the module is read, written and missing.
     * Expected: the written default, `EXPLICIT TAGS` if none is written.
     */
    fun testTagDefault() {
        assertNull(AsnTagSupport.writtenTagDefaultOf(tag("x [0] INTEGER ::= 1")))
        assertEquals(AsnTagDefault.EXPLICIT, AsnTagSupport.effectiveTagDefaultOf(tag("x [0] INTEGER ::= 1")))
        for (default in AsnTagDefault.entries) {
            val written = tag("x [0] INTEGER ::= 1", "${default.phrase} ")
            assertEquals(default, AsnTagSupport.writtenTagDefaultOf(written))
            assertEquals(default, AsnTagSupport.effectiveTagDefaultOf(written))
        }
    }

    /**
     * Use case: the mode of tags without a written mode, in front of a plain type and an untagged `CHOICE`, under
     * every tag default (X.680 (07/2002) clause 30.6).
     * Expected: explicit under `EXPLICIT TAGS` and in front of an untagged `CHOICE`, implicit otherwise; a written
     * mode always wins.
     */
    fun testEffectiveMode() {
        val choice = "x [0] CHOICE { a INTEGER } ::= a: 1"
        assertEquals(AsnTagMode.EXPLICIT, AsnTagSupport.effectiveModeOf(tag("x [0] INTEGER ::= 1")))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagSupport.effectiveModeOf(tag("x [0] INTEGER ::= 1", "IMPLICIT TAGS ")))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagSupport.effectiveModeOf(tag("x [0] INTEGER ::= 1", "AUTOMATIC TAGS ")))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagSupport.effectiveModeOf(tag(choice, "IMPLICIT TAGS ")))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagSupport.effectiveModeOf(tag(choice, "AUTOMATIC TAGS ")))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagSupport.effectiveModeOf(tag("x [0] EXPLICIT INTEGER ::= 1", "IMPLICIT TAGS ")))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagSupport.effectiveModeOf(tag("x [0] IMPLICIT INTEGER ::= 1")))
    }

    /**
     * Use case: several tags in front of a `CHOICE` (X.680 (07/2002) clauses 30.6 c and 30.8 look at the type behind
     * each tag).
     * Expected: only the innermost tag stands in front of an untagged `CHOICE`; `IMPLICIT` is only an error there.
     */
    fun testUntaggedChoiceBehindTag() {
        val both = tags("x [0] IMPLICIT [1] IMPLICIT CHOICE { a INTEGER } ::= a: 1")
        assertFalse(AsnTagSupport.isUntaggedChoiceBehind(both[0]))
        assertTrue(AsnTagSupport.isUntaggedChoiceBehind(both[1]))
        assertFalse(AsnTagSupport.isImplicitOnUntaggedChoice(both[0]))
        assertTrue(AsnTagSupport.isImplicitOnUntaggedChoice(both[1]))
        assertFalse(AsnTagSupport.isUntaggedChoiceBehind(tag("x [0] SEQUENCE { a INTEGER } ::= { a 1 }")))
    }

    /**
     * Use case: written modes that repeat the mode the tag has anyway, under every tag default.
     * Expected: redundant exactly as the inspection greys them out; `IMPLICIT` in front of an untagged `CHOICE` never is.
     */
    fun testRedundantMode() {
        assertTrue(AsnTagSupport.isModeRedundant(tag("x [0] EXPLICIT INTEGER ::= 1")))
        assertTrue(AsnTagSupport.isModeRedundant(tag("x [0] EXPLICIT INTEGER ::= 1", "EXPLICIT TAGS ")))
        assertFalse(AsnTagSupport.isModeRedundant(tag("x [0] EXPLICIT INTEGER ::= 1", "IMPLICIT TAGS ")))
        assertTrue(AsnTagSupport.isModeRedundant(tag("x [0] IMPLICIT INTEGER ::= 1", "IMPLICIT TAGS ")))
        assertTrue(AsnTagSupport.isModeRedundant(tag("x [0] IMPLICIT INTEGER ::= 1", "AUTOMATIC TAGS ")))
        assertFalse(AsnTagSupport.isModeRedundant(tag("x [0] IMPLICIT INTEGER ::= 1")))
        assertTrue(AsnTagSupport.isModeRedundant(tag("x [0] EXPLICIT CHOICE { a INTEGER } ::= a: 1", "AUTOMATIC TAGS ")))
        assertFalse(AsnTagSupport.isModeRedundant(tag("x [0] IMPLICIT CHOICE { a INTEGER } ::= a: 1", "AUTOMATIC TAGS ")))
        assertFalse(AsnTagSupport.isModeRedundant(tag("x [0] INTEGER ::= 1")))
    }

    /**
     * Use case: automatic tagging of component lists (X.680 (07/2002) clauses 24.2 and 28.2).
     * Expected: only under `AUTOMATIC TAGS` and only if no component is tagged; the components then get `[0]`, `[1]`.
     */
    fun testAutomaticTagging() {
        val automatic = list("x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 }", "AUTOMATIC TAGS ")
        assertTrue(AsnTagSupport.isAutomaticallyTagged(automatic))
        assertEquals(
            listOf(setOf(AsnTagValue.contextSpecific(0)), setOf(AsnTagValue.contextSpecific(1))),
            AsnTagSupport.componentTagsOf(automatic),
        )
        assertFalse(AsnTagSupport.isAutomaticallyTagged(list("x SEQUENCE { a [3] INTEGER, b INTEGER } ::= { }", "AUTOMATIC TAGS ")))
        assertFalse(AsnTagSupport.isAutomaticallyTagged(list("x SEQUENCE { a INTEGER } ::= { a 1 }", "IMPLICIT TAGS ")))
    }

    /**
     * Use case: the tags of types: tagged, builtin, a type reference and an untagged `CHOICE`.
     * Expected: the outermost tag, the universal tag, `null` and the tags of the alternatives.
     */
    fun testTagsOfTypes() {
        val file = parse(
            "a [APPLICATION 1] [2] INTEGER ::= 1 b BOOLEAN ::= TRUE c Unknown ::= 1 " +
                "d CHOICE { e INTEGER, f [3] BOOLEAN } ::= e: 1",
        )
        val types = elements(file, AsnTypes.VALUE_ASSIGNMENT)
            .map { checkNotNull(it.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi) }
        assertEquals(setOf(value(AsnTagClass.APPLICATION, 1)), AsnTagSupport.tagsOfType(types[0]))
        assertEquals(setOf(value(AsnTagClass.UNIVERSAL, 1)), AsnTagSupport.tagsOfType(types[1]))
        assertNull(AsnTagSupport.tagsOfType(types[2]))
        assertEquals(
            setOf(value(AsnTagClass.UNIVERSAL, 2), value(AsnTagClass.CONTEXT_SPECIFIC, 3)),
            AsnTagSupport.tagsOfType(types[3]),
        )
    }

    /**
     * Use case: an untagged `CHOICE` whose alternatives are tagged automatically, or of an unknown type.
     * Expected: the automatic tags of the alternatives; `null` as soon as one alternative is unknown.
     */
    fun testTagsOfChoiceAlternatives() {
        val automatic = parse("x CHOICE { a INTEGER, b INTEGER } ::= a: 1", "AUTOMATIC TAGS ")
        val choice = elements(automatic, AsnTypes.TYPE_NOTATION).first()
        assertEquals(setOf(AsnTagValue.contextSpecific(0), AsnTagValue.contextSpecific(1)), AsnTagSupport.tagsOfType(choice))

        val unknown = parse("x CHOICE { a INTEGER, b Unknown } ::= a: 1")
        assertNull(AsnTagSupport.tagsOfType(elements(unknown, AsnTypes.TYPE_NOTATION).first()))
    }

    /**
     * Use case: queries on elements outside of a module or without the expected structure.
     * Expected: `null`, an empty list or `false`, never an exception.
     */
    fun testIncompleteStructures() {
        val element: PsiElement = myFixture.configureByText(AsnFileType, "")
        assertNull(AsnTagSupport.moduleOf(element))
        assertNull(AsnTagSupport.writtenTagDefaultOf(element))
        assertEmpty(AsnTagSupport.tagsOf(element))
        assertNull(AsnTagSupport.typeNotationOf(element))
        assertFalse(AsnTagSupport.isUntaggedChoiceBehind(element))
        assertNull(AsnTagSupport.typeNotationOfComponent(element))
        assertNull(AsnTagSupport.tagDefaultAnchorOf(element))
        assertEmpty(AsnTagSupport.automaticTagsOf(element))
    }

    /**
     * Use case: the tags automatic tagging gives the components of a list without tags under `AUTOMATIC TAGS`, with
     * an untagged `CHOICE` among them.
     * Expected: one tag per component, numbered by position, `EXPLICIT` for the `CHOICE` and `IMPLICIT` otherwise,
     * written like `[1] EXPLICIT`; none for a list with a tagged component or under another tag default.
     */
    fun testAutomaticTags() {
        val automatic = AsnTagSupport.automaticTagsOf(
            list("x SEQUENCE { a INTEGER, b CHOICE { c INTEGER } } ::= { a 1, b c: 2 }", "AUTOMATIC TAGS "),
        )
        assertEquals(listOf(0, 1), automatic.map { it.number })
        assertEquals(listOf(AsnTagMode.IMPLICIT, AsnTagMode.EXPLICIT), automatic.map { it.mode })
        assertEquals(listOf("INTEGER", "CHOICE"), automatic.map { it.typeNotation.text.substringBefore(' ') })
        assertEquals(listOf("[0] IMPLICIT", "[1] EXPLICIT"), automatic.map { it.text })
        assertEquals(AsnTagMode.EXPLICIT, AsnTagSupport.automaticModeOf(automatic[1].typeNotation))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagSupport.automaticModeOf(automatic[0].typeNotation))

        assertEmpty(AsnTagSupport.automaticTagsOf(list("x SEQUENCE { a [0] INTEGER, b INTEGER } ::= { a 1, b 2 }", "AUTOMATIC TAGS ")))
        assertEmpty(AsnTagSupport.automaticTagsOf(list("x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 }", "IMPLICIT TAGS ")))
    }

    /**
     * Use case: the place of the tag default in module headers with and without encoding reference default.
     * Expected: the encoding reference default if written, otherwise `DEFINITIONS`.
     */
    fun testTagDefaultAnchor() {
        val plain = parse("x INTEGER ::= 1")
        val plainModule = checkNotNull(elements(plain, AsnTypes.MODULE_DEFINITION).firstOrNull())
        assertEquals("DEFINITIONS", AsnTagSupport.tagDefaultAnchorOf(plainModule)?.text)

        val encoded = myFixture.configureByText(AsnFileType, "M DEFINITIONS XER INSTRUCTIONS ::= BEGIN x INTEGER ::= 1 END")
        val encodedModule = checkNotNull(elements(encoded, AsnTypes.MODULE_DEFINITION).firstOrNull())
        assertEquals(AsnTypes.ENCODING_REFERENCE_DEFAULT, AsnTagSupport.tagDefaultAnchorOf(encodedModule)?.node?.elementType)
    }
}
