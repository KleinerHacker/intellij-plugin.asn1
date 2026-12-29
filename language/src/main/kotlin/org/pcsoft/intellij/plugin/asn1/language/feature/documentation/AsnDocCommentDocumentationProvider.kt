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

package org.pcsoft.intellij.plugin.asn1.language.feature.documentation

import com.intellij.codeInsight.documentation.DocumentationManagerProtocol
import com.intellij.lang.documentation.AbstractDocumentationProvider
import com.intellij.lang.documentation.DocumentationMarkup
import com.intellij.markdown.utils.doc.DocMarkdownToHtmlConverter
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentTargetSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentContent
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagText

/** Marks the address of a member of the documented definition, in contrast to a definition of the module. */
private const val MEMBER_MARK = "."

/**
 * Quick documentation of declarations (modules, assignments, components, enumeration items, named bits and class
 * fields) from their documentation comment. The comment is Markdown, which the platform turns into the content of the
 * window; its tags get sections of their own. A member without a comment shows what `@field` of the enclosing definition
 * says about it.
 */
class AsnDocCommentDocumentationProvider : AbstractDocumentationProvider() {
    private val blockStart = Regex("""^\s{0,3}([-*+] |\d+[.)] |#|>|```|~~~|\|)""")

    /**
     * The module if the caret or mouse is on its name, otherwise `null`: every other declaration is found by the
     * platform itself.
     */
    override fun getCustomDocumentationElement(
        editor: Editor,
        file: PsiFile,
        contextElement: PsiElement?,
        targetOffset: Int,
    ): PsiElement? = contextElement?.let(AsnDocumentationSupport::moduleNamedBy)

    /** The declaration in one line. */
    override fun getQuickNavigateInfo(element: PsiElement?, originalElement: PsiElement?): String? =
        element?.takeIf(AsnDocumentationSupport::isDocumentable)
            ?.let { StringUtil.escapeXmlEntities(AsnDocumentationSupport.headOf(it)) }

    /** The declaration, its module and its documentation, `null` if [element] is no declaration. */
    override fun generateDoc(element: PsiElement?, originalElement: PsiElement?): String? {
        val declaration = element?.takeIf(AsnDocumentationSupport::isDocumentable) ?: return null
        val builder = StringBuilder()
        definition(builder, declaration)
        val comment = AsnDocumentationSupport.commentOf(declaration)
        if (comment != null) {
            documentation(builder, comment)
        } else {
            described(builder, declaration)
        }
        return builder.toString()
    }

    /** The declaration a link of the documentation of [context] leads to. */
    override fun getDocumentationElementForLink(
        psiManager: PsiManager?,
        link: String?,
        context: PsiElement?,
    ): PsiElement? {
        if (link == null || context == null) return null
        val name = link.removePrefix(MEMBER_MARK)
        val candidates = if (name == link) {
            AsnDocCommentTargetSupport.definitionsOf(context)
        } else {
            AsnDocumentationSupport.commentOf(context)?.let(AsnDocCommentTargetSupport::fieldsOf).orEmpty()
        }
        return candidates.firstOrNull { it.first == name }?.second
    }

    private fun definition(builder: StringBuilder, declaration: PsiElement) {
        builder.append(DocumentationMarkup.DEFINITION_START)
            .append(StringUtil.escapeXmlEntities(AsnDocumentationSupport.headOf(declaration)))
        val module = AsnDocumentationSupport.moduleNameOf(declaration)
        if (module != null && AsnDocumentationSupport.moduleNameOf(declaration.parent) != null) {
            builder.append("<br/>").append(StringUtil.escapeXmlEntities(module))
        }
        builder.append(DocumentationMarkup.DEFINITION_END)
    }

    /** The content and the sections of the documentation comment [comment]. */
    private fun documentation(builder: StringBuilder, comment: PsiElement) {
        val project = comment.project
        val definitions = definitionNamesOf(comment)
        val content = contentOf(comment, definitions)
        content(builder, project, listOf(content.brief, content.description, content.details))

        // A tag at a place where it is of no use is reported by the annotator and not shown.
        val tags = content.tags.filter { tag ->
            tag.tag == null || AsnDocCommentTargetSupport.fitsAt(comment, tag.tag.place)
        }
        val members = AsnDocCommentTargetSupport.fieldsOf(comment).map { it.first }.toSet()

        fun textsOf(tag: AsnDocTag): List<String> = tags.filter { it.tag == tag }.map { it.text }

        val sections = mutableListOf(
            AsnBundle.message("documentation.doc.fields") to tags.filter { it.tag?.describesMember == true }
                .map { entry(labelOf(it, members, MEMBER_MARK), it.text) },
            AsnBundle.message("documentation.doc.category") to textsOf(AsnDocTag.CATEGORY),
            AsnBundle.message("documentation.doc.class") to textsOf(AsnDocTag.CLASS),
            AsnBundle.message("documentation.doc.note") to textsOf(AsnDocTag.NOTE),
            AsnBundle.message("documentation.doc.revision") to textsOf(AsnDocTag.REVISION),
            AsnBundle.message("documentation.doc.see-also") to
                tags.filter { it.tag == AsnDocTag.REF || it.tag == AsnDocTag.SEE }
                    .map { entry(labelOf(it, definitions, ""), it.text) },
        )
        tags.filter { it.tag == null }
            .groupBy { it.word }
            .forEach { (word, unknown) -> sections += "@$word" to unknown.map { it.text } }
        sections(builder, project, sections)
    }

    /** What `@field` of an enclosing definition says about the member [declaration]. */
    private fun described(builder: StringBuilder, declaration: PsiElement) {
        val (comment, name) = AsnDocumentationSupport.describingCommentOf(declaration) ?: return
        val texts = contentOf(comment, definitionNamesOf(comment)).tags
            .filter { it.tag?.describesMember == true && it.name == name }
            .map { it.text }
        content(builder, declaration.project, texts)
    }

    private fun definitionNamesOf(comment: PsiElement): Set<String> =
        AsnDocCommentTargetSupport.definitionsOf(comment).map { it.first }.toSet()

    private fun contentOf(comment: PsiElement, definitions: Set<String>): AsnDocCommentContent =
        AsnDocCommentMarkdown.contentOf(comment.text) { name ->
            if (name in definitions) DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + name else null
        }

    /** The name behind a tag as Markdown, a link if it is one of [known]. */
    private fun labelOf(tag: AsnDocTagText, known: Set<String>, mark: String): String? {
        val name = tag.name ?: return null
        return if (name in known) "[$name](${DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL}$mark$name)" else name
    }

    /** One entry of a section: the name and its description, a description of blocks below the name. */
    private fun entry(label: String?, text: String): String = when {
        label == null -> text
        text.isBlank() -> label
        blockStart.containsMatchIn(text) -> "$label\n\n$text"
        else -> "$label – $text"
    }

    private fun content(builder: StringBuilder, project: Project, parts: List<String>) {
        val html = parts.filter(String::isNotBlank).joinToString("") { html(project, it) }
        if (html.isEmpty()) return
        builder.append(DocumentationMarkup.CONTENT_START).append(html).append(DocumentationMarkup.CONTENT_END)
    }

    private fun sections(builder: StringBuilder, project: Project, sections: List<Pair<String, List<String>>>) {
        val filled = sections.map { (header, entries) -> header to entries.filter(String::isNotBlank) }
            .filter { it.second.isNotEmpty() }
        if (filled.isEmpty()) return
        builder.append(DocumentationMarkup.SECTIONS_START)
        for ((header, entries) in filled) {
            builder.append(DocumentationMarkup.SECTION_HEADER_START)
                .append(StringUtil.escapeXmlEntities(header))
                .append(DocumentationMarkup.SECTION_SEPARATOR)
            entries.forEach { builder.append(html(project, it)) }
            builder.append(DocumentationMarkup.SECTION_END)
        }
        builder.append(DocumentationMarkup.SECTIONS_END)
    }

    private fun html(project: Project, markdown: String): String = DocMarkdownToHtmlConverter.convert(project, markdown)
}
