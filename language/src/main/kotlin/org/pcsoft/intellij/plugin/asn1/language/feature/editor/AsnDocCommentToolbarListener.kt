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

import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.ex.EditorEx

/** Gives every new editor its formatting toolbar for documentation comments. */
class AsnDocCommentToolbarListener : EditorFactoryListener {
    /** Installs the toolbar; it stays invisible until the caret enters a documentation comment. */
    override fun editorCreated(event: EditorFactoryEvent) {
        (event.editor as? EditorEx)?.let { AsnDocCommentToolbar.install(it) }
    }
}
