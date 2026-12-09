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

import com.intellij.codeInsight.generation.CommenterDataHolder
import com.intellij.codeInsight.generation.SelfManagingCommenter
import com.intellij.codeInsight.generation.SelfManagingCommenterUtil
import com.intellij.lang.Commenter
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile

private const val LINE_MARKER = "--"
private const val BLOCK_START = "/*"
private const val BLOCK_END = "*/"

/**
 * Supports "Comment with Line Comment" and "Comment with Block Comment" (X.680 clause 12.6).
 *
 * Self managing, because an ASN.1 line comment ends at the next `--`, not only at the end of the line: putting `--`
 * in front of a line which contains `--` already (a trailing comment, or a string such as `"a--b"`) would turn the
 * rest of that line back into code. Such a line is wrapped in a block comment instead.
 */
class AsnCommenter : Commenter, SelfManagingCommenter<CommenterDataHolder> {
    /** The marker starting a line comment. */
    override fun getLineCommentPrefix(): String = LINE_MARKER

    /** The delimiter opening a block comment. */
    override fun getBlockCommentPrefix(): String = BLOCK_START

    /** The delimiter closing a block comment. */
    override fun getBlockCommentSuffix(): String = BLOCK_END

    /** Not needed: ASN.1 block comments nest, so an inner block comment is never rewritten. */
    override fun getCommentedBlockCommentPrefix(): String? = null

    /** Not needed: ASN.1 block comments nest, so an inner block comment is never rewritten. */
    override fun getCommentedBlockCommentSuffix(): String? = null

    /** No state is needed for line comments. */
    override fun createLineCommentingState(
        startLine: Int,
        endLine: Int,
        document: Document,
        file: PsiFile,
    ): CommenterDataHolder? = null

    /** No state is needed for block comments. */
    override fun createBlockCommentingState(
        selectionStart: Int,
        selectionEnd: Int,
        document: Document,
        file: PsiFile,
    ): CommenterDataHolder? = null

    /**
     * Comments out the text from [offset] to the end of [line], with a line comment if possible. A line whose block
     * comment delimiters are unbalanced cannot be wrapped in a block comment and always gets a line comment.
     */
    override fun commentLine(line: Int, offset: Int, document: Document, data: CommenterDataHolder) {
        val content = textFrom(line, offset, document)
        if (content.contains(LINE_MARKER) && hasBalancedBlockDelimiters(content)) {
            SelfManagingCommenterUtil.insertBlockComment(
                offset, document.getLineEndOffset(line), document, BLOCK_START, BLOCK_END,
            )
        } else {
            document.insertString(offset, LINE_MARKER)
        }
    }

    /**
     * Removes the comment starting at [offset], including the closing marker of a `-- text --` comment. Does nothing
     * if the line is not completely commented out.
     */
    override fun uncommentLine(line: Int, offset: Int, document: Document, data: CommenterDataHolder) {
        if (!isLineCommented(line, offset, document, data)) return

        val content = textFrom(line, offset, document).trimEnd()
        val end = offset + content.length
        when {
            content.startsWith(BLOCK_START) ->
                SelfManagingCommenterUtil.uncommentBlockComment(offset, end, document, BLOCK_START, BLOCK_END)

            else -> {
                if (content.indexOf(LINE_MARKER, LINE_MARKER.length) >= 0) {
                    document.deleteString(end - LINE_MARKER.length, end)
                }
                document.deleteString(offset, offset + LINE_MARKER.length)
            }
        }
    }

    /**
     * Whether everything from [offset] to the end of [line] is exactly one comment. A line with code behind a closed
     * comment (`-- a -- x`) is not commented.
     */
    override fun isLineCommented(line: Int, offset: Int, document: Document, data: CommenterDataHolder): Boolean {
        val content = textFrom(line, offset, document).trimEnd()
        return when {
            content.startsWith(LINE_MARKER) -> {
                val closing = content.indexOf(LINE_MARKER, LINE_MARKER.length)
                closing < 0 || closing == content.length - LINE_MARKER.length
            }

            content.startsWith(BLOCK_START) -> blockCommentLength(content) == content.length
            else -> false
        }
    }

    /** The prefix used to place the caret behind a newly inserted line comment. */
    override fun getCommentPrefix(line: Int, document: Document, data: CommenterDataHolder): String = LINE_MARKER

    /** The range of the block comment enclosing the selection, or `null` if the selection is not one. */
    override fun getBlockCommentRange(
        selectionStart: Int,
        selectionEnd: Int,
        document: Document,
        data: CommenterDataHolder,
    ): TextRange? = SelfManagingCommenterUtil.getBlockCommentRange(
        selectionStart, selectionEnd, document, BLOCK_START, BLOCK_END,
    )

    /** The delimiter opening a block comment. */
    override fun getBlockCommentPrefix(selectionStart: Int, document: Document, data: CommenterDataHolder): String =
        BLOCK_START

    /** The delimiter closing a block comment. */
    override fun getBlockCommentSuffix(selectionEnd: Int, document: Document, data: CommenterDataHolder): String =
        BLOCK_END

    /** Removes the delimiters of the block comment spanning the given range. */
    override fun uncommentBlockComment(
        startOffset: Int,
        endOffset: Int,
        document: Document,
        data: CommenterDataHolder,
    ) {
        SelfManagingCommenterUtil.uncommentBlockComment(startOffset, endOffset, document, BLOCK_START, BLOCK_END)
    }

    /** Wraps the given range in a block comment. */
    override fun insertBlockComment(
        startOffset: Int,
        endOffset: Int,
        document: Document,
        data: CommenterDataHolder,
    ): TextRange =
        SelfManagingCommenterUtil.insertBlockComment(startOffset, endOffset, document, BLOCK_START, BLOCK_END)

    private fun textFrom(line: Int, offset: Int, document: Document): String {
        val end = document.getLineEndOffset(line)
        return document.charsSequence.substring(offset.coerceAtMost(end), end)
    }

    /** The length of the (nested) block comment at the start of [text], or `-1` if it is not closed within it. */
    private fun blockCommentLength(text: String): Int {
        var depth = 0
        var pos = 0
        while (pos < text.length) {
            when {
                text.startsWith(BLOCK_START, pos) -> {
                    depth++
                    pos += BLOCK_START.length
                }

                text.startsWith(BLOCK_END, pos) -> {
                    depth--
                    pos += BLOCK_END.length
                    if (depth == 0) return pos
                }

                else -> pos++
            }
        }
        return -1
    }

    private fun hasBalancedBlockDelimiters(text: String): Boolean {
        var depth = 0
        var pos = 0
        while (pos < text.length && depth >= 0) {
            when {
                text.startsWith(BLOCK_START, pos) -> {
                    depth++
                    pos += BLOCK_START.length
                }

                text.startsWith(BLOCK_END, pos) -> {
                    depth--
                    pos += BLOCK_END.length
                }

                else -> pos++
            }
        }
        return depth == 0
    }
}
