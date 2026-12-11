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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleDefinition
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleIdentifier

/**
 * Shared helpers of the inspections and quick fixes that relate a module definition to the file it is written in.
 * X.680 itself knows no files; the conventions checked here (one module per file, file named like the module) are
 * conventions of tools and module collections. Every helper tolerates incomplete trees and returns `null` (or an
 * empty result) instead of failing.
 */
object AsnModuleFileSupport {
    /**
     * A module reference as defined by X.680 clause 12.2/12.5: an upper case letter, followed by letters and
     * digits, single hyphens allowed between them, none at the end.
     */
    private val MODULE_REFERENCE = Regex("[A-Z](-?[A-Za-z0-9])*")

    /**
     * A run of characters that may not occur in a module reference.
     */
    private val SEPARATORS = Regex("[^A-Za-z0-9]+")

    /**
     * The name token of [module] - the upper case module reference, or the wrongly lower case identifier the
     * parser tolerates - or `null` if the module header has no name yet. The identifier is looked up without
     * the generated not-null getter, so a broken tree never fails here.
     */
    fun nameElement(module: AsnModuleDefinition): PsiElement? {
        val identifier = PsiTreeUtil.getChildOfType(module, AsnModuleIdentifier::class.java) ?: return null
        return identifier.upperReference ?: identifier.identifier
    }

    /**
     * All module definitions written directly in [file], in text order.
     */
    fun modules(file: PsiFile): List<AsnModuleDefinition> =
        PsiTreeUtil.getChildrenOfTypeAsList(file, AsnModuleDefinition::class.java)

    /**
     * Whether [name] is a valid module reference and may therefore become the name of a module.
     */
    fun isValidModuleReference(name: String): Boolean = MODULE_REFERENCE.matches(name)

    /**
     * The module reference closest to [name], e.g. a file name: every run of characters other than ASCII letters and
     * digits becomes a single hyphen (none at the start or end) and the first letter is made upper case, so `test`
     * becomes `Test` and `my_module` becomes `My-module`. `null` if [name] does not start with an ASCII letter (after
     * leading separators), since no module reference can be derived from it then.
     */
    fun toModuleReference(name: String): String? {
        val first = name.firstOrNull { it.isLetterOrDigit() } ?: return null
        if (first !in 'a'..'z' && first !in 'A'..'Z') return null
        val reference = name.split(SEPARATORS).filter { it.isNotEmpty() }.joinToString("-")
            .replaceFirstChar { it.uppercaseChar() }
        return reference.takeIf { isValidModuleReference(it) }
    }

    /**
     * The name of [file] without its extension, or `null` if the file has no backing virtual file.
     */
    fun baseName(file: PsiFile): String? = file.originalFile.virtualFile?.nameWithoutExtension

    /**
     * The file name made of [baseName] and the extension of [file] (`asn` or `asn1`); without an extension just
     * [baseName].
     */
    fun fileName(file: PsiFile, baseName: String): String {
        val extension = file.originalFile.virtualFile?.extension
        return if (extension.isNullOrEmpty()) baseName else "$baseName.$extension"
    }

    /**
     * Whether a file named [fileName] other than [file] itself already exists in the directory of [file]. A file
     * without a directory counts as blocked, since nothing can be created or renamed next to it.
     */
    fun isBlocked(file: PsiFile, fileName: String): Boolean {
        val original = file.originalFile
        val directory = original.containingDirectory ?: return true
        val existing = directory.virtualFile.findChild(fileName) ?: return false
        return existing != original.virtualFile
    }
}
