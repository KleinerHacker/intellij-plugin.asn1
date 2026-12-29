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
 * Where a tag of a documentation comment is of use.
 */
enum class AsnDocTagPlace {
    /** In every documentation comment. */
    ANY,

    /** In front of a definition with components, enumeration items, named bits or class fields. */
    MEMBERS,

    /** In front of a type assignment or an information object class. */
    TYPE_DEFINITION,

    /** In front of any definition or in front of a module, not in front of a single member. */
    DEFINITION,
}

/**
 * The tags of a documentation comment the plugin knows. X.680 defines none; these are the ones ASN.1 modules use in
 * practice. Every other tag is kept as it is and reported as unknown.
 *
 * @property word the tag as it is written, without the leading "@"
 * @property place where the tag is of use
 */
enum class AsnDocTag(val word: String, val place: AsnDocTagPlace = AsnDocTagPlace.ANY) {
    /** Describes one component, item, named bit or class field of the documented definition. */
    FIELD("field", AsnDocTagPlace.MEMBERS),

    /** Refers to a definition of the same module, also in the middle of a text. */
    REF("ref"),

    /** The subject area of a definition. */
    CATEGORY("category", AsnDocTagPlace.DEFINITION),

    /** A remark. */
    NOTE("note"),

    /** The history of a definition. */
    REVISION("revision", AsnDocTagPlace.DEFINITION),

    /** The name of the described class of values. */
    CLASS("class", AsnDocTagPlace.TYPE_DEFINITION),

    /** The same as [FIELD]. */
    PARAM("param", AsnDocTagPlace.MEMBERS),

    /** A related definition or document, as free text. */
    SEE("see"),

    /** The short description. */
    BRIEF("brief"),

    /** The long description. */
    DETAILS("details");

    /** Whether a name of a member of the documented definition stands behind the tag. */
    val describesMember: Boolean get() = place == AsnDocTagPlace.MEMBERS

    /** Lookup of the tags. */
    companion object {
        /** The tag written as [word] (without "@", upper and lower case do not matter), or `null` if it is unknown. */
        fun ofWord(word: String): AsnDocTag? = entries.firstOrNull { it.word.equals(word, ignoreCase = true) }
    }
}
