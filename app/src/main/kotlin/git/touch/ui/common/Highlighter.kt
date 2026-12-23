package git.touch.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

class SyntaxColors(val keyword: Color, val string: Color, val comment: Color, val number: Color) {
    companion object {
        val Dark = SyntaxColors(Color(0xFFFF7B72), Color(0xFFA5D6FF), Color(0xFF8B949E), Color(0xFF79C0FF))
        val Light = SyntaxColors(Color(0xFFCF222E), Color(0xFF0A3069), Color(0xFF6E7781), Color(0xFF0550AE))
    }
}

/** Лёгкая построчная подсветка синтаксиса (общая для большинства языков). */
object Highlighter {
    private const val KW = "abstract|as|async|await|break|case|catch|class|const|continue|data|def|default|del|do|" +
        "else|elif|enum|except|export|extends|false|final|finally|fn|for|from|fun|func|function|global|if|" +
        "implements|import|in|interface|is|lambda|let|match|mod|new|nil|None|not|null|object|of|open|or|" +
        "override|package|pass|private|protected|pub|public|raise|return|sealed|self|static|struct|super|" +
        "switch|this|throw|throws|trait|true|try|type|typealias|typeof|undefined|use|val|var|void|when|" +
        "where|while|with|yield|and|int|long|float|double|bool|boolean|string|char|byte|short|auto|using|" +
        "namespace|template|virtual|volatile|extern|inline|operator|sizeof|True|False|echo|fi|then|esac|done"

    private val RE = Regex(
        "(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`)" +
            "|(//.*|/\\*.*?\\*/|^\\s*#.*)" +
            "|(\\b\\d+(?:\\.\\d+)?\\b)" +
            "|(\\b(?:$KW)\\b)"
    )

    fun highlight(line: String, c: SyntaxColors): AnnotatedString {
        if (line.length > 400 || line.isBlank()) return AnnotatedString(line)
        return buildAnnotatedString {
            var last = 0
            for (m in RE.findAll(line)) {
                if (m.range.first > last) append(line.substring(last, m.range.first))
                val color = when {
                    m.groups[1] != null -> c.string
                    m.groups[2] != null -> c.comment
                    m.groups[3] != null -> c.number
                    else -> c.keyword
                }
                withStyle(SpanStyle(color = color)) { append(m.value) }
                last = m.range.last + 1
            }
            if (last < line.length) append(line.substring(last))
        }
    }

    fun highlightDocument(text: String, c: SyntaxColors): AnnotatedString = buildAnnotatedString {
        var start = 0
        while (start < text.length) {
            val end = text.indexOf('\n', start).let { if (it == -1) text.length else it }
            append(highlight(text.substring(start, end), c))
            if (end < text.length) append('\n')
            start = end + 1
        }
    }
}
