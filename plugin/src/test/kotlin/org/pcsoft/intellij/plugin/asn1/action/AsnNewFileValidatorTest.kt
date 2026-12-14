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

package org.pcsoft.intellij.plugin.asn1.action

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnNewFileValidator]: invalid module names, file names, object identifiers and encoding references
 * are rejected, valid ones are accepted.
 */
class AsnNewFileValidatorTest : BasePlatformTestCase() {
    /**
     * Use case: valid module names are typed.
     * Expected: no error.
     */
    fun testValidModuleNames() {
        for (name in listOf("A", "Test", "My-Module", "Module2", "A-b-C-1", "Begin")) {
            assertNull(name, AsnNewFileValidator.moduleName(name))
        }
    }

    /**
     * Use case: invalid module names are typed: empty, lower case start, digit start, blank, umlaut, special
     * characters, double hyphen, hyphen at the end, reserved words.
     * Expected: every one is rejected with a message.
     */
    fun testInvalidModuleNames() {
        for (name in listOf("", "test", "1Test", "-Test", "My Module", "Mödule", "My_Module", "My.Module", "A--B", "A-", "BEGIN", "END", "INTEGER", "UTF8String")) {
            assertNotNull(name, AsnNewFileValidator.moduleName(name))
        }
    }

    /**
     * Use case: file names are typed.
     * Expected: valid names pass; empty names, path separators, only dots and surrounding blanks are rejected.
     */
    fun testFileNames() {
        assertNull(AsnNewFileValidator.fileName("Test.asn"))
        assertNull(AsnNewFileValidator.fileName("my-file.asn1"))
        for (name in listOf("", ".", "..", "a/b.asn", "a\\b.asn", " Test.asn", "Test.asn ")) {
            assertNotNull(name, AsnNewFileValidator.fileName(name))
        }
    }

    /**
     * Use case: the target directory contains a file of the chosen name.
     * Expected: that name is rejected, another one is accepted; without directory nothing is rejected.
     */
    fun testExistingFile() {
        val directory = myFixture.addFileToProject("validator/Existing.asn", "").containingDirectory.virtualFile
        assertNotNull(AsnNewFileValidator.fileExists(directory, "Existing.asn"))
        assertNull(AsnNewFileValidator.fileExists(directory, "Existing.asn1"))
        assertNull(AsnNewFileValidator.fileExists(directory, "Other.asn"))
        assertNull(AsnNewFileValidator.fileExists(null, "Existing.asn"))
    }

    /**
     * Use case: object identifiers are given as text.
     * Expected: empty and valid arcs pass; incomplete or broken text is rejected.
     */
    fun testObjectIdentifier() {
        assertNull(AsnNewFileValidator.objectIdentifier(project, ""))
        assertNull(AsnNewFileValidator.objectIdentifier(project, "iso(1) identified-organization(3) 6"))
        assertNull(AsnNewFileValidator.objectIdentifier(project, "1 3 6 1"))
        assertNotNull(AsnNewFileValidator.objectIdentifier(project, "iso("))
        assertNotNull(AsnNewFileValidator.objectIdentifier(project, "iso(1"))
        assertNotNull(AsnNewFileValidator.objectIdentifier(project, "} DEFINITIONS"))
    }

    /**
     * Use case: encoding references are typed.
     * Expected: empty and upper case references pass; lower case, digit start and a hyphen at the end are rejected.
     */
    fun testEncodingReference() {
        assertNull(AsnNewFileValidator.encodingReference(""))
        assertNull(AsnNewFileValidator.encodingReference("XER"))
        assertNull(AsnNewFileValidator.encodingReference("A-B1"))
        for (reference in listOf("xer", "1X", "XER-", "X--R", "X R")) {
            assertNotNull(reference, AsnNewFileValidator.encodingReference(reference))
        }
    }
}
