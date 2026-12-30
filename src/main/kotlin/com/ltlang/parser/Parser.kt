package com.ltlang.parser

import com.ltlang.ast.*
import com.ltlang.lexer.Token
import com.ltlang.lexer.TokenType

class Parser(private val tokens: List<Token>) {

    private var pos = 0

    private val reservedKeywords: Set<TokenType> = setOf(
        TokenType.EVENT, TokenType.IF, TokenType.ELSE, TokenType.ELSEIF, TokenType.FOR,
        TokenType.WHILE, TokenType.IN, TokenType.RETURN, TokenType.BREAK, TokenType.CONTINUE,
        TokenType.FUNCTION, TokenType.VAR, TokenType.TRUE, TokenType.FALSE, TokenType.NULL,
        TokenType.AND, TokenType.OR, TokenType.NOT, TokenType.CONST, TokenType.GLOBAL,
        TokenType.LOCAL, TokenType.CLASS, TokenType.NEW, TokenType.EXTENDS, TokenType.TRY,
        TokenType.CATCH, TokenType.FINALLY, TokenType.THROW, TokenType.IMPORT, TokenType.FROM,
        TokenType.AS, TokenType.SWITCH, TokenType.CASE, TokenType.DEFAULT, TokenType.PASS,
        TokenType.IS, TokenType.LAMBDA, TokenType.STATIC, TokenType.PRIVATE, TokenType.PUBLIC,
        TokenType.PROTECTED, TokenType.THIS, TokenType.SUPER, TokenType.YIELD, TokenType.DELETE,
        TokenType.EXISTS, TokenType.MATCH, TokenType.ASYNC, TokenType.AWAIT
    )

    private fun describeToken(t: Token): String {
        if (t.type == TokenType.EOF) return "end of file"
        if (t.type == TokenType.NEWLINE) return "end of line"
        if (t.type == TokenType.INDENT) return "an indent"
        if (t.type == TokenType.DEDENT) return "a dedent"
        if (t.type in reservedKeywords) return "reserved keyword '${t.lexeme}'"
        return "'${t.lexeme.ifEmpty { t.type.toString() }}'"
    }

    private fun parseParamList(): List<Param> {
        val params = mutableListOf<Param>()
        if (!check(TokenType.RPAREN)) {
            var seenDefault = false
            var seenVararg = false
            do {
                if (seenVararg) {
                    val t = peek()
                    throw ParseException("A variadic parameter must be the last parameter", t.line, t.column)
                }
                val isVararg = match(TokenType.STAR) || match(TokenType.SPREAD)
                val paramName = consumeIdentifier("Expected parameter name").lexeme
                var typeName: String? = null
                if (match(TokenType.COLON)) {
                    typeName = consumeIdentifier("Expected a type name after ':'").lexeme
                }
                var defaultValue: Expr? = null
                if (match(TokenType.ASSIGN)) {
                    defaultValue = expression()
                    seenDefault = true
                } else if (seenDefault && !isVararg) {
                    val t = peek()
                    throw ParseException("Parameter '$paramName' must have a default value, since a previous parameter does", t.line, t.column)
                }
                if (isVararg) seenVararg = true
                params.add(Param(paramName, defaultValue, isVararg, typeName))
            } while (match(TokenType.COMMA))
        }
        return params
    }

    private fun classModifierLookaheadFindsClassOrInterface(): Boolean {
        var i = pos
        while (i < tokens.size) {
            val type = tokens[i].type
            if (type == TokenType.ABSTRACT || type == TokenType.DATA || type == TokenType.FINAL) {
                i++
                continue
            }
            return type == TokenType.CLASS || type == TokenType.INTERFACE
        }
        return false
    }

    private fun enumDecl(): Stmt {
        val startTok = advance()
        val name = consumeIdentifier("Expected enum name after 'enum'").lexeme
        consume(TokenType.COLON, "Expected ':' after enum name")
        skipNewlines()
        if (check(TokenType.NEWLINE)) advance()
        skipNewlines()
        consume(TokenType.INDENT, "Expected an indented enum body")
        val constants = mutableListOf<String>()
        skipNewlines()
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            constants.add(consumeIdentifier("Expected an enum constant name").lexeme)
            if (!check(TokenType.DEDENT)) endOfStatement()
            skipNewlines()
        }
        consume(TokenType.DEDENT, "Expected end of enum body")
        return EnumDeclStmt(name, constants).at(startTok)
    }

    /** Member names after '.' may be keywords (mask.and(), filter.match()). */
    private fun consumeMemberName(message: String): Token =
        if (peek().type in reservedKeywords) advance() else consumeIdentifier(message)

    private fun consumeIdentifier(message: String): Token {
        if (check(TokenType.IDENTIFIER)) return advance()
        val t = peek()
        if (t.type in reservedKeywords) {
            throw ParseException(
                "$message, but '${t.lexeme}' is a reserved keyword and cannot be used as a name",
                t.line, t.column
            )
        }
        throw ParseException("$message, got ${describeToken(t)}", t.line, t.column)
    }

    fun parse(): Script {
        val statements = mutableListOf<Stmt>()
        skipNewlines()
        while (!check(TokenType.EOF)) {
            statements.add(declaration())
            skipNewlines()
        }
        return Script(statements)
    }

    fun parseAllErrors(): Pair<Script?, List<ParseException>> {
        val statements = mutableListOf<Stmt>()
        val errors = mutableListOf<ParseException>()
        skipNewlines()
        while (!check(TokenType.EOF)) {
            try {
                statements.add(declaration())
            } catch (e: ParseException) {
                errors.add(e)
                synchronize()
            }
            skipNewlines()
        }
        val script = if (errors.isEmpty()) Script(statements) else null
        return script to errors
    }

    private fun synchronize() {
        if (!check(TokenType.EOF)) advance()
        while (!check(TokenType.EOF)) {
            if (check(TokenType.NEWLINE) || check(TokenType.DEDENT)) {
                while (check(TokenType.NEWLINE)) advance()
                return
            }
            when (peek().type) {
                TokenType.EVENT, TokenType.FUNCTION, TokenType.ASYNC, TokenType.CLASS,
                TokenType.IMPORT, TokenType.IF, TokenType.WHILE, TokenType.FOR, TokenType.VAR,
                TokenType.CONST, TokenType.GLOBAL, TokenType.RETURN, TokenType.TRY, TokenType.THROW,
                TokenType.SWITCH, TokenType.MATCH, TokenType.DELETE -> return
                else -> advance()
            }
        }
    }

    private fun declaration(): Stmt {
        return when {
            check(TokenType.EVENT) && checkNext(TokenType.IDENTIFIER) -> eventDecl()
            check(TokenType.FUNCTION) -> functionDecl()
            check(TokenType.ASYNC) -> asyncFunctionDecl()
            check(TokenType.CLASS) -> classDecl()
            check(TokenType.INTERFACE) -> classDecl()
            (check(TokenType.ABSTRACT) || check(TokenType.DATA) || check(TokenType.FINAL)) &&
                classModifierLookaheadFindsClassOrInterface() -> classDecl()
            check(TokenType.ENUM) -> enumDecl()
            check(TokenType.IMPORT) -> importStmt()
            else -> statement()
        }
    }

    private fun asyncFunctionDecl(): Stmt {
        val startTok = advance()
        consume(TokenType.FUNCTION, "Expected 'function' after 'async'")
        val name = consumeIdentifier("Expected function name").lexeme
        consume(TokenType.LPAREN, "Expected '(' after function name")
        val params = parseParamList()
        consume(TokenType.RPAREN, "Expected ')' after parameters")
        var returnType: String? = null
        if (match(TokenType.ARROW)) {
            returnType = consumeIdentifier("Expected a return type name after '->'").lexeme
        }
        consume(TokenType.COLON, "Expected ':' after function signature")
        val body = block()
        return AsyncFunctionDeclStmt(name, params, body, returnType).at(startTok)
    }

    private fun importStmt(): Stmt {
        val startTok = advance()
        var names: List<String>? = null
        var moduleName: String
        var alias: String? = null

        if (check(TokenType.STRING)) {
            moduleName = advance().lexeme
        } else {
            val imported = mutableListOf<String>()
            imported.add(consumeIdentifier("Expected an imported name").lexeme)
            while (match(TokenType.COMMA)) {
                imported.add(consumeIdentifier("Expected an imported name").lexeme)
            }
            consume(TokenType.FROM, "Expected 'from' after imported names")
            moduleName = consume(TokenType.STRING, "Expected a module name string after 'from'").lexeme
            names = imported
        }
        if (match(TokenType.AS)) {
            alias = consumeIdentifier("Expected an alias name after 'as'").lexeme
        }
        endOfStatement()
        return ImportStmt(moduleName, names, alias).at(startTok)
    }

    private fun classDecl(): Stmt {
        var isAbstract = false
        var isData = false
        var isFinal = false
        while (check(TokenType.ABSTRACT) || check(TokenType.DATA) || check(TokenType.FINAL)) {
            when (advance().type) {
                TokenType.ABSTRACT -> isAbstract = true
                TokenType.DATA -> isData = true
                TokenType.FINAL -> isFinal = true
                else -> {}
            }
        }
        val isInterface = check(TokenType.INTERFACE)
        val startTok = advance()
        val name = consumeIdentifier(if (isInterface) "Expected interface name" else "Expected class name").lexeme
        var superclass: String? = null
        if (match(TokenType.EXTENDS)) {
            superclass = consumeIdentifier("Expected superclass name after 'extends'").lexeme
        }
        val interfaces = mutableListOf<String>()
        if (match(TokenType.IMPLEMENTS)) {
            interfaces.add(consumeIdentifier("Expected an interface name after 'implements'").lexeme)
            while (match(TokenType.COMMA)) {
                interfaces.add(consumeIdentifier("Expected an interface name").lexeme)
            }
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
            var methodIsAbstract = false
            var methodIsOverride = false
            while (check(TokenType.STATIC) || check(TokenType.PRIVATE) || check(TokenType.PUBLIC) ||
                check(TokenType.PROTECTED) || check(TokenType.ABSTRACT) || check(TokenType.OVERRIDE)) {
                when (advance().type) {
                    TokenType.STATIC -> isStatic = true
                    TokenType.PRIVATE -> visibility = Visibility.PRIVATE
                    TokenType.PUBLIC -> visibility = Visibility.PUBLIC
                    TokenType.PROTECTED -> visibility = Visibility.PROTECTED
                    TokenType.ABSTRACT -> methodIsAbstract = true
                    TokenType.OVERRIDE -> methodIsOverride = true
                    else -> {}
                }
            }
            when {
                check(TokenType.FUNCTION) -> {
                    advance()
                    val methodName = consumeIdentifier("Expected method name").lexeme
                    consume(TokenType.LPAREN, "Expected '(' after method name")
                    val params = parseParamList()
                    consume(TokenType.RPAREN, "Expected ')' after parameters")
                    if (match(TokenType.ARROW)) {
                        consumeIdentifier("Expected a return type name after '->'")
                    }
                    if (methodIsAbstract || isInterface) {
                        endOfStatement()
                        methods.add(MethodDeclStmt(methodName, params, emptyList(), isStatic, visibility, true, methodIsOverride))
                    } else {
                        consume(TokenType.COLON, "Expected ':' after method signature")
                        val body = block()
                        methods.add(MethodDeclStmt(methodName, params, body, isStatic, visibility, false, methodIsOverride))
                    }
                }
                check(TokenType.VAR) || check(TokenType.CONST) -> {
                    val isConst = check(TokenType.CONST)
                    advance()
                    val fieldName = consumeIdentifier("Expected field name").lexeme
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
        return ClassDeclStmt(name, superclass, fields, methods, interfaces, isAbstract, isInterface, isData, isFinal).at(startTok)
    }

    private fun eventPriorityFromName(token: Token): EventHandlerPriority {
        return when (token.lexeme.lowercase()) {
            "lowest" -> EventHandlerPriority.LOWEST
            "low" -> EventHandlerPriority.LOW
            "normal" -> EventHandlerPriority.NORMAL
            "high" -> EventHandlerPriority.HIGH
            "highest" -> EventHandlerPriority.HIGHEST
            "monitor" -> EventHandlerPriority.MONITOR
            else -> throw ParseException(
                "Unknown event priority '${token.lexeme}'; expected one of: lowest, low, normal, high, highest, monitor",
                token.line, token.column
            )
        }
    }

    private fun eventDecl(): Stmt {
        val startTok = advance()
        val name = consumeIdentifier("Expected event name after 'event'").lexeme
        consume(TokenType.LPAREN, "Expected '(' after event name")
        val params = mutableListOf<EventParam>()
        if (!check(TokenType.RPAREN)) {
            do {
                val paramName = consumeIdentifier("Expected parameter name").lexeme
                var typeName: String? = null
                if (check(TokenType.IDENTIFIER)) {
                    typeName = advance().lexeme
                }
                params.add(EventParam(paramName, typeName))
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')' after event parameters")

        var priority = EventHandlerPriority.NORMAL
        var ignoreCancelled = false
        var aliasOf: String? = null
        while (check(TokenType.IDENTIFIER)) {
            val modifierTok = advance()
            when (modifierTok.lexeme) {
                "priority" -> {
                    consume(TokenType.ASSIGN, "Expected '=' after 'priority'")
                    priority = eventPriorityFromName(consumeIdentifier("Expected a priority name after 'priority='"))
                }
                "ignoreCancelled" -> {
                    consume(TokenType.ASSIGN, "Expected '=' after 'ignoreCancelled'")
                    val valueTok = peek()
                    ignoreCancelled = when {
                        check(TokenType.TRUE) -> { advance(); true }
                        check(TokenType.FALSE) -> { advance(); false }
                        else -> throw ParseException(
                            "Expected 'true' or 'false' after 'ignoreCancelled=', got ${describeToken(valueTok)}",
                            valueTok.line, valueTok.column
                        )
                    }
                }
                "alias" -> {
                    consume(TokenType.ASSIGN, "Expected '=' after 'alias'")
                    aliasOf = consumeIdentifier("Expected an event name after 'alias='").lexeme
                }
                else -> throw ParseException(
                    "Unknown event modifier '${modifierTok.lexeme}'; expected one of: priority, ignoreCancelled, alias",
                    modifierTok.line, modifierTok.column
                )
            }
        }

        consume(TokenType.COLON, "Expected ':' after event signature")
        val body = block()
        return EventDeclStmt(name, params, body, priority, ignoreCancelled, aliasOf).at(startTok)
    }

    private fun functionDecl(): Stmt {
        val startTok = advance()
        val name = consumeIdentifier("Expected function name").lexeme
        consume(TokenType.LPAREN, "Expected '(' after function name")
        val params = parseParamList()
        consume(TokenType.RPAREN, "Expected ')' after parameters")
        var returnType: String? = null
        if (match(TokenType.ARROW)) {
            returnType = consumeIdentifier("Expected a return type name after '->'").lexeme
        }
        consume(TokenType.COLON, "Expected ':' after function signature")
        val body = block()
        return FunctionDeclStmt(name, params, body, returnType).at(startTok)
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
            check(TokenType.MATCH) -> switchStmt()
            check(TokenType.DELETE) -> deleteStmt()
            check(TokenType.ASSERT) -> assertStmt()
            else -> exprOrAssignStmt()
        }
    }

    private fun assertStmt(): Stmt {
        val startTok = advance()
        val condition = expression()
        var message: Expr? = null
        if (match(TokenType.COMMA)) {
            message = expression()
        }
        endOfStatement()
        return AssertStmt(condition, message).at(startTok)
    }

    private fun tryStmt(): Stmt {
        val startTok = advance()
        consume(TokenType.COLON, "Expected ':' after 'try'")
        val tryBody = block()

        var catchParam: String? = null
        var catchBody: List<Stmt>? = null
        if (check(TokenType.CATCH)) {
            advance()
            if (check(TokenType.LPAREN)) {
                advance()
                catchParam = consumeIdentifier("Expected a parameter name in 'catch(...)'").lexeme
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
        val startTok = advance()
        val value = expression()
        endOfStatement()
        return ThrowStmt(value).at(startTok)
    }

    private fun switchStmt(): Stmt {
        val startTok = advance()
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
        val startTok = advance()
        val target = postfixExpr()
        endOfStatement()
        return DeleteStmt(target).at(startTok)
    }

    private fun ifStmt(): Stmt {
        val startTok = advance()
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
        val varName = consumeIdentifier("Expected loop variable name").lexeme
        consume(TokenType.IN, "Expected 'in' in for statement")
        val iterable = expression()
        consume(TokenType.COLON, "Expected ':' after for statement")
        val body = block()
        return ForStmt(varName, iterable, body).at(startTok)
    }

    private fun varDeclStmt(kind: VarKind): Stmt {
        val startTok = advance()
        if (check(TokenType.LPAREN) || check(TokenType.LBRACKET)) {
            val closing = if (check(TokenType.LPAREN)) TokenType.RPAREN else TokenType.RBRACKET
            advance()
            val names = mutableListOf<String>()
            if (!check(closing)) {
                do {
                    names.add(consumeIdentifier("Expected a name in destructuring pattern").lexeme)
                } while (match(TokenType.COMMA))
            }
            consume(closing, "Expected a closing bracket after destructuring pattern")
            consume(TokenType.ASSIGN, "Expected '=' after destructuring pattern")
            val value = expression()
            endOfStatement()
            return DestructuringDeclStmt(names, kind == VarKind.CONST, value).at(startTok)
        }
        val name = consumeIdentifier("Expected variable name").lexeme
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
            check(TokenType.PERCENT_ASSIGN) -> AssignOp.PERCENT
            check(TokenType.DOUBLE_STAR_ASSIGN) -> AssignOp.DOUBLE_STAR
            check(TokenType.AMP_ASSIGN) -> AssignOp.AMP
            check(TokenType.PIPE_ASSIGN) -> AssignOp.PIPE
            check(TokenType.CARET_ASSIGN) -> AssignOp.CARET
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

        } else {
            val t = peek()
            throw ParseException("Expected end of statement, got ${describeToken(t)}", t.line, t.column)
        }
    }

    private fun expression(): Expr = ternaryExpr()

    private fun ternaryExpr(): Expr {
        val condition = nullCoalesceExpr()
        if (check(TokenType.QUESTION)) {
            val t = advance()
            val thenExpr = ternaryExpr()
            consume(TokenType.COLON, "Expected ':' in ternary expression")
            val elseExpr = ternaryExpr()
            return TernaryExpr(condition, thenExpr, elseExpr).at(t)
        }
        return condition
    }

    private fun nullCoalesceExpr(): Expr {
        var left = orExpr()
        while (check(TokenType.QUESTION_QUESTION)) {
            val t = advance()
            val right = orExpr()
            left = BinaryExpr(BinaryOp.NULL_COALESCE, left, right).at(t)
        }
        return left
    }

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
        if (check(TokenType.NOT) && !checkNext(TokenType.IN)) {
            val t = advance()
            val operand = notExpr()
            return UnaryExpr(UnaryOp.NOT, operand).at(t)
        }
        return membershipExpr()
    }

    private fun membershipExpr(): Expr {
        var left = equalityExpr()
        while (true) {
            left = when {
                check(TokenType.IN) -> {
                    val t = advance()
                    val right = equalityExpr()
                    BinaryExpr(BinaryOp.IN, left, right).at(t)
                }
                check(TokenType.NOT) && checkNext(TokenType.IN) -> {
                    val t = advance()
                    advance()
                    val right = equalityExpr()
                    BinaryExpr(BinaryOp.NOT_IN, left, right).at(t)
                }
                else -> return left
            }
        }
    }

    private fun equalityExpr(): Expr {
        var left = bitwiseOrExpr()
        while (check(TokenType.EQ) || check(TokenType.NEQ) || check(TokenType.IS)) {
            val t = advance()
            if (t.type == TokenType.IS) {
                val negated = match(TokenType.NOT)
                val typeNameTok = consume(TokenType.STRING, "Expected a string type name after 'is'")
                left = IsExpr(left, typeNameTok.lexeme, negated).at(t)
                continue
            }
            val op = if (t.type == TokenType.EQ) BinaryOp.EQ else BinaryOp.NEQ
            val right = bitwiseOrExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun bitwiseOrExpr(): Expr {
        var left = bitwiseXorExpr()
        while (check(TokenType.PIPE)) {
            val t = advance()
            val right = bitwiseXorExpr()
            left = BinaryExpr(BinaryOp.BIT_OR, left, right).at(t)
        }
        return left
    }

    private fun bitwiseXorExpr(): Expr {
        var left = bitwiseAndExpr()
        while (check(TokenType.CARET)) {
            val t = advance()
            val right = bitwiseAndExpr()
            left = BinaryExpr(BinaryOp.BIT_XOR, left, right).at(t)
        }
        return left
    }

    private fun bitwiseAndExpr(): Expr {
        var left = shiftExpr()
        while (check(TokenType.AMP)) {
            val t = advance()
            val right = shiftExpr()
            left = BinaryExpr(BinaryOp.BIT_AND, left, right).at(t)
        }
        return left
    }

    private fun shiftExpr(): Expr {
        var left = comparisonExpr()
        while (check(TokenType.SHL) || check(TokenType.SHR)) {
            val t = advance()
            val op = if (t.type == TokenType.SHL) BinaryOp.SHL else BinaryOp.SHR
            val right = comparisonExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun comparisonExpr(): Expr {
        var left = rangeExpr()
        while (check(TokenType.LT) || check(TokenType.GT) || check(TokenType.LTE) || check(TokenType.GTE)) {
            val t = advance()
            val op = when (t.type) {
                TokenType.LT -> BinaryOp.LT
                TokenType.GT -> BinaryOp.GT
                TokenType.LTE -> BinaryOp.LTE
                else -> BinaryOp.GTE
            }
            val right = rangeExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun rangeExpr(): Expr {
        val left = additiveExpr()
        if (check(TokenType.RANGE)) {
            val t = advance()
            val right = additiveExpr()
            val step = if (match(TokenType.COLON)) additiveExpr() else null
            return RangeExpr(left, right, true, step).at(t)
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
        var left = powerExpr()
        while (check(TokenType.STAR) || check(TokenType.SLASH) || check(TokenType.PERCENT) || check(TokenType.DOUBLE_SLASH)) {
            val t = advance()
            val op = when (t.type) {
                TokenType.STAR -> BinaryOp.MUL
                TokenType.SLASH -> BinaryOp.DIV
                TokenType.DOUBLE_SLASH -> BinaryOp.FLOOR_DIV
                else -> BinaryOp.MOD
            }
            val right = powerExpr()
            left = BinaryExpr(op, left, right).at(t)
        }
        return left
    }

    private fun powerExpr(): Expr {
        val left = unaryExpr()
        if (check(TokenType.DOUBLE_STAR)) {
            val t = advance()
            val right = powerExpr()
            return BinaryExpr(BinaryOp.POWER, left, right).at(t)
        }
        return left
    }

    private fun unaryExpr(): Expr {
        if (check(TokenType.MINUS)) {
            val t = advance()
            val operand = unaryExpr()
            return UnaryExpr(UnaryOp.NEGATE, operand).at(t)
        }
        if (check(TokenType.PLUS)) {
            val t = advance()
            val operand = unaryExpr()
            return UnaryExpr(UnaryOp.PLUS, operand).at(t)
        }
        if (check(TokenType.TILDE)) {
            val t = advance()
            val operand = unaryExpr()
            return UnaryExpr(UnaryOp.BIT_NOT, operand).at(t)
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
                check(TokenType.DOT) || check(TokenType.QUESTION_DOT) -> {
                    val isSafe = check(TokenType.QUESTION_DOT)
                    val t = advance()
                    val name = consumeMemberName("Expected property or method name after '${if (isSafe) "?." else "."}'").lexeme
                    if (check(TokenType.LPAREN)) {
                        advance()
                        val (args, names) = argListWithNames()
                        consume(TokenType.RPAREN, "Expected ')' after arguments")
                        if (isSafe) SafeMethodCallExpr(expr, name, args).at(t) else MethodCallExpr(expr, name, args, names).at(t)
                    } else {
                        if (isSafe) SafeNavigationExpr(expr, name).at(t) else PropertyAccessExpr(expr, name).at(t)
                    }
                }
                check(TokenType.LBRACKET) -> {
                    val t = advance()
                    if (check(TokenType.COLON)) {
                        advance()
                        val end = if (check(TokenType.RBRACKET) || check(TokenType.COLON)) null else expression()
                        val step = if (match(TokenType.COLON)) expression() else null
                        consume(TokenType.RBRACKET, "Expected ']' after slice")
                        SliceExpr(expr, null, end, step).at(t)
                    } else {
                        val first = expression()
                        if (check(TokenType.COLON)) {
                            advance()
                            val end = if (check(TokenType.RBRACKET) || check(TokenType.COLON)) null else expression()
                            val step = if (match(TokenType.COLON)) expression() else null
                            consume(TokenType.RBRACKET, "Expected ']' after slice")
                            SliceExpr(expr, first, end, step).at(t)
                        } else {
                            consume(TokenType.RBRACKET, "Expected ']' after index")
                            IndexAccessExpr(expr, first).at(t)
                        }
                    }
                }
                check(TokenType.LPAREN) -> {
                    val t = advance()
                    val (args, names) = argListWithNames()
                    consume(TokenType.RPAREN, "Expected ')' after arguments")
                    CallExpr(expr, args, names).at(t)
                }
                else -> return expr
            }
        }
    }

    private fun argList(): List<Expr> = argListWithNames().first

    private fun argListWithNames(): Pair<List<Expr>, List<String?>> {
        val args = mutableListOf<Expr>()
        val names = mutableListOf<String?>()
        if (!check(TokenType.RPAREN)) {
            do {
                if ((match(TokenType.STAR) || match(TokenType.SPREAD))) {
                    args.add(SpreadExpr(expression()))
                    names.add(null)
                } else if (check(TokenType.IDENTIFIER) && checkNext(TokenType.ASSIGN)) {
                    val argName = advance().lexeme
                    advance()
                    args.add(expression())
                    names.add(argName)
                } else {
                    args.add(expression())
                    names.add(null)
                }
            } while (match(TokenType.COMMA))
        }
        return args to names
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
                val className = consumeIdentifier("Expected a class name after 'new'").lexeme
                consume(TokenType.LPAREN, "Expected '(' after class name")
                val args = argList()
                consume(TokenType.RPAREN, "Expected ')' after constructor arguments")
                NewExpr(className, args).at(t)
            }
            check(TokenType.LAMBDA) -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after 'lambda'")
                val params = parseParamList()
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
                if (check(TokenType.RPAREN)) {
                    advance()
                    TupleExpr(emptyList()).at(t)
                } else {
                    val first = expression()
                    if (check(TokenType.COMMA)) {
                        val items = mutableListOf(first)
                        while (match(TokenType.COMMA)) {
                            if (check(TokenType.RPAREN)) break
                            items.add(expression())
                        }
                        consume(TokenType.RPAREN, "Expected ')' after tuple elements")
                        TupleExpr(items).at(t)
                    } else {
                        consume(TokenType.RPAREN, "Expected ')' after expression")
                        first
                    }
                }
            }
            check(TokenType.LBRACKET) -> {
                advance()
                val elements = mutableListOf<Expr>()
                if (!check(TokenType.RBRACKET)) {
                    do {
                        if (match(TokenType.STAR) || match(TokenType.SPREAD)) {
                            elements.add(SpreadExpr(expression()))
                        } else {
                            elements.add(expression())
                        }
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RBRACKET, "Expected ']' after array literal")
                ArrayExpr(elements).at(t)
            }
            check(TokenType.LBRACE) -> {
                advance()
                if (check(TokenType.RBRACE)) {
                    advance()
                    MapExpr(emptyList()).at(t)
                } else {
                    val firstKey = expression()
                    if (check(TokenType.COLON)) {
                        advance()
                        val entries = mutableListOf<Pair<Expr, Expr>>()
                        val firstValue = expression()
                        entries.add(firstKey to firstValue)
                        while (match(TokenType.COMMA)) {
                            if (check(TokenType.RBRACE)) break
                            val key = expression()
                            consume(TokenType.COLON, "Expected ':' in map literal")
                            val value = expression()
                            entries.add(key to value)
                        }
                        consume(TokenType.RBRACE, "Expected '}' after map literal")
                        MapExpr(entries).at(t)
                    } else {
                        val items = mutableListOf(firstKey)
                        while (match(TokenType.COMMA)) {
                            if (check(TokenType.RBRACE)) break
                            items.add(expression())
                        }
                        consume(TokenType.RBRACE, "Expected '}' after set literal")
                        SetLiteralExpr(items).at(t)
                    }
                }
            }
            else -> {
                val reason = when {
                    t.type == TokenType.EOF -> "Expected an expression, but reached end of file"
                    t.type == TokenType.NEWLINE -> "Expected an expression before end of line"
                    t.type == TokenType.DEDENT -> "Expected an expression"
                    t.type == TokenType.RPAREN || t.type == TokenType.RBRACKET || t.type == TokenType.RBRACE ->
                        "Expected an expression before '${t.lexeme}'"
                    t.type in reservedKeywords ->
                        "Expected an expression, but '${t.lexeme}' is a reserved keyword here"
                    else -> "Expected an expression, got ${describeToken(t)}"
                }
                throw ParseException(reason, t.line, t.column)
            }
        }
    }

    private fun <T : Node> T.at(token: Token): T {
        this.line = token.line
        this.column = token.column
        return this
    }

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
        throw ParseException("$message, got ${describeToken(t)}", t.line, t.column)
    }
}
