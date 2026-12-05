package com.ltlang.lexer

enum class TokenType {
    IDENTIFIER,
    NUMBER,
    STRING,
    BOOLEAN,

    EVENT,
    IF,
    ELSE,
    ELSEIF,
    FOR,
    WHILE,
    IN,
    RETURN,
    BREAK,
    CONTINUE,
    FUNCTION,
    VAR,
    TRUE,
    FALSE,
    NULL,
    AND,
    OR,
    NOT,

    // Phase 2 keywords
    CONST,
    GLOBAL,
    LOCAL,
    CLASS,
    NEW,
    EXTENDS,
    TRY,
    CATCH,
    FINALLY,
    THROW,
    IMPORT,
    FROM,
    AS,
    SWITCH,
    CASE,
    DEFAULT,
    PASS,
    IS,
    LAMBDA,
    STATIC,
    PRIVATE,
    PUBLIC,
    PROTECTED,
    THIS,
    SUPER,
    YIELD,
    DELETE,
    EXISTS,
    MATCH,
    ASYNC,
    AWAIT,

    ARROW,       // -> (used by lambda)
    FAT_ARROW,   // => (used by case/match branches)

    DOT,
    COMMA,
    COLON,
    LPAREN,
    RPAREN,
    LBRACKET,
    RBRACKET,
    LBRACE,
    RBRACE,

    PLUS,
    MINUS,
    STAR,
    SLASH,
    PERCENT,

    ASSIGN,
    PLUS_ASSIGN,
    MINUS_ASSIGN,
    STAR_ASSIGN,
    SLASH_ASSIGN,

    EQ,
    NEQ,
    LT,
    GT,
    LTE,
    GTE,

    NEWLINE,
    INDENT,
    DEDENT,
    EOF
}

data class Token(
    val type: TokenType,
    val lexeme: String,
    val line: Int,
    val column: Int
)
