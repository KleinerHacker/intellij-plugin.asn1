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

package org.pcsoft.intellij.plugin.asn1

import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/**
 * Collection of all icons of the plugin.
 */
object AsnIcons {
    /** Icon of ASN.1 files. */
    @JvmField
    val FILE: Icon = load("file-icon")

    /** Icon of a module definition. */
    @JvmField
    val MODULE: Icon = load("module")

    /** Icon of a value assignment of a simple type. */
    @JvmField
    val VALUE: Icon = load("value")

    /** Icon of a type assignment, whatever type it assigns. */
    @JvmField
    val TYPE: Icon = load("type")

    /** Icon of an object identifier, shown in the gutter next to it. */
    @JvmField
    val OID: Icon = load("oid")

    /** Icon of a component or element of a simple type. */
    @JvmField
    val COMPONENT: Icon = load("component")

    /** Icon of a `SEQUENCE`. */
    @JvmField
    val SEQUENCE: Icon = load("sequence")

    /** Icon of a `SET`. */
    @JvmField
    val SET: Icon = load("set")

    /** Icon of a `CHOICE`. */
    @JvmField
    val CHOICE: Icon = load("choice")

    /** Icon of a `SEQUENCE OF`. */
    @JvmField
    val SEQUENCE_OF: Icon = load("sequence-of")

    /** Icon of a `SET OF`. */
    @JvmField
    val SET_OF: Icon = load("set-of")

    /** Icon of an information object class assignment (`CLASS`). */
    @JvmField
    val CLASS: Icon = load("class")

    /** Icon of an information object assignment (`name Class ::= { ... }`). */
    @JvmField
    val OBJECT: Icon = load("object")

    /** Icon of an information object set assignment (`Name Class ::= { a | b }`). */
    @JvmField
    val OBJECT_SET: Icon = load("object-set")

    /** Icon of a type field (`&Name`) of an information object class. */
    @JvmField
    val TYPE_FIELD: Icon = load("type-field")

    /** Icon of the action which formats bold text in a documentation comment. */
    @JvmField
    val DOC_BOLD: Icon = load("doc-bold")

    /** Icon of the action which formats italic text in a documentation comment. */
    @JvmField
    val DOC_ITALIC: Icon = load("doc-italic")

    /** Icon of the action which formats code in a documentation comment. */
    @JvmField
    val DOC_CODE: Icon = load("doc-code")

    /** Icon of the action which formats struck through text in a documentation comment. */
    @JvmField
    val DOC_STRIKETHROUGH: Icon = load("doc-strikethrough")

    /** Icon of the action which formats a bullet list in a documentation comment. */
    @JvmField
    val DOC_BULLET_LIST: Icon = load("doc-bullet-list")

    /** Icon of the action which formats a numbered list in a documentation comment. */
    @JvmField
    val DOC_NUMBERED_LIST: Icon = load("doc-numbered-list")

    /** Icon of the action which formats a link in a documentation comment. */
    @JvmField
    val DOC_LINK: Icon = load("doc-link")

    private fun load(name: String): Icon = IconLoader.getIcon("/icons/asn1-$name.svg", AsnIcons::class.java)
}
