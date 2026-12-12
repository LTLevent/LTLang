package com.ltlang.lexer

class LexException(val msg: String, val line: Int, val column: Int) :
    RuntimeException("$msg (line $line, column $column)")
