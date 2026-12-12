package com.ltlang.lexer

class Lexer(private val source: String) {

    private val tokens = mutableListOf<Token>()
    private var start = 0
    private var current = 0
    private var line = 1
    private var lineStart = 0

    private val indentStack = ArrayDeque<Int>().apply { addLast(0) }
    private var atLineStart = true
    private var parenDepth = 0
    private data class OpenBracket(val type: TokenType, val lexeme: String, val line: Int, val column: Int)
    private val bracketStack = ArrayDeque<OpenBracket>()

    companion object {
        private val KEYWORDS = mapOf(
            "event" to TokenType.EVENT,
            "if" to TokenType.IF,
            "else" to TokenType.ELSE,
            "elseif" to TokenType.ELSEIF,
            "for" to TokenType.FOR,
            "while" to TokenType.WHILE,
            "in" to TokenType.IN,
            "return" to TokenType.RETURN,
            "break" to TokenType.BREAK,
            "continue" to TokenType.CONTINUE,
            "function" to TokenType.FUNCTION,
            "var" to TokenType.VAR,
            "true" to TokenType.TRUE,
            "false" to TokenType.FALSE,
            "null" to TokenType.NULL,
            "and" to TokenType.AND,
            "or" to TokenType.OR,
            "not" to TokenType.NOT,

            "const" to TokenType.CONST,
            "global" to TokenType.GLOBAL,
            "local" to TokenType.LOCAL,
            "class" to TokenType.CLASS,
            "new" to TokenType.NEW,
            "extends" to TokenType.EXTENDS,
            "try" to TokenType.TRY,
            "catch" to TokenType.CATCH,
            "finally" to TokenType.FINALLY,
            "throw" to TokenType.THROW,
            "import" to TokenType.IMPORT,
            "from" to TokenType.FROM,
            "as" to TokenType.AS,
            "switch" to TokenType.SWITCH,
            "case" to TokenType.CASE,
            "default" to TokenType.DEFAULT,
            "pass" to TokenType.PASS,
            "is" to TokenType.IS,
            "lambda" to TokenType.LAMBDA,
            "static" to TokenType.STATIC,
            "private" to TokenType.PRIVATE,
            "public" to TokenType.PUBLIC,
            "protected" to TokenType.PROTECTED,
            "this" to TokenType.THIS,
            "super" to TokenType.SUPER,
            "yield" to TokenType.YIELD,
            "delete" to TokenType.DELETE,
            "exists" to TokenType.EXISTS,
            "match" to TokenType.MATCH,
            "async" to TokenType.ASYNC,
            "await" to TokenType.AWAIT,
            "assert" to TokenType.ASSERT,
            "enum" to TokenType.ENUM,
            "interface" to TokenType.INTERFACE,
            "abstract" to TokenType.ABSTRACT,
            "override" to TokenType.OVERRIDE,
            "data" to TokenType.DATA,
            "final" to TokenType.FINAL,
            "implements" to TokenType.IMPLEMENTS
        )
    }

    fun tokenize(): List<Token> {
        while (!isAtEnd()) {
            if (atLineStart && parenDepth == 0) {
                handleIndentation()
                if (isAtEnd()) break
            }
            start = current
            scanToken()
        }

        if (!atLineStart) {
            addToken(TokenType.NEWLINE, "")
        }

        while (indentStack.size > 1) {
            indentStack.removeLast()
            addToken(TokenType.DEDENT, "")
        }

        if (bracketStack.isNotEmpty()) {
            val unclosed = bracketStack.last()
            throw LexException("Unclosed '${unclosed.lexeme}' opened at line ${unclosed.line}, column ${unclosed.column}", unclosed.line, unclosed.column)
        }

        addToken(TokenType.EOF, "")
        return tokens
    }

    private fun openBracket(type: TokenType, lexeme: String) {
        parenDepth++
        bracketStack.addLast(OpenBracket(type, lexeme, line, start - lineStart + 1))
        addToken(type, lexeme)
    }

    private fun closeBracket(type: TokenType, lexeme: String, expectedOpen: TokenType, expectedLexeme: String) {
        if (bracketStack.isEmpty()) {
            throw LexException("Unexpected '$lexeme' with no matching '$expectedLexeme'", line, start - lineStart + 1)
        }
        val top = bracketStack.last()
        if (top.type != expectedOpen) {
            throw LexException(
                "Mismatched bracket: '$lexeme' does not close '${top.lexeme}' opened at line ${top.line}, column ${top.column}",
                line, start - lineStart + 1
            )
        }
        bracketStack.removeLast()
        parenDepth--
        addToken(type, lexeme)
    }

    private var indentStyle: Char? = null

    private fun handleIndentation() {
        var indent = 0
        var sawSpace = false
        var sawTab = false
        while (!isAtEnd()) {
            val c = peek()
            if (c == ' ') {
                indent++
                sawSpace = true
                advance()
            } else if (c == '\t') {
                indent += 4
                sawTab = true
                advance()
            } else {
                break
            }
        }

        if (isAtEnd()) return

        val c = peek()
        if (c == '\n' || c == '\r' || c == '#') {
            skipBlankOrCommentLine()
            if (!isAtEnd()) handleIndentation()
            return
        }

        atLineStart = false

        if (sawSpace && sawTab) {
            throw LexException("Mixed tabs and spaces in indentation", line, 1)
        }
        if (sawSpace || sawTab) {
            val style = if (sawTab) '\t' else ' '
            if (indentStyle == null) {
                indentStyle = style
            } else if (indentStyle != style) {
                throw LexException(
                    "Inconsistent indentation: this file uses ${if (indentStyle == '\t') "tabs" else "spaces"} elsewhere, but this line uses ${if (style == '\t') "tabs" else "spaces"}",
                    line, 1
                )
            }
        }

        if (indent > indentStack.last()) {
            indentStack.addLast(indent)
            tokens.add(Token(TokenType.INDENT, "", line, 1))
        } else if (indent < indentStack.last()) {
            while (indentStack.size > 1 && indent < indentStack.last()) {
                indentStack.removeLast()
                tokens.add(Token(TokenType.DEDENT, "", line, 1))
            }
            if (indentStack.last() != indent) {
                throw LexException("Inconsistent indentation: this line does not match any enclosing indentation level", line, 1)
            }
        }
    }

    private fun skipBlankOrCommentLine() {
        while (!isAtEnd() && peek() != '\n') advance()
        if (!isAtEnd()) advance()
        line++
        lineStart = current
    }

    private fun scanToken() {
        val c = advance()
        when (c) {
            ' ', '\t', '\r' -> {}
            '\n' -> {
                if (parenDepth == 0) {
                    addToken(TokenType.NEWLINE, "\n")
                    atLineStart = true
                }
                line++
                lineStart = current
            }
            '#' -> {
                while (!isAtEnd() && peek() != '\n') advance()
            }
            '(' -> openBracket(TokenType.LPAREN, "(")
            ')' -> closeBracket(TokenType.RPAREN, ")", TokenType.LPAREN, "(")
            '[' -> openBracket(TokenType.LBRACKET, "[")
            ']' -> closeBracket(TokenType.RBRACKET, "]", TokenType.LBRACKET, "[")
            '{' -> openBracket(TokenType.LBRACE, "{")
            '}' -> closeBracket(TokenType.RBRACE, "}", TokenType.LBRACE, "{")
            ',' -> addToken(TokenType.COMMA, ",")
            ':' -> addToken(TokenType.COLON, ":")
            '.' -> {
                if (match('.')) {
                    if (match('.')) addToken(TokenType.SPREAD, "...") else addToken(TokenType.RANGE, "..")
                } else {
                    addToken(TokenType.DOT, ".")
                }
            }
            '+' -> if (match('=')) addToken(TokenType.PLUS_ASSIGN, "+=") else addToken(TokenType.PLUS, "+")
            '-' -> if (match('>')) addToken(TokenType.ARROW, "->") else if (match('=')) addToken(TokenType.MINUS_ASSIGN, "-=") else addToken(TokenType.MINUS, "-")
            '*' -> {
                if (match('*')) {
                    if (match('=')) addToken(TokenType.DOUBLE_STAR_ASSIGN, "**=") else addToken(TokenType.DOUBLE_STAR, "**")
                } else if (match('=')) {
                    addToken(TokenType.STAR_ASSIGN, "*=")
                } else {
                    addToken(TokenType.STAR, "*")
                }
            }
            '/' -> {
                if (match('/')) {
                    if (match('=')) addToken(TokenType.SLASH_ASSIGN, "//=") else addToken(TokenType.DOUBLE_SLASH, "//")
                } else if (match('=')) {
                    addToken(TokenType.SLASH_ASSIGN, "/=")
                } else {
                    addToken(TokenType.SLASH, "/")
                }
            }
            '%' -> if (match('=')) addToken(TokenType.PERCENT_ASSIGN, "%=") else addToken(TokenType.PERCENT, "%")
            '=' -> if (match('>')) addToken(TokenType.FAT_ARROW, "=>") else if (match('=')) addToken(TokenType.EQ, "==") else addToken(TokenType.ASSIGN, "=")
            '!' -> if (match('=')) addToken(TokenType.NEQ, "!=") else throw LexException("Unexpected character '!'; use 'not' for logical negation", line, start - lineStart + 1)
            '<' -> if (match('=')) addToken(TokenType.LTE, "<=") else if (match('<')) addToken(TokenType.SHL, "<<") else addToken(TokenType.LT, "<")
            '>' -> if (match('=')) addToken(TokenType.GTE, ">=") else if (match('>')) addToken(TokenType.SHR, ">>") else addToken(TokenType.GT, ">")
            '?' -> {
                if (match('?')) addToken(TokenType.QUESTION_QUESTION, "??")
                else if (match('.')) addToken(TokenType.QUESTION_DOT, "?.")
                else addToken(TokenType.QUESTION, "?")
            }
            '&' -> if (match('=')) addToken(TokenType.AMP_ASSIGN, "&=") else addToken(TokenType.AMP, "&")
            '|' -> if (match('=')) addToken(TokenType.PIPE_ASSIGN, "|=") else addToken(TokenType.PIPE, "|")
            '^' -> if (match('=')) addToken(TokenType.CARET_ASSIGN, "^=") else addToken(TokenType.CARET, "^")
            '~' -> addToken(TokenType.TILDE, "~")
            '"' -> string('"')
            '\'' -> string('\'')
            else -> {
                when {
                    c.isDigit() -> number()
                    c.isLetter() || c == '_' -> identifier()
                    else -> throw LexException("Unexpected character '$c' (U+${c.code.toString(16).padStart(4, '0')})", line, start - lineStart + 1)
                }
            }
        }
    }

    private fun string(quote: Char) {
        val startLine = line
        val startCol = start - lineStart + 1
        val sb = StringBuilder()
        while (!isAtEnd() && peek() != quote) {
            val c = advance()
            if (c == '\\' && !isAtEnd()) {
                when (val esc = advance()) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    'b' -> sb.append('\b')
                    '0' -> sb.append('\u0000')
                    '\\' -> sb.append('\\')
                    '"' -> sb.append('"')
                    '\'' -> sb.append('\'')
                    '\n' -> { line++; lineStart = current }
                    'u' -> sb.append(readUnicodeEscape())
                    else -> throw LexException("Unknown escape sequence '\\$esc' in string", line, start - lineStart + 1)
                }
            } else {
                if (c == '\n') { line++; lineStart = current }
                sb.append(c)
            }
        }
        if (isAtEnd()) throw LexException("Unterminated string starting at line $startLine, column $startCol", startLine, startCol)
        advance()
        addToken(TokenType.STRING, sb.toString())
    }

    private fun readUnicodeEscape(): Char {
        if (current + 4 > source.length) throw LexException("Incomplete unicode escape '\\u'; expected 4 hex digits", line, start - lineStart + 1)
        val hex = source.substring(current, current + 4)
        val code = hex.toIntOrNull(16)
            ?: throw LexException("Invalid unicode escape '\\u$hex'; expected 4 hex digits", line, start - lineStart + 1)
        repeat(4) { advance() }
        return code.toChar()
    }

    private fun number() {
        while (!isAtEnd() && peek().isDigit()) advance()
        if (!isAtEnd() && peek() == '.' && peekNext().isDigit()) {
            advance()
            while (!isAtEnd() && peek().isDigit()) advance()
        }
        addToken(TokenType.NUMBER, source.substring(start, current))
    }

    private fun identifier() {
        while (!isAtEnd() && (peek().isLetterOrDigit() || peek() == '_')) advance()
        val text = source.substring(start, current)
        val type = KEYWORDS[text] ?: TokenType.IDENTIFIER
        addToken(type, text)
    }

    private fun match(expected: Char): Boolean {
        if (isAtEnd() || source[current] != expected) return false
        current++
        return true
    }

    private fun peek(): Char = if (isAtEnd()) '\u0000' else source[current]
    private fun peekNext(): Char = if (current + 1 >= source.length) '\u0000' else source[current + 1]
    private fun advance(): Char = source[current++]
    private fun isAtEnd(): Boolean = current >= source.length

    private fun addToken(type: TokenType, lexeme: String) {
        val col = start - lineStart + 1
        tokens.add(Token(type, lexeme, line, col))
    }
}
