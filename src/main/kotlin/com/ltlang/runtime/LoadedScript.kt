package com.ltlang.runtime

import com.ltlang.ast.EventDeclStmt
import com.ltlang.ast.Script
import com.ltlang.parser.Parser
import java.io.File

class LoadedScript(
    val file: File,
    val script: Script,
    val interpreter: Interpreter,
    val globalScope: Scope,
    val handlers: List<EventDeclStmt>
) {
    val lock = Any()
    val name: String get() = file.name
}
