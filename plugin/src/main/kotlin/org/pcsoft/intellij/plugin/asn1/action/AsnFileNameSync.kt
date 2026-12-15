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

/**
 * The coupling of the file name to the module name in the new file dialog: as long as the file name equals the
 * module name, it follows every change of the module name. Once it differs (the user changed it), it stays as it is
 * when the module name changes. Typing the module name into the file name couples both again. The comparison is exact,
 * the case counts.
 */
class AsnFileNameSync {
    /**
     * The current module name.
     */
    var moduleName: String = ""
        private set

    /**
     * The current file name, without extension.
     */
    var fileName: String = ""
        private set

    /**
     * Whether the file name follows the module name, i.e. both are equal.
     */
    val isCoupled: Boolean get() = fileName == moduleName

    /**
     * Sets the new module name and returns the resulting file name: the new module name if the file name was equal
     * to the old one, the unchanged file name otherwise.
     */
    fun moduleNameChanged(name: String): String {
        if (isCoupled) fileName = name
        moduleName = name
        return fileName
    }

    /**
     * Sets the file name as changed by the user (or as set by [moduleNameChanged]).
     */
    fun fileNameChanged(name: String) {
        fileName = name
    }
}
