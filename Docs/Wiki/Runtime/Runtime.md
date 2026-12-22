# Runtime

How LTLang actually executes a script under the hood: loading, scoping, error propagation, execution context, and scheduling. These pages go a layer deeper than the Syntax section — useful when you need to understand *why* something behaves a certain way, not just *what* the syntax is.

«Platform: All hosts
API Type: Runtime Internals Overview
Source: `runtime/`, `bridge/ScriptManager.kt`»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| ScriptLifecycle | How a script file loads, runs its top-level code, and what happens on failure |
| Scopes | The parent-chained `Scope` structure behind `var`/`const`/`global` |
| ExecutionContext | What's carried alongside every running piece of code — the current event, the guard, callback invocation |
| ErrorHandling | `try`/`catch`/`finally`, `RuntimeError`'s structure, and what happens to uncaught errors |
| Scheduler | Index comparing GlobalFunctions' and SystemAPI's two scheduler systems, plus `await` |

---

## 2. The Big Picture

Each script file gets its own independent `Interpreter` and root `Scope` (ScriptLifecycle), runs under its own `ExecutionGuard` limiting steps/time/recursion (Loops, ExecutionContext), and any error it produces is either caught locally (`try`/`catch`, ErrorHandling) or isolated and logged without affecting other scripts (ErrorHandling, EventAPI). Scripts only share state with each other deliberately — through `setGlobalVar`/`getGlobalVar` (PlayerDataAPI), files/databases, or `emit()`-based custom events — never through ordinary variable scope.
