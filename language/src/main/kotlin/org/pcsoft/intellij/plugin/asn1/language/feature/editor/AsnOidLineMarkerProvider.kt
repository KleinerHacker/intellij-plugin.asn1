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

import com.intellij.codeInsight.daemon.GutterIconNavigationHandler
import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.LineMarkerProviderDescriptor
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import java.util.function.Function
import java.util.function.Supplier
import javax.swing.Icon

/**
 * Puts the object identifier icon into the gutter in front of every object identifier that can be read without any
 * error (the identifier of a module header and object identifier values). A click opens the
 * [AsnObjectIdentifierDialog] filled with the current arcs; with OK the object identifier in the code is replaced.
 */
class AsnOidLineMarkerProvider : LineMarkerProviderDescriptor() {
    override fun getName(): String = AsnBundle.message("oid.marker.name")

    override fun getIcon(): Icon = AsnIcons.OID

    override fun getLineMarkerInfo(element: PsiElement): LineMarkerInfo<*>? {
        val location = AsnOidLocator.locate(element) ?: return null
        val text = location.arcs.joinToString(" ") { it.text }
        val handler = GutterIconNavigationHandler<PsiElement> { _, brace -> AsnOidEditor.edit(brace) }
        return LineMarkerInfo(
            element,
            element.textRange,
            AsnIcons.OID,
            Function<PsiElement, String> { AsnBundle.message("oid.marker.tooltip", text) },
            handler,
            GutterIconRenderer.Alignment.LEFT,
            Supplier { AsnBundle.message("oid.marker.name") },
        )
    }
}
