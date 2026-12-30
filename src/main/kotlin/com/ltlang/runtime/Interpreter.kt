package com.ltlang.runtime

import com.ltlang.ast.*
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject

class Interpreter(private val registry: LTLangRegistry = LTLangRegistry) {

    private val userFunctions = HashMap<String, FunctionDeclStmt>()
    private val classes = HashMap<String, LTClass>()
    private val enums = HashMap<String, LTEnum>()
    private val asyncFunctionNames = HashSet<String>()
    private val importedModules = HashSet<String>()

    var scriptDirectory: java.io.File? = null

    fun loadScript(script: Script) {
        for (stmt in script.statements) {
            if (stmt is FunctionDeclStmt) {
                userFunctions[stmt.name] = stmt
            }
        }
    }

    fun initializeScript(script: Script, context: ExecutionContext) {
        loadScript(script)
        for (stmt in script.statements) {
            if (stmt !is FunctionDeclStmt && stmt !is EventDeclStmt) {
                execute(stmt, context.globalScope, context)
            }
        }
    }

    fun eventHandlers(script: Script): List<EventDeclStmt> =
        script.statements.filterIsInstance<EventDeclStmt>()

    fun runEventHandler(handler: EventDeclStmt, context: ExecutionContext, paramValues: Map<String, Any?>) {
        val scope = context.globalScope.child()
        for (param in handler.params) {
            scope.define(param.name, toLTValue(paramValues[param.name]))
        }
        context.guard.enterCall()
        try {
            executeBlock(handler.body, scope, context)
        } catch (r: ControlSignal.Return) {

        } catch (e: RuntimeError) {
            throw e.withFrame(StackFrame("event '${handler.eventName}'", handler.line, handler.column))
        } finally {
            context.guard.exitCall()
        }
    }

    fun hasUserFunction(name: String): Boolean = userFunctions.containsKey(name)

    fun bindParams(params: List<Param>, args: List<Any?>, scope: Scope, context: ExecutionContext, calleeDescription: String) {
        var argIndex = 0
        for ((paramIndex, param) in params.withIndex()) {
            if (param.isVararg) {
                val rest = if (argIndex < args.size) args.subList(argIndex, args.size).toMutableList() else mutableListOf()
                scope.define(param.name, LTArray(rest))
                argIndex = args.size
                continue
            }
            if (argIndex < args.size) {
                scope.define(param.name, args[argIndex])
                argIndex++
            } else if (param.defaultValue != null) {
                scope.define(param.name, evaluate(param.defaultValue, scope, context))
            } else {
                throw RuntimeError(
                    "$calleeDescription expects an argument for parameter '${param.name}' (position ${paramIndex + 1}), but only ${args.size} argument(s) were given"
                )
            }
        }
    }

    fun callUserFunction(name: String, args: List<Any?>, context: ExecutionContext): Any? {
        val decl = userFunctions[name] ?: throw RuntimeError("Unknown function '$name'")
        val scope = context.globalScope.child()
        bindParams(decl.params, args, scope, context, "Function '$name'")
        context.guard.enterCall()
        return try {
            executeBlock(decl.body, scope, context)
            null
        } catch (r: ControlSignal.Return) {
            r.value
        } catch (e: RuntimeError) {
            throw e.withFrame(StackFrame("function '$name'", decl.line, decl.column))
        } finally {
            context.guard.exitCall()
        }
    }

    private fun executeBlock(statements: List<Stmt>, scope: Scope, context: ExecutionContext) {
        for (stmt in statements) {
            execute(stmt, scope, context)
        }
    }

    private fun evaluateArgs(
        exprs: List<Expr>,
        names: List<String?>,
        params: List<Param>?,
        scope: Scope,
        context: ExecutionContext
    ): List<Any?> {
        val positional = mutableListOf<Any?>()
        val named = LinkedHashMap<String, Any?>()
        for (i in exprs.indices) {
            val e = exprs[i]
            val name = names.getOrNull(i)
            if (e is SpreadExpr) {
                when (val spread = evaluate(e.target, scope, context)) {
                    is LTArray -> positional.addAll(spread.items)
                    is LTTuple -> positional.addAll(spread.items)
                    is LTSet -> positional.addAll(spread.items)
                    else -> throw RuntimeError("Cannot spread a value of type ${spread?.javaClass?.simpleName ?: "null"}")
                }
                continue
            }
            val value = evaluate(e, scope, context)
            if (name != null) named[name] = value else positional.add(value)
        }
        if (named.isEmpty()) return positional
        if (params == null) return positional + named.values
        val result = MutableList<Any?>(params.size) { null }
        var pi = 0
        for (v in positional) {
            while (pi < params.size && params[pi].isVararg) break
            if (pi < params.size) result[pi] = v
            pi++
        }
        for ((name, value) in named) {
            val idx = params.indexOfFirst { it.name == name }
            if (idx == -1) throw RuntimeError("Unknown named argument '$name'")
            result[idx] = value
        }
        return result
    }

    private fun execute(stmt: Stmt, scope: Scope, context: ExecutionContext) {
        context.guard.tickStep()
        try {
            executeInner(stmt, scope, context)
        } catch (e: RuntimeError) {
            throw e.withPosition(stmt.line, stmt.column)
        }
    }

    private fun executeInner(stmt: Stmt, scope: Scope, context: ExecutionContext) {
        when (stmt) {
            is ExprStmt -> evaluate(stmt.expr, scope, context)
            is VarDeclStmt -> {
                val value = stmt.initializer?.let { evaluate(it, scope, context) }
                when (stmt.kind) {
                    VarKind.LOCAL -> scope.define(stmt.name, value)
                    VarKind.CONST -> scope.defineConst(stmt.name, value)
                    VarKind.GLOBAL -> scope.root().define(stmt.name, value)
                }
            }
            is AssignStmt -> executeAssign(stmt, scope, context)
            is PassStmt -> {  }
            is TryStmt -> executeTry(stmt, scope, context)
            is ThrowStmt -> throw LTThrow(evaluate(stmt.value, scope, context))
            is SwitchStmt -> executeSwitch(stmt, scope, context)
            is DeleteStmt -> executeDelete(stmt, scope, context)
            is ClassDeclStmt -> classes[stmt.name] = defineClass(stmt, scope, context)
            is AsyncFunctionDeclStmt -> userFunctions[stmt.name] = FunctionDeclStmt(stmt.name, stmt.params, stmt.body).also { asyncFunctionNames.add(stmt.name) }
            is ImportStmt -> executeImport(stmt, scope, context)
            is IfStmt -> {
                for (branch in stmt.branches) {
                    if (branch.condition == null || truthy(evaluate(branch.condition, scope, context))) {
                        executeBlock(branch.body, scope.child(), context)
                        return
                    }
                }
            }
            is WhileStmt -> {
                while (truthy(evaluate(stmt.condition, scope, context))) {
                    context.guard.tickStep()
                    try {
                        executeBlock(stmt.body, scope.child(), context)
                    } catch (b: ControlSignal.Break) {
                        break
                    } catch (c: ControlSignal.Continue) {
                        continue
                    }
                }
            }
            is ForStmt -> {
                val iterable = evaluate(stmt.iterable, scope, context)
                val items: List<Any?> = when (iterable) {
                    is LTArray -> iterable.items
                    is LTTuple -> iterable.items
                    is LTSet -> iterable.items.toList()
                    is List<*> -> iterable
                    is LTMap -> iterable.entries.keys.toList()
                    else -> throw RuntimeError("Value is not iterable in for-loop")
                }
                for (item in items) {
                    context.guard.tickStep()
                    val loopScope = scope.child()
                    loopScope.define(stmt.variableName, item)
                    try {
                        executeBlock(stmt.body, loopScope, context)
                    } catch (b: ControlSignal.Break) {
                        break
                    } catch (c: ControlSignal.Continue) {
                        continue
                    }
                }
            }
            is FunctionDeclStmt -> userFunctions[stmt.name] = stmt
            is ReturnStmt -> throw ControlSignal.Return(stmt.value?.let { evaluate(it, scope, context) })
            is BreakStmt -> throw ControlSignal.Break
            is ContinueStmt -> throw ControlSignal.Continue
            is EventDeclStmt -> {  }
            is AssertStmt -> {
                if (!truthy(evaluate(stmt.condition, scope, context))) {
                    val message = stmt.message?.let { stringify(evaluate(it, scope, context)) } ?: "Assertion failed"
                    throw RuntimeError(message)
                }
            }
            is EnumDeclStmt -> {
                val enumType = LTEnum(stmt.name, stmt.constants)
                enums[stmt.name] = enumType
                val enumScope = scope.root()
                val namespace = LTMap()
                for (constant in stmt.constants) {
                    namespace.entries[constant] = enumType.constant(constant)
                }
                enumScope.define(stmt.name, namespace)
            }
            is DestructuringDeclStmt -> {
                val value = evaluate(stmt.value, scope, context)
                val items: List<Any?> = when (value) {
                    is LTTuple -> value.items
                    is LTArray -> value.items
                    else -> throw RuntimeError("Cannot destructure a value of type ${value?.javaClass?.simpleName ?: "null"}")
                }
                for ((i, name) in stmt.names.withIndex()) {
                    val v = items.getOrNull(i)
                    if (stmt.isConst) scope.defineConst(name, v) else scope.define(name, v)
                }
            }
        }
    }

    private fun executeTry(stmt: TryStmt, scope: Scope, context: ExecutionContext) {
        try {
            try {
                executeBlock(stmt.tryBody, scope.child(), context)
            } catch (t: LTThrow) {
                if (stmt.catchBody == null) throw t
                val catchScope = scope.child()
                if (stmt.catchParam != null) catchScope.define(stmt.catchParam, t.value)
                executeBlock(stmt.catchBody, catchScope, context)
            } catch (r: RuntimeError) {
                if (stmt.catchBody == null) throw r
                val catchScope = scope.child()
                if (stmt.catchParam != null) catchScope.define(stmt.catchParam, r.message ?: "error")
                executeBlock(stmt.catchBody, catchScope, context)
            }
        } finally {
            stmt.finallyBody?.let { executeBlock(it, scope.child(), context) }
        }
    }

    private fun executeSwitch(stmt: SwitchStmt, scope: Scope, context: ExecutionContext) {
        val subject = evaluate(stmt.subject, scope, context)
        var defaultBranch: CaseBranch? = null
        for (branch in stmt.cases) {
            if (branch.value == null) {
                defaultBranch = branch
                continue
            }
            val caseValue = evaluate(branch.value, scope, context)
            if (valuesEqual(subject, caseValue)) {
                try {
                    executeBlock(branch.body, scope.child(), context)
                } catch (b: ControlSignal.Break) {

                }
                return
            }
        }
        defaultBranch?.let {
            try {
                executeBlock(it.body, scope.child(), context)
            } catch (b: ControlSignal.Break) {

            }
        }
    }

    private fun executeDelete(stmt: DeleteStmt, scope: Scope, context: ExecutionContext) {
        when (val target = stmt.target) {
            is IndexAccessExpr -> {
                val collection = evaluate(target.target, scope, context)
                val index = evaluate(target.index, scope, context)
                when (collection) {
                    is LTMap -> collection.entries.remove(index)
                    is LTArray -> {
                        val i = (index as? Number)?.toInt() ?: throw RuntimeError("Array index must be a number")
                        if (i in collection.items.indices) collection.items.removeAt(i)
                    }
                    else -> throw RuntimeError("'delete' is not supported on this value")
                }
            }
            is PropertyAccessExpr -> {
                val instance = evaluate(target.target, scope, context)
                when (instance) {
                    is LTMap -> instance.entries.remove(target.property)
                    is LTInstance -> instance.fields.remove(target.property)
                    else -> throw RuntimeError("'delete' is not supported on this value")
                }
            }
            else -> throw RuntimeError("'delete' expects a map entry, array index, or property")
        }
    }

    private fun defineClass(stmt: ClassDeclStmt, scope: Scope, context: ExecutionContext): LTClass {
        val superclass = stmt.superclass?.let {
            classes[it] ?: throw RuntimeError("Unknown superclass '$it' for class '${stmt.name}'")
        }
        val staticScope = scope.child()
        val methods = stmt.methods.associateBy { it.name }
        val ltClass = LTClass(
            stmt.name, superclass, stmt.fields, methods, staticScope,
            interfaces = stmt.interfaces,
            isAbstract = stmt.isAbstract,
            isInterface = stmt.isInterface,
            isData = stmt.isData,
            isFinal = stmt.isFinal
        )
        for (field in stmt.fields) {
            if (field.isStatic) {
                val value = field.initializer?.let { evaluate(it, staticScope, context) }
                if (field.isConst) staticScope.defineConst(field.name, value) else staticScope.define(field.name, value)
            }
        }
        return ltClass
    }

    private fun executeImport(stmt: ImportStmt, scope: Scope, context: ExecutionContext) {
        val dir = scriptDirectory
        if (dir == null) {
            throw RuntimeError("import is not available in this context (no script directory configured)")
        }
        val fileName = if (stmt.moduleName.endsWith(".ltlang") || stmt.moduleName.endsWith(".lt")) stmt.moduleName else "${stmt.moduleName}.ltlang"
        val file = java.io.File(dir, fileName)
        if (!file.exists()) throw RuntimeError("Cannot import '${stmt.moduleName}': file not found")

        val alreadyImported = !importedModules.add(file.canonicalPath)
        val source = file.readText(Charsets.UTF_8)
        val parsed = com.ltlang.parser.Parser(com.ltlang.lexer.Lexer(source).tokenize()).parse()

        val exported = LinkedHashMap<String, Any?>()
        for (moduleStmt in parsed.statements) {
            when (moduleStmt) {
                is FunctionDeclStmt -> userFunctions[moduleStmt.name] = moduleStmt
                is AsyncFunctionDeclStmt -> {
                    userFunctions[moduleStmt.name] = FunctionDeclStmt(moduleStmt.name, moduleStmt.params, moduleStmt.body)
                    asyncFunctionNames.add(moduleStmt.name)
                }
                is ClassDeclStmt -> classes[moduleStmt.name] = defineClass(moduleStmt, scope.root(), context)
                else -> if (!alreadyImported) execute(moduleStmt, scope.root(), context)
            }
        }
        for (moduleStmt in parsed.statements) {
            val name = when (moduleStmt) {
                is FunctionDeclStmt -> moduleStmt.name
                is AsyncFunctionDeclStmt -> moduleStmt.name
                is ClassDeclStmt -> moduleStmt.name
                is VarDeclStmt -> moduleStmt.name
                else -> null
            } ?: continue
            exported[name] = if (scope.root().has(name)) scope.root().get(name) else null
        }

        when {
            stmt.names != null -> for (name in stmt.names) {
                if (userFunctions.containsKey(name) || classes.containsKey(name)) continue
                if (exported.containsKey(name)) scope.define(name, exported[name])
            }
            stmt.alias != null -> {
                val namespace = LTMap()
                for ((k, v) in exported) namespace.entries[k] = v
                scope.define(stmt.alias, namespace)
            }
            else -> {  }
        }
    }

    private fun executeAssign(stmt: AssignStmt, scope: Scope, context: ExecutionContext) {
        val newValue: Any? = if (stmt.op == AssignOp.ASSIGN) {
            evaluate(stmt.value, scope, context)
        } else {
            val current = evaluate(stmt.target, scope, context)
            val rhs = evaluate(stmt.value, scope, context)
            applyArith(stmt.op, current, rhs)
        }

        when (val target = stmt.target) {
            is IdentifierExpr -> scope.assign(target.name, newValue)
            is PropertyAccessExpr -> {
                val instance = evaluate(target.target, scope, context)
                setProperty(instance, target.property, newValue, context, target.target)
            }
            is IndexAccessExpr -> {
                val collection = evaluate(target.target, scope, context)
                val index = evaluate(target.index, scope, context)
                setIndex(collection, index, newValue)
            }
            else -> throw RuntimeError("Invalid assignment target")
        }
    }

    private fun applyArith(op: AssignOp, left: Any?, right: Any?): Any? = when (op) {
        AssignOp.PLUS -> binaryAdd(left, right)
        AssignOp.MINUS -> numOp(left, right) { a, b -> a - b }
        AssignOp.STAR -> numOp(left, right) { a, b -> a * b }
        AssignOp.SLASH -> numOp(left, right) { a, b -> a / b }
        AssignOp.PERCENT -> numOp(left, right) { a, b -> a % b }
        AssignOp.DOUBLE_STAR -> numOp(left, right) { a, b -> Math.pow(a, b) }
        AssignOp.AMP -> toLong(left) and toLong(right)
        AssignOp.PIPE -> toLong(left) or toLong(right)
        AssignOp.CARET -> toLong(left) xor toLong(right)
        AssignOp.ASSIGN -> right
    }

    fun evaluate(expr: Expr, scope: Scope, context: ExecutionContext): Any? {
        try {
            return evaluateInner(expr, scope, context)
        } catch (e: RuntimeError) {
            throw e.withPosition(expr.line, expr.column)
        }
    }

    private fun evaluateInner(expr: Expr, scope: Scope, context: ExecutionContext): Any? {
        return when (expr) {
            is LiteralExpr -> expr.value
            is InterpolatedStringExpr -> {
                val sb = StringBuilder()
                for (part in expr.parts) {
                    sb.append(
                        if (part is LiteralExpr && part.value is String) part.value
                        else stringify(evaluate(part, scope, context))
                    )
                }
                sb.toString()
            }
            is IdentifierExpr -> {
                if (scope.has(expr.name)) scope.get(expr.name)
                else if (userFunctions.containsKey(expr.name) || asyncFunctionNames.contains(expr.name) || registry.hasGlobalFunction(expr.name)) expr.name
                else if (classes.containsKey(expr.name)) classes[expr.name]
                else throw RuntimeError("Undefined variable '${expr.name}'")
            }
            is EventRefExpr -> EventHandle(context)
            is ArrayExpr -> LTArray(
                evaluateArgs(expr.elements, List(expr.elements.size) { null }, null, scope, context).toMutableList()
            )
            is MapExpr -> {
                val map = LTMap()
                for ((k, v) in expr.entries) {
                    map.entries[evaluate(k, scope, context)] = evaluate(v, scope, context)
                }
                map
            }
            is PropertyAccessExpr -> {
                val target = evaluate(expr.target, scope, context)
                getProperty(target, expr.property, context, expr.target)
            }
            is IndexAccessExpr -> {
                val target = evaluate(expr.target, scope, context)
                val index = evaluate(expr.index, scope, context)
                getIndex(target, index, context)
            }
            is CallExpr -> evaluateCall(expr, scope, context)
            is MethodCallExpr -> evaluateMethodCall(expr, scope, context)
            is UnaryExpr -> {
                val value = evaluate(expr.operand, scope, context)
                when (expr.op) {
                    UnaryOp.NOT -> !truthy(value)
                    UnaryOp.NEGATE -> numOp(value, null) { a, _ -> -a }
                    UnaryOp.PLUS -> numOp(value, null) { a, _ -> a }
                    UnaryOp.BIT_NOT -> toLong(value).inv()
                }
            }
            is BinaryExpr -> evaluateBinary(expr, scope, context)
            is IsExpr -> {
                val value = evaluate(expr.value, scope, context)
                val result = if (value is LTInstance) {
                    val targetClass = classes[expr.typeName]
                    targetClass != null && value.ltClass.isSubclass(targetClass)
                } else {
                    resolveTypeName(value) == expr.typeName
                }
                if (expr.negated) !result else result
            }
            is ExistsExpr -> {
                val key = evaluate(expr.key, scope, context)
                when (val collection = evaluate(expr.collection, scope, context)) {
                    is LTMap -> collection.entries.containsKey(key)
                    is LTArray -> collection.items.contains(key)
                    is LTSet -> collection.items.contains(key)
                    is LTTuple -> collection.items.contains(key)
                    is String -> collection.contains(key.toString())
                    else -> false
                }
            }
            is ThisExpr -> {
                if (scope.has("this")) scope.get("this")
                else throw RuntimeError("'this' can only be used inside a method")
            }
            is SuperExpr -> {
                if (scope.has("this")) scope.get("this")
                else throw RuntimeError("'super' can only be used inside a method")
            }
            is LambdaExpr -> LTLambda(expr.params, expr.body, scope)
            is NewExpr -> {
                val ltClass = classes[expr.className] ?: throw RuntimeError("Unknown class '${expr.className}'")
                val args = evaluateArgs(expr.args, List(expr.args.size) { null }, null, scope, context)
                instantiate(ltClass, args, context)
            }
            is AwaitExpr -> {
                when (val value = evaluate(expr.value, scope, context)) {
                    is LTFuture -> value.awaitBlocking()
                    else -> value
                }
            }
            is TernaryExpr -> {
                if (truthy(evaluate(expr.condition, scope, context))) evaluate(expr.thenExpr, scope, context)
                else evaluate(expr.elseExpr, scope, context)
            }
            is RangeExpr -> {
                val start = toLong(evaluate(expr.start, scope, context))
                val end = toLong(evaluate(expr.end, scope, context))
                val step = expr.step?.let { toLong(evaluate(it, scope, context)) } ?: 1L
                val items = mutableListOf<Any?>()
                if (step > 0) {
                    var i = start
                    while (if (expr.inclusive) i <= end else i < end) {
                        items.add(i)
                        i += step
                    }
                } else if (step < 0) {
                    var i = start
                    while (if (expr.inclusive) i >= end else i > end) {
                        items.add(i)
                        i += step
                    }
                }
                LTArray(items)
            }
            is SpreadExpr -> evaluate(expr.target, scope, context)
            is SliceExpr -> evaluateSlice(expr, scope, context)
            is SafeNavigationExpr -> {
                val target = evaluate(expr.target, scope, context)
                if (target == null) null else getProperty(target, expr.property, context, expr.target)
            }
            is SafeMethodCallExpr -> {
                val target = evaluate(expr.target, scope, context)
                if (target == null) null
                else evaluateMethodCall(MethodCallExpr(expr.target, expr.method, expr.args), scope, context)
            }
            is SetLiteralExpr -> LTSet(
                LinkedHashSet(evaluateArgs(expr.items, List(expr.items.size) { null }, null, scope, context))
            )
            is TupleExpr -> LTTuple(
                evaluateArgs(expr.items, List(expr.items.size) { null }, null, scope, context)
            )
        }
    }

    private fun evaluateSlice(expr: SliceExpr, scope: Scope, context: ExecutionContext): Any? {
        val target = evaluate(expr.target, scope, context)
        val step = expr.step?.let { toLong(evaluate(it, scope, context)).toInt() } ?: 1
        if (step == 0) throw RuntimeError("Slice step cannot be zero")

        fun <T> sliceList(items: List<T>): List<T> {
            val size = items.size
            var start = expr.start?.let { toLong(evaluate(it, scope, context)).toInt() } ?: if (step > 0) 0 else size - 1
            var end = expr.end?.let { toLong(evaluate(it, scope, context)).toInt() } ?: if (step > 0) size else -1
            if (start < 0) start += size
            if (end < 0 && expr.end != null) end += size
            val result = mutableListOf<T>()
            if (step > 0) {
                var i = start.coerceIn(0, size)
                val e = end.coerceIn(0, size)
                while (i < e) {
                    result.add(items[i])
                    i += step
                }
            } else {
                var i = start.coerceIn(-1, size - 1)
                val e = if (expr.end != null) end.coerceIn(-1, size - 1) else -1
                while (i > e) {
                    result.add(items[i])
                    i += step
                }
            }
            return result
        }

        return when (target) {
            is LTArray -> LTArray(sliceList(target.items).toMutableList())
            is LTTuple -> LTTuple(sliceList(target.items))
            is String -> sliceList(target.toList()).joinToString("")
            else -> throw RuntimeError("Cannot slice a value of type ${target?.javaClass?.simpleName ?: "null"}")
        }
    }

    private fun instantiate(ltClass: LTClass, args: List<Any?>, context: ExecutionContext): LTInstance {
        if (ltClass.isAbstract) throw RuntimeError("Cannot instantiate abstract class '${ltClass.name}'")
        if (ltClass.isInterface) throw RuntimeError("Cannot instantiate interface '${ltClass.name}'")
        val instance = LTInstance(ltClass)
        initializeInstanceFields(instance, ltClass, context)
        val ctor = ltClass.findMethod("constructor") ?: ltClass.findMethod("init")
        if (ctor != null) {
            val (methodDecl, ownerClass) = ctor
            invokeMethod(instance, ownerClass, methodDecl, args, context)
        }
        return instance
    }

    private fun initializeInstanceFields(instance: LTInstance, ltClass: LTClass, context: ExecutionContext) {
        ltClass.superclass?.let { initializeInstanceFields(instance, it, context) }
        val fieldScope = ltClass.staticScope.child()
        fieldScope.define("this", instance)
        for (field in ltClass.fields) {
            if (!field.isStatic) {
                instance.fields[field.name] = field.initializer?.let { evaluate(it, fieldScope, context) }
            }
        }
    }

    private fun invokeMethod(instance: LTInstance, ownerClass: LTClass, methodDecl: MethodDeclStmt, args: List<Any?>, context: ExecutionContext): Any? {
        val methodScope = ownerClass.staticScope.child()
        methodScope.define("this", instance)
        methodScope.define("__class__", ownerClass)
        bindParams(methodDecl.params, args, methodScope, context, "Method '${ownerClass.name}.${methodDecl.name}'")
        context.guard.enterCall()
        return try {
            executeBlock(methodDecl.body, methodScope, context)
            null
        } catch (r: ControlSignal.Return) {
            r.value
        } catch (e: RuntimeError) {
            throw e.withFrame(StackFrame("${ownerClass.name}.${methodDecl.name}()", methodDecl.line, methodDecl.column))
        } finally {
            context.guard.exitCall()
        }
    }

    private fun evaluateCall(expr: CallExpr, scope: Scope, context: ExecutionContext): Any? {
        val callee = expr.callee

        if (callee is IdentifierExpr) {
            if (asyncFunctionNames.contains(callee.name)) {
                val args = evaluateArgs(expr.args, expr.argNames, null, scope, context)
                return callAsyncUserFunction(callee.name, args, context)
            }
            if (userFunctions.containsKey(callee.name)) {
                val decl = userFunctions[callee.name]!!
                val args = evaluateArgs(expr.args, expr.argNames, decl.params, scope, context)
                return callUserFunction(callee.name, args, context)
            }
            if (!scope.has(callee.name)) {
                val native = registry.globalFunction(callee.name)
                if (native != null) {
                    if (registry.acceptsNamedArgs(callee.name) && expr.argNames.any { it != null }) {
                        val positionalIdx = expr.args.indices.filter { expr.argNames[it] == null }
                        val positional = evaluateArgs(
                            positionalIdx.map { expr.args[it] }, positionalIdx.map { null }, null, scope, context
                        )
                        val named = LinkedHashMap<String, Any?>()
                        for (i in expr.args.indices) {
                            val argName = expr.argNames[i] ?: continue
                            named[argName] = evaluate(expr.args[i], scope, context)
                        }
                        return native(context, positional + NamedArgs(named))
                    }
                    val args = evaluateArgs(expr.args, expr.argNames, null, scope, context)
                    return native(context, args)
                }
            }
        }

        val calleeValue = evaluate(callee, scope, context)
        val params = when (calleeValue) {
            is LTLambda -> calleeValue.params
            is BoundMethod -> calleeValue.methodDecl.params
            else -> null
        }
        val args = evaluateArgs(expr.args, expr.argNames, params, scope, context)
        return callValue(calleeValue, args, context)
    }

    fun callValue(calleeValue: Any?, args: List<Any?>, context: ExecutionContext): Any? {
        return when (calleeValue) {
            is LTLambda -> callLambda(calleeValue, args, context)
            is BoundMethod -> invokeMethod(calleeValue.instance, calleeValue.ownerClass, calleeValue.methodDecl, args, context)
            is String -> {

                if (asyncFunctionNames.contains(calleeValue)) callAsyncUserFunction(calleeValue, args, context)
                else if (userFunctions.containsKey(calleeValue)) callUserFunction(calleeValue, args, context)
                else registry.globalFunction(calleeValue)?.invoke(context, args)
                    ?: throw RuntimeError("'$calleeValue' is not callable")
            }
            else -> throw RuntimeError("Value is not callable")
        }
    }

    private fun callLambda(lambda: LTLambda, args: List<Any?>, context: ExecutionContext): Any? {
        val callScope = lambda.closure.child()
        bindParams(lambda.params, args, callScope, context, "This lambda")
        context.guard.enterCall()
        return try {
            executeBlock(lambda.body, callScope, context)
            null
        } catch (r: ControlSignal.Return) {
            r.value
        } catch (e: RuntimeError) {
            throw e.withFrame(StackFrame("<lambda>", lambda.body.firstOrNull()?.line ?: 0, lambda.body.firstOrNull()?.column ?: 0))
        } finally {
            context.guard.exitCall()
        }
    }

    private fun callAsyncUserFunction(name: String, args: List<Any?>, context: ExecutionContext): LTFuture {
        val future = LTFuture()
        val asyncContext = ExecutionContext(
            globalScope = context.globalScope,
            registry = context.registry,
            userFunctionInvoker = context.userFunctionInvoker,
            valueInvoker = context.valueInvoker,
            guard = ExecutionGuard(),
            scriptDirectory = context.scriptDirectory
        )
        Thread {
            try {
                future.complete(callUserFunction(name, args, asyncContext))
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }.apply { isDaemon = true }.start()
        return future
    }

    private fun evaluateMethodCall(expr: MethodCallExpr, scope: Scope, context: ExecutionContext): Any? {
        if (expr.target is SuperExpr) {
            val instance = (if (scope.has("this")) scope.get("this") else null) as? LTInstance
                ?: throw RuntimeError("'super' can only be used inside a method")
            val currentClass = (if (scope.has("__class__")) scope.get("__class__") else null) as? LTClass
                ?: throw RuntimeError("'super' can only be used inside a method")
            val superclass = currentClass.superclass ?: throw RuntimeError("'${currentClass.name}' has no superclass")
            val (methodDecl, ownerClass) = superclass.findMethod(expr.method)
                ?: throw RuntimeError("No method '${expr.method}' on superclass '${superclass.name}'")
            val args = evaluateArgs(expr.args, expr.argNames, methodDecl.params, scope, context)
            return invokeMethod(instance, ownerClass, methodDecl, args, context)
        }

        val target = evaluate(expr.target, scope, context)

        if (target is LTInstance) {
            val (methodDecl, ownerClass) = target.ltClass.findMethod(expr.method)
                ?: throw RuntimeError("No method '${expr.method}' on class '${target.ltClass.name}'")
            if (methodDecl.visibility != Visibility.PUBLIC && expr.target !is ThisExpr) {
                throw RuntimeError("Method '${expr.method}' on class '${target.ltClass.name}' is not public")
            }
            val args = evaluateArgs(expr.args, expr.argNames, methodDecl.params, scope, context)
            return invokeMethod(target, ownerClass, methodDecl, args, context)
        }
        if (target is LTLambda) {
            throw RuntimeError("Lambdas are not callable with '.${expr.method}(...)'; call them directly")
        }

        val args = evaluateArgs(expr.args, expr.argNames, null, scope, context)

        when (target) {
            is EventHandle -> {
                if (expr.method == "cancel") {
                    context.cancelEvent()
                    return null
                }
            }
            is LTArray -> builtinArrayMethod(target, expr.method, args)?.let { return it.value }
            is LTMap -> builtinMapMethod(target, expr.method, args)?.let { return it.value }
            is String -> builtinStringMethod(target, expr.method, args)?.let { return it.value }
            is LTSet -> builtinSetMethod(target, expr.method, args)?.let { return it.value }
            is LTTuple -> builtinTupleMethod(target, expr.method, args)?.let { return it.value }
        }

        if (target == null) {
            throw RuntimeError("Cannot call '${expr.method}()' on '${describe(expr.target)}' because it is null")
        }
        val typeName = resolveTypeName(target)
        val handler = typeName?.let { registry.type(it) }
            ?: throw RuntimeError("No method '${expr.method}' on type '${typeName ?: target.javaClass.simpleName}'")
        val rawInstance = unwrap(target)
        val result = handler.invokeMethod(expr.method, args.size, context, rawInstance, args)
        return toLTValue(result)
    }

    private fun evaluateBinary(expr: BinaryExpr, scope: Scope, context: ExecutionContext): Any? {
        if (expr.op == BinaryOp.AND) {
            val left = evaluate(expr.left, scope, context)
            return if (!truthy(left)) false else truthy(evaluate(expr.right, scope, context))
        }
        if (expr.op == BinaryOp.OR) {
            val left = evaluate(expr.left, scope, context)
            return if (truthy(left)) true else truthy(evaluate(expr.right, scope, context))
        }
        if (expr.op == BinaryOp.NULL_COALESCE) {
            val left = evaluate(expr.left, scope, context)
            return if (left != null) left else evaluate(expr.right, scope, context)
        }

        val left = evaluate(expr.left, scope, context)
        val right = evaluate(expr.right, scope, context)

        return when (expr.op) {
            BinaryOp.ADD -> binaryAdd(left, right)
            BinaryOp.SUB -> numOp(left, right) { a, b -> a - b }
            BinaryOp.MUL -> numOp(left, right) { a, b -> a * b }
            BinaryOp.DIV -> numOp(left, right) { a, b -> a / b }
            BinaryOp.MOD -> numOp(left, right) { a, b -> a % b }
            BinaryOp.FLOOR_DIV -> numOp(left, right) { a, b -> Math.floor(a / b) }
            BinaryOp.POWER -> numOp(left, right) { a, b -> Math.pow(a, b) }
            BinaryOp.EQ -> valuesEqual(left, right)
            BinaryOp.NEQ -> !valuesEqual(left, right)
            BinaryOp.LT -> compareNumbers(left, right) < 0
            BinaryOp.GT -> compareNumbers(left, right) > 0
            BinaryOp.LTE -> compareNumbers(left, right) <= 0
            BinaryOp.GTE -> compareNumbers(left, right) >= 0
            BinaryOp.IN -> membershipTest(left, right)
            BinaryOp.NOT_IN -> !membershipTest(left, right)
            BinaryOp.IS_NOT -> !valuesEqual(left, right)
            BinaryOp.BIT_AND -> toLong(left) and toLong(right)
            BinaryOp.BIT_OR -> toLong(left) or toLong(right)
            BinaryOp.BIT_XOR -> toLong(left) xor toLong(right)
            BinaryOp.SHL -> toLong(left) shl toLong(right).toInt()
            BinaryOp.SHR -> toLong(left) shr toLong(right).toInt()
            BinaryOp.NULL_COALESCE -> throw IllegalStateException("handled above")
            BinaryOp.AND, BinaryOp.OR -> throw IllegalStateException("handled above")
        }
    }

    private fun membershipTest(needle: Any?, haystack: Any?): Boolean = when (haystack) {
        is LTArray -> haystack.items.any { valuesEqual(it, needle) }
        is LTSet -> haystack.items.any { valuesEqual(it, needle) }
        is LTTuple -> haystack.items.any { valuesEqual(it, needle) }
        is LTMap -> haystack.entries.keys.any { valuesEqual(it, needle) }
        is String -> needle is String && haystack.contains(needle)
        else -> throw RuntimeError("'in' cannot be used with ${haystack?.javaClass?.simpleName ?: "null"}")
    }

    private fun getProperty(target: Any?, name: String, context: ExecutionContext, sourceExpr: Expr? = null): Any? {
        if (target is EventHandle) {
            return when (name) {
                "cancelled", "isCancelled" -> context.eventCancelled
                else -> throw RuntimeError("Event object has no property '$name'; did you mean to call event.cancel()?")
            }
        }
        if (target is LTMap) {
            return target.entries[name]
        }
        if (target is LTInstance) {
            if (target.fields.containsKey(name)) return target.fields[name]
            target.ltClass.findMethod(name)?.let { return BoundMethod(target, it.second, it.first) }
            throw RuntimeError("No field or method '$name' on class '${target.ltClass.name}'")
        }
        if (target == null) {
            val where = sourceExpr?.let { describe(it) } ?: "value"
            throw RuntimeError("Cannot read property '$name' of '$where' because it is null")
        }
        val typeName = resolveTypeName(target) ?: throw RuntimeError("Cannot read property '$name' of ${target.javaClass.simpleName}")
        val handler = registry.type(typeName) ?: throw RuntimeError("Unknown type '$typeName'")
        val directGetter = handler.findProperty(name)
        if (directGetter != null) {
            return toLTValue(directGetter.get(context, unwrap(target)))
        }
        if (handler.hasMethod(name)) {
            throw RuntimeError("'$name' is a method on type '$typeName'; did you mean '$name()'?")
        }
        val (ownerHandler, ownerTypeName) = handler.findPropertyWithCoercion(name)
            ?: throw RuntimeError("No property '$name' on type '$typeName'")
        val coercedInstance = com.ltlang.api.TypeCoercion.coerce(unwrap(target), ownerTypeName)
            ?: throw RuntimeError("No property '$name' on type '$typeName'")
        val getter = ownerHandler.findProperty(name)!!
        return toLTValue(getter.get(context, coercedInstance))
    }

    private fun setProperty(target: Any?, name: String, value: Any?, context: ExecutionContext, sourceExpr: Expr? = null) {
        if (target is LTMap) {
            target.entries[name] = value
            return
        }
        if (target is LTInstance) {
            target.fields[name] = value
            return
        }
        if (target == null) {
            val where = sourceExpr?.let { describe(it) } ?: "value"
            throw RuntimeError("Cannot set property '$name' of '$where' because it is null")
        }
        val typeName = resolveTypeName(target) ?: throw RuntimeError("Cannot set property '$name' of ${target.javaClass.simpleName}")
        val handler = registry.type(typeName) ?: throw RuntimeError("Unknown type '$typeName'")
        val setter = handler.findSetter(name)
            ?: throw RuntimeError("Property '$name' on type '$typeName' is not settable")
        setter.set(context, unwrap(target), value)
    }

    private fun getIndex(target: Any?, index: Any?, context: ExecutionContext): Any? = when (target) {
        is LTArray -> {
            val i = (index as? Number)?.toInt() ?: throw RuntimeError("Array index must be a number")
            target.items.getOrNull(i) ?: throw RuntimeError("Array index out of bounds: $i")
        }
        is LTMap -> target.entries[index]
        is LTTuple -> {
            val i = (index as? Number)?.toInt() ?: throw RuntimeError("Tuple index must be a number")
            target.items.getOrNull(i) ?: throw RuntimeError("Tuple index out of bounds: $i")
        }
        is String -> {
            val i = (index as? Number)?.toInt() ?: throw RuntimeError("String index must be a number")
            target.getOrNull(i)?.toString() ?: throw RuntimeError("String index out of bounds: $i")
        }
        is WrappedObject -> {
            val delegateArray = indexableDelegate(target, context)
                ?: throw RuntimeError("Value is not indexable")
            val i = (index as? Number)?.toInt() ?: throw RuntimeError("Array index must be a number")
            delegateArray.items.getOrNull(i) ?: throw RuntimeError("Array index out of bounds: $i")
        }
        else -> throw RuntimeError("Value is not indexable")
    }

    private fun indexableDelegate(target: WrappedObject, context: ExecutionContext): LTArray? {
        val handler = registry.type(target.typeName) ?: return null
        val getter = handler.findProperty("arguments") ?: return null
        return getter.get(context, target.handle) as? LTArray
    }

    private fun setIndex(target: Any?, index: Any?, value: Any?) {
        when (target) {
            is LTArray -> {
                val i = (index as? Number)?.toInt() ?: throw RuntimeError("Array index must be a number")
                if (i < 0 || i >= target.items.size) throw RuntimeError("Array index out of bounds: $i")
                target.items[i] = value
            }
            is LTMap -> target.entries[index] = value
            else -> throw RuntimeError("Value does not support index assignment")
        }
    }

    private fun resolveTypeName(target: Any?): String? {
        if (target == null) return null
        if (target is WrappedObject) return target.typeName
        if (target is LTInstance) return target.ltClass.name
        if (target is LTSet) return "Set"
        if (target is LTTuple) return "Tuple"
        if (target is LTEnumValue) return target.enumType.name
        return registry.resolveTypeName(target)
    }

    private fun unwrap(target: Any?): Any = when (target) {
        is WrappedObject -> target.handle
        else -> target!!
    }

    private fun describe(expr: Expr): String = when (expr) {
        is IdentifierExpr -> expr.name
        else -> "<expression>"
    }

    private class BuiltinResult(val value: Any?)

    private fun builtinArrayMethod(arr: LTArray, name: String, args: List<Any?>): BuiltinResult? {
        return when (name) {
            "append", "add", "push" -> { arr.items.add(args[0]); BuiltinResult(null) }
            "remove" -> { arr.items.remove(args[0]); BuiltinResult(null) }
            "removeAt" -> { BuiltinResult(arr.items.removeAt((args[0] as Number).toInt())) }
            "contains" -> BuiltinResult(arr.items.contains(args[0]))
            "size", "length" -> BuiltinResult(arr.items.size.toLong())
            "get" -> BuiltinResult(arr.items.getOrNull((args[0] as Number).toInt()))
            "clear" -> { arr.items.clear(); BuiltinResult(null) }
            "join" -> BuiltinResult(arr.items.joinToString(args.getOrNull(0) as? String ?: ""))
            else -> null
        }
    }

    private fun builtinMapMethod(map: LTMap, name: String, args: List<Any?>): BuiltinResult? {
        return when (name) {
            "get" -> BuiltinResult(map.entries[args[0]])
            "put", "set" -> { map.entries[args[0]] = args[1]; BuiltinResult(null) }
            "containsKey", "has" -> BuiltinResult(map.entries.containsKey(args[0]))
            "remove" -> BuiltinResult(map.entries.remove(args[0]))
            "keys" -> BuiltinResult(LTArray(map.entries.keys.toMutableList()))
            "values" -> BuiltinResult(LTArray(map.entries.values.toMutableList()))
            "size" -> BuiltinResult(map.entries.size.toLong())
            else -> null
        }
    }

    private fun builtinStringMethod(str: String, name: String, args: List<Any?>): BuiltinResult? {
        return when (name) {
            "length" -> BuiltinResult(str.length.toLong())
            "toUpperCase", "upper" -> BuiltinResult(str.uppercase())
            "toLowerCase", "lower" -> BuiltinResult(str.lowercase())
            "trim" -> BuiltinResult(str.trim())
            "contains" -> BuiltinResult(str.contains(args[0] as String))
            "startsWith" -> BuiltinResult(str.startsWith(args[0] as String))
            "endsWith" -> BuiltinResult(str.endsWith(args[0] as String))
            "split" -> BuiltinResult(LTArray(str.split(args[0] as String).toMutableList<Any?>()))
            "replace" -> BuiltinResult(str.replace(args[0] as String, args[1] as String))
            "substring" -> BuiltinResult(
                if (args.size >= 2) str.substring((args[0] as Number).toInt(), (args[1] as Number).toInt())
                else str.substring((args[0] as Number).toInt())
            )
            "charAt" -> BuiltinResult(str.getOrNull((args[0] as Number).toInt())?.toString() ?: "")
            "indexOf" -> BuiltinResult(str.indexOf(args[0] as String).toLong())
            else -> null
        }
    }

    private fun builtinSetMethod(set: LTSet, name: String, args: List<Any?>): BuiltinResult? {
        return when (name) {
            "add" -> BuiltinResult(set.items.add(args[0]))
            "remove" -> BuiltinResult(set.items.remove(args[0]))
            "contains" -> BuiltinResult(set.items.contains(args[0]))
            "size", "length" -> BuiltinResult(set.items.size.toLong())
            "clear" -> { set.items.clear(); BuiltinResult(null) }
            "toArray", "toList" -> BuiltinResult(LTArray(set.items.toMutableList()))
            "union" -> BuiltinResult(LTSet(LinkedHashSet(set.items).also { it.addAll((args[0] as LTSet).items) }))
            "intersect" -> BuiltinResult(LTSet(LinkedHashSet(set.items.filter { (args[0] as LTSet).items.contains(it) })))
            "subtract" -> BuiltinResult(LTSet(LinkedHashSet(set.items.filterNot { (args[0] as LTSet).items.contains(it) })))
            else -> null
        }
    }

    private fun builtinTupleMethod(tuple: LTTuple, name: String, args: List<Any?>): BuiltinResult? {
        return when (name) {
            "get" -> BuiltinResult(tuple.items.getOrNull((args[0] as Number).toInt()))
            "size", "length" -> BuiltinResult(tuple.items.size.toLong())
            "contains" -> BuiltinResult(tuple.items.contains(args[0]))
            "toArray", "toList" -> BuiltinResult(LTArray(tuple.items.toMutableList()))
            else -> null
        }
    }
}

class EventHandle(val context: ExecutionContext)

fun truthy(value: Any?): Boolean = when (value) {
    null -> false
    is Boolean -> value
    is Number -> value.toDouble() != 0.0
    is String -> value.isNotEmpty()
    is LTArray -> value.items.isNotEmpty()
    is LTMap -> value.entries.isNotEmpty()
    is LTSet -> value.items.isNotEmpty()
    is LTTuple -> value.items.isNotEmpty()
    else -> true
}

fun valuesEqual(a: Any?, b: Any?): Boolean {
    if (a is Number && b is Number) return a.toDouble() == b.toDouble()
    return a == b
}

private fun binaryAdd(left: Any?, right: Any?): Any? {
    if (left is String || right is String) return stringify(left) + stringify(right)
    return numOp(left, right) { a, b -> a + b }
}

private fun numOp(left: Any?, right: Any?, op: (Double, Double) -> Double): Any {
    val a = toDouble(left)
    val b = if (right != null) toDouble(right) else 0.0
    val result = op(a, b)
    return if (left is Long && (right == null || right is Long) && result == Math.floor(result)) {
        result.toLong()
    } else {
        result
    }
}

private fun compareNumbers(left: Any?, right: Any?): Int = toDouble(left).compareTo(toDouble(right))

private fun toDouble(value: Any?): Double = when (value) {
    is Number -> value.toDouble()
    else -> throw RuntimeError("Expected a number, got ${value?.javaClass?.simpleName ?: "null"}")
}

private fun toLong(value: Any?): Long = when (value) {
    is Number -> value.toLong()
    else -> throw RuntimeError("Expected an integer, got ${value?.javaClass?.simpleName ?: "null"}")
}

fun toLTValue(value: Any?): Any? = when (value) {
    null -> null
    is LTArray, is LTMap, is LTSet, is LTTuple, is LTEnum, is LTEnumValue, is com.ltlang.api.WrappedObject -> value
    is Boolean, is String, is Long, is Int, is Double, is Float, is Short, is Byte -> normalizeNumber(value)
    is LTLambda, is BoundMethod, is LTClass, is LTInstance, is LTFuture -> value
    is Map<*, *> -> {
        val map = LTMap()
        for ((k, v) in value) map.entries[toLTValue(k)] = toLTValue(v)
        map
    }
    is Collection<*> -> LTArray(value.map { toLTValue(it) }.toMutableList())
    is Array<*> -> LTArray(value.map { toLTValue(it) }.toMutableList())
    is Enum<*> -> value.name
    else -> {
        val typeName = com.ltlang.api.LTLangRegistry.resolveTypeName(value)
        if (typeName != null) com.ltlang.api.WrappedObject(typeName, value) else value
    }
}

private fun normalizeNumber(value: Any?): Any? = when (value) {
    is Int -> value.toLong()
    is Short -> value.toLong()
    is Byte -> value.toLong()
    is Float -> value.toDouble()
    else -> value
}

fun stringify(value: Any?): String = when (value) {
    null -> "null"
    is Long -> value.toString()
    is Double -> if (value == Math.floor(value) && !value.isInfinite()) value.toLong().toString() else value.toString()
    is LTArray -> "[" + value.items.joinToString(", ") { stringify(it) } + "]"
    is LTMap -> "{" + value.entries.entries.joinToString(", ") { "${stringify(it.key)}: ${stringify(it.value)}" } + "}"
    is LTSet -> "{" + value.items.joinToString(", ") { stringify(it) } + "}"
    is LTTuple -> "(" + value.items.joinToString(", ") { stringify(it) } + ")"
    is LTEnumValue -> value.toString()
    else -> value.toString()
}
