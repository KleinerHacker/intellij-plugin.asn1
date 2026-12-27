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

package org.pcsoft.intellij.plugin.asn1.language.types

/**
 * The tags of a documentation comment the plugin knows. X.680 defines none; these are the ones ASN.1 modules use in
 * practice. Every other tag is kept as it is and reported as unknown.
 *
 * @property word the tag as it is written, without the leading "@"
 */
enum class AsnDocTag(val word: String) {
    /** Describes one component, item, named bit or class field of the documented definition. */
    FIELD("field"),

    /** Refers to a definition of the same module, also in the middle of a text. */
    REF("ref"),

    /** The subject area of a definition. */
    CATEGORY("category"),

    /** A remark. */
    NOTE("note"),

    /** The history of a definition. */
    REVISION("revision"),

    /** The name of the described class of values. */
    CLASS("class"),

    /** A parameter. */
    PARAM("param"),

    /** A related definition or document, as free text. */
    SEE("see"),

    /** The short description. */
    BRIEF("brief"),

    /** The long description. */
    DETAILS("details");

    /** Lookup of the tags. */
    companion object {
        /** The tag written as [word] (without "@", upper and lower case do not matter), or `null` if it is unknown. */
        fun ofWord(word: String): AsnDocTag? = entries.firstOrNull { it.word.equals(word, ignoreCase = true) }
    }
}
