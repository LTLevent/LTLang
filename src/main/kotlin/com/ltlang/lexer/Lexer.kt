package com.ltlang.lexer

class Lexer(private val source: String) {

    private val tokens = mutableListOf<Token>()
    private var start = 0
    private var current = 0
    private var line = 1
    private var column = 1
    private var lineStart = 0

    private val indentStack = ArrayDeque<Int>().apply { addLast(0) }
    private var atLineStart = true
    private var parenDepth = 0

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
            "await" to TokenType.AWAIT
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

        addToken(TokenType.EOF, "")
        return tokens
    }

    private fun handleIndentation() {
        var indent = 0
        val lineBeginPos = current
        while (!isAtEnd()) {
            val c = peek()
            if (c == ' ') {
                indent++
                advance()
            } else if (c == '\t') {
                indent += 4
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

        if (indent > indentStack.last()) {
            indentStack.addLast(indent)
            tokens.add(Token(TokenType.INDENT, "", line, 1))
        } else if (indent < indentStack.last()) {
            while (indentStack.size > 1 && indent < indentStack.last()) {
                indentStack.removeLast()
                tokens.add(Token(TokenType.DEDENT, "", line, 1))
            }
            if (indentStack.last() != indent) {
                throw LexException("Inconsistent indentation", line, 1)
            }
        }

        if (current != lineBeginPos) {
            // consumed whitespace counts toward column tracking; fine as-is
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
            '(' -> { parenDepth++; addToken(TokenType.LPAREN, "(") }
            ')' -> { parenDepth--; addToken(TokenType.RPAREN, ")") }
            '[' -> { parenDepth++; addToken(TokenType.LBRACKET, "[") }
            ']' -> { parenDepth--; addToken(TokenType.RBRACKET, "]") }
            '{' -> { parenDepth++; addToken(TokenType.LBRACE, "{") }
            '}' -> { parenDepth--; addToken(TokenType.RBRACE, "}") }
            ',' -> addToken(TokenType.COMMA, ",")
            ':' -> addToken(TokenType.COLON, ":")
            '.' -> addToken(TokenType.DOT, ".")
            '+' -> if (match('=')) addToken(TokenType.PLUS_ASSIGN, "+=") else addToken(TokenType.PLUS, "+")
            '-' -> if (match('>')) addToken(TokenType.ARROW, "->") else if (match('=')) addToken(TokenType.MINUS_ASSIGN, "-=") else addToken(TokenType.MINUS, "-")
            '*' -> if (match('=')) addToken(TokenType.STAR_ASSIGN, "*=") else addToken(TokenType.STAR, "*")
            '/' -> if (match('=')) addToken(TokenType.SLASH_ASSIGN, "/=") else addToken(TokenType.SLASH, "/")
            '%' -> addToken(TokenType.PERCENT, "%")
            '=' -> if (match('>')) addToken(TokenType.FAT_ARROW, "=>") else if (match('=')) addToken(TokenType.EQ, "==") else addToken(TokenType.ASSIGN, "=")
            '!' -> if (match('=')) addToken(TokenType.NEQ, "!=") else throw LexException("Unexpected character '!'", line, column)
            '<' -> if (match('=')) addToken(TokenType.LTE, "<=") else addToken(TokenType.LT, "<")
            '>' -> if (match('=')) addToken(TokenType.GTE, ">=") else addToken(TokenType.GT, ">")
            '"' -> string('"')
            '\'' -> string('\'')
            else -> {
                when {
                    c.isDigit() -> number()
                    c.isLetter() || c == '_' -> identifier()
                    else -> throw LexException("Unexpected character '$c'", line, column)
                }
            }
        }
    }

    private fun string(quote: Char) {
        val sb = StringBuilder()
        while (!isAtEnd() && peek() != quote) {
            var c = advance()
            if (c == '\\' && !isAtEnd()) {
                c = when (val esc = advance()) {
                    'n' -> '\n'
                    't' -> '\t'
                    'r' -> '\r'
                    '\\' -> '\\'
                    '"' -> '"'
                    '\'' -> '\''
                    else -> esc
                }
            }
            if (c == '\n') line++
            sb.append(c)
        }
        if (isAtEnd()) throw LexException("Unterminated string", line, column)
        advance()
        addToken(TokenType.STRING, sb.toString())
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
