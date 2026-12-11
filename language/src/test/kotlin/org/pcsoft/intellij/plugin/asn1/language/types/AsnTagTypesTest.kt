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

package org.pcsoft.intellij.plugin.asn1.language.types

import junit.framework.TestCase
import java.math.BigInteger

/**
 * Tests for the tagging types [AsnTagClass], [AsnTagValue], [AsnTagDefault], [AsnTagMode] and the universal tags of
 * [AsnBuiltinType] (ITU-T X.680 (07/2002) clauses 8.4, 12 and 30).
 */
class AsnTagTypesTest : TestCase() {
    /**
     * Use case: a tag of each class is written as text, e.g. in a message.
     * Expected: the context-specific class has no keyword, the others are written with theirs.
     */
    fun testTagValueText() {
        assertEquals("[0]", AsnTagValue(AsnTagClass.CONTEXT_SPECIFIC, BigInteger.ZERO).toString())
        assertEquals("[APPLICATION 5]", AsnTagValue(AsnTagClass.APPLICATION, BigInteger.valueOf(5)).toString())
        assertEquals("[PRIVATE 1]", AsnTagValue(AsnTagClass.PRIVATE, BigInteger.ONE).toString())
        assertEquals("[UNIVERSAL 2]", AsnTagValue(AsnTagClass.UNIVERSAL, BigInteger.TWO).toString())
    }

    /**
     * Use case: the universal tag of builtin types is looked up.
     * Expected: the numbers of X.680 clause 8.4, the collections share the tag of their structure, `CHOICE` has none.
     */
    fun testUniversalTags() {
        assertEquals(AsnTagValue(AsnTagClass.UNIVERSAL, BigInteger.valueOf(2)), AsnTagValue.universalOf(AsnBuiltinType.INTEGER))
        assertEquals(1, AsnBuiltinType.BOOLEAN.universalTagNumber)
        assertEquals(16, AsnBuiltinType.SEQUENCE.universalTagNumber)
        assertEquals(16, AsnBuiltinType.SEQUENCE_OF.universalTagNumber)
        assertEquals(17, AsnBuiltinType.SET_OF.universalTagNumber)
        assertEquals(12, AsnBuiltinType.UTF8_STRING.universalTagNumber)
        assertEquals(36, AsnBuiltinType.RELATIVE_OID_IRI.universalTagNumber)
        assertNull(AsnBuiltinType.CHOICE.universalTagNumber)
        assertNull(AsnTagValue.universalOf(AsnBuiltinType.CHOICE))
    }

    /**
     * Use case: every builtin type except the collections and `CHOICE` is a type of its own.
     * Expected: no two of them share a universal tag.
     */
    fun testUniversalTagsAreDistinct() {
        val numbers = AsnBuiltinType.entries
            .filter { !it.isCollection && it != AsnBuiltinType.CHOICE }
            .map { it.universalTagNumber }
        assertEquals(numbers.size, numbers.toSet().size)
    }

    /**
     * Use case: automatic tagging assigns context-specific tags.
     * Expected: the tag has the context-specific class and the given number.
     */
    fun testContextSpecificTag() {
        assertEquals(AsnTagValue(AsnTagClass.CONTEXT_SPECIFIC, BigInteger.valueOf(3)), AsnTagValue.contextSpecific(3))
    }

    /**
     * Use case: the mode of a tag without `IMPLICIT`/`EXPLICIT` is determined (X.680 (07/2002) clause 30.6).
     * Expected: explicit under `EXPLICIT TAGS` and in front of an untagged `CHOICE`, implicit otherwise.
     */
    fun testImpliedMode() {
        assertEquals(AsnTagMode.EXPLICIT, AsnTagDefault.EXPLICIT.impliedMode(false))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagDefault.EXPLICIT.impliedMode(true))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagDefault.IMPLICIT.impliedMode(false))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagDefault.IMPLICIT.impliedMode(true))
        assertEquals(AsnTagMode.IMPLICIT, AsnTagDefault.AUTOMATIC.impliedMode(false))
        assertEquals(AsnTagMode.EXPLICIT, AsnTagDefault.AUTOMATIC.impliedMode(true))
    }

    /**
     * Use case: a module without a tag default (X.680 (07/2002) clause 12.2).
     * Expected: `EXPLICIT TAGS` applies; a written default applies as written.
     */
    fun testEffectiveTagDefault() {
        assertEquals(AsnTagDefault.EXPLICIT, AsnTagDefault.effective(null))
        assertEquals(AsnTagDefault.AUTOMATIC, AsnTagDefault.effective(AsnTagDefault.AUTOMATIC))
        assertEquals("IMPLICIT TAGS", AsnTagDefault.IMPLICIT.phrase)
    }

    /**
     * Use case: the mode of a tag is switched and the class keyword is written.
     * Expected: each mode has the other as opposite; the prefix of a class ends in front of the number.
     */
    fun testModeAndClassTexts() {
        assertEquals(AsnTagMode.IMPLICIT, AsnTagMode.EXPLICIT.opposite)
        assertEquals(AsnTagMode.EXPLICIT, AsnTagMode.IMPLICIT.opposite)
        assertEquals("IMPLICIT", AsnTagMode.IMPLICIT.keyword)
        assertEquals("[", AsnTagClass.CONTEXT_SPECIFIC.prefix)
        assertEquals("[PRIVATE ", AsnTagClass.PRIVATE.prefix)
        assertNull(AsnTagClass.CONTEXT_SPECIFIC.keyword)
    }
}
