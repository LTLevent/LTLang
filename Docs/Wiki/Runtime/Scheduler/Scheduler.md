# Scheduler

LTLang has two overlapping scheduler systems — a fuller one in GlobalFunctions and a simpler one in SystemAPI — plus the `await`/`LTFuture` mechanism for async operations. This page is a short index clarifying which is which, since both are already fully documented on their own API pages.

«Platform: All hosts
API Type: Runtime Overview (indexed here, fully documented on GlobalFunctions and SystemAPI)
Source: `bridge/GlobalFunctions.kt`, `bridge/SystemApi.kt`»

---

## 1. Two Scheduler Systems

| | GlobalFunctions' Scheduler | SystemAPI's Scheduler |
|---|---|---|
| Functions | `delay`, `repeat`, `runAsync`, `runSync`, `createTask`, `cancelTask`, `getTaskStatus`, `listTasks` | `runAt`, `cancelAll` |
| Events | `on_task_complete`, `on_task_error` | (none specific to this one) |
| Scope | Per-task, individually cancellable by ID | `cancelAll()` cancels every task belonging to the current script at once |
| Blocking wait helper | `wait(ticks)` — guarded against main-thread misuse | (none) |

**These are two separate, independently-implemented scheduling systems** — a task started with one's functions is not visible to or cancellable by the other's. Pick one and stay consistent within a script; GlobalFunctions' system is the fuller-featured of the two (individual task status, async-vs-sync distinction, completion/error events).

```
// GlobalFunctions' system:
var taskId = delay(100, "myFunction")
cancelTask(taskId)

// SystemAPI's system:
var simpleTaskId = runAt("myOtherFunction", 100)
cancelAll()   // cancels every SystemAPI task for this script, not the GlobalFunctions one above
```

---

## 2. await / LTFuture

A third, different async mechanism — not a scheduler in the repeating/delayed-task sense, but a way to wait for one specific asynchronous operation (currently, `httpGetFuture`, documented on SystemAPI) to complete:

```
var future = httpGetFuture("https://example.com")
var result = await future
```

See SystemAPI section 1 and Expressions section 3 for full detail.

---

## 3. StandardLibrary's sleep() — Not a Scheduler

StandardLibrary's `sleep(milliseconds)` genuinely blocks the calling thread and is not part of either scheduler system — it's a raw blocking wait, dangerous on the main thread, and documented fully (with its warning) on StandardLibrary and GlobalFunctions (where the safer, main-thread-guarded `wait(ticks)` alternative lives).

---

## 4. Where to Go

- For "run this once, later" or "run this repeatedly" with full task tracking → GlobalFunctions.
- For a simpler one-off delayed callback, or to cancel everything your script scheduled at once → SystemAPI.
- For waiting on one async HTTP call's result → `await` with `httpGetFuture` (SystemAPI, Expressions).
- Never use StandardLibrary's `sleep()` on the main thread — use `wait()` (GlobalFunctions) instead, which is guarded against exactly that mistake.
