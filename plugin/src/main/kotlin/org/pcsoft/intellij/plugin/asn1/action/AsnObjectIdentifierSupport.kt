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

import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidNode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidRegistry

/**
 * One arc of an object identifier as typed by the user: a [name] and/or a [number], both as text because they may
 * be incomplete or wrong while the user is typing. An arc with neither is open.
 *
 * @property name The name form, empty if none is given.
 * @property number The number form, empty if none is given.
 */
data class AsnOidArc(val name: String = "", val number: String = "") {
    /**
     * Whether the arc is still open, i.e. neither the name nor the number is given.
     */
    val isOpen: Boolean get() = name.isEmpty() && number.isEmpty()

    /**
     * The arc as written in an object identifier: `name(number)`, only the name or only the number.
     */
    val text: String
        get() = when {
            name.isNotEmpty() && number.isNotEmpty() -> "$name($number)"
            name.isNotEmpty() -> name
            else -> number
        }
}

/**
 * The rules for composing the object identifier of a module header (ITU-T X.660 and X.680 clause 32), independent
 * of any user interface: parsing and formatting, the arcs a registry knows at a position, and the checks of the
 * arcs. Arcs that are open stay open; the result of [result] ends in front of the first open arc.
 */
object AsnObjectIdentifierSupport {
    private val NAME = Regex("[a-z](-?[A-Za-z0-9])*")
    private val NUMBER = Regex("0|[1-9][0-9]*")
    private val NAME_AND_NUMBER = Regex("([a-z][A-Za-z0-9-]*)\\((\\d+)\\)")
    private val WHITESPACE = Regex("\\s+")

    /**
     * The arcs of [text], e.g. `iso(1) identified-organization(3) 6`; surrounding braces are tolerated. A token
     * that is neither a name, a number nor a name with number becomes an arc with that token as name, so the
     * checks of [errors] report it.
     */
    fun parse(text: String): List<AsnOidArc> =
        text.trim().removePrefix("{").removeSuffix("}").trim().split(WHITESPACE).filter { it.isNotEmpty() }.map { token ->
            val both = NAME_AND_NUMBER.matchEntire(token)
            when {
                both != null -> AsnOidArc(both.groupValues[1], both.groupValues[2])
                token.first().isDigit() -> AsnOidArc(number = token)
                else -> AsnOidArc(name = token)
            }
        }

    /**
     * The text of the arcs in front of the first open arc, separated by blanks, exactly as typed.
     */
    fun format(arcs: List<AsnOidArc>): String = arcs.takeWhile { !it.isOpen }.joinToString(" ") { it.text }

    /**
     * The arcs [registry] knows below the path [before]: the root arcs for an empty path, the children of the arc
     * the path leads to otherwise. Empty if an arc of the path is open or not known.
     */
    fun siblings(registry: AsnOidRegistry, before: List<AsnOidArc>): List<AsnOidNode> {
        var level = registry.roots
        for (arc in before) {
            level = find(level, arc)?.children ?: return emptyList()
        }
        return level
    }

    /**
     * The object identifier of [arcs] as written into the module header: the arcs in front of the first open arc,
     * where an arc with a name only gets the number the [registry] knows for it.
     */
    fun result(registry: AsnOidRegistry, arcs: List<AsnOidArc>): String {
        val complete = arcs.takeWhile { !it.isOpen }
        return complete.mapIndexed { index, arc ->
            if (arc.number.isNotEmpty()) arc.text
            else {
                val number = siblings(registry, complete.subList(0, index)).firstOrNull { it.name == arc.name }?.number
                if (number == null) arc.text else AsnOidArc(arc.name, number.toString()).text
            }
        }.joinToString(" ") { it }
    }

    /**
     * The number of arcs that stay open, i.e. all arcs from the first open one on.
     */
    fun openCount(arcs: List<AsnOidArc>): Int = arcs.size - arcs.takeWhile { !it.isOpen }.size

    /**
     * The error message of every arc of [arcs], `null` for an arc without error and for an open arc. Checked are
     * the form of name and number, a gap (an arc behind an open one), a name or number contradicting the
     * [registry], and the rules of X.660: the first arc is `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`, the second
     * arc below the first two is a number from 0 to 39.
     */
    fun errors(registry: AsnOidRegistry, arcs: List<AsnOidArc>): List<String?> {
        var gap = false
        val rootNumber = arcs.firstOrNull()?.takeIf { !it.isOpen }?.let { numberOf(registry.roots, it) }
        return arcs.mapIndexed { index, arc ->
            if (arc.isOpen) {
                gap = true
                null
            } else {
                error(registry, arcs.subList(0, index), arc, rootNumber, gap)
            }
        }
    }

    private fun error(registry: AsnOidRegistry, before: List<AsnOidArc>, arc: AsnOidArc, rootNumber: Long?, gap: Boolean): String? {
        if (gap) return AsnBundle.message("oid.error.gap")
        if (arc.name.isNotEmpty() && !NAME.matches(arc.name)) return AsnBundle.message("oid.error.name")
        if (arc.number.isNotEmpty() && (!NUMBER.matches(arc.number) || arc.number.toLongOrNull() == null)) {
            return AsnBundle.message("oid.error.number")
        }
        val level = siblings(registry, before)
        val known = level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }
        if (arc.number.isEmpty() && known == null) return AsnBundle.message("oid.error.number-required", arc.name)
        if (known != null && arc.number.isNotEmpty() && known.number.toString() != arc.number) {
            return AsnBundle.message("oid.error.conflict", known.name, known.number)
        }
        val number = numberOf(level, arc)
        if (before.isEmpty() && (number == null || number !in 0..2 || (arc.name.isNotEmpty() && known == null))) {
            return AsnBundle.message("oid.error.root")
        }
        if (before.size == 1 && rootNumber != null && rootNumber in 0..1 && number != null && number > 39) {
            return AsnBundle.message("oid.error.second")
        }
        return null
    }

    private fun find(level: List<AsnOidNode>, arc: AsnOidArc): AsnOidNode? =
        level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }
            ?: level.firstOrNull { arc.number.isNotEmpty() && it.number.toString() == arc.number }

    private fun numberOf(level: List<AsnOidNode>, arc: AsnOidArc): Long? =
        arc.number.toLongOrNull() ?: level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }?.number
}
