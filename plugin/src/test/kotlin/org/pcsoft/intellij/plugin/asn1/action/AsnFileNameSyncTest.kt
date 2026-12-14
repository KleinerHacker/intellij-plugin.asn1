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

import junit.framework.TestCase

/**
 * Tests for [AsnFileNameSync]: the file name follows the module name as long as both are equal.
 */
class AsnFileNameSyncTest : TestCase() {
    /**
     * Use case: the user types the module name and never touches the file name.
     * Expected: the file name equals the module name after every change.
     */
    fun testFileNameFollowsModuleName() {
        val sync = AsnFileNameSync()
        assertEquals("M", sync.moduleNameChanged("M"))
        assertEquals("My", sync.moduleNameChanged("My"))
        assertEquals("", sync.moduleNameChanged(""))
        assertTrue(sync.isCoupled)
    }

    /**
     * Use case: the user changes the file name to something else than the module name, then edits the module name.
     * Expected: the file name stays as typed.
     */
    fun testDeviatingFileNameStaysWhenModuleNameChanges() {
        val sync = AsnFileNameSync()
        sync.moduleNameChanged("Mod")
        sync.fileNameChanged("other")
        assertFalse(sync.isCoupled)
        assertEquals("other", sync.moduleNameChanged("Module"))
        assertEquals("other", sync.moduleNameChanged("Module2"))
    }

    /**
     * Use case: the user changed the file name, then types it equal to the module name again.
     * Expected: both are coupled again, the file name follows the next module name change.
     */
    fun testFileNameCoupledAgainWhenEqual() {
        val sync = AsnFileNameSync()
        sync.moduleNameChanged("Mod")
        sync.fileNameChanged("other")
        sync.fileNameChanged("Mod")
        assertTrue(sync.isCoupled)
        assertEquals("Mod2", sync.moduleNameChanged("Mod2"))
    }

    /**
     * Use case: the file name differs from the module name only in the case.
     * Expected: they are not equal, the file name is not changed with the module name.
     */
    fun testComparisonIsCaseSensitive() {
        val sync = AsnFileNameSync()
        sync.moduleNameChanged("Mod")
        sync.fileNameChanged("mod")
        assertFalse(sync.isCoupled)
        assertEquals("mod", sync.moduleNameChanged("Module"))
    }
}
