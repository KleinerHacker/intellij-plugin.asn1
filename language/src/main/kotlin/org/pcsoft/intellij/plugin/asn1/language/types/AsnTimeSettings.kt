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
 * The property settings of the `TIME` type, as written behind `SETTINGS` (X.680 clause 51.10, tables 6 and 13).
 */
object AsnTimeSettings {
    private val PROPERTIES: Map<String, Regex> = mapOf(
        "Basic" to Regex("Date|Time|Date-Time|Interval|Rec-Interval"),
        "Date" to Regex("C|Y|YM|YMD|YD|YW|YWD"),
        "Year" to Regex("Basic|Proleptic|Negative|L([5-9]|[1-9][0-9]+)"),
        "Time" to Regex("H|HM|HMS|(HF|HMF|HMSF)[1-9][0-9]*"),
        "Local-or-UTC" to Regex("L|Z|LD"),
        "Interval-type" to Regex("SE|D|SD|DE"),
        "SE-point" to Regex("Date|Time|Date-Time"),
        "Recurrence" to Regex("Unlimited|R[1-9][0-9]*"),
        "Midnight" to Regex("Start|End"),
    )

    private val PROHIBITED: Map<String, Set<String>> = mapOf(
        "Date" to setOf("Time", "Local-or-UTC", "Midnight", "Interval-type", "SE-point", "Recurrence"),
        "Time" to setOf("Date", "Year", "Interval-type", "SE-point", "Recurrence"),
        "Date-Time" to setOf("Interval-type", "SE-point", "Recurrence"),
        "Interval" to setOf("Recurrence"),
    )

    /**
     * The first part of [settings] (`"Basic=Date Date=YMD"`) that is not valid: an unknown property, an unknown
     * setting, a property given twice or one that the `Basic` setting prohibits. `null` if everything is valid.
     */
    fun firstInvalidPart(settings: String): String? {
        val parts = settings.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return settings
        val seen = mutableMapOf<String, String>()
        for (part in parts) {
            val name = part.substringBefore('=')
            val setting = part.substringAfter('=', "")
            if (PROPERTIES[name]?.matches(setting) != true) return part
            if (seen.put(name, setting) != null) return part
        }
        val prohibited = PROHIBITED[seen["Basic"]].orEmpty()
        return parts.firstOrNull { it.substringBefore('=') in prohibited }
    }
}
