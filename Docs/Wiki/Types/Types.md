# Types

LTLang's type system: primitives, collections, custom classes, and the wrapped-object mechanism that bridges to Bukkit/Java.

«Platform: All hosts
API Type: Type System Overview
Source: `runtime/Interpreter.kt`, `api/WrappedObject.kt`, `runtime` (`LTClass`, `LTInstance`)»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| PrimitiveTypes | Numbers (whole vs. decimal), strings (with interpolation), booleans, `null` |
| Collections | Array, map, set, tuple — see the Syntax section's Collections page for full literal syntax and methods |
| CustomTypes | How a script's own `class` declarations are represented at runtime (`LTClass`/`LTInstance`) |
| WrappedObjects | How built-in Bukkit-backed types (`player`, `block`, `item`, etc.) are represented |
| TypeCoercion | Automatic conversion rules and explicit conversion functions |

---

## 2. Quick Orientation

```
print(type(42))              // "int"
print(type(42.5))            // "float"
print(type("hello"))         // "string"
print(type(true))            // "bool"
print(type([1, 2, 3]))       // "array"
print(type({"a": 1}))        // "map"
print(type(null))            // "null"
print(type(getPlayer("Steve")))  // "player" — a wrapped object
print(type(new MyClass()))       // "MyClass" — a custom type's own name
```

Every value in LTLang falls into one of these categories: a primitive (number, string, boolean, `null`), a built-in collection (array, map, set, tuple), a wrapped object (anything Bukkit-backed), or a custom-class instance (anything your own script's `class` declarations produce).
