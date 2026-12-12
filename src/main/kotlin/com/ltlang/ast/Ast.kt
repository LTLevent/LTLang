package com.ltlang.ast

sealed class Node {
    var line: Int = 0
    var column: Int = 0
}

sealed class Expr : Node()

class LiteralExpr(val value: Any?) : Expr()

class InterpolatedStringExpr(val parts: List<Expr>) : Expr()

class IdentifierExpr(val name: String) : Expr()

class EventRefExpr : Expr()

class ArrayExpr(val elements: List<Expr>) : Expr()

class MapExpr(val entries: List<Pair<Expr, Expr>>) : Expr()

class PropertyAccessExpr(val target: Expr, val property: String) : Expr()

class IndexAccessExpr(val target: Expr, val index: Expr) : Expr()

class CallExpr(val callee: Expr, val args: List<Expr>, val argNames: List<String?> = List(args.size) { null }) : Expr()

class MethodCallExpr(val target: Expr, val method: String, val args: List<Expr>, val argNames: List<String?> = List(args.size) { null }) : Expr()

enum class UnaryOp { NEGATE, NOT, BIT_NOT, PLUS }

class UnaryExpr(val op: UnaryOp, val operand: Expr) : Expr()

enum class BinaryOp {
    ADD, SUB, MUL, DIV, MOD, FLOOR_DIV, POWER,
    EQ, NEQ, LT, GT, LTE, GTE,
    AND, OR,
    IN, NOT_IN, IS_NOT,
    NULL_COALESCE,
    BIT_AND, BIT_OR, BIT_XOR, SHL, SHR
}

class BinaryExpr(val op: BinaryOp, val left: Expr, val right: Expr) : Expr()

class TernaryExpr(val condition: Expr, val thenExpr: Expr, val elseExpr: Expr) : Expr()

class RangeExpr(val start: Expr, val end: Expr, val inclusive: Boolean = true, val step: Expr? = null) : Expr()

class SpreadExpr(val target: Expr) : Expr()

class SliceExpr(val target: Expr, val start: Expr?, val end: Expr?, val step: Expr?) : Expr()

class SafeNavigationExpr(val target: Expr, val property: String) : Expr()

class SafeMethodCallExpr(val target: Expr, val method: String, val args: List<Expr>) : Expr()

class SetLiteralExpr(val items: List<Expr>) : Expr()

class TupleExpr(val items: List<Expr>) : Expr()

class IsExpr(val value: Expr, val typeName: String, val negated: Boolean = false) : Expr()

class ExistsExpr(val key: Expr, val collection: Expr) : Expr()

class ThisExpr : Expr()

class SuperExpr : Expr()

class Param(
    val name: String,
    val defaultValue: Expr? = null,
    val isVararg: Boolean = false,
    val typeName: String? = null
)

fun List<String>.toParams(): List<Param> = map { Param(it) }

class LambdaExpr(val params: List<Param>, val body: List<Stmt>) : Expr()

class NewExpr(val className: String, val args: List<Expr>) : Expr()

class AwaitExpr(val value: Expr) : Expr()

sealed class Stmt : Node()

class ExprStmt(val expr: Expr) : Stmt()

enum class VarKind { LOCAL, CONST, GLOBAL }

class VarDeclStmt(val name: String, val initializer: Expr?, val kind: VarKind = VarKind.LOCAL) : Stmt()

enum class AssignOp { ASSIGN, PLUS, MINUS, STAR, SLASH, PERCENT, DOUBLE_STAR, AMP, PIPE, CARET }

class AssignStmt(val target: Expr, val op: AssignOp, val value: Expr) : Stmt()

class AssertStmt(val condition: Expr, val message: Expr?) : Stmt()

class EnumDeclStmt(val name: String, val constants: List<String>) : Stmt()

class DestructuringDeclStmt(val names: List<String>, val isConst: Boolean, val value: Expr) : Stmt()

class IfBranch(val condition: Expr?, val body: List<Stmt>)

class IfStmt(val branches: List<IfBranch>) : Stmt()

class WhileStmt(val condition: Expr, val body: List<Stmt>) : Stmt()

class ForStmt(val variableName: String, val iterable: Expr, val body: List<Stmt>) : Stmt()

class FunctionDeclStmt(val name: String, val params: List<Param>, val body: List<Stmt>, val returnType: String? = null) : Stmt()

class ReturnStmt(val value: Expr?) : Stmt()

class BreakStmt : Stmt()

class ContinueStmt : Stmt()

class EventParam(val name: String, val typeName: String?)

enum class EventHandlerPriority { LOWEST, LOW, NORMAL, HIGH, HIGHEST, MONITOR }

class EventDeclStmt(
    val eventName: String,
    val params: List<EventParam>,
    val body: List<Stmt>,
    val priority: EventHandlerPriority = EventHandlerPriority.NORMAL,
    val ignoreCancelled: Boolean = false,
    val aliasOf: String? = null
) : Stmt()

enum class Visibility { PUBLIC, PRIVATE, PROTECTED }

class MethodDeclStmt(
    val name: String,
    val params: List<Param>,
    val body: List<Stmt>,
    val isStatic: Boolean = false,
    val visibility: Visibility = Visibility.PUBLIC,
    val isAbstract: Boolean = false,
    val isOverride: Boolean = false
) : Node()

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
    val methods: List<MethodDeclStmt>,
    val interfaces: List<String> = emptyList(),
    val isAbstract: Boolean = false,
    val isInterface: Boolean = false,
    val isData: Boolean = false,
    val isFinal: Boolean = false
) : Stmt()

class TryStmt(
    val tryBody: List<Stmt>,
    val catchParam: String?,
    val catchBody: List<Stmt>?,
    val finallyBody: List<Stmt>?
) : Stmt()

class ThrowStmt(val value: Expr) : Stmt()

class CaseBranch(val value: Expr?, val body: List<Stmt>)

class SwitchStmt(val subject: Expr, val cases: List<CaseBranch>) : Stmt()

class PassStmt : Stmt()

class DeleteStmt(val target: Expr) : Stmt()

class ImportStmt(val moduleName: String, val names: List<String>?, val alias: String?) : Stmt()

class AsyncFunctionDeclStmt(val name: String, val params: List<Param>, val body: List<Stmt>, val returnType: String? = null) : Stmt()

class Script(val statements: List<Stmt>)
