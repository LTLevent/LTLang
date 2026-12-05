package com.ltlang.parser

class ParseException(val msg: String, val line: Int, val column: Int) :
    RuntimeException("$msg (line $line, column $column)")
