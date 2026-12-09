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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.OUTSIDE_ROOT
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.SATISFIED
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.UNKNOWN
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.VIOLATED

/**
 * Tests for the types describing constraints: [AsnConstraintKind], [AsnConstraintResult] and [AsnTimeSettings].
 */
class AsnConstraintTypesTest : BasePlatformTestCase() {
    private fun typesOf(kind: AsnConstraintKind) = AsnBuiltinType.entries.filter { kind.appliesTo(it) }.toSet()

    /**
     * Use case: the applicability tables of ITU-T X.680.
     * Expected: a few representative rows and columns.
     */
    fun testApplicability() {
        assertEquals(AsnBuiltinType.entries.toSet(), typesOf(AsnConstraintKind.SINGLE_VALUE))
        assertEquals(
            setOf(AsnBuiltinType.SEQUENCE_OF, AsnBuiltinType.SET_OF),
            typesOf(AsnConstraintKind.SINGLE_INNER),
        )
        assertEquals(
            setOf(AsnBuiltinType.BIT_STRING, AsnBuiltinType.OCTET_STRING),
            typesOf(AsnConstraintKind.CONTENTS),
        )
        assertTrue(AsnConstraintKind.SIZE.appliesTo(AsnBuiltinType.OBJECT_DESCRIPTOR))
        assertFalse(AsnConstraintKind.PATTERN.appliesTo(AsnBuiltinType.OBJECT_DESCRIPTOR))
        assertFalse(AsnConstraintKind.CONTAINED_SUBTYPE.appliesTo(AsnBuiltinType.CHARACTER_STRING))
        assertTrue(AsnConstraintKind.MULTIPLE_INNER.appliesTo(AsnBuiltinType.REAL))
        assertTrue(AsnConstraintKind.VALUE_RANGE.appliesTo(AsnBuiltinType.IA5_STRING, inAlphabet = true))
        assertFalse(AsnConstraintKind.PATTERN.appliesTo(AsnBuiltinType.IA5_STRING, inAlphabet = true))
    }

    /**
     * Use case: combining the results of the elements of a constraint.
     * Expected: union, intersection and complement keep "unknown" where it cannot be decided.
     */
    fun testResultCombination() {
        assertEquals(SATISFIED, VIOLATED or SATISFIED)
        assertEquals(UNKNOWN, VIOLATED or UNKNOWN)
        assertEquals(OUTSIDE_ROOT, VIOLATED or OUTSIDE_ROOT)
        assertEquals(VIOLATED, VIOLATED or VIOLATED)
        assertEquals(VIOLATED, SATISFIED and VIOLATED)
        assertEquals(OUTSIDE_ROOT, UNKNOWN and OUTSIDE_ROOT)
        assertEquals(UNKNOWN, SATISFIED and UNKNOWN)
        assertEquals(SATISFIED, SATISFIED and SATISFIED)
        assertEquals(
            listOf(VIOLATED, SATISFIED, SATISFIED, UNKNOWN),
            listOf(SATISFIED, VIOLATED, OUTSIDE_ROOT, UNKNOWN).map { it.negate() },
        )
    }

    /**
     * Use case: valid and invalid property settings of `TIME`.
     * Expected: `null` for valid ones, otherwise the offending part.
     */
    fun testTimeSettings() {
        assertNull(AsnTimeSettings.firstInvalidPart("Basic=Date Date=YMD Year=L5"))
        assertNull(AsnTimeSettings.firstInvalidPart("Basic=Rec-Interval Recurrence=R2"))
        assertEquals("", AsnTimeSettings.firstInvalidPart(""))
        assertEquals("Colour=Red", AsnTimeSettings.firstInvalidPart("Colour=Red"))
        assertEquals("Time", AsnTimeSettings.firstInvalidPart("Time"))
    }
}
