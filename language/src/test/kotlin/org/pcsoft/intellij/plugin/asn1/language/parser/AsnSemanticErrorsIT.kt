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

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnMultipleModulesInspection
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRedundantTagModeInspection
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import java.util.Properties

/**
 * Integration test over one ASN.1 file (`parsing/AsnSemanticErrors.asn`) that is syntactically correct but wrong in its
 * content: duplicates, wrong kinds, wrong types, violated constraints, broken classes and so on.
 *
 * It guards the tolerance model (skill `parser`): the lexer and the grammar accept whatever is written, only the
 * annotators report mistakes of the content. A change of the grammar that makes the parser report an error element
 * for such a mistake, or that lets it lose a part of the text, fails here. The sample is complete against the message
 * bundle: [testEveryMessageOfTheAnnotatorsIsProvoked] fails as soon as a message exists that the sample does not
 * provoke, so every new check needs its mistake in the sample.
 */
class AsnSemanticErrorsIT : BasePlatformTestCase() {
    private val sample: String by lazy {
        val resource = checkNotNull(javaClass.getResource(SAMPLE_PATH)) { "Missing test resource $SAMPLE_PATH" }
        resource.readText().replace("\r\n", "\n")
    }

    private fun parse(text: String) = PsiFileFactory.getInstance(project).createFileFromText("Sample.asn", AsnFileType, text)

    private fun errorsOf(text: String): List<String> {
        val file = parse(text)
        val errors = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).map {
            describe(text, it.textOffset, it.errorDescription)
        }
        // A token that stands loose in the module body is an assignment the parser lost: the annotator reports it as
        // "unexpected token", but it is a failure of the parser, not a mistake of the content.
        val loose = PsiTreeUtil.collectElements(file) {
            it.parent?.node?.elementType == AsnTypes.MODULE_BODY && it.firstChild == null && it !is PsiWhiteSpace && it !is PsiComment
        }.take(1).map { describe(text, it.textOffset, "unexpected token '${it.text}' in the module body") }
        return errors + loose
    }

    private fun describe(text: String, offset: Int, message: String): String {
        val line = text.substring(0, offset).count { c -> c == '\n' } + 1
        return "line $line: $message at '${text.substring(offset).take(40).replace("\n", " ")}'"
    }

    /**
     * Use case: the file with mistakes of the content only is parsed, as the editor does it while the user writes.
     * Expected: not one error element of the parser, and the tree covers the whole text, so no mistake of the content
     * makes the parser stumble or lose text.
     */
    fun testParserAcceptsEveryMistakeOfTheContent() {
        val file = parse(sample)

        assertEquals(sample, file.text)
        assertEquals(emptyList<String>(), errorsOf(sample))
    }

    /**
     * Use case: the mistakes are written one after the other, so every module and every assignment is parsed on its own
     * in a smaller file as well (the text of a module must not depend on its neighbours).
     * Expected: every module of the sample parses without error element when it stands alone.
     */
    fun testEveryModuleParsesOnItsOwn() {
        val modules = ArrayList<String>()
        val current = ArrayList<String>()
        for (line in sample.lines()) {
            if (current.isEmpty() && "DEFINITIONS" in line && "BEGIN" in line) current += line
            else if (current.isNotEmpty()) current += line
            if (current.isNotEmpty() && (line.trim() == "END" || line.trimEnd().endsWith("BEGIN END"))) {
                modules += current.joinToString("\n")
                current.clear()
            }
        }
        assertTrue("modules found: ${modules.size}", modules.size >= 11)
        val problems = modules.flatMap { module -> errorsOf(module).map { "${module.lineSequence().first()}: $it" } }
        assertEquals(emptyList<String>(), problems)
    }

    /**
     * Use case: every single line of the body of a module is parsed alone in a module of its own.
     * Expected: no line, taken for itself, makes the parser report an error element.
     */
    fun testEveryAssignmentParsesOnItsOwn() {
        val lines = sample.lines().filter { line ->
            val trimmed = line.trim()
            trimmed.isNotEmpty() && !trimmed.startsWith("--") && line.startsWith("    ") &&
                trimmed.contains("::=") && !trimmed.endsWith("{") && !trimmed.contains("first line")
        }
        assertTrue("lines found: ${lines.size}", lines.size > 60)
        val problems = lines.flatMap { line ->
            errorsOf("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\n$line\nEND").map { "${line.trim()}: $it" }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /**
     * Use case: the sample is cut at every line break and at every token, as when the user types it from the top.
     * Expected: the parser never throws and the tree always covers the text (error elements are allowed here, the text
     * is incomplete).
     */
    fun testEveryPrefixIsCovered() {
        val cuts = sample.indices.filter { sample[it] == '\n' || sample[it] == ' ' || sample[it] == '{' || sample[it] == '}' }
        for (end in cuts) {
            val prefix = sample.substring(0, end)
            assertEquals("prefix of $end characters", prefix, parse(prefix).text)
        }
    }

    /**
     * Use case: the sample is checked by the annotators as in the editor.
     * Expected: no exception is thrown by any annotator on any of the mistakes, there are errors, warnings and hints,
     * and none of them is an error of the parser (its messages are `parser.*` of the bundle).
     */
    fun testAnnotatorsSurviveEveryMistake() {
        val infos = highlight()

        assertTrue(infos.any { it.severity == HighlightSeverity.ERROR })
        assertTrue(infos.any { it.severity == HighlightSeverity.WARNING })
        assertTrue(infos.any { it.severity == HighlightSeverity.WEAK_WARNING })
        val parserMessages = bundle().filterKeys { it.startsWith("parser.") && !it.startsWith("parser.token.") }
            .map { pattern(it.value) }
        val parserErrors = infos.filter { info ->
            info.severity == HighlightSeverity.ERROR && info.description != null &&
                parserMessages.any { it.matches(info.description) }
        }.map { "${it.description} at line ${sample.substring(0, it.startOffset).count { c -> c == '\n' } + 1}" }
        assertEquals(emptyList<String>(), parserErrors)
    }

    /**
     * Use case: a message was added to the bundle (annotator or inspection) and nobody provoked it in the sample.
     * Expected: every message of the annotators and inspections is shown at least once for the sample, so the sample
     * stays complete and the test of the tolerance covers every check. Only the file name inspection is excluded, as it
     * depends on the name of the file and is covered by `AsnAnnotatorCatalogIT`.
     */
    fun testEveryMessageOfTheAnnotatorsIsProvoked() {
        val infos = highlight()
        val descriptions = infos.mapNotNull { it.description }.toSet()
        val from = sample.indexOf("PlainOnly ::=")
        val to = sample.indexOf("END", from)
        val around = infos.filter { it.startOffset in from..to }
            .joinToString("; ") { "${it.severity} '${sample.substring(it.startOffset, it.endOffset)}' ${it.description}" }

        val missing = bundle()
            .filterKeys { (it.startsWith("annotator.") || (it.startsWith("inspection.") && it.endsWith(".problem"))) && it !in NOT_PROVOKED }
            .filterValues { raw -> pattern(raw).let { regex -> descriptions.none { regex.matches(it) } } }
            .keys.sorted()
        assertEquals("messages the sample does not provoke; around PlainOnly: $around", emptyList<String>(), missing)
    }

    private fun highlight() = run {
        myFixture.enableInspections(AsnMultipleModulesInspection::class.java, AsnRedundantTagModeInspection::class.java)
        myFixture.configureByText("Sample.asn", sample)
        myFixture.doHighlighting(HighlightSeverity.INFORMATION)
    }

    private fun bundle(): Map<String, String> {
        val properties = Properties()
        val stream = checkNotNull(AsnBundle::class.java.getResourceAsStream("/messages/AsnBundle.properties")) {
            "message bundle not found"
        }
        stream.reader(Charsets.UTF_8).use { properties.load(it) }
        return properties.entries.associate { it.key.toString() to it.value.toString() }
    }

    /** The regular expression of a message of the bundle, its placeholders (`{0}`) match any text. */
    private fun pattern(raw: String): Regex =
        Regex(raw.replace("''", "'").split(Regex("\\{\\d+}")).joinToString(".*", transform = Regex::escape), RegexOption.DOT_MATCHES_ALL)

    private companion object {
        const val SAMPLE_PATH = "/parsing/AsnSemanticErrors.asn"

        val NOT_PROVOKED = setOf("inspection.module.file-name.problem")
    }
}
