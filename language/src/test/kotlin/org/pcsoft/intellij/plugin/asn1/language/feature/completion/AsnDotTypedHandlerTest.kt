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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnDotTypedHandler]: whether it asks the platform to schedule the completion autopopup for "." (an
 * ObjectClassFieldType, X.681 clause 14) and lets every other character and every other file type pass through to
 * the platform's own default handling untouched.
 */
class AsnDotTypedHandlerTest : BasePlatformTestCase() {
    private val handler = AsnDotTypedHandler()

    /**
     * Use case: "." is typed in an ASN.1 file.
     * Expected: the handler schedules the autopopup and stops the chain of typed handler delegates for this
     * character.
     */
    fun testDotInAnAsnFileSchedulesAutoPopup() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x OPERATION<caret> END")

        val result = handler.checkAutoPopup('.', project, myFixture.editor, myFixture.file)

        assertEquals(TypedHandlerDelegate.Result.STOP, result)
    }

    /**
     * Use case: a character other than "." is typed in an ASN.1 file.
     * Expected: the handler leaves the decision to the platform's default handling.
     */
    fun testOtherCharacterInAnAsnFileLeavesTheDefaultBehaviour() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x INTEGER<caret> END")

        val result = handler.checkAutoPopup('x', project, myFixture.editor, myFixture.file)

        assertEquals(TypedHandlerDelegate.Result.CONTINUE, result)
    }

    /**
     * Use case: "." is typed in a file of an unrelated language.
     * Expected: the handler leaves the decision to the platform's default handling, so other languages keep their
     * own autopopup behaviour behind a dot.
     */
    fun testDotInAnUnrelatedFileLeavesTheDefaultBehaviour() {
        myFixture.configureByText("test.txt", "abc")

        val result = handler.checkAutoPopup('.', project, myFixture.editor, myFixture.file)

        assertEquals(TypedHandlerDelegate.Result.CONTINUE, result)
    }
}
