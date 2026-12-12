package com.ltlang.ast

sealed class Node {
    var line: Int = 0
    var column: Int = 0
}

sealed class Expr : Node()

class LiteralExpr(val value: Any?) : Expr()

/**
 * A string literal containing one or more `%expr%` or `{expr}` placeholders.
 * `parts` alternates plain text segments (as LiteralExpr) and embedded
 * expressions to be evaluated and stringified at runtime, in source order.
 */
class InterpolatedStringExpr(val parts: List<Expr>) : Expr()

class IdentifierExpr(val name: String) : Expr()

class EventRefExpr : Expr()

class ArrayExpr(val elements: List<Expr>) : Expr()

class MapExpr(val entries: List<Pair<Expr, Expr>>) : Expr()

class PropertyAccessExpr(val target: Expr, val property: String) : Expr()

class IndexAccessExpr(val target: Expr, val index: Expr) : Expr()

class CallExpr(val callee: Expr, val args: List<Expr>) : Expr()

class MethodCallExpr(val target: Expr, val method: String, val args: List<Expr>) : Expr()

enum class UnaryOp { NEGATE, NOT }

class UnaryExpr(val op: UnaryOp, val operand: Expr) : Expr()

enum class BinaryOp {
    ADD, SUB, MUL, DIV, MOD,
    EQ, NEQ, LT, GT, LTE, GTE,
    AND, OR
}

class BinaryExpr(val op: BinaryOp, val left: Expr, val right: Expr) : Expr()

/** `value is "typeName"` — runtime type check. */
class IsExpr(val value: Expr, val typeName: String) : Expr()

/** `exists key in collection` — membership / existence check. */
class ExistsExpr(val key: Expr, val collection: Expr) : Expr()

/** `this` inside a method body. */
class ThisExpr : Expr()

/** `super.method(args)` or bare `super(args)` inside a method body. */
class SuperExpr : Expr()

/** `lambda(params): expr` or `lambda(params): <indented block>` as a value. */
class LambdaExpr(val params: List<String>, val body: List<Stmt>) : Expr()

/** `new ClassName(args)`. */
class NewExpr(val className: String, val args: List<Expr>) : Expr()

/** `await expr` — awaits a value produced by an async call (see AsyncCallStmt/AwaitExpr semantics in the interpreter). */
class AwaitExpr(val value: Expr) : Expr()

sealed class Stmt : Node()

class ExprStmt(val expr: Expr) : Stmt()

enum class VarKind { LOCAL, CONST, GLOBAL }

class VarDeclStmt(val name: String, val initializer: Expr?, val kind: VarKind = VarKind.LOCAL) : Stmt()

enum class AssignOp { ASSIGN, PLUS, MINUS, STAR, SLASH }

class AssignStmt(val target: Expr, val op: AssignOp, val value: Expr) : Stmt()

class IfBranch(val condition: Expr?, val body: List<Stmt>)

class IfStmt(val branches: List<IfBranch>) : Stmt()

class WhileStmt(val condition: Expr, val body: List<Stmt>) : Stmt()

class ForStmt(val variableName: String, val iterable: Expr, val body: List<Stmt>) : Stmt()

class FunctionDeclStmt(val name: String, val params: List<String>, val body: List<Stmt>) : Stmt()

class ReturnStmt(val value: Expr?) : Stmt()

class BreakStmt : Stmt()

class ContinueStmt : Stmt()

class EventParam(val name: String, val typeName: String?)

class EventDeclStmt(
    val eventName: String,
    val params: List<EventParam>,
    val body: List<Stmt>
) : Stmt()

/** A single `function` declaration inside a `class` body. */
enum class Visibility { PUBLIC, PRIVATE, PROTECTED }

class MethodDeclStmt(
    val name: String,
    val params: List<String>,
    val body: List<Stmt>,
    val isStatic: Boolean = false,
    val visibility: Visibility = Visibility.PUBLIC
) : Node()

/** A single `var`/`const` field declared directly in a `class` body. */
class FieldDeclStmt(
    val name: String,
    val initializer: Expr?,
    val isStatic: Boolean = false,
    val isConst: Boolean = false,
    val visibility: Visibility = Visibility.PUBLIC
) : Node()

class ClassDeclStmt(
    val name: String,
    val superclass: String?,
    val fields: List<FieldDeclStmt>,
    val methods: List<MethodDeclStmt>
) : Stmt()

class TryStmt(
    val tryBody: List<Stmt>,
    val catchParam: String?,
    val catchBody: List<Stmt>?,
    val finallyBody: List<Stmt>?
) : Stmt()

class ThrowStmt(val value: Expr) : Stmt()

class CaseBranch(val value: Expr?, val body: List<Stmt>) // value == null means "default"

class SwitchStmt(val subject: Expr, val cases: List<CaseBranch>) : Stmt()

/** `pass` — a no-op statement, used as a placeholder body. */
class PassStmt : Stmt()

/** `delete target[key]` or `delete target.property` — removes an entry/property. */
class DeleteStmt(val target: Expr) : Stmt()

/** `import "name"` or `import a, b from "name"` — loads another script file by relative path/name. */
class ImportStmt(val moduleName: String, val names: List<String>?, val alias: String?) : Stmt()

/** `async function name(params): <block>` — a function whose body runs on a background thread when called. */
class AsyncFunctionDeclStmt(val name: String, val params: List<String>, val body: List<Stmt>) : Stmt()

class Script(val statements: List<Stmt>)
