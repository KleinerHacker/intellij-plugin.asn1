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

import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidNode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidRegistry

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
    fun errors(registry: AsnOidRegistry, arcs: List<AsnOidArc>): List<String?> =
        fieldErrors(registry, arcs).map { it?.message }

    /**
     * Like [errors], but every error also names the input of the arc (name or number) it belongs to, so a user
     * interface can show the error directly at that box. An arc without a name or with a name and no number that is
     * missing gets its error at the number; an arc behind a gap at the input that is filled.
     */
    fun fieldErrors(registry: AsnOidRegistry, arcs: List<AsnOidArc>): List<AsnOidArcError?> {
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

    private fun error(registry: AsnOidRegistry, before: List<AsnOidArc>, arc: AsnOidArc, rootNumber: Long?, gap: Boolean): AsnOidArcError? {
        val filled = if (arc.name.isNotEmpty()) AsnOidArcField.NAME else AsnOidArcField.NUMBER
        val numberOrName = if (arc.number.isNotEmpty()) AsnOidArcField.NUMBER else AsnOidArcField.NAME
        if (gap) return AsnOidArcError(AsnBundle.message("oid.error.gap"), filled)
        if (arc.name.isNotEmpty() && !NAME.matches(arc.name)) {
            return AsnOidArcError(AsnBundle.message("oid.error.name"), AsnOidArcField.NAME)
        }
        if (arc.number.isNotEmpty() && (!NUMBER.matches(arc.number) || arc.number.toLongOrNull() == null)) {
            return AsnOidArcError(AsnBundle.message("oid.error.number"), AsnOidArcField.NUMBER)
        }
        val level = siblings(registry, before)
        val known = level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }
        if (arc.number.isEmpty() && known == null) {
            return AsnOidArcError(AsnBundle.message("oid.error.number-required", arc.name), AsnOidArcField.NUMBER)
        }
        if (known != null && arc.number.isNotEmpty() && known.number.toString() != arc.number) {
            return AsnOidArcError(AsnBundle.message("oid.error.conflict", known.name, known.number), AsnOidArcField.NUMBER)
        }
        val number = numberOf(level, arc)
        if (before.isEmpty() && (number == null || number !in 0..2 || (arc.name.isNotEmpty() && known == null))) {
            return AsnOidArcError(AsnBundle.message("oid.error.root"), if (arc.name.isNotEmpty() && known == null) AsnOidArcField.NAME else numberOrName)
        }
        if (before.size == 1 && rootNumber != null && rootNumber in 0..1 && number != null && number > 39) {
            return AsnOidArcError(AsnBundle.message("oid.error.second"), numberOrName)
        }
        return null
    }

    /**
     * Whether the [registry] knows arcs below the path [before], but neither the name nor the number of [arc] among
     * them. Such an arc follows the rules of X.660 but may still be a mistake, since the registry is incomplete: it is
     * no error, only worth a warning. Nothing is unknown below an arc the registry does not know itself, and an open
     * arc is never unknown.
     */
    fun isUnknownArc(registry: AsnOidRegistry, before: List<AsnOidArc>, arc: AsnOidArc): Boolean {
        if (arc.isOpen) return false
        val level = siblings(registry, before)
        if (level.isEmpty()) return false
        return level.none { (arc.name.isNotEmpty() && it.name == arc.name) || (arc.number.isNotEmpty() && it.number.toString() == arc.number) }
    }

    private fun find(level: List<AsnOidNode>, arc: AsnOidArc): AsnOidNode? =
        level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }
            ?: level.firstOrNull { arc.number.isNotEmpty() && it.number.toString() == arc.number }

    private fun numberOf(level: List<AsnOidNode>, arc: AsnOidArc): Long? =
        arc.number.toLongOrNull() ?: level.firstOrNull { arc.name.isNotEmpty() && it.name == arc.name }?.number
}
