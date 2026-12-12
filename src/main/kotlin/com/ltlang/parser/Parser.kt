package com.ltlang.parser

import com.ltlang.ast.*
import com.ltlang.lexer.Token
import com.ltlang.lexer.TokenType

class Parser(private val tokens: List<Token>) {

    private var pos = 0

    fun parse(): Script {
        val statements = mutableListOf<Stmt>()
        skipNewlines()
        while (!check(TokenType.EOF)) {
            statements.add(declaration())
            skipNewlines()
        }
        return Script(statements)
    }

    private fun declaration(): Stmt {
        return when {
            check(TokenType.EVENT) && checkNext(TokenType.IDENTIFIER) -> eventDecl()
            check(TokenType.FUNCTION) -> functionDecl()
            check(TokenType.ASYNC) -> asyncFunctionDecl()
            check(TokenType.CLASS) -> classDecl()
            check(TokenType.IMPORT) -> importStmt()
            else -> statement()
        }
    }

    private fun asyncFunctionDecl(): Stmt {
        val startTok = advance() // 'async'
        consume(TokenType.FUNCTION, "Expected 'function' after 'async'")
        val name = consume(TokenType.IDENTIFIER, "Expected function name").lexeme
        consume(TokenType.LPAREN, "Expected '(' after function name")
        val params = mutableListOf<String>()
        if (!check(TokenType.RPAREN)) {
            do {
                params.add(consume(TokenType.IDENTIFIER, "Expected parameter name").lexeme)
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')' after parameters")
        consume(TokenType.COLON, "Expected ':' after function signature")
        val body = block()
        return AsyncFunctionDeclStmt(name, params, body).at(startTok)
    }

    private fun importStmt(): Stmt {
        val startTok = advance() // 'import'
        var names: List<String>? = null
        var moduleName: String
        var alias: String? = null

        if (check(TokenType.STRING)) {
            moduleName = advance().lexeme
        } else {
            val imported = mutableListOf<String>()
            imported.add(consume(TokenType.IDENTIFIER, "Expected an imported name").lexeme)
            while (match(TokenType.COMMA)) {
                imported.add(consume(TokenType.IDENTIFIER, "Expected an imported name").lexeme)
            }
            consume(TokenType.FROM, "Expected 'from' after imported names")
            moduleName = consume(TokenType.STRING, "Expected a module name string after 'from'").lexeme
            names = imported
        }
        if (match(TokenType.AS)) {
            alias = consume(TokenType.IDENTIFIER, "Expected an alias name after 'as'").lexeme
        }
        endOfStatement()
        return ImportStmt(moduleName, names, alias).at(startTok)
    }

    private fun classDecl(): Stmt {
        val startTok = advance() // 'class'
        val name = consume(TokenType.IDENTIFIER, "Expected class name").lexeme
        var superclass: String? = null
        if (match(TokenType.EXTENDS)) {
            superclass = consume(TokenType.IDENTIFIER, "Expected superclass name after 'extends'").lexeme
        }
        consume(TokenType.COLON, "Expected ':' after class signature")

        skipNewlines()
        if (check(TokenType.NEWLINE)) advance()
        skipNewlines()
        consume(TokenType.INDENT, "Expected an indented class body")

        val fields = mutableListOf<FieldDeclStmt>()
        val methods = mutableListOf<MethodDeclStmt>()
        skipNewlines()
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            var isStatic = false
            var visibility = Visibility.PUBLIC
            while (check(TokenType.STATIC) || check(TokenType.PRIVATE) || check(TokenType.PUBLIC) || check(TokenType.PROTECTED)) {
                when (advance().type) {
                    TokenType.STATIC -> isStatic = true
                    TokenType.PRIVATE -> visibility = Visibility.PRIVATE
                    TokenType.PUBLIC -> visibility = Visibility.PUBLIC
                    TokenType.PROTECTED -> visibility = Visibility.PROTECTED
                    else -> {}
                }
            }
            when {
                check(TokenType.FUNCTION) -> {
                    advance()
                    val methodName = consume(TokenType.IDENTIFIER, "Expected method name").lexeme
                    consume(TokenType.LPAREN, "Expected '(' after method name")
                    val params = mutableListOf<String>()
                    if (!check(TokenType.RPAREN)) {
                        do {
                            params.add(consume(TokenType.IDENTIFIER, "Expected parameter name").lexeme)
                        } while (match(TokenType.COMMA))
                    }
                    consume(TokenType.RPAREN, "Expected ')' after parameters")
                    consume(TokenType.COLON, "Expected ':' after method signature")
                    val body = block()
                    methods.add(MethodDeclStmt(methodName, params, body, isStatic, visibility))
                }
                check(TokenType.VAR) || check(TokenType.CONST) -> {
                    val isConst = check(TokenType.CONST)
                    advance()
                    val fieldName = consume(TokenType.IDENTIFIER, "Expected field name").lexeme
                    var initializer: Expr? = null
                    if (match(TokenType.ASSIGN)) initializer = expression()
                    endOfStatement()
                    fields.add(FieldDeclStmt(fieldName, initializer, isStatic, isConst, visibility))
                }
                else -> throw ParseException("Expected a field or method declaration in class body", peek().line, peek().column)
            }
            skipNewlines()
        }
        consume(TokenType.DEDENT, "Expected end of class body")
        return ClassDeclStmt(name, superclass, fields, methods).at(startTok)
    }

    private fun eventDecl(): Stmt {
        val startTok = advance() // 'event'
        val name = consume(TokenType.IDENTIFIER, "Expected event name after 'event'").lexeme
        consume(TokenType.LPAREN, "Expected '(' after event name")
        val params = mutableListOf<EventParam>()
        if (!check(TokenType.RPAREN)) {
            do {
                val paramName = consume(TokenType.IDENTIFIER, "Expected parameter name").lexeme
                var typeName: String? = null
                if (check(TokenType.IDENTIFIER)) {
                    typeName = advance().lexeme
                }
                params.add(EventParam(paramName, typeName))
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')' after event parameters")
        consume(TokenType.COLON, "Expected ':' after event signature")
        val body = block()
        return EventDeclStmt(name, params, body).at(startTok)
    }

    private fun functionDecl(): Stmt {
        val startTok = advance() // 'function'
        val name = consume(TokenType.IDENTIFIER, "Expected function name").lexeme
        consume(TokenType.LPAREN, "Expected '(' after function name")
        val params = mutableListOf<String>()
        if (!check(TokenType.RPAREN)) {
            do {
                params.add(consume(TokenType.IDENTIFIER, "Expected parameter name").lexeme)
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')' after parameters")
        consume(TokenType.COLON, "Expected ':' after function signature")
        val body = block()
        return FunctionDeclStmt(name, params, body).at(startTok)
    }

    private fun block(): List<Stmt> {
        skipNewlines()
        if (check(TokenType.NEWLINE)) advance()
        skipNewlines()
        consume(TokenType.INDENT, "Expected an indented block")
        val statements = mutableListOf<Stmt>()
        skipNewlines()
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            statements.add(declaration())
            skipNewlines()
        }
        consume(TokenType.DEDENT, "Expected end of indented block")
        return statements
    }

    private fun statement(): Stmt {
        return when {
            check(TokenType.IF) -> ifStmt()
            check(TokenType.WHILE) -> whileStmt()
            check(TokenType.FOR) -> forStmt()
            check(TokenType.VAR) -> varDeclStmt(VarKind.LOCAL)
            check(TokenType.CONST) -> varDeclStmt(VarKind.CONST)
            check(TokenType.GLOBAL) -> varDeclStmt(VarKind.GLOBAL)
            check(TokenType.RETURN) -> returnStmt()
            check(TokenType.BREAK) -> { val t = advance(); endOfStatement(); BreakStmt().at(t) }
            check(TokenType.CONTINUE) -> { val t = advance(); endOfStatement(); ContinueStmt().at(t) }
            check(TokenType.PASS) -> { val t = advance(); endOfStatement(); PassStmt().at(t) }
            check(TokenType.TRY) -> tryStmt()
            check(TokenType.THROW) -> throwStmt()
            check(TokenType.SWITCH) -> switchStmt()
            check(TokenType.MATCH) -> switchStmt() // 'match' is parsed identically to 'switch'
            check(TokenType.DELETE) -> deleteStmt()
            else -> exprOrAssignStmt()
        }
    }

    private fun tryStmt(): Stmt {
        val startTok = advance() // 'try'
        consume(TokenType.COLON, "Expected ':' after 'try'")
        val tryBody = block()

        var catchParam: String? = null
        var catchBody: List<Stmt>? = null
        if (check(TokenType.CATCH)) {
            advance()
            if (check(TokenType.LPAREN)) {
                advance()
                catchParam = consume(TokenType.IDENTIFIER, "Expected a parameter name in 'catch(...)'").lexeme
                consume(TokenType.RPAREN, "Expected ')' after catch parameter")
            } else if (check(TokenType.IDENTIFIER)) {
                catchParam = advance().lexeme
            }
            consume(TokenType.COLON, "Expected ':' after 'catch'")
            catchBody = block()
        }

        var finallyBody: List<Stmt>? = null
        if (check(TokenType.FINALLY)) {
            advance()
            consume(TokenType.COLON, "Expected ':' after 'finally'")
            finallyBody = block()
        }

        if (catchBody == null && finallyBody == null) {
            throw ParseException("Expected 'catch' or 'finally' after 'try' block", peek().line, peek().column)
        }
        return TryStmt(tryBody, catchParam, catchBody, finallyBody).at(startTok)
    }

    private fun throwStmt(): Stmt {
        val startTok = advance() // 'throw'
        val value = expression()
        endOfStatement()
        return ThrowStmt(value).at(startTok)
    }

    private fun switchStmt(): Stmt {
        val startTok = advance() // 'switch' or 'match'
        val subject = expression()
        consume(TokenType.COLON, "Expected ':' after switch subject")
        skipNewlines()
        if (check(TokenType.NEWLINE)) advance()
        skipNewlines()
        consume(TokenType.INDENT, "Expected an indented switch body")

        val cases = mutableListOf<CaseBranch>()
        skipNewlines()
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            when {
                check(TokenType.CASE) -> {
                    advance()
                    val value = expression()
                    val body = caseBody()
                    cases.add(CaseBranch(value, body))
                }
                check(TokenType.DEFAULT) -> {
                    advance()
                    val body = caseBody()
                    cases.add(CaseBranch(null, body))
                }
                else -> throw ParseException("Expected 'case' or 'default' in switch body", peek().line, peek().column)
            }
            skipNewlines()
        }
        consume(TokenType.DEDENT, "Expected end of switch body")
        return SwitchStmt(subject, cases).at(startTok)
    }

    /** A case/default body is either `case X: <indented block>` or `case X => expr` on one line. */
    private fun caseBody(): List<Stmt> {
        return if (match(TokenType.FAT_ARROW)) {
            val startTok = peek()
            val expr = expression()
            endOfStatement()
            listOf(ExprStmt(expr).at(startTok))
        } else {
            consume(TokenType.COLON, "Expected ':' or '=>' after case value")
            block()
        }
    }

    private fun deleteStmt(): Stmt {
        val startTok = advance() // 'delete'
        val target = postfixExpr()
        endOfStatement()
        return DeleteStmt(target).at(startTok)
    }

    private fun ifStmt(): Stmt {
        val startTok = advance() // 'if'
        val branches = mutableListOf<IfBranch>()
        val cond = expression()
        consume(TokenType.COLON, "Expected ':' after if condition")
        val body = block()
        branches.add(IfBranch(cond, body))

        while (check(TokenType.ELSEIF)) {
            advance()
            val c = expression()
            consume(TokenType.COLON, "Expected ':' after elseif condition")
            val b = block()
            branches.add(IfBranch(c, b))
        }

        if (check(TokenType.ELSE)) {
            advance()
            consume(TokenType.COLON, "Expected ':' after else")
            val b = block()
            branches.add(IfBranch(null, b))
        }

        return IfStmt(branches).at(startTok)
    }

    private fun whileStmt(): Stmt {
        val startTok = advance()
        val cond = expression()
        consume(TokenType.COLON, "Expected ':' after while condition")
        val body = block()
        return WhileStmt(cond, body).at(startTok)
    }

    private fun forStmt(): Stmt {
        val startTok = advance()
        val varName = consume(TokenType.IDENTIFIER, "Expected loop variable name").lexeme
        consume(TokenType.IN, "Expected 'in' in for statement")
        val iterable = expression()
        consume(TokenType.COLON, "Expected ':' after for statement")
        val body = block()
        return ForStmt(varName, iterable, body).at(startTok)
    }

    private fun varDeclStmt(kind: VarKind): Stmt {
        val startTok = advance() // 'var' / 'const' / 'global'
        val name = consume(TokenType.IDENTIFIER, "Expected variable name").lexeme
        var initializer: Expr? = null
        if (match(TokenType.ASSIGN)) {
            initializer = expression()
        } else if (kind == VarKind.CONST) {
            throw ParseException("A 'const' declaration must have an initializer", peek().line, peek().column)
        }
        endOfStatement()
        return VarDeclStmt(name, initializer, kind).at(startTok)
    }

    private fun returnStmt(): Stmt {
        val startTok = advance()
        var value: Expr? = null
        if (!check(TokenType.NEWLINE) && !check(TokenType.EOF) && !check(TokenType.DEDENT)) {
            value = expression()
        }
        endOfStatement()
        return ReturnStmt(value).at(startTok)
    }

    private fun exprOrAssignStmt(): Stmt {
        val startTok = peek()
        val expr = expression()

        val assignOp: AssignOp? = when {
            check(TokenType.ASSIGN) -> AssignOp.ASSIGN
            check(TokenType.PLUS_ASSIGN) -> AssignOp.PLUS
            check(TokenType.MINUS_ASSIGN) -> AssignOp.MINUS
            check(TokenType.STAR_ASSIGN) -> AssignOp.STAR
            check(TokenType.SLASH_ASSIGN) -> AssignOp.SLASH
            else -> null
        }

        if (assignOp != null) {
            advance()
            val value = expression()
            endOfStatement()
            return AssignStmt(expr, assignOp, value).at(startTok)
        }

        endOfStatement()
        return ExprStmt(expr).at(startTok)
    }

    private fun endOfStatement() {
        if (check(TokenType.NEWLINE)) {
            advance()
        } else if (check(TokenType.DEDENT) || check(TokenType.EOF)) {
            // allow implicit end at block boundary
        } else {
            throw ParseException("Expected end of statement", peek().line, peek().column)
        }
    }

    // ---- Expressions (precedence climbing) ----

    private fun expression(): Expr = orExpr()

    private fun orExpr(): Expr {
        var left = andExpr()
        while (check(TokenType.OR)) {
            val t = advance()
            val right = andExpr()
            left = BinaryExpr(BinaryOp.OR, left, right).at(t)
        }
        return left
    }

    private fun andExpr(): Expr {
        var left = notExpr()
        while (check(TokenType.AND)) {
            val t = advance()
            val right = notExpr()
            left = BinaryExpr(BinaryOp.AND, left, right).at(t)
        }
        return left
    }

    private fun notExpr(): Expr {
        if (check(TokenType.NOT)) {
            val t = advance()
            val operand = notExpr()
            return UnaryExpr(UnaryOp.NOT, operand).at(t)
        }
        return equalityExpr()
    }

    private fun equalityExpr(): Expr {
        var left = comparisonExpr()
        while (check(TokenType.EQ) || check(TokenType.NEQ) || check(TokenType.IS)) {
            val t = advance()
            if (t.type == TokenType.IS) {
                val typeNameTok = consume(TokenType.STRING, "Expected a string type name after 'is'")
                left = IsExpr(left, typeNameTok.lexeme).at(t)
                continue
            }
            val op = if (t.type == TokenType.EQ) BinaryOp.EQ else BinaryOp.NEQ
            val right = comparisonExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun comparisonExpr(): Expr {
        var left = additiveExpr()
        while (check(TokenType.LT) || check(TokenType.GT) || check(TokenType.LTE) || check(TokenType.GTE)) {
            val t = advance()
            val op = when (t.type) {
                TokenType.LT -> BinaryOp.LT
                TokenType.GT -> BinaryOp.GT
                TokenType.LTE -> BinaryOp.LTE
                else -> BinaryOp.GTE
            }
            val right = additiveExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun additiveExpr(): Expr {
        var left = multiplicativeExpr()
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            val t = advance()
            val op = if (t.type == TokenType.PLUS) BinaryOp.ADD else BinaryOp.SUB
            val right = multiplicativeExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun multiplicativeExpr(): Expr {
        var left = unaryExpr()
        while (check(TokenType.STAR) || check(TokenType.SLASH) || check(TokenType.PERCENT)) {
            val t = advance()
            val op = when (t.type) {
                TokenType.STAR -> BinaryOp.MUL
                TokenType.SLASH -> BinaryOp.DIV
                else -> BinaryOp.MOD
            }
            val right = unaryExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun unaryExpr(): Expr {
        if (check(TokenType.MINUS)) {
            val t = advance()
            val operand = unaryExpr()
            return UnaryExpr(UnaryOp.NEGATE, operand).at(t)
        }
        if (check(TokenType.EXISTS)) {
            val t = advance()
            val key = orExpr()
            consume(TokenType.IN, "Expected 'in' after 'exists <key>'")
            val collection = orExpr()
            return ExistsExpr(key, collection).at(t)
        }
        if (check(TokenType.AWAIT)) {
            val t = advance()
            val value = unaryExpr()
            return AwaitExpr(value).at(t)
        }
        return postfixExpr()
    }

    private fun postfixExpr(): Expr {
        var expr = primaryExpr()
        while (true) {
            expr = when {
                check(TokenType.DOT) -> {
                    val t = advance()
                    val name = consume(TokenType.IDENTIFIER, "Expected property or method name after '.'").lexeme
                    if (check(TokenType.LPAREN)) {
                        advance()
                        val args = argList()
                        consume(TokenType.RPAREN, "Expected ')' after arguments")
                        MethodCallExpr(expr, name, args).at(t)
                    } else {
                        PropertyAccessExpr(expr, name).at(t)
                    }
                }
                check(TokenType.LBRACKET) -> {
                    val t = advance()
                    val index = expression()
                    consume(TokenType.RBRACKET, "Expected ']' after index")
                    IndexAccessExpr(expr, index).at(t)
                }
                check(TokenType.LPAREN) -> {
                    val t = advance()
                    val args = argList()
                    consume(TokenType.RPAREN, "Expected ')' after arguments")
                    CallExpr(expr, args).at(t)
                }
                else -> return expr
            }
        }
    }

    private fun argList(): List<Expr> {
        val args = mutableListOf<Expr>()
        if (!check(TokenType.RPAREN)) {
            do {
                args.add(expression())
            } while (match(TokenType.COMMA))
        }
        return args
    }

    private fun primaryExpr(): Expr {
        val t = peek()
        return when {
            check(TokenType.NUMBER) -> {
                advance()
                val value = if (t.lexeme.contains('.')) t.lexeme.toDouble() else t.lexeme.toLong()
                LiteralExpr(value).at(t)
            }
            check(TokenType.STRING) -> {
                advance()
                parseStringLiteral(t.lexeme, t).at(t)
            }
            check(TokenType.TRUE) -> { advance(); LiteralExpr(true).at(t) }
            check(TokenType.FALSE) -> { advance(); LiteralExpr(false).at(t) }
            check(TokenType.NULL) -> { advance(); LiteralExpr(null).at(t) }
            check(TokenType.EVENT) -> { advance(); EventRefExpr().at(t) }
            check(TokenType.THIS) -> { advance(); ThisExpr().at(t) }
            check(TokenType.SUPER) -> { advance(); SuperExpr().at(t) }
            check(TokenType.NEW) -> {
                advance()
                val className = consume(TokenType.IDENTIFIER, "Expected a class name after 'new'").lexeme
                consume(TokenType.LPAREN, "Expected '(' after class name")
                val args = argList()
                consume(TokenType.RPAREN, "Expected ')' after constructor arguments")
                NewExpr(className, args).at(t)
            }
            check(TokenType.LAMBDA) -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after 'lambda'")
                val params = mutableListOf<String>()
                if (!check(TokenType.RPAREN)) {
                    do {
                        params.add(consume(TokenType.IDENTIFIER, "Expected parameter name").lexeme)
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RPAREN, "Expected ')' after lambda parameters")
                val body: List<Stmt> = if (match(TokenType.FAT_ARROW)) {
                    val exprStart = peek()
                    val expr = expression()
                    listOf(ReturnStmt(expr).at(exprStart))
                } else {
                    consume(TokenType.COLON, "Expected ':' or '=>' after lambda parameters")
                    block()
                }
                LambdaExpr(params, body).at(t)
            }
            check(TokenType.IDENTIFIER) -> { advance(); IdentifierExpr(t.lexeme).at(t) }
            check(TokenType.LPAREN) -> {
                advance()
                val expr = expression()
                consume(TokenType.RPAREN, "Expected ')' after expression")
                expr
            }
            check(TokenType.LBRACKET) -> {
                advance()
                val elements = mutableListOf<Expr>()
                if (!check(TokenType.RBRACKET)) {
                    do {
                        elements.add(expression())
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RBRACKET, "Expected ']' after array literal")
                ArrayExpr(elements).at(t)
            }
            check(TokenType.LBRACE) -> {
                advance()
                val entries = mutableListOf<Pair<Expr, Expr>>()
                if (!check(TokenType.RBRACE)) {
                    do {
                        val key = expression()
                        consume(TokenType.COLON, "Expected ':' in map literal")
                        val value = expression()
                        entries.add(key to value)
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RBRACE, "Expected '}' after map literal")
                MapExpr(entries).at(t)
            }
            else -> throw ParseException("Unexpected token '${t.lexeme}'", t.line, t.column)
        }
    }

    // ---- helpers ----

    private fun <T : Node> T.at(token: Token): T {
        this.line = token.line
        this.column = token.column
        return this
    }

    /**
     * Scans a raw string literal's text for `%expr%` and `{expr}` placeholders
     * (escaped as `%%`, `{{`, `}}` for a literal character). Returns a plain
     * LiteralExpr when no placeholder is found, or an InterpolatedStringExpr
     * whose parts alternate literal text and parsed sub-expressions.
     */
    private fun parseStringLiteral(raw: String, sourceToken: Token): Expr {
        if (!raw.contains('%') && !raw.contains('{') && !raw.contains('}')) {
            return LiteralExpr(raw)
        }

        val parts = mutableListOf<Expr>()
        val text = StringBuilder()
        var i = 0
        var sawPlaceholder = false

        fun flushText() {
            if (text.isNotEmpty()) {
                parts.add(LiteralExpr(text.toString()))
                text.clear()
            }
        }

        while (i < raw.length) {
            val c = raw[i]
            when {
                c == '%' && i + 1 < raw.length && raw[i + 1] == '%' -> { text.append('%'); i += 2 }
                c == '{' && i + 1 < raw.length && raw[i + 1] == '{' -> { text.append('{'); i += 2 }
                c == '}' && i + 1 < raw.length && raw[i + 1] == '}' -> { text.append('}'); i += 2 }
                c == '%' -> {
                    val end = raw.indexOf('%', i + 1)
                    if (end < 0) { text.append(c); i++ }
                    else {
                        val inner = raw.substring(i + 1, end)
                        if (inner.isBlank()) { text.append(c); i++ }
                        else {
                            flushText()
                            parts.add(parseEmbeddedExpression(inner, sourceToken))
                            sawPlaceholder = true
                            i = end + 1
                        }
                    }
                }
                c == '{' -> {
                    var depth = 1
                    var j = i + 1
                    while (j < raw.length && depth > 0) {
                        if (raw[j] == '{') depth++
                        else if (raw[j] == '}') depth--
                        if (depth > 0) j++
                    }
                    if (depth != 0) { text.append(c); i++ }
                    else {
                        val inner = raw.substring(i + 1, j)
                        if (inner.isBlank()) { text.append(c); i++ }
                        else {
                            flushText()
                            parts.add(parseEmbeddedExpression(inner, sourceToken))
                            sawPlaceholder = true
                            i = j + 1
                        }
                    }
                }
                c == '}' -> { text.append(c); i++ }
                else -> { text.append(c); i++ }
            }
        }
        flushText()

        if (!sawPlaceholder) return LiteralExpr(raw)
        return InterpolatedStringExpr(parts)
    }

    private fun parseEmbeddedExpression(source: String, sourceToken: Token): Expr {
        return try {
            val innerTokens = com.ltlang.lexer.Lexer(source).tokenize()
            val innerParser = Parser(innerTokens)
            innerParser.expression().also {
                innerParser.skipNewlines()
                if (!innerParser.check(TokenType.EOF)) {
                    throw ParseException(
                        "Unexpected token in placeholder expression '${source}': '${innerParser.peek().lexeme}'",
                        sourceToken.line, sourceToken.column
                    )
                }
            }
        } catch (e: ParseException) {
            throw ParseException("Invalid placeholder expression '${source}': ${e.msg}", sourceToken.line, sourceToken.column)
        } catch (e: com.ltlang.lexer.LexException) {
            throw ParseException("Invalid placeholder expression '${source}': ${e.msg}", sourceToken.line, sourceToken.column)
        }
    }

    private fun skipNewlines() {
        while (check(TokenType.NEWLINE)) advance()
    }

    private fun check(type: TokenType): Boolean = peek().type == type

    private fun checkNext(type: TokenType): Boolean {
        val nextPos = pos + 1
        if (nextPos >= tokens.size) return false
        return tokens[nextPos].type == type
    }

    private fun peek(): Token = tokens[pos]

    private fun advance(): Token {
        val t = tokens[pos]
        if (pos < tokens.size - 1) pos++
        return t
    }

    private fun match(type: TokenType): Boolean {
        if (check(type)) {
            advance()
            return true
        }
        return false
    }

    private fun consume(type: TokenType, message: String): Token {
        if (check(type)) return advance()
        val t = peek()
        throw ParseException("$message, got '${t.lexeme.ifEmpty { t.type.toString() }}'", t.line, t.column)
    }
}
