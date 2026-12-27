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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnSyntaxHighlighter
import javax.swing.Icon

/**
 * Color settings page of the ASN.1 language. Lists every highlighting role; the defaults are inherited from the
 * standard keys of the color scheme.
 */
class AsnColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName(): String = AsnBundle.message("color-settings.display-name")

    override fun getIcon(): Icon = AsnIcons.FILE

    override fun getHighlighter(): SyntaxHighlighter = AsnSyntaxHighlighter()

    override fun getDemoText(): String = DEMO_TEXT

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> = TAGS

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = arrayOf(
        AttributesDescriptor(AsnBundle.message("color-settings.keyword"), AsnSyntaxHighlighter.KEYWORD),
        AttributesDescriptor(AsnBundle.message("color-settings.number"), AsnSyntaxHighlighter.NUMBER),
        AttributesDescriptor(AsnBundle.message("color-settings.string"), AsnSyntaxHighlighter.STRING),
        AttributesDescriptor(
            AsnBundle.message("color-settings.valid-string-escape"),
            AsnSyntaxHighlighter.VALID_STRING_ESCAPE,
        ),
        AttributesDescriptor(AsnBundle.message("color-settings.line-comment"), AsnSyntaxHighlighter.LINE_COMMENT),
        AttributesDescriptor(AsnBundle.message("color-settings.block-comment"), AsnSyntaxHighlighter.BLOCK_COMMENT),
        AttributesDescriptor(AsnBundle.message("color-settings.doc-comment"), AsnSyntaxHighlighter.DOC_COMMENT),
        AttributesDescriptor(AsnBundle.message("color-settings.doc-tag"), AsnSyntaxHighlighter.DOC_COMMENT_TAG),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-tag-value"),
            AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-bold"),
            AsnSyntaxHighlighter.DOC_COMMENT_BOLD,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-italic"),
            AsnSyntaxHighlighter.DOC_COMMENT_ITALIC,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-strikethrough"),
            AsnSyntaxHighlighter.DOC_COMMENT_STRIKETHROUGH,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-code"),
            AsnSyntaxHighlighter.DOC_COMMENT_CODE,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.doc-link"),
            AsnSyntaxHighlighter.DOC_COMMENT_LINK,
        ),
        AttributesDescriptor(AsnBundle.message("color-settings.operator"), AsnSyntaxHighlighter.OPERATOR),
        AttributesDescriptor(AsnBundle.message("color-settings.braces"), AsnSyntaxHighlighter.BRACES),
        AttributesDescriptor(AsnBundle.message("color-settings.comma"), AsnSyntaxHighlighter.COMMA),
        AttributesDescriptor(AsnBundle.message("color-settings.module-name"), AsnSyntaxHighlighter.MODULE_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.oid-arc-name"), AsnSyntaxHighlighter.OID_ARC_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.value-name"), AsnSyntaxHighlighter.VALUE_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.type-name"), AsnSyntaxHighlighter.TYPE_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.class-name"), AsnSyntaxHighlighter.CLASS_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.field-name"), AsnSyntaxHighlighter.FIELD_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.type-field-name"), AsnSyntaxHighlighter.TYPE_FIELD_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.object-name"), AsnSyntaxHighlighter.OBJECT_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.object-set-name"), AsnSyntaxHighlighter.OBJECT_SET_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.constant-name"), AsnSyntaxHighlighter.CONSTANT_NAME),
        AttributesDescriptor(AsnBundle.message("color-settings.bad-character"), AsnSyntaxHighlighter.BAD_CHARACTER),
        AttributesDescriptor(
            AsnBundle.message("color-settings.unresolved-reference"),
            AsnSyntaxHighlighter.UNRESOLVED_REFERENCE,
        ),
        AttributesDescriptor(
            AsnBundle.message("color-settings.unused-declaration"),
            AsnSyntaxHighlighter.UNUSED_DECLARATION,
        ),
    )

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    private companion object {
        val DEMO_TEXT: String = """
            <module>Example-Module</module> { <arc>iso</arc>(1) <arc>identified-organization</arc>(3) <arc>dod</arc>(6) 1 4 1 }
            DEFINITIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN

            -- A line comment
            /* A block comment */
            /**
             * A documentation comment, see <doctag>@ref</doctag> <doctagvalue>Level</doctagvalue>.
             * <doctag>@field</doctag> <doctagvalue>admin</doctagvalue>: whether the person is an administrator
             * <doctag>@category</doctag>: Persons
             * <docbold>**bold**</docbold>, <docitalic>*italic*</docitalic>, <docstrike>~~struck~~</docstrike>, <doccode>`code`</doccode>, <doclink>[link](https://example.org)</doclink>
             */

            <value>myOid</value> <builtin>OBJECT IDENTIFIER</builtin> ::= { <arc>iso</arc>(1) 3 6 }
            <value>greeting</value> <builtin>UTF8String</builtin> ::= <string>"Hello, </string><escape>""</escape><string>Quoted</string><escape>""</escape><string> World"</string>
            <value>flag</value> <builtin>BOOLEAN</builtin> ::= TRUE
            <value>flags</value> <builtin>BIT STRING</builtin> { <constant>urgent</constant>(0)<comma>,</comma> <unused>active</unused>(1) } ::= { <constant>urgent</constant><comma>,</comma> <unresolved>unknown</unresolved> }
            <value>person</value> <builtin>SEQUENCE</builtin> { <field>admin</field> <builtin>BOOLEAN</builtin> } ::= { <field>admin</field> <value>flag</value> }
            <type>Level</type> ::= <builtin>INTEGER</builtin> (0..<10 | 20, ...)
            <type>Grade</type> ::= <type>Level</type>
            <value>limit</value> <type>Grade</type> ::= 5
            <value>tagged</value> [APPLICATION 1] EXPLICIT <builtin>INTEGER</builtin> ::= 7
            <value>code</value> <builtin>IA5String</builtin> (SIZE (1..4) ^ FROM ("A".."Z")) ::= <string>"AB"</string>
            <class>Operation</class> ::= CLASS { <field>&code</field> <builtin>INTEGER</builtin> UNIQUE, <typefield>&Argument</typefield> OPTIONAL }
                WITH SYNTAX { CODE <field>&code</field> [ARGUMENT <typefield>&Argument</typefield>] }
            <object>read</object> <class>Operation</class> ::= { CODE 1 ARGUMENT <builtin>INTEGER</builtin> }
            <object>write</object> <class>Operation</class> ::= { <field>&code</field> 2<comma>,</comma> <typefield>&Argument</typefield> <builtin>INTEGER</builtin> }
            <objectset>Operations</objectset> <class>Operation</class> ::= { <object>read</object> | <object>write</object> }
            <type>Invoke</type> ::= <builtin>SEQUENCE</builtin> { <field>opcode</field> <class>Operation</class>.<field>&code</field> (<objectset>Operations</objectset>{@<field>opcode</field>}) }

            END
        """.trimIndent()

        val TAGS: Map<String, TextAttributesKey> = mapOf(
            "docbold" to AsnSyntaxHighlighter.DOC_COMMENT_BOLD,
            "docitalic" to AsnSyntaxHighlighter.DOC_COMMENT_ITALIC,
            "docstrike" to AsnSyntaxHighlighter.DOC_COMMENT_STRIKETHROUGH,
            "doccode" to AsnSyntaxHighlighter.DOC_COMMENT_CODE,
            "doclink" to AsnSyntaxHighlighter.DOC_COMMENT_LINK,
            "doctag" to AsnSyntaxHighlighter.DOC_COMMENT_TAG,
            "doctagvalue" to AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE,
            "module" to AsnSyntaxHighlighter.MODULE_NAME,
            "arc" to AsnSyntaxHighlighter.OID_ARC_NAME,
            "value" to AsnSyntaxHighlighter.VALUE_NAME,
            "type" to AsnSyntaxHighlighter.TYPE_NAME,
            "class" to AsnSyntaxHighlighter.CLASS_NAME,
            "field" to AsnSyntaxHighlighter.FIELD_NAME,
            "typefield" to AsnSyntaxHighlighter.TYPE_FIELD_NAME,
            "object" to AsnSyntaxHighlighter.OBJECT_NAME,
            "objectset" to AsnSyntaxHighlighter.OBJECT_SET_NAME,
            "constant" to AsnSyntaxHighlighter.CONSTANT_NAME,
            "builtin" to AsnSyntaxHighlighter.KEYWORD,
            "string" to AsnSyntaxHighlighter.STRING,
            "escape" to AsnSyntaxHighlighter.VALID_STRING_ESCAPE,
            "comma" to AsnSyntaxHighlighter.COMMA,
            "unresolved" to AsnSyntaxHighlighter.UNRESOLVED_REFERENCE,
            "unused" to AsnSyntaxHighlighter.UNUSED_DECLARATION,
        )
    }
}
