package com.example.domain.content

/**
 * Lightweight, 100% offline LaTeX math tokenizer & AST parser.
 * Splits mixed text into plain text, inline math ($...$), and block math ($$...$$),
 * and parses each math expression into a safe AST (fractions, roots, super/subscripts,
 * Greek symbols, operators, accents) without crashing on malformed input.
 */
sealed interface TextSegment {
    data class Plain(val text: String) : TextSegment
    data class InlineMath(val latex: String) : TextSegment
    data class BlockMath(val latex: String) : TextSegment
}

sealed interface MathNode {
    data class Run(val text: String, val italic: Boolean = false, val bold: Boolean = false) : MathNode
    data class Group(val children: List<MathNode>) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Sqrt(val radicand: MathNode, val index: MathNode? = null) : MathNode
    data class Script(val base: MathNode, val sup: MathNode? = null, val sub: MathNode? = null) : MathNode
    data class Accent(val base: MathNode, val mark: String) : MathNode
}

object LatexMathHelper {

    private val CURRENCY_OR_PLAIN_NUMBER = Regex("^\\d+([.,]\\d+)?$")

    fun containsLatex(input: String): Boolean {
        if (!input.contains('$')) return false
        val segments = splitIntoSegments(input)
        return segments.any { it is TextSegment.InlineMath || it is TextSegment.BlockMath }
    }

    /**
     * Converts mixed text containing `$...$` / `$$...$$` LaTeX expressions into crisp,
     * readable Unicode math suitable for Android Canvas PNG/JPG/PDF exports and list snippets.
     */
    fun toPlainDisplayString(input: String): String {
        if (input.isEmpty() || !input.contains('$')) return input
        val segments = splitIntoSegments(input)
        if (segments.none { it is TextSegment.InlineMath || it is TextSegment.BlockMath }) return input
        val sb = StringBuilder()
        for (seg in segments) {
            when (seg) {
                is TextSegment.Plain -> sb.append(seg.text)
                is TextSegment.InlineMath -> sb.append(mathNodeToUnicode(parseMath(seg.latex)))
                is TextSegment.BlockMath -> {
                    if (sb.isNotEmpty() && sb.last() != '\n') sb.append(' ')
                    sb.append(mathNodeToUnicode(parseMath(seg.latex)))
                }
            }
        }
        return sb.toString().replace(Regex("  +"), " ").trim()
    }

    private fun mathNodeToUnicode(node: MathNode): String {
        return when (node) {
            is MathNode.Run -> node.text
            is MathNode.Group -> node.children.joinToString("") { mathNodeToUnicode(it) }
            is MathNode.Fraction -> {
                val n = mathNodeToUnicode(node.numerator).trim()
                val d = mathNodeToUnicode(node.denominator).trim()
                if (n.length <= 2 && d.length <= 2) "$n/$d" else "($n)/($d)"
            }
            is MathNode.Sqrt -> {
                val r = mathNodeToUnicode(node.radicand).trim()
                val idx = node.index?.let { toSuperscript(mathNodeToUnicode(it).trim()) }.orEmpty()
                "${idx}√($r)"
            }
            is MathNode.Script -> {
                val b = mathNodeToUnicode(node.base)
                val sub = node.sub?.let { toSubscript(mathNodeToUnicode(it).trim()) }.orEmpty()
                val sup = node.sup?.let { toSuperscript(mathNodeToUnicode(it).trim()) }.orEmpty()
                "$b$sub$sup"
            }
            is MathNode.Accent -> "${mathNodeToUnicode(node.base)}${node.mark}"
        }
    }

    private fun toSuperscript(raw: String): String {
        if (raw.isEmpty()) return ""
        val mapped = raw.map { SUPERSCRIPT_MAP[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") else "^($raw)"
    }

    private fun toSubscript(raw: String): String {
        if (raw.isEmpty()) return ""
        val mapped = raw.map { SUBSCRIPT_MAP[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") else "_($raw)"
    }

    private val SUPERSCRIPT_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ', 'y' to 'ʸ',
    )

    private val SUBSCRIPT_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '−' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'i' to 'ᵢ', 'j' to 'ⱼ', 'n' to 'ₙ',
        'k' to 'ₖ', 'm' to 'ₘ', 'o' to 'ₒ', 'x' to 'ₓ',
    )

    fun splitIntoSegments(input: String): List<TextSegment> {
        if (input.isEmpty() || !input.contains('$')) {
            return if (input.isEmpty()) emptyList() else listOf(TextSegment.Plain(input))
        }
        val out = mutableListOf<TextSegment>()
        val plainBuf = StringBuilder()
        var i = 0
        val n = input.length

        fun flushPlain() {
            if (plainBuf.isNotEmpty()) {
                out.add(TextSegment.Plain(plainBuf.toString()))
                plainBuf.setLength(0)
            }
        }

        while (i < n) {
            val ch = input[i]
            // Respect escaped \$
            if (ch == '\\' && i + 1 < n && input[i + 1] == '$') {
                plainBuf.append('$')
                i += 2
                continue
            }
            if (ch == '$') {
                val isBlock = i + 1 < n && input[i + 1] == '$'
                if (isBlock) {
                    val closeIdx = findClosingDelimiter(input, i + 2, "$$")
                    if (closeIdx != -1) {
                        val expr = input.substring(i + 2, closeIdx).trim()
                        if (expr.isNotEmpty()) {
                            flushPlain()
                            out.add(TextSegment.BlockMath(expr))
                            i = closeIdx + 2
                            continue
                        }
                    }
                    plainBuf.append("$$")
                    i += 2
                    continue
                } else {
                    val closeIdx = findClosingDelimiter(input, i + 1, "$")
                    if (closeIdx != -1) {
                        val rawExpr = input.substring(i + 1, closeIdx)
                        val expr = rawExpr.trim()
                        if (looksLikeInlineMath(rawExpr, expr)) {
                            flushPlain()
                            out.add(TextSegment.InlineMath(expr))
                            i = closeIdx + 1
                            continue
                        }
                    }
                    plainBuf.append('$')
                    i += 1
                    continue
                }
            }
            plainBuf.append(ch)
            i++
        }
        flushPlain()
        return out
    }

    private fun findClosingDelimiter(input: String, start: Int, delim: String): Int {
        var i = start
        val n = input.length
        while (i < n) {
            if (input[i] == '\\' && i + 1 < n) {
                i += 2
                continue
            }
            if (delim == "$$") {
                if (i + 1 < n && input[i] == '$' && input[i + 1] == '$') return i
            } else {
                if (input[i] == '\n') return -1 // keep inline math on a single line
                if (input[i] == '$') return i
            }
            i++
        }
        return -1
    }

    private fun looksLikeInlineMath(raw: String, trimmed: String): Boolean {
        if (trimmed.isEmpty()) return false
        if (raw.startsWith(' ') || raw.endsWith(' ')) return false
        if (CURRENCY_OR_PLAIN_NUMBER.matches(trimmed)) return false
        return trimmed.any { ch ->
            ch.isLetter() || ch == '\\' || ch == '^' || ch == '_' ||
                ch == '=' || ch == '+' || ch == '-' || ch == '*' || ch == '/' ||
                ch == '<' || ch == '>' || ch == '{' || ch == '}' || ch == '(' || ch == ')'
        }
    }

    fun parseMath(latex: String): MathNode {
        return runCatching {
            val parser = Parser(latex.trim())
            val nodes = parser.parseSequence(stopAtBrace = false)
            if (nodes.size == 1) nodes.first() else MathNode.Group(nodes)
        }.getOrElse {
            MathNode.Run(latex, italic = false)
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseSequence(stopAtBrace: Boolean): List<MathNode> {
            val list = mutableListOf<MathNode>()
            while (pos < src.length) {
                skipWhitespace()
                if (pos >= src.length) break
                val ch = src[pos]
                if (stopAtBrace && ch == '}') {
                    pos++
                    break
                }
                if (ch == '}') {
                    pos++
                    break
                }
                val base = parseAtom() ?: continue
                list.add(parseScripts(base))
            }
            return list
        }

        private fun parseAtom(): MathNode? {
            skipWhitespace()
            if (pos >= src.length) return null
            return when (val ch = src[pos]) {
                '{' -> {
                    pos++
                    MathNode.Group(parseSequence(stopAtBrace = true))
                }
                '\\' -> parseCommand()
                '^', '_' -> MathNode.Run("")
                '-' -> {
                    pos++
                    MathNode.Run("−")
                }
                '*' -> {
                    pos++
                    MathNode.Run("·")
                }
                else -> {
                    pos++
                    when {
                        ch.isLetter() -> MathNode.Run(ch.toString(), italic = true)
                        ch.isDigit() || ch == '.' || ch == ',' -> MathNode.Run(ch.toString())
                        ch == '=' || ch == '+' || ch == '<' || ch == '>' -> MathNode.Run(" $ch ")
                        else -> MathNode.Run(ch.toString())
                    }
                }
            }
        }

        private fun parseScripts(base: MathNode): MathNode {
            var sup: MathNode? = null
            var sub: MathNode? = null
            while (pos < src.length) {
                val saved = pos
                skipWhitespace()
                if (pos >= src.length) {
                    pos = saved
                    break
                }
                when (src[pos]) {
                    '^' -> {
                        pos++
                        sup = parseScriptArg()
                    }
                    '_' -> {
                        pos++
                        sub = parseScriptArg()
                    }
                    else -> {
                        pos = saved
                        break
                    }
                }
            }
            return if (sup != null || sub != null) {
                MathNode.Script(base = base, sup = sup, sub = sub)
            } else {
                base
            }
        }

        private fun parseScriptArg(): MathNode {
            skipWhitespace()
            if (pos >= src.length) return MathNode.Run("")
            return if (src[pos] == '{') {
                pos++
                MathNode.Group(parseSequence(stopAtBrace = true))
            } else {
                parseAtom() ?: MathNode.Run("")
            }
        }

        private fun parseRequiredGroup(): MathNode {
            skipWhitespace()
            if (pos < src.length && src[pos] == '{') {
                pos++
                return MathNode.Group(parseSequence(stopAtBrace = true))
            }
            return parseAtom() ?: MathNode.Run("")
        }

        private fun parseOptionalBracket(): MathNode? {
            skipWhitespace()
            if (pos >= src.length || src[pos] != '[') return null
            pos++
            val end = src.indexOf(']', pos)
            if (end == -1) return null
            val inner = src.substring(pos, end)
            pos = end + 1
            return parseMath(inner)
        }

        private fun parseRawBracedText(): String {
            skipWhitespace()
            if (pos >= src.length) return ""
            if (src[pos] != '{') {
                return src[pos++].toString()
            }
            pos++
            var depth = 1
            val start = pos
            while (pos < src.length && depth > 0) {
                when (src[pos]) {
                    '{' -> depth++
                    '}' -> depth--
                }
                pos++
            }
            val end = if (depth == 0) pos - 1 else pos
            return src.substring(start, end)
        }

        private fun parseCommand(): MathNode {
            pos++ // consume '\'
            if (pos >= src.length) return MathNode.Run("\\")
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    '{', '}', '%', '#', '$', '&', '_' -> MathNode.Run(first.toString())
                    ',', ';', ':' -> MathNode.Run(" ")
                    ' ' -> MathNode.Run(" ")
                    '\\' -> MathNode.Run("\n")
                    else -> MathNode.Run(first.toString())
                }
            }
            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val name = src.substring(start, pos)

            return when (name) {
                "frac", "dfrac", "tfrac" -> {
                    val num = parseRequiredGroup()
                    val den = parseRequiredGroup()
                    MathNode.Fraction(num, den)
                }
                "sqrt" -> {
                    val idx = parseOptionalBracket()
                    val rad = parseRequiredGroup()
                    MathNode.Sqrt(radicand = rad, index = idx)
                }
                "text", "textrm", "mathrm", "operatorname" -> {
                    MathNode.Run(parseRawBracedText(), italic = false)
                }
                "mathbf", "textbf" -> {
                    MathNode.Run(parseRawBracedText(), italic = false, bold = true)
                }
                "mathit", "textit" -> {
                    MathNode.Run(parseRawBracedText(), italic = true)
                }
                "vec" -> MathNode.Accent(parseRequiredGroup(), "→")
                "bar", "overline" -> MathNode.Accent(parseRequiredGroup(), "‾")
                "hat" -> MathNode.Accent(parseRequiredGroup(), "^")
                "tilde" -> MathNode.Accent(parseRequiredGroup(), "˜")
                "left", "right" -> {
                    skipWhitespace()
                    if (pos < src.length) {
                        val next = src[pos]
                        if (next == '.') {
                            pos++
                            MathNode.Run("")
                        } else if (next == '\\') {
                            parseCommand()
                        } else {
                            pos++
                            MathNode.Run(next.toString())
                        }
                    } else {
                        MathNode.Run("")
                    }
                }
                "quad", "qquad" -> MathNode.Run("  ")
                in SYMBOL_MAP -> MathNode.Run(SYMBOL_MAP.getValue(name))
                in FUNCTION_NAMES -> MathNode.Run(name, italic = false)
                else -> MathNode.Run(name, italic = false)
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private val FUNCTION_NAMES = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc",
        "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "log", "ln", "exp", "lim", "max", "min", "sup", "inf", "det", "mod", "deg",
    )

    private val SYMBOL_MAP = mapOf(
        // Lowercase Greek
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ",
        "upsilon" to "υ", "phi" to "φ", "varphi" to "ϕ", "chi" to "χ",
        "psi" to "ψ", "omega" to "ω",
        // Uppercase Greek
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        // Operators & Calculus
        "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬",
        "oint" to "∮", "partial" to "∂", "nabla" to "∇", "infty" to "∞",
        "pm" to "±", "mp" to "∓", "times" to "×", "div" to "÷",
        "cdot" to "·", "bullet" to "•", "star" to "★", "circ" to "∘",
        // Relations
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "∼", "propto" to "∝", "ll" to "≪", "gg" to "≫",
        // Sets & Logic
        "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂",
        "subseteq" to "⊆", "supset" to "⊃", "supseteq" to "⊇",
        "cup" to "∪", "cap" to "∩", "emptyset" to "∅", "varnothing" to "∅",
        "forall" to "∀", "exists" to "∃", "neg" to "¬",
        "land" to "∧", "lor" to "∨", "therefore" to "∴", "because" to "∵",
        // Arrows
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "leftrightarrow" to "↔",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
        "mapsto" to "↦", "uparrow" to "↑", "downarrow" to "↓",
        // Misc
        "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "triangle" to "△",
        "dots" to "…", "ldots" to "…", "cdots" to "⋯", "degree" to "°",
        "prime" to "′", "hbar" to "ℏ", "ell" to "ℓ", "Re" to "ℜ", "Im" to "ℑ",
        "mathbb" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ", "R" to "ℝ", "C" to "ℂ",
    )
}
