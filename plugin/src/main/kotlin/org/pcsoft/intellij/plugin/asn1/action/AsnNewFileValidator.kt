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

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.PathUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnModuleFileSupport

/**
 * The checks of the input of the new file dialog, independent of any user interface. Every function returns the
 * localized error message, or `null` if the input is valid.
 */
object AsnNewFileValidator {
    private val MODULE_CHARACTERS = Regex("[A-Za-z0-9-]*")
    private val ENCODING_REFERENCE = Regex("[A-Z](-?[A-Z0-9])*")

    /**
     * The reserved words of ASN.1 (ITU-T X.680 clause 12.38) that look like a module reference.
     */
    private val RESERVED = setOf(
        "ABSENT", "ABSTRACT-SYNTAX", "ALL", "APPLICATION", "AUTOMATIC", "BEGIN", "BIT", "BMPString", "BOOLEAN", "BY",
        "CHARACTER", "CHOICE", "CLASS", "COMPONENT", "COMPONENTS", "CONSTRAINED", "CONTAINING", "DATE", "DATE-TIME",
        "DEFAULT", "DEFINITIONS", "DURATION", "EMBEDDED", "ENCODED", "ENCODING-CONTROL", "END", "ENUMERATED", "EXCEPT",
        "EXPLICIT", "EXPORTS", "EXTENSIBILITY", "EXTERNAL", "FALSE", "FROM", "GeneralizedTime", "GeneralString",
        "GraphicString", "IA5String", "IDENTIFIER", "IMPLICIT", "IMPLIED", "IMPORTS", "INCLUDES", "INSTANCE",
        "INSTRUCTIONS", "INTEGER", "INTERSECTION", "ISO646String", "MAX", "MIN", "MINUS-INFINITY", "NULL",
        "NumericString", "OBJECT", "ObjectDescriptor", "OCTET", "OF", "OID-IRI", "OPTIONAL", "PATTERN", "PDV",
        "PLUS-INFINITY", "PRESENT", "PrintableString", "PRIVATE", "REAL", "RELATIVE-OID", "RELATIVE-OID-IRI",
        "SEQUENCE", "SET", "SETTINGS", "SIZE", "STRING", "SYNTAX", "T61String", "TAGS", "TeletexString", "TIME",
        "TIME-OF-DAY", "TRUE", "TYPE-IDENTIFIER", "UNION", "UNIQUE", "UNIVERSAL", "UniversalString", "UTCTime",
        "UTF8String", "VideotexString", "VisibleString", "WITH",
    )

    /**
     * The error of the module [name]: it must not be empty, must start with an upper case letter A-Z, may only
     * contain the letters A-Z and a-z, digits and hyphens, no two hyphens in a row, none at the end, and must not
     * be a reserved word of ASN.1.
     */
    fun moduleName(name: String): String? = when {
        name.isEmpty() -> AsnBundle.message("new-file.error.module-empty")
        name.first() !in 'A'..'Z' -> AsnBundle.message("new-file.error.module-start")
        !MODULE_CHARACTERS.matches(name) -> AsnBundle.message("new-file.error.module-chars")
        name.contains("--") -> AsnBundle.message("new-file.error.module-hyphen-double")
        name.endsWith("-") -> AsnBundle.message("new-file.error.module-hyphen-end")
        name in RESERVED -> AsnBundle.message("new-file.error.module-reserved", name)
        !AsnModuleFileSupport.isValidModuleReference(name) -> AsnBundle.message("new-file.error.module-chars")
        else -> null
    }

    /**
     * The error of the [fileName] (with its extension): it must not be empty, must not start or end with a blank
     * and must be a valid file name of the platform, which excludes path separators and reserved characters.
     */
    fun fileName(fileName: String): String? = when {
        fileName.isEmpty() -> AsnBundle.message("new-file.error.file-empty")
        fileName != fileName.trim() || fileName.all { it == '.' } || !PathUtil.isValidFileName(fileName) ->
            AsnBundle.message("new-file.error.file-invalid")
        else -> null
    }

    /**
     * The error if a file named [fileName] (with its extension) already exists in [directory]; `null` if it does
     * not or if there is no directory to check.
     */
    fun fileExists(directory: VirtualFile?, fileName: String): String? =
        if (directory?.findChild(fileName) != null) AsnBundle.message("new-file.error.file-exists", fileName) else null

    /**
     * The error of the object identifier [arcs] (e.g. `iso(1) 3`, without braces): an empty text is valid, since
     * the object identifier is optional; otherwise the arcs are parsed as the object identifier of a module header
     * and every syntax error of that text is reported.
     */
    fun objectIdentifier(project: Project, arcs: String): String? {
        if (arcs.isBlank()) return null
        val probe = "Probe { $arcs } DEFINITIONS ::= BEGIN END"
        val file = PsiFileFactory.getInstance(project).createFileFromText("probe.asn", AsnLanguage, probe)
        return if (PsiTreeUtil.hasErrorElements(file)) AsnBundle.message("new-file.error.oid-invalid") else null
    }

    /**
     * The error of the encoding reference [reference] (e.g. `XER`): an empty text is valid, since it is optional;
     * otherwise only the upper case letters A-Z, digits and single hyphens are allowed, starting with a letter.
     */
    fun encodingReference(reference: String): String? =
        if (reference.isEmpty() || ENCODING_REFERENCE.matches(reference) && !reference.endsWith("-")) null
        else AsnBundle.message("new-file.error.encoding-invalid")
}
