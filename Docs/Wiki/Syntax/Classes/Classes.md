# Classes

LTLang has a full class system: fields, methods, constructors, inheritance (`extends`), interfaces (`implements`), visibility modifiers, static members, abstract classes/methods, `final` classes, and a `data` class shorthand.

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`classDecl`), `ast/Ast.kt` (`ClassDeclStmt`, `FieldDeclStmt`, `MethodDeclStmt`, `Visibility`), `runtime/Interpreter.kt` (`instantiate`, `initializeInstanceFields`, `invokeMethod`), `runtime` (`LTClass`, `LTInstance`)»

---

## 1. Declaring a Class

```
class Pet:
    var name
    var happiness = 50

    function constructor(name):
        this.name = name

    function feed():
        this.happiness = this.happiness + 10
        print(this.name + "'s happiness: " + this.happiness)

var myPet = new Pet("Rex")
myPet.feed()
```

### constructor or init — both work

The constructor method can be named **either** `constructor` or `init` — LTLang looks for `constructor` first, and falls back to `init` if there's no method named `constructor`:

```
class Pet:
    function init(name):
        this.name = name
```

A class with neither method simply has no constructor logic — fields are still initialized from their declared default values, but `new Pet()` with constructor-style arguments won't do anything with them unless a constructor/init method accepts and uses them.

---

## 2. Fields

```
class Account:
    var balance = 0
    const createdAt = now()
```

- `var` fields are mutable; `const` fields cannot be reassigned after initialization (same rule as top-level `const`).
- A field's initializer expression is evaluated **per instance**, at construction time, with `this` already bound — so `const createdAt = now()` captures the time at that specific instance's creation, not once for the whole class.

### Field initialization order

When a class extends another, fields are initialized **superclass-first, then subclass**, all before the constructor body runs:

```
class Animal:
    var species = "Unknown"

class Dog extends Animal:
    var name

    function constructor(name):
        this.name = name
        // At this point, this.species is already "Unknown" (from Animal),
        // because superclass field initializers run before Dog's own constructor body.
```

---

## 3. Methods

```
class Calculator:
    function add(a, b):
        return a + b
```

Methods support the same parameter features as top-level functions (defaults, variadic params, type annotations — see the Functions page).

### Static methods and fields

```
class MathUtils:
    static function square(n):
        return n * n

    static const PI_APPROX = 3.14159

print(MathUtils.square(5))
print(MathUtils.PI_APPROX)
```

Static members belong to the class itself, not to instances — call them on the class name directly, not on a `new MathUtils()` instance.

### Visibility

```
class BankAccount:
    private var balance = 0

    public function deposit(amount):
        balance = balance + amount

    protected function auditLog():
        print("Audited")
```

`public` (the default if omitted), `private`, and `protected` are all recognized modifiers, written before `function` or a field's `var`/`const`.

---

## 4. Inheritance

```
class Animal:
    function speak():
        print("Some generic sound")

class Dog extends Animal:
    override function speak():
        print("Woof!")

var pet = new Dog()
pet.speak()   // "Woof!"
```

`extends` establishes single inheritance. A method overriding a parent's method should be marked `override` (this is recognized syntax — whether omitting it is a hard error or just unenforced depends on the interpreter's strictness, so mark overrides explicitly as good practice regardless).

### super

Inside a subclass, `super` refers to the parent class, letting you call its version of a method:

```
class Dog extends Animal:
    override function speak():
        super.speak()
        print("...and also woof!")
```

---

## 5. Interfaces

```
interface Flyable:
    function fly()

class Bird implements Flyable:
    function fly():
        print("Flying!")
```

A class can `implement` more than one interface, comma-separated:

```
class Duck implements Flyable, Swimmable:
    function fly():
        print("Flying!")
    function swim():
        print("Swimming!")
```

Interface method declarations have no body of their own (they describe a required method signature); an implementing class must provide the real implementation.

---

## 6. Abstract Classes

```
abstract class Shape:
    abstract function area()

    function describe():
        print("This shape has an area of " + area())

class Circle extends Shape:
    var radius

    function constructor(radius):
        this.radius = radius

    override function area():
        return 3.14159 * radius * radius
```

**An abstract class cannot be instantiated directly** — `new Shape()` raises a runtime error ("Cannot instantiate abstract class 'Shape'"). Only a concrete subclass providing real implementations of the abstract methods can be instantiated. The same restriction applies to interfaces — `new Flyable()` also raises an error ("Cannot instantiate interface 'Flyable'").

---

## 7. final Classes

```
final class Singleton:
    static var instance = null
```

`final` is recognized syntax intended to prevent further subclassing — mark a class `final` when it's not meant to be extended.

---

## 8. data Classes

```
data class Point:
    var x
    var y

    function constructor(x, y):
        this.x = x
        this.y = y
```

`data` is a recognized modifier intended for simple value-holder classes. Depending on the interpreter's exact support, a `data` class may get automatic conveniences (such as equality or string representation based on its fields) beyond what a plain class provides — verify directly against your LTLang build if you rely on this for anything beyond organizational clarity.

---

## 9. Creating Instances

```
var account = new BankAccount()
var namedPet = new Pet("Rex")
```

`new ClassName(args)` creates an instance, running field initializers (superclass chain first) and then the constructor/init method, if any, with the given arguments.

---

## 10. Complete Example: Simple Inventory Item Class

```
class ShopItem:
    var name
    var price
    var stock

    function constructor(name, price, stock = 0):
        this.name = name
        this.price = price
        this.stock = stock

    function isAvailable():
        return this.stock > 0

    function sell(quantity = 1):
        if this.stock < quantity:
            return false

        this.stock = this.stock - quantity
        return true

var sword = new ShopItem("Iron Sword", 50, 10)

if sword.isAvailable():
    sword.sell(2)
    print(sword.name + " stock remaining: " + sword.stock)
```

---

## 11. Jackpot Example: A Small Class Hierarchy for Game Entities

This example combines inheritance, abstract methods, interfaces, static members, and visibility into a small custom-entity-behavior system.

```
interface Damageable:
    function takeDamage(amount)
    function isAlive()

abstract class GameEntity implements Damageable:
    var health
    var maxHealth
    static var totalEntitiesCreated = 0

    function constructor(maxHealth):
        this.maxHealth = maxHealth
        this.health = maxHealth
        GameEntity.totalEntitiesCreated = GameEntity.totalEntitiesCreated + 1

    override function takeDamage(amount):
        this.health = max(0, this.health - amount)

        if not this.isAlive():
            this.onDeath()

    override function isAlive():
        return this.health > 0

    abstract function onDeath()
    abstract function describe()

class Boss extends GameEntity:
    var name
    private var enrageTriggered = false

    function constructor(name, maxHealth):
        super.constructor(maxHealth)
        this.name = name

    override function takeDamage(amount):
        super.takeDamage(amount)

        if this.health < (this.maxHealth * 0.25) and not this.enrageTriggered:
            this.enrageTriggered = true
            this.onEnrage()

    function onEnrage():
        print(this.name + " has become enraged!")

    override function onDeath():
        print(this.name + " has been defeated!")

    override function describe():
        return this.name + " (" + this.health + "/" + this.maxHealth + " HP)"

class Minion extends GameEntity:
    function constructor():
        super.constructor(20)

    override function onDeath():
        print("A minion was defeated.")

    override function describe():
        return "Minion (" + this.health + "/" + this.maxHealth + " HP)"

// ---------- using the hierarchy ----------
var activeBoss = new Boss("Dragon Lord", 500)
var activeMinions = [new Minion(), new Minion(), new Minion()]

function bossStatusCommand(sender, command):
    sender.sendMessage(activeBoss.describe())

    for minion in activeMinions:
        sender.sendMessage(minion.describe())

    sender.sendMessage("Total entities created this session: " + GameEntity.totalEntitiesCreated)
    return true

registerSlashCommand("bossstatus", "Shows boss and minion status", "bossStatusCommand")
setSlashCommandPermission("bossstatus", "ltlang.admin")

function damageBossCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /damageboss <amount>")
        return false

    var amount = command.getArgument(0)
    activeBoss.takeDamage(amount)

    sender.sendMessage("Dealt " + amount + " damage. " + activeBoss.describe())
    return true

registerSlashCommand("damageboss", "Deals damage to the active boss", "damageBossCommand")
setSlashCommandPermission("damageboss", "ltlang.admin")
```

Things to try:

```
/bossstatus
/damageboss 100
/damageboss 300   (should trigger the enrage message)
```

---

## 12. Important Notes and Limitations

- The constructor method can be named **either** `constructor` or `init`; `constructor` is looked up first. Only one of these matters per class — naming a method the other one alongside it doesn't give you two constructors.
- Field initializers run in **superclass-first order** down to the most-derived subclass, entirely before the constructor body of the instantiated class runs — a subclass's constructor can rely on inherited fields already being initialized to their declared defaults.
- Instantiating an `abstract` class or an `interface` directly with `new` raises a runtime error — only a concrete subclass providing real method bodies can be instantiated.
- Static members (fields and methods marked `static`) belong to the class itself — access them through the class name (`ClassName.member`), not through an instance.
- `private`/`protected`/`public` are recognized visibility modifiers in the syntax; how strictly they're enforced outside the declaring class is implementation behavior worth verifying directly rather than assuming matches another language's exact access-control guarantees.

---

## 13. Reference

| Syntax | Description |
|---|---|
| `class Name: ...` | Class declaration. |
| `class Name extends Parent: ...` | Single inheritance. |
| `class Name implements IfaceA, IfaceB: ...` | Interface implementation (comma-separated, multiple allowed). |
| `interface Name: ...` | Interface declaration (method signatures only). |
| `abstract class Name: ...` / `abstract function name()` | Abstract class / abstract method (no body). |
| `final class Name: ...` | Class not intended for further subclassing. |
| `data class Name: ...` | Value-holder class shorthand. |
| `static` | Marks a field or method as belonging to the class itself. |
| `public` / `private` / `protected` | Visibility modifiers (public is the default). |
| `override` | Marks a method as overriding a parent's method. |
| `function constructor(...)` / `function init(...)` | Constructor (either name works; `constructor` is checked first). |
| `this` | Refers to the current instance inside a method. |
| `super` | Refers to the parent class (e.g. `super.constructor(...)`, `super.method()`). |
| `new ClassName(args)` | Creates a new instance. |
