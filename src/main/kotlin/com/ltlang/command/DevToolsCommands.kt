package com.ltlang.command

import com.ltlang.LTLangPlugin
import com.ltlang.ast.*
import com.ltlang.lexer.Lexer
import com.ltlang.parser.Parser
import org.bukkit.ChatColor
import org.bukkit.command.CommandSender
import java.io.File

object DevToolsCommands {
    private val prefix = "${ChatColor.DARK_AQUA}[LTLang] ${ChatColor.GRAY}"

    fun compile(plugin: LTLangPlugin, sender: CommandSender, name: String) {
        val file = plugin.fileManager.resolve(name)
        if (file == null || !file.exists()) {
            sender.sendMessage(prefix + ChatColor.RED + "Script file '$name' was not found.")
            return
        }
        val source = runCatching { file.readText(Charsets.UTF_8) }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not read '$name': ${it.message}")
            return
        }
        val tokens = runCatching { Lexer(source).tokenize() }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Lexer error in '$name': ${it.message}")
            return
        }
        val (script, errors) = Parser(tokens).parseAllErrors()
        if (errors.isEmpty()) {
            val stmtCount = script?.statements?.size ?: 0
            sender.sendMessage(prefix + "${ChatColor.GREEN}'$name' compiled successfully ($stmtCount top-level statements).")
        } else {
            sender.sendMessage(prefix + ChatColor.RED + "'$name' has ${errors.size} syntax error(s):")
            for (error in errors.take(20)) {
                sender.sendMessage("${ChatColor.GRAY}  line ${error.line}:${error.column} - ${error.msg}")
            }
            if (errors.size > 20) sender.sendMessage("${ChatColor.GRAY}  ...and ${errors.size - 20} more.")
        }
    }

    fun ast(plugin: LTLangPlugin, sender: CommandSender, name: String) {
        val file = plugin.fileManager.resolve(name)
        if (file == null || !file.exists()) {
            sender.sendMessage(prefix + ChatColor.RED + "Script file '$name' was not found.")
            return
        }
        val source = runCatching { file.readText(Charsets.UTF_8) }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not read '$name': ${it.message}")
            return
        }
        val result = runCatching {
            val tokens = Lexer(source).tokenize()
            Parser(tokens).parse()
        }
        val script = result.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not parse '$name': ${it.message}")
            return
        }
        val dump = StringBuilder()
        for (stmt in script.statements) dumpNode(stmt, 0, dump)
        val outFile = File(plugin.dataFolder, "debug/${name.replace("/", "_")}.ast.txt")
        outFile.parentFile?.mkdirs()
        outFile.writeText(dump.toString(), Charsets.UTF_8)
        sender.sendMessage(prefix + "AST for '$name' (${script.statements.size} top-level statements) written to ${outFile.path}")
    }

    private fun header(node: Node, label: String, out: StringBuilder, indent: String) {
        out.append(indent).append(label).append(" (line ").append(node.line).append(")\n")
    }

    private fun field(name: String, value: Any?, depth: Int, out: StringBuilder) {
        val indent = "  ".repeat(depth)
        when (value) {
            is Node -> { out.append(indent).append(name).append(":\n"); dumpNode(value, depth + 1, out) }
            is List<*> -> {
                out.append(indent).append(name).append(": [")
                if (value.isEmpty()) { out.append("]\n"); return }
                out.append("\n")
                for (item in value) dumpNode(item, depth + 1, out)
                out.append(indent).append("]\n")
            }
            else -> out.append(indent).append(name).append(": ").append(value.toString()).append("\n")
        }
    }

    private fun dumpNode(node: Any?, depth: Int, out: StringBuilder) {
        val indent = "  ".repeat(depth)
        if (node == null) { out.append(indent).append("null\n"); return }
        if (node is List<*>) { for (item in node) dumpNode(item, depth, out); return }
        if (node is Pair<*, *>) {
            out.append(indent).append("Entry:\\n")
            out.append(indent).append("  key:\\n")
            dumpNode(node.first, depth + 2, out)
            out.append(indent).append("  value:\\n")
            dumpNode(node.second, depth + 2, out)
            return
        }
        if (node !is Node) { out.append(indent).append(node.toString()).append("\n"); return }

        header(node, node::class.simpleName ?: "Node", out, indent)
        when (node) {
            is LiteralExpr -> field("value", node.value, depth + 1, out)
            is InterpolatedStringExpr -> field("parts", node.parts, depth + 1, out)
            is IdentifierExpr -> field("name", node.name, depth + 1, out)
            is EventRefExpr -> {}
            is ArrayExpr -> field("elements", node.elements, depth + 1, out)
            is MapExpr -> field("entries", node.entries, depth + 1, out)
            is PropertyAccessExpr -> { field("target", node.target, depth + 1, out); field("property", node.property, depth + 1, out) }
            is IndexAccessExpr -> { field("target", node.target, depth + 1, out); field("index", node.index, depth + 1, out) }
            is CallExpr -> { field("callee", node.callee, depth + 1, out); field("args", node.args, depth + 1, out) }
            is MethodCallExpr -> { field("target", node.target, depth + 1, out); field("method", node.method, depth + 1, out); field("args", node.args, depth + 1, out) }
            is UnaryExpr -> { field("op", node.op, depth + 1, out); field("operand", node.operand, depth + 1, out) }
            is BinaryExpr -> { field("op", node.op, depth + 1, out); field("left", node.left, depth + 1, out); field("right", node.right, depth + 1, out) }
            is TernaryExpr -> { field("condition", node.condition, depth + 1, out); field("then", node.thenExpr, depth + 1, out); field("else", node.elseExpr, depth + 1, out) }
            is RangeExpr -> { field("start", node.start, depth + 1, out); field("end", node.end, depth + 1, out); field("inclusive", node.inclusive, depth + 1, out) }
            is SpreadExpr -> field("target", node.target, depth + 1, out)
            is SliceExpr -> { field("target", node.target, depth + 1, out); field("start", node.start, depth + 1, out); field("end", node.end, depth + 1, out) }
            is SafeNavigationExpr -> { field("target", node.target, depth + 1, out); field("property", node.property, depth + 1, out) }
            is SafeMethodCallExpr -> { field("target", node.target, depth + 1, out); field("method", node.method, depth + 1, out); field("args", node.args, depth + 1, out) }
            is SetLiteralExpr -> field("items", node.items, depth + 1, out)
            is TupleExpr -> field("items", node.items, depth + 1, out)
            is IsExpr -> { field("value", node.value, depth + 1, out); field("typeName", node.typeName, depth + 1, out); field("negated", node.negated, depth + 1, out) }
            is ExistsExpr -> { field("key", node.key, depth + 1, out); field("collection", node.collection, depth + 1, out) }
            is ThisExpr -> {}
            is SuperExpr -> {}
            is LambdaExpr -> field("body", node.body, depth + 1, out)
            is NewExpr -> { field("className", node.className, depth + 1, out); field("args", node.args, depth + 1, out) }
            is AwaitExpr -> field("value", node.value, depth + 1, out)
            is ExprStmt -> field("expr", node.expr, depth + 1, out)
            is VarDeclStmt -> { field("name", node.name, depth + 1, out); field("kind", node.kind, depth + 1, out); field("initializer", node.initializer, depth + 1, out) }
            is AssignStmt -> { field("target", node.target, depth + 1, out); field("op", node.op, depth + 1, out); field("value", node.value, depth + 1, out) }
            is AssertStmt -> { field("condition", node.condition, depth + 1, out); field("message", node.message, depth + 1, out) }
            is EnumDeclStmt -> { field("name", node.name, depth + 1, out); field("constants", node.constants, depth + 1, out) }
            is DestructuringDeclStmt -> { field("names", node.names, depth + 1, out); field("value", node.value, depth + 1, out) }
            is IfStmt -> {
                for ((i, branch) in node.branches.withIndex()) {
                    field("branch[$i].condition", branch.condition, depth + 1, out)
                    field("branch[$i].body", branch.body, depth + 1, out)
                }
            }
            is WhileStmt -> { field("condition", node.condition, depth + 1, out); field("body", node.body, depth + 1, out) }
            is ForStmt -> { field("variableName", node.variableName, depth + 1, out); field("iterable", node.iterable, depth + 1, out); field("body", node.body, depth + 1, out) }
            is FunctionDeclStmt -> { field("name", node.name, depth + 1, out); field("params", node.params.size, depth + 1, out); field("returnType", node.returnType, depth + 1, out); field("body", node.body, depth + 1, out) }
            is AsyncFunctionDeclStmt -> { field("name", node.name, depth + 1, out); field("params", node.params.size, depth + 1, out); field("body", node.body, depth + 1, out) }
            is ReturnStmt -> field("value", node.value, depth + 1, out)
            is BreakStmt -> {}
            is ContinueStmt -> {}
            is EventDeclStmt -> { field("eventName", node.eventName, depth + 1, out); field("priority", node.priority, depth + 1, out); field("body", node.body, depth + 1, out) }
            is ClassDeclStmt -> { field("name", node.name, depth + 1, out); field("superclass", node.superclass, depth + 1, out); field("methods", node.methods.size, depth + 1, out) }
            is ThrowStmt -> field("value", node.value, depth + 1, out)
            is SwitchStmt -> {
                field("subject", node.subject, depth + 1, out)
                for ((i, c) in node.cases.withIndex()) {
                    field("case[$i].value", c.value, depth + 1, out)
                    field("case[$i].body", c.body, depth + 1, out)
                }
            }
            is PassStmt -> {}
            is DeleteStmt -> field("target", node.target, depth + 1, out)
            is ImportStmt -> { field("moduleName", node.moduleName, depth + 1, out); field("names", node.names, depth + 1, out) }
            else -> {}
        }
    }


    fun inspect(plugin: LTLangPlugin, sender: CommandSender, name: String) {
        val file = plugin.fileManager.resolve(name)
        if (file == null || !file.exists()) {
            sender.sendMessage(prefix + ChatColor.RED + "Script file '$name' was not found.")
            return
        }
        val source = runCatching { file.readText(Charsets.UTF_8) }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not read '$name': ${it.message}")
            return
        }
        val tokens = runCatching { Lexer(source).tokenize() }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Lexer error in '$name': ${it.message}")
            return
        }
        val (script, errors) = Parser(tokens).parseAllErrors()
        if (errors.isNotEmpty() || script == null) {
            sender.sendMessage(prefix + ChatColor.RED + "'$name' contains ${errors.size} syntax error(s). Run /ltlang check '$name'.")
            for (error in errors.take(8)) sender.sendMessage("${ChatColor.GRAY} line ${error.line}:${error.column} - ${error.msg}")
            return
        }
        val statements = script.statements
        val functions = statements.count { it is FunctionDeclStmt || it is AsyncFunctionDeclStmt }
        val classes = statements.filterIsInstance<ClassDeclStmt>()
        val events = statements.filterIsInstance<EventDeclStmt>()
        val variables = statements.count { it is VarDeclStmt }
        sender.sendMessage(prefix + "Inspection: $name")
        sender.sendMessage("${ChatColor.GRAY} Top-level statements: ${statements.size}")
        sender.sendMessage("${ChatColor.GRAY} Functions: $functions | Classes/interfaces: ${classes.size} | Variables: $variables")
        sender.sendMessage("${ChatColor.GRAY} Event handlers: ${events.size} | Tokens: ${tokens.size}")
        for (event in events) {
            val params = event.params.joinToString(", ") { "${it.name}${it.typeName?.let { type -> ": $type" } ?: ""}" }
            sender.sendMessage("${ChatColor.GRAY} Event: ${event.eventName}($params) [${event.priority}]")
        }
        for (cls in classes) {
            sender.sendMessage("${ChatColor.GRAY} ${if (cls.isInterface) "interface" else "class"} ${cls.name}: ${cls.fields.size} fields, ${cls.methods.size} methods")
        }
    }

    fun docs(plugin: LTLangPlugin, sender: CommandSender, name: String) {
        val file = plugin.fileManager.resolve(name)
        if (file == null || !file.exists()) {
            sender.sendMessage(prefix + ChatColor.RED + "Script file '$name' was not found.")
            return
        }
        val source = runCatching { file.readText(Charsets.UTF_8) }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not read '$name': ${it.message}")
            return
        }
        val script = runCatching {
            val tokens = Lexer(source).tokenize()
            Parser(tokens).parse()
        }.getOrElse {
            sender.sendMessage(prefix + ChatColor.RED + "Could not parse '$name': ${it.message}")
            return
        }
        val markdown = buildDocs(name, script)
        val outFile = File(plugin.dataFolder, "docs/${name.replace("/", "_")}.md")
        outFile.parentFile?.mkdirs()
        outFile.writeText(markdown, Charsets.UTF_8)
        sender.sendMessage(prefix + "Documentation for '$name' written to ${outFile.path}")
    }

    private fun buildDocs(name: String, script: Script): String {
        val sb = StringBuilder()
        sb.append("# $name\n\n")

        val functions = script.statements.filterIsInstance<FunctionDeclStmt>() +
            script.statements.filterIsInstance<AsyncFunctionDeclStmt>().map { FunctionDeclStmt(it.name, it.params, it.body, it.returnType) }
        if (functions.isNotEmpty()) {
            sb.append("## Functions\n\n")
            for (fn in functions) {
                val paramList = fn.params.joinToString(", ") { p ->
                    val default = p.defaultValue?.let { " = ..." } ?: ""
                    val vararg = if (p.isVararg) "*" else ""
                    "$vararg${p.name}${p.typeName?.let { ": $it" } ?: ""}$default"
                }
                sb.append("### `${fn.name}($paramList)")
                if (fn.returnType != null) sb.append(" -> ${fn.returnType}")
                sb.append("`\n\n")
            }
        }

        val classes = script.statements.filterIsInstance<ClassDeclStmt>()
        if (classes.isNotEmpty()) {
            sb.append("## Classes\n\n")
            for (cls in classes) {
                val kind = if (cls.isInterface) "interface" else if (cls.isAbstract) "abstract class" else "class"
                sb.append("### $kind ${cls.name}")
                if (cls.superclass != null) sb.append(" extends ${cls.superclass}")
                if (cls.interfaces.isNotEmpty()) sb.append(" implements ${cls.interfaces.joinToString(", ")}")
                sb.append("\n\n")
                for (method in cls.methods) {
                    val paramList = method.params.joinToString(", ") { it.name }
                    val modifiers = buildList {
                        if (method.isStatic) add("static")
                        if (method.isAbstract) add("abstract")
                        if (method.isOverride) add("override")
                    }.joinToString(" ")
                    sb.append("- `${modifiers}${if (modifiers.isNotEmpty()) " " else ""}${method.name}($paramList)`\n")
                }
                sb.append("\n")
            }
        }

        val events = script.statements.filterIsInstance<EventDeclStmt>()
        if (events.isNotEmpty()) {
            sb.append("## Event Handlers\n\n")
            for (event in events) {
                sb.append("- `${event.eventName}`")
                if (event.aliasOf != null) sb.append(" (alias of ${event.aliasOf})")
                sb.append(" - priority: ${event.priority}, ignoreCancelled: ${event.ignoreCancelled}\n")
            }
        }

        return sb.toString()
    }
}
