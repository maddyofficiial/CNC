package com.example.cnc

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkTertiary
import java.util.Locale

private val GCodeViolet = Color(0xFFA78BFA)
private val GCodeLime = Color(0xFFA3E635)
private val GCodeWordRegex = Regex("([A-Za-z])([+-]?(?:\\d+\\.?\\d*|\\.\\d+))?")

/**
 * Syntax highlights ISO G-code in real time and marks lines containing syntax errors or warnings.
 */
class GCodeSyntaxVisualTransformation(
    private val diagnosticsByLine: Map<Int, CncDiagnostic>
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val builder = AnnotatedString.Builder(raw)
        val lines = raw.split('\n')
        var offset = 0

        lines.forEachIndexed { lineIdx, line ->
            val lineStart = offset
            val lineEnd = offset + line.length
            val diagnostic = diagnosticsByLine[lineIdx + 1]

            // Base tint for error/warning lines
            if (diagnostic != null) {
                val bg = if (diagnostic.severity == DiagnosticSeverity.ERROR) {
                    CoralError.copy(alpha = 0.16f)
                } else {
                    AmberSecondary.copy(alpha = 0.10f)
                }
                builder.addStyle(
                    SpanStyle(background = bg),
                    lineStart,
                    lineEnd
                )
            }

            // Detect inline comments: (...) and ;...
            var commentStart = line.indexOf(';')
            if (commentStart < 0) commentStart = line.length
            val codePart = line.substring(0, commentStart)

            // Track paren comments inside codePart
            val parenRanges = mutableListOf<IntRange>()
            var pStart = -1
            for (i in codePart.indices) {
                if (codePart[i] == '(' && pStart < 0) pStart = i
                else if (codePart[i] == ')' && pStart >= 0) {
                    parenRanges.add(pStart..i)
                    builder.addStyle(SpanStyle(color = InkTertiary), lineStart + pStart, lineStart + i + 1)
                    pStart = -1
                }
            }
            if (pStart >= 0) {
                parenRanges.add(pStart until codePart.length)
                builder.addStyle(
                    SpanStyle(color = CoralError, textDecoration = TextDecoration.Underline),
                    lineStart + pStart,
                    lineStart + codePart.length
                )
            }

            // Highlight code tokens outside comments
            GCodeWordRegex.findAll(codePart).forEach { match ->
                val rangeStart = match.range.first
                val rangeEnd = match.range.last + 1
                if (parenRanges.any { rangeStart in it }) return@forEach

                val letter = match.groupValues[1].uppercase(Locale.US)[0]
                val numStr = match.groupValues[2]
                val num = numStr.toDoubleOrNull()

                val style = when {
                    letter == 'N' && num != null -> SpanStyle(color = InkTertiary)
                    letter == 'O' && num != null -> SpanStyle(color = GCodeViolet, fontWeight = FontWeight.Bold)
                    numStr.isEmpty() -> SpanStyle(
                        color = CoralError,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                    letter == 'G' -> when (num?.toInt()) {
                        0, 28 -> SpanStyle(color = AmberSecondary, fontWeight = FontWeight.Bold)
                        1 -> SpanStyle(color = CyanPrimary, fontWeight = FontWeight.Bold)
                        2, 3 -> SpanStyle(color = EmeraldTertiary, fontWeight = FontWeight.Bold)
                        else -> SpanStyle(color = CyanPrimary.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold)
                    }
                    letter == 'M' -> SpanStyle(color = GCodeViolet, fontWeight = FontWeight.Bold)
                    letter == 'F' -> SpanStyle(color = GCodeLime, fontWeight = FontWeight.SemiBold)
                    letter == 'S' -> SpanStyle(color = AmberSecondary, fontWeight = FontWeight.SemiBold)
                    letter in listOf('X', 'Y', 'Z', 'I', 'J', 'K', 'R') -> SpanStyle(color = InkPrimary)
                    letter in listOf('T', 'H', 'D', 'P', 'Q') -> SpanStyle(color = EmeraldTertiary)
                    else -> SpanStyle(
                        color = CoralError,
                        textDecoration = TextDecoration.Underline
                    )
                }
                builder.addStyle(style, lineStart + rangeStart, lineStart + rangeEnd)
            }

            // Semicolon trailing comment
            if (commentStart < line.length) {
                builder.addStyle(SpanStyle(color = InkTertiary), lineStart + commentStart, lineEnd)
            }

            offset = lineEnd + 1
        }

        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}
