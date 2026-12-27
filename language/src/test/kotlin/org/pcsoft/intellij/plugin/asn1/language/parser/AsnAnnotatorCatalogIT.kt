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
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnModuleFileNameInspection
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnMultipleModulesInspection
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRedundantTagModeInspection
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind
import java.util.Properties

/**
 * The catalog of everything the editor reports that is no parser error: every message of the annotators and of the
 * inspections together with every quick fix, each with a text that provokes it.
 *
 * For every case the message must be shown with its severity, on the marked range (where the case marks one), with the
 * quick fixes the case lists (annotators: exactly these), and after applying the first quick fix the text must be the
 * expected one. [testEveryMessageAndEveryQuickFixIsInTheCatalog] reads the message bundle, so a message or a quick fix
 * that is added without a case here fails the build.
 *
 * Markup of a case text: the range between `{|` and `|}` is the range the message must have; a case without markup only
 * checks that the message is shown.
 */
class AsnAnnotatorCatalogIT : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(
            AsnModuleFileNameInspection::class.java,
            AsnMultipleModulesInspection::class.java,
            AsnRedundantTagModeInspection::class.java,
        )
    }

    /** A quick fix by the key of its text in the bundle. */
    private class Fix(val key: String, vararg val args: String) {
        val text: String get() = AsnBundle.message(key, *args)
    }

    /**
     * One reported message. [text] is the body of the module (or the whole file with [wrap] unset) with the markup of
     * the expected range; [after] is the whole text after the first of [fixes] has been applied.
     */
    private class Case(
        val key: String,
        val text: String,
        val args: List<String> = emptyList(),
        val severity: HighlightSeverity? = HighlightSeverity.ERROR,
        val fixes: List<Fix> = emptyList(),
        val header: String = "",
        val fileName: String = "test.asn",
        val wrap: Boolean = true,
        val prefix: Boolean = false,
        val after: String? = null,
        val afterContains: List<String> = emptyList(),
        val afterLacks: List<String> = emptyList(),
    ) {
        fun wrapped(body: String): String = if (wrap) "M DEFINITIONS $header::= BEGIN $body END" else body

        fun message(): String =
            if (prefix) AsnBundle.message(key, "\u0000", "\u0000").substringBefore('\u0000')
            else AsnBundle.message(key, *args.toTypedArray())
    }

    private fun fix(key: String, vararg args: String) = Fix(key, *args)

    private val removeUnused = fix("quickfix.declaration.remove-unused")

    private val addMissingFields = fix("quickfix.object.add-missing-fields")

    private val constraintHeader = "AUTOMATIC TAGS "

    /**
     * Checks one case, answers what is wrong with it, or `null` if the editor reports it exactly as the case says.
     */
    private fun problemOf(case: Case): String? {
        val marked = case.wrapped(case.text)
        val open = marked.indexOf(OPEN)
        val close = marked.indexOf(CLOSE)
        val plain = marked.replace(OPEN, "").replace(CLOSE, "")
        myFixture.configureByText(case.fileName, plain)

        val message = case.message()
        val infos = myFixture.doHighlighting(HighlightSeverity.INFORMATION).filter {
            val description = it.description ?: return@filter false
            (if (case.prefix) description.startsWith(message) else description == message) &&
                (case.severity == null || it.severity == case.severity)
        }
        if (infos.isEmpty()) {
            val seen = myFixture.doHighlighting(HighlightSeverity.INFORMATION)
                .filter { it.severity >= HighlightSeverity.WEAK_WARNING }
                .map { "${it.severity} '${plain.substring(it.startOffset, it.endOffset)}' ${it.description}" }
            return "message not shown; shown instead: $seen"
        }
        val info = if (open >= 0) {
            val start = open
            val end = close - OPEN.length
            infos.firstOrNull { it.startOffset == start && it.endOffset == end }
                ?: return "wrong range ${infos.map { plain.substring(it.startOffset, it.endOffset) }}, " +
                    "expected '${plain.substring(start, end)}'"
        } else {
            infos.first()
        }

        val expectedFixes = case.fixes.map { it.text }
        if (case.key.startsWith("annotator.")) {
            val registered = ArrayList<String>()
            info.findRegisteredQuickFix<Any?> { descriptor, _ -> registered += descriptor.action.text; null }
            if (registered.sorted() != expectedFixes.sorted()) {
                return "quick fixes of the message are $registered, expected $expectedFixes"
            }
        }

        myFixture.editor.caretModel.moveToOffset(info.startOffset)
        val available = myFixture.getAllQuickFixes()
        val offered = available.map { it.text }
        val missing = expectedFixes.filter { it !in offered }
        if (missing.isNotEmpty()) return "quick fixes $missing not offered at the message, offered: $offered"

        if (case.after != null || case.afterContains.isNotEmpty() || case.afterLacks.isNotEmpty()) {
            val first = available.first { it.text == expectedFixes.first() }
            myFixture.launchAction(first)
            val result = myFixture.file.text
            if (case.after != null && result != case.wrapped(case.after)) {
                return "text after '${expectedFixes.first()}' is '$result', expected '${case.wrapped(case.after)}'"
            }
            case.afterContains.firstOrNull { it !in result }?.let { return "text after the fix lacks '$it': '$result'" }
            case.afterLacks.firstOrNull { it in result }?.let { return "text after the fix still has '$it': '$result'" }
        }
        return null
    }

    private fun check(cases: List<Case>) {
        val problems = cases.mapNotNull { case ->
            val problem = try {
                problemOf(case)
            } catch (e: AssertionError) {
                "assertion: ${e.message}"
            } catch (e: IllegalStateException) {
                "state: ${e.message}"
            } catch (e: NoSuchElementException) {
                "fix or element not found: ${e.message}"
            }
            problem?.let { "[${case.key}] ${case.wrapped(case.text).replace("\n", "\\n")}\n    -> $it" }
        }
        assertTrue("${problems.size} of ${cases.size} cases fail:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private val moduleCases = listOf(
        Case("annotator.unexpected-token", "${OPEN}1$CLOSE M DEFINITIONS ::= BEGIN END", wrap = false),
        Case("annotator.number.leading-zero", "M { 1 ${OPEN}007$CLOSE } DEFINITIONS ::= BEGIN END", wrap = false),
        Case(
            "annotator.oid.arc-unknown", "M { 1 ${OPEN}30$CLOSE } DEFINITIONS ::= BEGIN END", args = listOf("30"),
            severity = HighlightSeverity.WEAK_WARNING, wrap = false,
        ),
        Case(
            "annotator.module.default.order",
            "M DEFINITIONS EXTENSIBILITY IMPLIED AUTOMATIC TAGS ::= BEGIN END", wrap = false,
        ),
        Case(
            "annotator.module.default.duplicate",
            "M DEFINITIONS AUTOMATIC TAGS IMPLICIT TAGS ::= BEGIN END", wrap = false,
        ),
        Case("annotator.module.name.lowercase", "${OPEN}myModule$CLOSE DEFINITIONS ::= BEGIN END", wrap = false),
        Case(
            "inspection.module.file-name.problem", "${OPEN}Other$CLOSE DEFINITIONS ::= BEGIN END",
            args = listOf("Other", "MyModule"), severity = HighlightSeverity.WEAK_WARNING, fileName = "MyModule.asn",
            wrap = false, fixes = listOf(fix("quickfix.module.rename", "MyModule"), fix("quickfix.file.rename", "Other")),
            after = "MyModule DEFINITIONS ::= BEGIN END",
        ),
        Case(
            "inspection.module.file-name.problem", "${OPEN}Other$CLOSE DEFINITIONS ::= BEGIN END",
            args = listOf("Other", "lower-case"), severity = HighlightSeverity.WEAK_WARNING, fileName = "lower-case.asn",
            wrap = false,
            fixes = listOf(fix("quickfix.module-and-file.rename", "Lower-case"), fix("quickfix.file.rename", "Other")),
        ),
        Case(
            "inspection.module.multiple.problem", "A DEFINITIONS ::= BEGIN END\n${OPEN}B$CLOSE DEFINITIONS ::= BEGIN END",
            args = listOf("B"), severity = HighlightSeverity.WEAK_WARNING, fileName = "A.asn", wrap = false,
            fixes = listOf(fix("quickfix.module.move-to-file", "B")),
        ),
        Case(
            "inspection.tag.redundant-mode.problem", "x [0] ${OPEN}EXPLICIT$CLOSE INTEGER ::= 1",
            args = listOf("EXPLICIT"), severity = null, fixes = listOf(fix("quickfix.tag.remove-mode", "EXPLICIT")),
            after = "x [0] INTEGER ::= 1",
        ),
        Case(
            "inspection.tag.redundant-default.problem", "M DEFINITIONS EXPLICIT TAGS ::= BEGIN END", severity = null,
            wrap = false, fixes = listOf(fix("quickfix.tag-default.remove")), after = "M DEFINITIONS ::= BEGIN END",
        ),
    )

    private val docCommentCases = listOf(
        Case(
            "annotator.doc.tag-misplaced-type", "/** ${OPEN}@class$CLOSE A */ a INTEGER ::= 1", args = listOf("class"),
            severity = HighlightSeverity.WARNING, fixes = listOf(fix("quickfix.doc.tag.remove", "class")),
            after = "/** */ a INTEGER ::= 1",
        ),
        Case(
            "annotator.doc.tag-misplaced-definition", "A ::= SEQUENCE { /** ${OPEN}@revision$CLOSE 2 */ a INTEGER }",
            args = listOf("revision"), severity = HighlightSeverity.WARNING,
            fixes = listOf(fix("quickfix.doc.tag.remove", "revision")), after = "A ::= SEQUENCE { /** */ a INTEGER }",
        ),
        Case(
            "annotator.doc.tag-misplaced", "/** ${OPEN}@field a$CLOSE */ A ::= INTEGER", args = listOf("field"),
            severity = HighlightSeverity.WARNING, fixes = listOf(fix("quickfix.doc.tag.remove", "field")),
            after = "/** */ A ::= INTEGER",
        ),
        Case(
            "annotator.doc.tag-unknown", "/** ${OPEN}@unit$CLOSE */ A ::= INTEGER", args = listOf("unit"),
            severity = HighlightSeverity.WEAK_WARNING,
        ),
        Case(
            "annotator.doc.ref-unresolved", "/** @ref ${OPEN}Missing$CLOSE */ A ::= INTEGER",
            args = listOf("Missing"),
        ),
        Case(
            "annotator.doc.field-unresolved", "/** @field ${OPEN}b$CLOSE */ A ::= SEQUENCE { a INTEGER }",
            args = listOf("b"),
        ),
        Case(
            "annotator.doc.tag-inline", "/** see ${OPEN}@note$CLOSE */ A ::= INTEGER", args = listOf("note"),
            severity = HighlightSeverity.WARNING,
        ),
    )

    private val declarationCases = listOf(
        Case(
            "annotator.type-assignment.name.lowercase", "${OPEN}person$CLOSE ::= INTEGER",
            fixes = listOf(fix("quickfix.type-assignment.capitalize", "Person")), after = "Person ::= INTEGER",
        ),
        Case(
            "annotator.name.uppercase", "x SEQUENCE { ${OPEN}Name$CLOSE INTEGER } ::= { name 1 }",
            fixes = listOf(fix("quickfix.name.lowercase", "name")), after = "x SEQUENCE { name INTEGER } ::= { name 1 }",
        ),
        Case(
            "annotator.name.uppercase", "${OPEN}Limit$CLOSE INTEGER ::= 5",
            fixes = listOf(fix("quickfix.name.lowercase", "limit")), after = "limit INTEGER ::= 5",
        ),
        Case("annotator.type-assignment.name.duplicate", "A ::= INTEGER ${OPEN}A$CLOSE ::= BOOLEAN"),
        Case(
            "annotator.type-assignment.name.reserved", "${OPEN}UTF8String$CLOSE ::= INTEGER", args = listOf("UTF8String"),
        ),
        Case("annotator.defined-type.cyclic", "A ::= ${OPEN}B$CLOSE B ::= A"),
        Case(
            "annotator.type-assignment.unused", "Used ::= INTEGER ${OPEN}Unused$CLOSE ::= INTEGER x Used ::= 1",
            args = listOf("Unused"), severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused),
            afterLacks = listOf("Unused"),
        ),
        Case(
            "annotator.value-assignment.unused", "${OPEN}x$CLOSE INTEGER ::= 1", args = listOf("x"),
            severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused), afterLacks = listOf("INTEGER"),
        ),
        Case("annotator.value-assignment.name.duplicate", "a INTEGER ::= 1 ${OPEN}a$CLOSE INTEGER ::= 2"),
        Case(
            "annotator.value-assignment.structure-inline", "x SEQUENCE { a INTEGER } ::= { a 1 }",
            args = listOf("SEQUENCE"), severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(fix("quickfix.type.extract")),
        ),
        Case(
            "annotator.component-type.name.duplicate", "x SEQUENCE { a INTEGER, ${OPEN}a$CLOSE INTEGER OPTIONAL } ::= { a 1 }",
        ),
        Case(
            "annotator.component-type.unused",
            "x SEQUENCE { a INTEGER, ${OPEN}b$CLOSE INTEGER OPTIONAL } ::= { a -1 } y BIT STRING { r(x) } ::= '0'B",
            args = listOf("b"), severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused),
            afterContains = listOf("{ a INTEGER }"),
        ),
        Case("annotator.component-type.choice-empty", "x ${OPEN}CHOICE$CLOSE ::= 1"),
        Case(
            "annotator.component-type.optionality-not-allowed-in-choice",
            "x CHOICE { a INTEGER ${OPEN}OPTIONAL$CLOSE } ::= a: 1",
        ),
        Case(
            "annotator.named-bit.name.duplicate", "x BIT STRING { a(0), ${OPEN}a$CLOSE(1) } ::= '0'B",
        ),
        Case("annotator.named-bit.number.duplicate", "x BIT STRING { a(0), b(${OPEN}0$CLOSE) } ::= '0'B"),
        Case("annotator.named-bit.number.negative", "x BIT STRING { a(${OPEN}-1$CLOSE) } ::= '0'B"),
        Case(
            "annotator.number.negative-zero", "x INTEGER ::= ${OPEN}-0$CLOSE", severity = HighlightSeverity.WEAK_WARNING,
            fixes = listOf(fix("quickfix.number.remove-minus")), after = "x INTEGER ::= 0",
        ),
        Case("annotator.number.not-whole", "x BIT STRING { a(${OPEN}1.5$CLOSE) } ::= '0'B"),
        Case("annotator.oid.number.negative", "x OBJECT IDENTIFIER ::= { 1 ${OPEN}-2$CLOSE }"),
        Case(
            "annotator.named-bit.unused", "x BIT STRING { a(0), ${OPEN}b$CLOSE(1) } ::= { a }", args = listOf("b"),
            severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused), afterLacks = listOf("b(1)"),
        ),
        Case("annotator.enumeration-item.name.duplicate", "x ENUMERATED { a, ${OPEN}a$CLOSE } ::= a"),
        Case("annotator.enumeration-item.value.duplicate", "x ENUMERATED { a(0), b(${OPEN}0$CLOSE) } ::= a"),
        Case(
            "annotator.enumeration-item.unused", "x ENUMERATED { yes, ${OPEN}no$CLOSE } ::= yes", args = listOf("no"),
            severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused), afterLacks = listOf(", no"),
        ),
        Case("annotator.enumeration-item.list-missing", "x ${OPEN}ENUMERATED$CLOSE ::= a"),
        Case("annotator.enumeration-item.list-empty", "x ENUMERATED { } ::= a"),
    )

    private val valueCases = listOf(
        Case("annotator.value.type-mismatch", "x INTEGER ::= ${OPEN}\"abc\"$CLOSE"),
        Case("annotator.value-reference.wrong-kind", "a BOOLEAN ::= TRUE x OCTET STRING ::= ${OPEN}a$CLOSE"),
        Case("annotator.defined-value.wrong-kind", "n BOOLEAN ::= TRUE x BIT STRING { a(${OPEN}n$CLOSE) } ::= '0'B"),
        Case("annotator.named-bit.wrong-kind", "x OCTET STRING ::= { ${OPEN}a$CLOSE }"),
        Case(
            "annotator.named-value.name.duplicate",
            "x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, ${OPEN}a$CLOSE 2, b 3 }",
        ),
        Case("annotator.named-value.wrong-kind", "x INTEGER ::= { ${OPEN}a$CLOSE 1, b 2 }"),
        Case("annotator.choice-value.wrong-kind", "x INTEGER ::= ${OPEN}a$CLOSE: 1"),
        Case("annotator.value-list.element-unnamed", "x SEQUENCE OF INTEGER ::= { ${OPEN}port$CLOSE 1 }"),
        Case(
            "annotator.named-value-list.missing-mandatory",
            "x SEQUENCE { a INTEGER, b INTEGER } ::= ${OPEN}{ a -1 }$CLOSE", args = listOf("b"),
            fixes = listOf(fix("quickfix.named-value-list.add-missing-mandatory")), afterContains = listOf("{ a -1, b 0 }"),
        ),
        Case(
            "annotator.string.multi-line", "a UTF8String ::= $OPEN\"first line\n        second line\"$CLOSE",
            severity = HighlightSeverity.WARNING, fixes = listOf(fix("quickfix.string.join-lines")),
            after = "a UTF8String ::= \"first linesecond line\"",
        ),
    )

    private val classCases = listOf(
        Case("annotator.class-assignment.field-list-missing", "OP ::= CLASS"),
        Case("annotator.class-assignment.syntax-list-missing", "OP ::= CLASS { &a INTEGER } WITH SYNTAX"),
        Case("annotator.class-field.name.duplicate", "OP ::= CLASS { &a INTEGER, &a INTEGER }"),
        Case("annotator.class-field.name-missing", "OP ::= CLASS { & }"),
        Case(
            "annotator.class-field.ampersand-missing", "OP ::= CLASS { code INTEGER }",
            fixes = listOf(fix("quickfix.class-field.add-ampersand", "code")), after = "OP ::= CLASS { &code INTEGER }",
        ),
        Case("annotator.class-field.type-missing", "OP ::= CLASS { &code }"),
        Case("annotator.component.optionality-repeated", "x SEQUENCE { a INTEGER OPTIONAL OPTIONAL } ::= { }"),
        Case("annotator.class-field.keyword-repeated", "OP ::= CLASS { &code INTEGER UNIQUE UNIQUE }"),
        Case("annotator.class-field.default-value-expected", "OP ::= CLASS { &code INTEGER DEFAULT INTEGER }"),
        Case("annotator.class-field.default-type-expected", "OP ::= CLASS { &Arg DEFAULT 3 }"),
        Case(
            "annotator.class-field.type-not-allowed", "OP ::= CLASS { &Arg INTEGER }",
            fixes = listOf(fix("quickfix.class-field.remove-type")), after = "OP ::= CLASS { &Arg }",
        ),
        Case(
            "annotator.class-field.unique-not-allowed", "OP ::= CLASS { &Arg UNIQUE }",
            fixes = listOf(fix("quickfix.class-field.remove-unique")), after = "OP ::= CLASS { &Arg }",
        ),
        Case(
            "annotator.syntax.ampersand-missing", "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE code }",
            fixes = listOf(fix("quickfix.class-field.add-ampersand", "code")),
            after = "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }",
        ),
        Case("annotator.syntax.field-name-missing", "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE & }"),
        Case(
            "annotator.syntax.field-unknown", "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &other }",
            args = listOf("other"),
        ),
        Case("annotator.syntax.unexpected", "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code 5 }"),
    )

    private val objectClass =
        "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &Arg } WITH SYNTAX { CODE &code [NAME &name] ARG &Arg }"

    private val objectCases = listOf(
        Case(
            "annotator.object.class-unknown", wrap = false, args = listOf("OP"),
            text = "A DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } END B DEFINITIONS ::= BEGIN x ${OPEN}OP$CLOSE ::= { code 1 } END",
        ),
        Case("annotator.object.field-unknown", "$objectClass a OP ::= { &code 1, &${OPEN}other$CLOSE 2, &Arg INTEGER }", args = listOf("other")),
        Case("annotator.object.field-duplicate", "$objectClass a OP ::= { &code 1, &${OPEN}code$CLOSE 2, &Arg INTEGER }", args = listOf("code")),
        Case(
            "annotator.object.field-missing", "$objectClass ${OPEN}a$CLOSE OP ::= { &Arg INTEGER }", args = listOf("code"),
            fixes = listOf(addMissingFields), afterContains = listOf("{ &Arg INTEGER, &code 0 }"),
        ),
        Case(
            "annotator.object.field-missing", "$objectClass ${OPEN}a$CLOSE OP ::= { ARG INTEGER }", args = listOf("code"),
            fixes = listOf(addMissingFields), afterContains = listOf("{ ARG INTEGER CODE 0 }"),
        ),
        Case(
            "annotator.object.field-missing", "$objectClass ${OPEN}a$CLOSE OP ::= { }", args = listOf("code"),
            fixes = listOf(addMissingFields), afterContains = listOf("&code 0"),
        ),
        Case(
            "annotator.object.value-type-mismatch", "$objectClass a OP ::= { &code ${OPEN}\"x\"$CLOSE, &Arg INTEGER }",
            args = listOf("code", "INTEGER"),
        ),
        Case(
            "annotator.object.unused", "$objectClass ${OPEN}a$CLOSE OP ::= { &code 1, &Arg INTEGER }", args = listOf("a"),
            severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused), afterLacks = listOf("&code 1"),
        ),
        Case("annotator.object.value-missing", "$objectClass a OP ::= { &${OPEN}code$CLOSE, &Arg INTEGER }", args = listOf("code")),
        Case("annotator.object.type-missing", "$objectClass a OP ::= { &code 1, &${OPEN}Arg$CLOSE }", args = listOf("Arg")),
        Case("annotator.object.item-unexpected", "$objectClass a OP ::= { &code 1, &Arg INTEGER, ${OPEN}7$CLOSE }"),
        Case("annotator.object.word-unknown", "$objectClass a OP ::= { CODE 1 ${OPEN}BOGUS$CLOSE ARG INTEGER }", args = listOf("BOGUS")),
        Case("annotator.object.syntax-missing", "P ::= CLASS { &a INTEGER } b P ::= { ${OPEN}A$CLOSE 1 }"),
        Case("annotator.object.separator-missing", "$objectClass a OP ::= { &code 1 ${OPEN}&${CLOSE}Arg INTEGER }"),
        Case("annotator.object.comma-unexpected", "$objectClass a OP ::= { &code 1,${OPEN},$CLOSE &Arg INTEGER }"),
        Case(
            "annotator.object.unique-duplicate", args = listOf("code"),
            text = "$objectClass a OP ::= { CODE 1 ARG INTEGER } b OP ::= { CODE ${OPEN}1$CLOSE ARG INTEGER }",
        ),
    )

    private val setClass =
        "OP ::= CLASS { &code INTEGER UNIQUE } WITH SYNTAX { CODE &code } OTHER ::= CLASS { &id INTEGER } " +
            "one OP ::= { CODE 1 } two OP ::= { CODE 2 } foreign OTHER ::= { &id 5 } plain INTEGER ::= 5"

    private val objectSetCases = listOf(
        Case(
            "annotator.object-set.class-unknown", wrap = false, args = listOf("OP"),
            text = "A DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } END B DEFINITIONS ::= BEGIN S ${OPEN}OP$CLOSE ::= { } END",
        ),
        Case("annotator.object-set.empty", "$setClass S OP ::= ${OPEN}{ }$CLOSE"),
        Case("annotator.object-set.element-unknown", "$setClass S OP ::= { ${OPEN}missing$CLOSE }", args = listOf("missing")),
        Case(
            "annotator.object-set.element-class", "$setClass S OP ::= { ${OPEN}foreign$CLOSE }",
            args = listOf("foreign", "OTHER", "OP"),
        ),
        Case("annotator.object-set.element-cycle", "$setClass S OP ::= { ${OPEN}S$CLOSE | one }", args = listOf("S")),
        Case("annotator.object-set.operand-missing", "$setClass S OP ::= { ${OPEN}|$CLOSE one }", args = listOf("|")),
        Case("annotator.object-set.operator-missing", "$setClass S OP ::= { one ${OPEN}two$CLOSE }"),
        Case("annotator.object-set.all-except", "$setClass S OP ::= { ${OPEN}ALL$CLOSE one }"),
        Case("annotator.object-set.comma-unexpected", "$setClass S OP ::= { one${OPEN},$CLOSE two }"),
        Case("annotator.object-set.extension-twice", "$setClass S OP ::= { one, ..., ${OPEN}...$CLOSE }"),
        Case("annotator.object-set.extension-separator", "$setClass S OP ::= { one ${OPEN}...$CLOSE }"),
        Case("annotator.object-set.extension-misplaced", "$setClass S OP ::= { (one ${OPEN}...$CLOSE) }"),
        Case("annotator.object-set.item-unexpected", "$setClass S OP ::= { one ${OPEN}5$CLOSE }"),
        Case("annotator.object-set.group-unclosed", "$setClass S OP ::= { ${OPEN}($CLOSE one }"),
        Case(
            "annotator.object-set.unused",
            "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code } one OP ::= { CODE 1 } ${OPEN}S$CLOSE OP ::= { one }", args = listOf("S"),
            severity = HighlightSeverity.WEAK_WARNING, fixes = listOf(removeUnused), afterLacks = listOf("S OP"),
        ),
    )

    private val fieldClass =
        "OP ::= CLASS { &code INTEGER UNIQUE, &Argument } WITH SYNTAX { CODE &code ARGUMENT &Argument }"
    private val fieldObjects = "$fieldClass firstOp OP ::= { CODE 1 ARGUMENT INTEGER } Operations OP ::= { firstOp }"

    private val objectClassFieldCases = listOf(
        Case(
            "annotator.object-class-field.class-unknown", wrap = false, args = listOf("OP"),
            text = "A DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } END " +
                "B DEFINITIONS ::= BEGIN x ${OPEN}OP$CLOSE.&code ::= 1 END",
        ),
        Case(
            "annotator.object-class-field.ampersand-missing", "$fieldClass x OP.${OPEN}code$CLOSE ::= 1",
            fixes = listOf(fix("quickfix.class-field.add-ampersand", "code")), after = "$fieldClass x OP.&code ::= 1",
        ),
        Case(
            "annotator.object-class-field.field-unknown", "$fieldClass x OP.${OPEN}&other$CLOSE ::= 1",
            args = listOf("other"),
        ),
        Case(
            "annotator.constraint.table.not-field-type",
            "$fieldObjects x SEQUENCE { a INTEGER (${OPEN}{Operations}$CLOSE) } ::= { a 1 }",
        ),
        Case(
            "annotator.constraint.table.set-unknown",
            "$fieldObjects x OP.&code ({${OPEN}missing$CLOSE}) ::= 1", args = listOf("missing"),
        ),
        Case(
            "annotator.constraint.table.class-mismatch",
            "$fieldObjects OTHER2 ::= CLASS { &id INTEGER } otherObj OTHER2 ::= { &id 1 } OtherSet OTHER2 ::= { otherObj } " +
                "x OP.&code ({${OPEN}OtherSet$CLOSE}) ::= 1",
        ),
        Case(
            "annotator.constraint.relational.unknown",
            "$fieldObjects x SEQUENCE { a OP.&code, b OP.&Argument ({Operations}{@${OPEN}missing$CLOSE}) } ::= { a 1, b INTEGER }",
            args = listOf("missing"),
        ),
        Case(
            "annotator.constraint.relational.no-structure",
            "$fieldObjects x OP.&code ({Operations}{@${OPEN}a$CLOSE}) ::= 1", args = listOf("a"),
        ),
    )

    private val tagCases = listOf(
        Case(
            "annotator.tag.universal", "x [${OPEN}UNIVERSAL$CLOSE 2] INTEGER ::= 1", severity = HighlightSeverity.WARNING,
            fixes = listOf(fix("quickfix.tag.remove-class", "UNIVERSAL")), after = "x [2] INTEGER ::= 1",
        ),
        Case("annotator.tag.number.negative", "x [-1] INTEGER ::= 1"),
        Case(
            "annotator.tag.implicit-choice", "x [0] ${OPEN}IMPLICIT$CLOSE CHOICE { a INTEGER, b BOOLEAN } ::= a: 1",
            fixes = listOf(fix("quickfix.tag.remove-mode", "IMPLICIT")),
            after = "x [0] CHOICE { a INTEGER, b BOOLEAN } ::= a: 1",
        ),
        Case("annotator.tag.duplicate", "x SET { a INTEGER, ${OPEN}b$CLOSE INTEGER } ::= { a 1, b 2 }", prefix = true),
    )

    private val sequence = "SEQUENCE { a INTEGER, b INTEGER OPTIONAL }"
    private val choice = "CHOICE { a INTEGER, b INTEGER }"

    private fun component(type: String) = "x SEQUENCE { c $type OPTIONAL } ::= { }"

    private val constraintCases = listOf(
        Case("annotator.constraint.keyword-repeated", "x UTF8String (SIZE SIZE (1)) ::= \"a\"", args = listOf("SIZE")),
        Case(
            "annotator.constraint.not-applicable", "x BOOLEAN (SIZE (1)) ::= TRUE",
            args = listOf(AsnConstraintKind.SIZE.label, AsnBuiltinType.BOOLEAN.phrase),
        ),
        Case(
            "annotator.constraint.not-in-alphabet", component("IA5String (FROM (PATTERN \"a\"))"),
            args = listOf(AsnConstraintKind.PATTERN.label),
        ),
        Case("annotator.constraint.violated", "x INTEGER (0..9) ::= ${OPEN}10$CLOSE", args = listOf("(0..9)")),
        Case(
            "annotator.constraint.outside-root", "x INTEGER (0..9, ...) ::= ${OPEN}10$CLOSE", args = listOf("(0..9, ...)"),
            severity = HighlightSeverity.WARNING,
        ),
        Case("annotator.constraint.value.type-mismatch", "x INTEGER (${OPEN}\"a\"$CLOSE) ::= 1", args = listOf("INTEGER")),
        Case("annotator.constraint.value.not-in-parent", "x INTEGER (0..10) (${OPEN}20$CLOSE) ::= 1"),
        Case("annotator.constraint.size.negative", "x UTF8String (SIZE (${OPEN}-1$CLOSE..2)) ::= \"a\""),
        Case("annotator.constraint.range.empty", "x INTEGER (${OPEN}2..1$CLOSE) ::= 1"),
        Case(
            "annotator.constraint.range.not-a-character", "x IA5String (FROM (${OPEN}\"ab\"..\"z\"$CLOSE)) ::= \"a\"",
        ),
        Case(
            "annotator.constraint.contained.type-mismatch", "x INTEGER (INCLUDES ${OPEN}REAL$CLOSE) ::= 1",
            args = listOf("INTEGER"),
        ),
        Case(
            "annotator.constraint.component.unknown",
            component("$sequence (WITH COMPONENTS { ..., ${OPEN}z$CLOSE })"), args = listOf("z"),
        ),
        Case(
            "annotator.constraint.component.duplicate",
            component("$sequence (WITH COMPONENTS { ..., a, ${OPEN}a$CLOSE })"),
        ),
        Case(
            "annotator.constraint.component.order",
            component("$sequence (WITH COMPONENTS { ..., b, ${OPEN}a$CLOSE })"),
        ),
        Case(
            "annotator.constraint.presence.not-optional",
            component("$sequence (WITH COMPONENTS { ..., a ${OPEN}PRESENT$CLOSE })"),
        ),
        Case(
            "annotator.constraint.presence.optional-in-choice",
            component("$choice (WITH COMPONENTS { a ${OPEN}OPTIONAL$CLOSE })"),
        ),
        Case(
            "annotator.constraint.presence.second-present",
            component("$choice (WITH COMPONENTS { a PRESENT, b ${OPEN}PRESENT$CLOSE })"),
        ),
        Case(
            "annotator.constraint.pattern.invalid", "x IA5String (${OPEN}PATTERN \"(a\"$CLOSE) ::= \"\"",
        ),
        Case(
            "annotator.constraint.settings.invalid", "x TIME (${OPEN}SETTINGS \"Basic=Nothing\"$CLOSE) ::= \"1\"",
            args = listOf("Basic=Nothing"),
        ),
    ).map { case ->
        Case(
            case.key, case.text, case.args, case.severity, case.fixes, constraintHeader, case.fileName, case.wrap,
            case.prefix, case.after, case.afterContains, case.afterLacks,
        )
    }

    /**
     * Use case: the messages about the module itself: stray token, number with leading zero, unknown arc, module
     * defaults, module name, and the inspections about the module and the file name.
     * Expected: every message is shown with its severity and its range; the quick fixes of the inspections are offered
     * and rename the module or the file as they say.
     */
    fun testModuleMessages() = check(moduleCases)

    /**
     * Use case: the messages about declarations: spelling of names, duplicates, reserved names, cycles, unused
     * declarations, structures written out in a value assignment, empty or missing lists.
     * Expected: every message is shown with its severity and its range, with exactly the quick fixes of the case; the
     * spelling fixes rename the name, the unused fix removes the declaration.
     */
    fun testDeclarationMessages() = check(declarationCases)

    /**
     * Use case: the messages about values: type mismatch, wrong kind of a reference, missing mandatory components and
     * strings over several lines.
     * Expected: every message is shown with its severity and its range; the quick fixes add the components and join
     * the lines.
     */
    fun testValueMessages() = check(valueCases)

    /**
     * Use case: the messages about tags: reserved class, negative number, `IMPLICIT` in front of a `CHOICE` and
     * duplicate tags in a list.
     * Expected: every message is shown with its severity and its range; the quick fixes remove the class or the mode.
     */
    fun testTagMessages() = check(tagCases)

    /**
     * Use case: the messages about information object classes: missing lists, field names, the type of a field, `UNIQUE`
     * and the fields of the `WITH SYNTAX` list.
     * Expected: every message is shown as an error; the quick fixes add the ampersand and remove the type or `UNIQUE`.
     */
    fun testClassMessages() = check(classCases)

    /**
     * Use case: the messages about information objects: unknown class and field, duplicate and missing fields, missing
     * values and types, unknown words, the commas of the raw notation and a repeated `UNIQUE` value.
     * Expected: every message is shown as an error on its range.
     */
    fun testObjectMessages() = check(objectCases)

    /**
     * Use case: the messages about information object sets: unknown class, empty body, unknown elements and elements of
     * another class, cycles, operators without operand, `ALL` without `EXCEPT`, the extension marker and its commas, a
     * group that is not closed and an unused set.
     * Expected: every message is shown on its range; the unused set is a weak warning with the quick fix that removes it.
     */
    fun testObjectSetMessages() = check(objectSetCases)

    /**
     * Use case: the messages about information from objects (X.681 clause 14) and table constraints (X.682 clauses
     * 10 to 12): unknown class, missing ampersand, unknown field, a table constraint behind a type that is no
     * ObjectClassFieldType, an unknown or wrong-class object set and an unresolved or misplaced relational reference.
     * Expected: every message is shown as an error on its range; the ampersand fix inserts it.
     */
    fun testObjectClassFieldMessages() = check(objectClassFieldCases)

    /**
     * Use case: the messages about constraints: applicability, violated values, ranges, sizes, component constraints,
     * presence constraints, patterns and time settings.
     * Expected: every message is shown on the range of the offending element.
     */
    fun testConstraintMessages() = check(constraintCases)

    /**
     * Use case: a documentation comment has an unknown tag, a tag at a wrong place, or a `@ref` or `@field` which names
     * nothing.
     * Expected: the message stands on the tag or on the name; only a misplaced tag can be removed by a quick fix.
     */
    fun testDocCommentMessages() = check(docCommentCases)

    /**
     * Use case: a message or a quick fix is added to the message bundle without a case in this catalog.
     * Expected: the test fails and names it, so no message is ever left without a test of its display. The texts of the
     * `.family` keys and of the inspection display names are no messages of their own.
     */
    fun testEveryMessageAndEveryQuickFixIsInTheCatalog() {
        val bundle = Properties()
        val stream = checkNotNull(AsnBundle::class.java.getResourceAsStream("/messages/AsnBundle.properties")) {
            "message bundle not found"
        }
        stream.reader(Charsets.UTF_8).use { bundle.load(it) }
        val keys = bundle.keys.map { it.toString() }

        val cases = moduleCases + declarationCases + valueCases + classCases + objectCases + objectSetCases +
            objectClassFieldCases + tagCases + constraintCases + docCommentCases
        val covered = cases.map { it.key }.toSet()
        val coveredFixes = cases.flatMap { it.fixes }.map { it.key }.toSet()

        val messages = keys.filter { it.startsWith("annotator.") || (it.startsWith("inspection.") && it.endsWith(".problem")) }
        val fixes = keys.filter { it.startsWith("quickfix.") && !it.endsWith(".family") }

        assertEquals("messages without a case", emptyList<String>(), messages.filter { it !in covered }.sorted())
        assertEquals("quick fixes without a case", emptyList<String>(), fixes.filter { it !in coveredFixes }.sorted())
        assertEquals("cases of unknown messages", emptyList<String>(), covered.filter { it !in keys }.sorted())
    }

    private companion object {
        const val OPEN = "{|"
        const val CLOSE = "|}"
    }
}
