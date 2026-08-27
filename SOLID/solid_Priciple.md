| POST-READ | Low-Level Design (LLD) | Backend LLD: SOLID Design Principles for Extensible Systems |
|-----------|-------------------------|-----------------------------------------------|

This document consolidates the material covered in the session. Each section states the relevant definition, walks through the design built live in class, and closes with the pitfalls most commonly associated with that concept. The entire session is organized around one running example, a `Bird` class hierarchy, which is deliberately built badly at the start and corrected one principle at a time, so this document follows that same progression rather than treating each principle in isolation.

This session builds directly on Module 1: encapsulation, inheritance, polymorphism, and the practical distinction between inheritance, abstract base classes, and composition, applied earlier to a layered Uber design. That material is assumed and is not re-explained here.

> **A note on Python and compile-time checks.** This document was originally written against a statically compiled language, where several of the fixes below are enforced by the compiler before the program ever runs. Python has no compile step, so those same fixes are enforced in one of two places instead: at **runtime**, as a `TypeError` or `AttributeError`, or **statically by a type checker such as mypy**, which reads your type hints and reports the error before you run anything. Wherever the original material said "won't compile," this version states which of the two applies. Running `mypy` in your project is what restores the guarantee; without it, type hints are documentation only.

---

## Section 1: The Naive `Bird` Class — Where It Breaks

### Deep-Dive Theory

Given the problem "design a `Bird` entity to store different bird types, their attributes, and their behavior," the most common first instinct for anyone new to OOP is to build a single class holding every attribute and every behavior. This session builds that version deliberately, live, in order to observe precisely where and why it breaks, rather than being told in the abstract that it is a bad design.

### Practical Mechanics

**Starting point — attributes only:**

```python
class Bird:
    def __init__(self, name: str, age: int, color: str, bird_type: str):
        self._name = name
        self._age = age
        self._color = color
        self._type = bird_type      # "pigeon", "sparrow", "eagle" ...
```

**Adding behavior — flight, branched on `_type`:**

```python
class Bird:
    def __init__(self, name: str, age: int, color: str, bird_type: str):
        self._name = name
        self._age = age
        self._color = color
        self._type = bird_type      # "pigeon", "sparrow", "eagle" ...

    def fly(self) -> None:
        if self._type == "pigeon":
            pass        # short bursts, close to the ground
        elif self._type == "sparrow":
            pass        # quick, fluttery flight
        elif self._type == "eagle":
            pass        # soars, long glides
```

```python
b1 = Bird("Oliver", 2, "grey", "pigeon")
b1.fly()

b2 = Bird("Max", 1, "brown", "sparrow")
b2.fly()
```

Replacing the `_type` string with an `Enum` is a reasonable instinct, but it does not solve the actual problem here: the branching logic inside `fly()` remains exactly as tangled either way. The failure is not in how the type is represented, it is in cramming every bird's behavior into one shared method.

As the number of supported bird types grows, this `if-elif` chain grows with it, one branch per type, turning into a long sequence of near-identical conditions.

### Hidden Pitfalls

- **Assuming a cleaner type representation (such as an `Enum`) fixes the design.** It removes a minor stringly-typed risk but leaves the actual structural problem, all bird-specific logic bundled inside one method, completely untouched.
- **Underestimating how quickly this scales badly.** A handful of `if-elif` branches looks manageable; the same pattern at 15 or 20 bird types becomes unreadable, hard to unit-test branch by branch, and prone to duplicated logic across branches.

---

## Section 2: Single Responsibility Principle (SRP)

### Deep-Dive Theory

**Single Responsibility Principle:** every code unit should have a single responsibility, meaning only one reason for it to change.

Applied to `fly()` above, at least four distinct, unrelated reasons could force it to change: the pigeon's flying style changes, the sparrow's changes, the eagle's changes, or a new bird type is added altogether. None of these reasons has anything to do with the others, which is precisely what makes this an SRP violation, and points toward the fix in spirit: give each bird its own class, with its own `fly()`.

Not every conditional is a violation. The distinguishing question is whether the branches represent unrelated jobs, or merely sequential steps of one coherent algorithm.

### Practical Mechanics

**Trap 1 — excessive branching is not automatically an SRP violation.** A chain of `if-elif` statements that are all steps of the same algorithm is fine. It becomes a violation specifically when each branch is doing something genuinely unrelated to the others, as with the per-bird flight logic above.

**Trap 2 — the monster method:**

```python
def save_to_database(self) -> None:
    # connect, build query, execute, map result, close connection
    ...
```

The method's name promises one job, saving to a database, but its body silently performs five: connecting, building a query, executing it, mapping the result, and closing the connection. This should be split into `connect_to_database()`, `create_query()`, `execute_query()`, `map_to_object()`, and `close_connection()`, each doing exactly one job.

**Trap 3 — the utility-file garbage drawer.** A `utils.py` file that accumulates date logic, string logic, and file logic together over the life of a project becomes difficult to navigate, and increases the chance that two engineers editing unrelated features collide in the same file. The fix is to split by concern:

```
Instead of one utils.py:
    date_utils.py     → date helpers only
    string_utils.py   → string helpers only
    file_utils.py     → file helpers only
```

### Hidden Pitfalls

- **Treating every long method or every conditional as an automatic violation.** The test is whether the reasons to change are unrelated, not the raw line count or branch count.
- **Treating perfect single-responsibility separation as always achievable.** Low-level design is inherently somewhat subjective; the goal of applying SRP is a codebase that is easier to work with, not a mechanically "perfect" split in every case.
- **Missing that a change to one unrelated concern (such as email sending) forcing an edit to a method also responsible for an unrelated concern (such as payment charging) is the actual signature of the violation**, not merely that the method is long.

---

## Section 3: Open/Closed Principle (OCP)

### Deep-Dive Theory

**Open/Closed Principle:** a class should be open for extension, but closed for modification. Adding a new feature should mean adding new code, not editing code that already works.

```python
def fly(self) -> None:
    if self._type == "eagle":
        self._fly_like_eagle()
    elif self._type == "penguin":
        self._fly_like_penguin()
    elif self._type == "parrot":
        self._fly_like_parrot()
```

Supporting a new bird, such as a Falcon, under this design means squeezing in another `elif` inside a method that already worked. That is a modification of existing, shared code, not an extension of the system.

### Practical Mechanics

The concrete risk of editing shared, already-working code is a **regression**: a change made for one purpose, such as adding a Falcon branch, accidentally breaking something unrelated that used to work, such as one of the other twelve bird types already covered by the method's existing branches.

```
Why OCP matters:
    - Editing shared, working code risks a REGRESSION
    - New feature       → touch NEW code only
    - Bird class        → GENERIC attributes/behaviour
    - SPECIFIC behaviour → SPECIFIC bird classes
```

SRP establishes that responsibilities should be split apart; it does not, on its own, explain how to add a sixteenth bird type without touching existing code. OCP is the principle that addresses that directly, and Section 4 below applies both together.

### Hidden Pitfalls

- **Confusing "adding a branch" with "extending the system."** Inserting a new `elif` into an existing, working method is a modification of that method, regardless of how small the insertion looks.
- **Underweighting regression risk on methods with substantial existing test coverage.** A method that already passes many tests across many cases is exactly the kind of shared code where an unrelated edit is most likely to silently break something that used to work.

---

## Section 4: Refactoring `Bird` — Abstract Base Class and the Penguin Problem

### Deep-Dive Theory

Applying SRP and OCP together means moving the generic, shared parts of `Bird` into a base class and forcing every bird-specific behavior into its own subclass, so that adding a new bird type never requires editing existing classes.

### Practical Mechanics

**Generic attributes and shared behavior stay on `Bird`:**

```python
from abc import ABC, abstractmethod


class Bird(ABC):
    def __init__(self, name: str, age: int, color: str):
        self._name = name
        self._age = age
        self._color = color

    def eat(self) -> None:
        # generic eating behaviour, shared by every bird
        ...

    @abstractmethod
    def fly(self) -> None:
        """every bird MUST provide its own version"""
```

`eat()` remains a single, concrete, shared implementation because it genuinely works the same way for every bird. `fly()` is declared `@abstractmethod` specifically because it differs per bird, forcing every subclass to supply its own implementation rather than leaving it optional.

Note that `@abstractmethod` does nothing on its own. The class must inherit from `ABC` (or use `ABCMeta`) for it to be enforced. With `ABC` in place, `Bird()` raises `TypeError: Can't instantiate abstract class Bird without an implementation for abstract method 'fly'`, and a subclass that forgets `fly()` fails the same way the moment it is instantiated.

**Each concrete bird supplies only its own flight logic:**

```python
class Pigeon(Bird):
    def fly(self) -> None:
        ...     # short bursts, low altitude


class Sparrow(Bird):
    def fly(self) -> None:
        ...     # quick, fluttery flight


class Eagle(Bird):
    def fly(self) -> None:
        ...     # soars, long glides
```

Supporting a new bird, such as a Falcon, now means adding exactly one new class and writing its `fly()`. `Bird`, `Pigeon`, `Sparrow`, and `Eagle` require zero edits. One new file, zero edits to existing code, is both OCP and SRP satisfied together.

**The Penguin problem:** a Penguin cannot fly, yet `Bird` requires every subclass to implement `fly()`.

```python
class Penguin(Bird):
    def fly(self) -> None:
        raise NotImplementedError("Penguins can't fly!")
```

```python
b: Bird = Pigeon("Oliver", 2, "grey")
b.fly()                                 # works fine

b = Penguin("Pingu", 3, "black")
b.fly()                                 # NotImplementedError, at RUNTIME
```

Leaving `fly()` empty instead of raising is not a safe alternative: a caller running `penguin.fly()` and observing nothing happen would reasonably assume it succeeded, which is a silent failure and arguably worse than an explicit exception.

As a caller of `b.fly()`, nothing distinguishes the working `Pigeon` call from the failing `Penguin` call; both are valid `Bird` calls, and the failure is only discoverable by running that exact line. A type checker cannot help here either, because `Penguin` genuinely does declare `fly()` — it just refuses to honor it.

### Hidden Pitfalls

- **Believing an explicit exception is an adequate fix for the Penguin problem.** It converts a silent failure into a loud one, which is an improvement, but the underlying issue, a bird being forced to implement a method it cannot honestly support, is still present.
- **Assuming this only affects `fly()`.** Any abstract method forced onto every subclass, regardless of whether every subclass genuinely supports that capability, is exposed to the same failure mode.

---

## Section 5: Splitting by Capability, the Dance Requirement, and Class Explosion

### Deep-Dive Theory

The ideal fix identified at the end of Section 4 is that a bird which genuinely cannot fly should simply not have a `fly()` method at all, rather than being forced to implement one dishonestly. Splitting `Bird` into flying and non-flying branches replaces the previous runtime exception with a much earlier, cheaper failure.

### Practical Mechanics

```python
from abc import ABC, abstractmethod


class Bird(ABC):
    def __init__(self, name: str):
        self._name = name

    def eat(self) -> None: ...


class FlyingBird(Bird):
    @abstractmethod
    def fly(self) -> None: ...


class NonFlyingBird(Bird):
    """deliberately no fly() at all"""


class Pigeon(FlyingBird):
    def fly(self) -> None: ...


class Penguin(NonFlyingBird):
    """fly() simply does not exist here"""
```

```python
p: FlyingBird = Pigeon("Oliver")
p.fly()                                 # works fine

pg: NonFlyingBird = Penguin("Pingu")
pg.fly()                                # AttributeError: 'Penguin' object has no attribute 'fly'
                                        # mypy: "Penguin" has no attribute "fly"  [attr-defined]
```

Calling `fly()` on a Penguin previously raised a `NotImplementedError` from inside a method that pretended to exist; it now fails immediately because the method genuinely is not there, and `mypy` reports it statically before the program is ever run. The failure moved earlier, which is a strictly stronger safety guarantee.

**The dance requirement exposes a scaling problem.** Applying the same can/cannot subclassing pattern to a second independent behavior, dancing, requires four classes to cover every combination: flying-and-dancing, flying-only, dancing-only, and neither.

```
FlyingDancingBird | FlyingNonDancingBird | NonFlyingDancingBird | NonFlyingNonDancingBird
```

A third independent behavior, such as swimming, doubles the class count again, to eight, because every existing class must split again into can/cannot for the new behavior.

```
2 behaviours  →   4 classes
3 behaviours  →   8 classes
4 behaviours  →  16 classes
n behaviours  →  2^n classes
```

Subclassing "can or cannot do X" does not scale as independent behaviors accumulate.

### Hidden Pitfalls

- **Treating the flying/non-flying split as a complete solution rather than an intermediate step.** It solves the Penguin problem for one behavior but reveals a worse problem, exponential class growth, the moment a second independent behavior is introduced.
- **Underestimating how quickly 2ⁿ growth becomes unmanageable.** Even a modest number of independent behaviors makes exhaustive subclassing impractical well before real-world systems reach their actual behavior count.

---

## Section 6: Liskov Substitution Principle (LSP)

### Deep-Dive Theory

**Liskov Substitution Principle:** anywhere a parent class is used, a child class should be safely substitutable in its place, with everything continuing to work correctly and no special treatment required.

The Penguin example from Section 4 is the direct illustration: code holding a `Bird` and calling `b.fly()` behaves fine for a Pigeon, but a Penguin requires a `try/except` or a type check first. That special handling is itself the violation. A Penguin is not truly substitutable for `Bird` if using it safely requires the caller to know, and account for, that it is a Penguin specifically.

**Formal definition — the preconditions/postconditions rule.** The intuitive "safely swappable" description above is a working definition, not the formal one. Liskov's actual rule, sometimes referred to as the behavioral subtyping rule, is stated in terms of contracts:

```
A subtype may not STRENGTHEN the preconditions inherited from its supertype.
A subtype may not WEAKEN    the postconditions inherited from its supertype.
```

A **precondition** is what a method requires to be true before it runs, what a caller is obligated to guarantee. A **postcondition** is what a method guarantees to be true after it runs, what a caller is entitled to rely on. The rule exists to protect the caller: a caller who only knows the parent type's contract should never be surprised by a subtype either demanding more from them upfront (a strengthened precondition) or promising them less afterward (a weakened postcondition).

This formal rule explains, precisely, why both LSP examples in this session are violations, not just informally "surprising":

- **Penguin:** `Bird`'s implicit contract for `fly()` promises the bird will fly, with no precondition beyond having a valid `Bird` instance. `Penguin` overrides `fly()` to raise, which weakens that postcondition, it no longer guarantees flight ever occurs, for a caller who has no way to know this from the `Bird` type alone.
- **`Square(Rectangle)`:** `Rectangle`'s implicit contract guarantees that setting `width` changes only `width`, leaving `height` untouched. `Square` weakens that postcondition by silently also changing `height`, so a caller relying on the parent contract, `width` and `height` being independently settable, gets an area it did not expect.

### Practical Mechanics

```python
b: Bird = Pigeon("Oliver", 2, "grey")
b.fly()                     # fine, no special handling

b = Penguin("Pingu", 3, "black")
# b.fly()                   needs a try/except, or an "if not a Penguin" check
```

Python's abstract base classes provide a way to express "this class supports behavior X" as an optional, independent choice, rather than a rigid, forced position in a single family tree. A class inherits its shared state from one base, but can pick up as many capability contracts as it genuinely needs, letting "can fly" and "can dance" become independent choices instead of forced branches in an inheritance tree.

🎬 **Animation — Interface-based Substitutability vs Inheritance**
<iframe src="https://acad-backend-vizs.vercel.app/lecture-script-lld-series-solid-design-principles/interface-based-substitutability-vs-inheritance/" width="100%" height="500" style="border:1px solid #ccc; border-radius:8px;"></iframe>

**Introducing the two capability contracts:**

```python
from abc import ABC, abstractmethod


class Flyable(ABC):
    @abstractmethod
    def fly(self) -> None: ...


class Dancable(ABC):
    @abstractmethod
    def dance(self) -> None: ...
```

`Bird` reverts to holding only the generic attributes and `eat()`, with nothing about flying or dancing on it at all.

```python
class Sparrow(Bird, Flyable, Dancable):
    def fly(self) -> None:
        ...     # fluttery

    def dance(self) -> None:
        ...     # hopping
```

A Penguin, which can dance but not fly, takes only `Dancable`, leaving `Flyable` out entirely:

```python
class Penguin(Bird, Dancable):
    def dance(self) -> None:
        ...     # waddling
    # Flyable NOT implemented at all
```

Unlike a statically compiled language, Python allows a class to inherit from several bases directly, so `Bird` and the capability contracts are all listed together. What matters is the same either way: `Bird` carries the shared state, and each capability is an independent, optional contract.

```python
flying_things: list[Flyable] = []
flying_things.append(Sparrow("Max", 1, "brown"))

# flying_things.append(Penguin("Pingu", 3, "black"))
#   mypy: Argument 1 to "append" of "list" has incompatible type "Penguin";
#         expected "Flyable"  [arg-type]

for f in flying_things:
    f.fly()                 # completely safe
```

No `try/except`, no type checks, and no special-casing remain necessary; substitutability is restored, because anything that is genuinely `Flyable` can safely be called with `fly()`, and a Penguin, not being `Flyable`, is excluded by the type checker rather than failing unpredictably at runtime.

**Be aware of what Python does and does not enforce here.** At runtime, Python will happily append a `Penguin` to that list — a list annotated `list[Flyable]` is still just a list, and the annotation is not checked while the program runs. The guarantee comes from running `mypy`. If your project does not run a type checker, this section buys you clearer intent and better editor support, but not enforcement. What Python *does* enforce at runtime is instantiation: a class inheriting `Flyable` that never defines `fly()` raises `TypeError` the moment you try to create one.

🎬 **Animation — LSP Substitutability: With & Without Interfaces**
<iframe src="https://acad-backend-vizs.vercel.app/lecture-script-lld-series-solid-design-principles/lsp-substitutability-with-and-without-interfaces/" width="100%" height="500" style="border:1px solid #ccc; border-radius:8px;"></iframe>

**A second illustration of LSP, independent of the `Bird` example, is the classic `Square`/`Rectangle` case:**

```python
class Rectangle:
    def __init__(self) -> None:
        self._width = 0
        self._height = 0

    def set_width(self, w: int) -> None:
        self._width = w

    def set_height(self, h: int) -> None:
        self._height = h

    def get_area(self) -> int:
        return self._width * self._height


class Square(Rectangle):
    def set_width(self, w: int) -> None:
        self._width = w
        self._height = w

    def set_height(self, h: int) -> None:
        self._width = h
        self._height = h
```

```python
r: Rectangle = Square()
r.set_width(5)
r.set_height(10)
# caller expects area = 5 * 10 = 50, but actually gets area = 100
```

> **Correction to the original example.** The version this material was adapted from overrode only `set_width()`. With just that one override, `set_width(5)` sets both fields to 5, then the inherited `set_height(10)` sets only the height, and the area comes out as **50** — the expected answer, with no violation demonstrated. Both setters must be overridden for a square to stay square, and that is what produces the surprising 100. Run it both ways; the difference is the whole point.

`Square` secretly changes more than the caller asked it to: after `set_height(10)` runs, both `_width` and `_height` are `10`, because `Square`'s overridden setters couple the two fields together. The caller has no way to know, from the `Rectangle` type alone, that this particular subtype behaves differently. This is the same failure shape as `Penguin.fly()` raising: a subtype that appears to fit but secretly breaks a promise the caller was relying on.

### Hidden Pitfalls

- **Assuming that if code runs without error, LSP is automatically satisfied.** The `Square`/`Rectangle` example runs cleanly, and `mypy` reports nothing, and it still violates LSP; the violation is behavioral, not syntactic.
- **Treating any need for a `try/except` around a subtype call as normal defensive programming, rather than a design smell.** If a subtype specifically, and only that subtype, needs to be handled differently from its siblings, that is the signature of an LSP violation.
- **Believing LSP is only about method overriding.** As the `Square` example shows, LSP violations can also come from a subtype silently changing invariants (here, the independence of width and height) that the caller was relying on.

---

## Section 7: Interface Segregation Principle (ISP)

### Deep-Dive Theory

**Interface Segregation Principle:** no client should be forced to depend on methods it does not use. Contracts should be kept small and focused, ideally representing one clear capability each.

Capability contracts solved the class-explosion problem in Section 5, but a contract itself can still be designed badly, by bundling unrelated capabilities into a single one.

### Practical Mechanics

**A tempting but flawed combination:**

```python
class Performable(ABC):
    @abstractmethod
    def fly(self) -> None: ...

    @abstractmethod
    def dance(self) -> None: ...


class Sparrow(Bird, Performable):
    def fly(self) -> None: ...
    def dance(self) -> None: ...
```

An Ostrich, which can dance but cannot fly, inheriting `Performable` is forced to provide some implementation of `fly()` anyway, leaving it empty or raising. Neither option is honest, and this is the Penguin problem recurring, now inside a bundled contract rather than an abstract base class. The root cause in both cases is the same: something was forced to implement a behavior it never actually had.

Python makes the pressure very concrete here: if `Ostrich` simply omits `fly()`, `Ostrich()` raises `TypeError: Can't instantiate abstract class Ostrich without an implementation for abstract method 'fly'`. The only way to make the class usable at all is to write a dishonest `fly()`.

**The fix — segregate into single-capability contracts:**

```python
class Flyable(ABC):
    @abstractmethod
    def fly(self) -> None: ...


class Dancable(ABC):
    @abstractmethod
    def dance(self) -> None: ...


class Sparrow(Bird, Flyable, Dancable):
    def fly(self) -> None: ...
    def dance(self) -> None: ...


class Ostrich(Bird, Dancable):
    def dance(self) -> None: ...
```

```
ISP, applied: several small contracts > one large bundled one.
A good contract should ideally represent ONE clear capability.
```

This is structurally the same correction made in Section 5 with `FlyingBird`/`NonFlyingBird`, applied this time to a capability contract rather than an abstract base class: something was forced into a behavior it never had, once by inheritance, once by a fat contract.

### Hidden Pitfalls

- **Combining two behaviors into one contract purely because a specific class happens to need both.** `Sparrow` needing both `fly()` and `dance()` does not justify bundling both into a single `Performable`; `Sparrow` can simply take two small contracts instead.
- **Missing that ISP violations and the Section 4/5 abstract-class violations share the same underlying shape.** Both are cases of a type being forced to implement a capability it does not genuinely have; only the mechanism (abstract base class vs. fat contract) differs.
- **Assuming a large, general-purpose contract is more "complete" or convenient.** A `Machine` contract bundling `print()`, `scan()`, and `fax()` forces a `SimplePrinter` implementation to also stub out `scan()` and `fax()`, even though it only genuinely supports printing.

---

## Section 8: Dependency Inversion Principle (DIP)

### Deep-Dive Theory

**Dependency Inversion Principle:** no two concrete classes should depend on each other directly. They should depend on each other through an abstraction, typically an abstract base class.

Pigeon and Sparrow fly in essentially the same way, short, low bursts, so writing that flight logic separately in each class duplicates the same code.

**Formal definition — high-level and low-level modules.** The intuitive "no two concrete classes should depend on each other directly" description is a simplification. Robert C. Martin's original two-clause definition is stated in terms of module levels:

```
A. High-level modules should not depend on low-level modules.
   Both should depend on abstractions.

B. Abstractions should not depend on details.
   Details should depend on abstractions.
```

A **high-level module** is one that encodes policy or orchestration, code whose job is to decide *what* should happen. A **low-level module** is one that encodes a specific, concrete detail of *how* something is done. In today's example, `Pigeon` is the high-level module, it represents the policy "a Pigeon flies by delegating to whatever flying behavior it has been given." `PigeonSparrowFlyingBehaviour` is the low-level module, one specific, concrete detail of how flying is actually carried out.

Read this way, clause A explains the direction of the fix already made: `Pigeon` (high-level) should not depend on `PigeonSparrowFlyingBehaviour` (low-level) directly, both should instead depend on the `FlyingBehaviour` abstraction. Clause B adds a constraint the session did not make explicit: the abstraction itself, `FlyingBehaviour`, must not be shaped around any one concrete implementation's details, it must stay general enough that `PigeonSparrowFlyingBehaviour`, `FastFlyingBehaviour`, or any future implementation can honor it without the abstraction needing to change. The dependency in a correct design always points from a detail toward an abstraction, never the reverse.

### Practical Mechanics

**Attempt 1 — extract the shared logic into its own class:**

```python
class PigeonSparrowFlyingBehaviour:
    def fly(self) -> None:
        ...     # short bursts, low altitude — written ONCE


class Pigeon(Bird, Flyable, Dancable):
    def __init__(self, name: str, age: int, color: str):
        super().__init__(name, age, color)
        self._flying_behaviour = PigeonSparrowFlyingBehaviour()

    def fly(self) -> None:
        self._flying_behaviour.fly()
```

The duplication is gone, but `Pigeon` is now tightly coupled to one specific concrete class. Introducing a `FastFlyingBehaviour` later requires going back into `Pigeon` and changing the constructor call, which is itself a form of modifying code that already worked, echoing the concern raised earlier under OCP.

🎬 **Animation — Tight Coupling vs Interface-Mediated Dependency**
<iframe src="https://acad-backend-vizs.vercel.app/lecture-script-lld-series-solid-design-principles/tight-coupling-vs-interface-mediated-dependency/" width="100%" height="500" style="border:1px solid #ccc; border-radius:8px;"></iframe>

**Attempt 2 — invert the dependency onto an abstraction:**

```python
class FlyingBehaviour(ABC):
    @abstractmethod
    def fly(self) -> None: ...


class PigeonSparrowFlyingBehaviour(FlyingBehaviour):
    def fly(self) -> None:
        ...     # short bursts, low altitude


class Pigeon(Bird, Flyable, Dancable):
    def __init__(self, name: str, age: int, color: str):
        super().__init__(name, age, color)
        self._flying_behaviour: FlyingBehaviour = PigeonSparrowFlyingBehaviour()

    def fly(self) -> None:
        self._flying_behaviour.fly()
```

`Pigeon` now depends on the `FlyingBehaviour` abstraction rather than on `PigeonSparrowFlyingBehaviour` directly. This flip in the direction of dependency, a concrete class depending on an abstraction instead of on another concrete class, is exactly what "Inversion" refers to in Dependency Inversion Principle. For a small, one-off script, this additional layer may look unnecessary; its value becomes apparent the moment an implementation needs to be swapped, without needing to edit `Pigeon` itself beyond the single assignment.

🎬 **Animation — DIP: Dependency Direction, Before & After Inversion**
<iframe src="https://acad-backend-vizs.vercel.app/lecture-script-lld-series-solid-design-principles/dip-dependency-direction-before-and-after-inversion/" width="100%" height="500" style="border:1px solid #ccc; border-radius:8px;"></iframe>

**Quick Reference: Recognizing a DIP Violation**

| Declaration | Genuine DIP Violation? |
|---|---|
| `self._gateway: PaymentGateway` (abstraction type) | No |
| `self._gateway = RazorpayGateway()` (concrete type) | Yes |
| `class PaymentGateway(ABC): @abstractmethod def pay(self, amount: float) -> None: ...` | No — this is the abstraction itself |
| `class RazorpayGateway(PaymentGateway): ...` | No — implementing the abstraction correctly |

The violation lies specifically in a class naming and directly constructing a concrete implementation, rather than depending on the abstraction, exactly the shape of the first `Pigeon` attempt above, before it was corrected.

Note that even after this correction, `PigeonSparrowFlyingBehaviour()` still sits inside `Pigeon`. DIP fixes *who* `Pigeon` depends on, an abstraction rather than a concrete class, but `Pigeon` still creates that dependency itself. That remaining concern is addressed next, by Dependency Injection.

### Hidden Pitfalls

- **Believing the abstraction layer alone is the finish line.** DIP only addresses the type of the dependency being held; the class still constructs its own concrete implementation, which is a separate concern addressed by Dependency Injection in Section 9.
- **Dismissing DIP as unnecessary overhead for small or one-off code.** The overhead is real for a script that will never change, but the entire value of the abstraction only appears once an implementation genuinely needs to be swapped.
- **Confusing "depends on an abstraction" with "depends on nothing."** `Pigeon` still has a dependency on `FlyingBehaviour`; DIP changes the nature of that dependency, it does not remove it.

---

## Section 9: Dependency Injection (Not a SOLID Letter)

### Deep-Dive Theory

Dependency Injection is not one of the five SOLID principles, but it is presented in this session as the natural payoff of Dependency Inversion Principle. In `self._flying_behaviour = PigeonSparrowFlyingBehaviour()`, `Pigeon` itself decides which concrete implementation gets created, right there in the constructor call, with no outside say in the matter.

**Dependency Injection:** a class should not create its own dependencies. Dependencies should instead be handed to it, "injected," from outside, typically via its constructor.

### Practical Mechanics

```python
class Pigeon(Bird, Flyable, Dancable):
    def __init__(self, name: str, age: int, color: str,
                 flying_behaviour: FlyingBehaviour):
        super().__init__(name, age, color)
        self._flying_behaviour = flying_behaviour

    def fly(self) -> None:
        self._flying_behaviour.fly()
```

```python
fb = PigeonSparrowFlyingBehaviour()
pigeon = Pigeon("Oliver", 2, "grey", fb)
```

`Pigeon` no longer constructs its own dependency. Whoever constructs a `Pigeon` is responsible for supplying a `FlyingBehaviour` to it.

**Why manual wiring stops scaling:** if class `A` depends on `B` and `C`, and `B` in turn depends on `D`, `E`, and `F`, manually constructing all of these objects in the correct order, `D`, `E`, `F` first, then `B`, then `C`, then `A`, becomes unmanageable quickly as the dependency graph grows.

```
Manual wiring:  b = B(); a = A(b)
                → unmanageable fast, as dependency graphs grow

Framework-managed injection: you declare WHAT you need in the
constructor. The framework figures out the correct creation order,
builds every object, hands it to you, wired up.
```

🎬 **Animation — Constructor Injection: Wiring Flow**
<iframe src="https://acad-backend-vizs.vercel.app/lecture-script-lld-series-solid-design-principles/constructor-injection-wiring-flow/" width="100%" height="500" style="border:1px solid #ccc; border-radius:8px;"></iframe>

The framework-managed container illustrated in the animation above is exactly what a dependency-injection framework does behind the scenes. In the Python ecosystem this is what libraries such as `dependency-injector` provide, and what FastAPI's `Depends` mechanism does for request-scoped dependencies. Understanding manual constructor injection first is what makes those tools legible later, rather than appearing to work by unexplained magic.

Dependency Injection is not one of the five SOLID letters. Dependency Inversion Principle specifies *who* a class should depend on, an abstraction, not a concrete class. Dependency Injection specifies *how* that dependency reaches the class, handed in from outside, rather than constructed by the class itself.

### Hidden Pitfalls

- **Conflating Dependency Injection with Dependency Inversion Principle.** They address different questions, the direction of the dependency versus the mechanism by which it is supplied, and a design can satisfy one without the other, as the `Pigeon` example after Section 8 demonstrates.
- **Assuming manual constructor wiring is a viable long-term strategy.** It works for a small, shallow dependency graph, and becomes error-prone and unmanageable as the graph deepens, which is precisely the gap a dependency-injection framework is built to close.
- **Treating framework-managed injection as unrelated magic rather than an automation of the same manual process.** The framework performs the same ordering and construction work shown manually here; it does not do anything conceptually different.

---

## Section 10: ISP and DIP Together, and the Cost of Violating LSP, ISP, and DIP at Once

### Deep-Dive Theory — Why ISP and DIP Are Usually Applied Together

DIP establishes that a high-level module such as `Pigeon` should depend on an abstraction rather than a concrete class. It does not, by itself, say anything about the *shape* of that abstraction. This is the gap ISP closes: DIP determines that a dependency should be an abstraction, and ISP determines whether that abstraction is actually a good one to depend on.

Consider what happens if `FlyingBehaviour` were designed as a fat contract instead of a focused one:

```python
class BirdBehaviour(ABC):
    @abstractmethod
    def fly(self) -> None: ...

    @abstractmethod
    def dance(self) -> None: ...

    @abstractmethod
    def swim(self) -> None: ...
```

If `Pigeon` depends on `BirdBehaviour` instead of `FlyingBehaviour`, DIP is technically satisfied, `Pigeon` depends on an abstraction, not a concrete class, but the fix is hollow. `Pigeon` is now coupled to `dance()` and `swim()` as well, methods it has no use for, and any concrete implementation of `BirdBehaviour` is forced to provide all three, exactly the ISP violation from Section 7, just relocated one level up, into the abstraction DIP told everyone to depend on.

The two principles are complementary, not redundant:

```
DIP without ISP:    "depend on an abstraction" is satisfied, but the
                    abstraction itself drags in unrelated obligations.

ISP without DIP:    contracts are small and focused, but a high-level
                    module might still be wired directly to one specific
                    concrete implementation, bypassing the abstraction
                    entirely.

ISP + DIP together: depend on an abstraction (DIP), AND make sure that
                    abstraction is narrow enough that depending on it
                    costs nothing beyond what is actually used (ISP).
```

In practice, ISP is what makes DIP's abstraction worth depending on in the first place. A high-level module inverted onto a bloated abstraction has not meaningfully reduced its coupling, it has simply moved the coupling from a concrete class to an oversized contract.

### Consequences of Violating LSP, ISP, and DIP Together

These three principles fail independently, but in a real codebase their violations tend to compound, because each one raises the cost of the others going unaddressed.

- **A single fat contract (ISP violation) forces every implementer, including ones that cannot honestly support every method, to either stub out or raise from the methods they lack.** This directly recreates the Penguin problem for every affected implementer, which is now also an LSP violation, since none of those implementers are safely substitutable wherever the contract is expected without a caller special-casing them.
- **A high-level module depending on that same fat contract (a DIP shape that looks correct but is not) inherits every one of those unsafe implementers as a plausible dependency.** Code written against the abstraction, trusting DIP's promise that "any implementation should work," now has no reliable way to know which concrete implementations are actually safe to substitute in, defeating the exact guarantee DIP was meant to provide.
- **The practical result is a redesign, not a local fix.** Narrowing the fat contract after the fact (correcting ISP) changes its method set, which ripples into every class currently inheriting it and every high-level module currently depending on it. What would have been a single new class, had the contract been narrow from the start, becomes a coordinated change across every implementer and every consumer, precisely the kind of shared-code edit that OCP was introduced earlier in this session to avoid.

The practical lesson is that ISP and DIP are best treated as a pair to check together, not two separate boxes to tick: before depending on an abstraction, confirm the abstraction itself is narrow enough that every current and reasonably foreseeable implementer of it can honestly satisfy every method, which is also what keeps every implementer safely substitutable under LSP.

### Hidden Pitfalls

- **Treating "depends on an abstraction" as sufficient evidence that DIP has been correctly applied.** The abstraction itself must also be checked against ISP; an abstraction-typed dependency on a bloated contract is still tight coupling to unnecessary methods, just one level removed from a concrete class.
- **Fixing an ISP violation in isolation without checking who already depends on the contract being narrowed.** Splitting a fat contract after several high-level modules already depend on it is a coordinated, multi-file change, not a local edit, which is the reason to get the contract's shape right before those dependencies accumulate.
- **Assuming LSP, ISP, and DIP are independent checks that can be verified one at a time and forgotten.** A violation in one is frequently the direct cause of a violation in another; treating them as a single, related check during design review catches issues that checking each principle in isolation can miss.

---

## Section 11: Common Pitfalls Summary

```text
1. Treating every long method or conditional chain as an automatic SRP
   violation
   -> the test is whether the reasons to change are genuinely unrelated,
      not raw length or branch count.

2. Inserting a new branch into an existing, working method to support a
   new case
   -> this is a modification, not an extension, and risks a regression
      in the branches that already worked; OCP calls for new code
      instead.

3. Treating an explicit exception (e.g. Penguin.fly() raising) as an
   adequate fix for a forced, unsupported method
   -> it converts a silent failure into a loud one, but the subtype is
      still being forced to implement a capability it does not have.

4. Assuming code that runs cleanly automatically satisfies LSP
   -> LSP violations, such as Square silently coupling width and
      height, are behavioral, not syntactic, and neither the interpreter
      nor a type checker will warn you.

5. Bundling multiple unrelated capabilities into one contract because a
   single class happens to need both
   -> forces every other implementer of that contract into behavior
      it may not have; ISP calls for small, single-capability
      contracts instead.

6. Believing an abstraction-typed attribute alone completes Dependency
   Inversion
   -> the class may still construct its own concrete implementation
      internally; DIP only fixes the declared type being depended on.

7. Conflating Dependency Injection with Dependency Inversion Principle
   -> DIP determines *who* a class depends on (an abstraction); DI
      determines *how* that dependency is supplied (from outside,
      not self-constructed).

8. Assuming type hints enforce anything at runtime
   -> they do not. list[Flyable] will accept a Penguin while the program
      runs. Running mypy is what turns the hint into a guarantee.
```

### Hidden Pitfalls

- **Treating the five principles as a checklist applied once, rather than a way of continuously evaluating a design as requirements change.** Each principle in this session was motivated by a new requirement breaking the previous design; the same pattern recurs in any real system as it grows.
- **Applying a principle in isolation without recognizing its interaction with the others.** SRP and OCP were applied together to reach the abstract-base-class version of `Bird`; DIP's fix directly enabled the swap-in scenario that motivates Dependency Injection. The principles compound rather than operate independently.

---

## Section 12: Key Terminology

| Term | Definition |
|------|------------|
| **Single Responsibility Principle (SRP)** | Every code unit should have exactly one reason to change |
| **Monster method** | A method whose name promises one job but whose body performs several unrelated ones |
| **Open/Closed Principle (OCP)** | A class should be open for extension but closed for modification |
| **Regression** | A change made for one purpose that unintentionally breaks something else that previously worked |
| **Abstract method** | A method declared with no implementation, forcing every concrete subclass to supply its own |
| **The Penguin problem** | A subtype forced to implement a method it cannot genuinely support, typically resulting in an empty body or a raised exception |
| **Class explosion** | The exponential (2ⁿ) growth in subclass count that results from modeling n independent can/cannot behaviors through subclassing alone |
| **Liskov Substitution Principle (LSP)** | A subtype must be usable anywhere its parent type is expected, with no special handling required |
| **Interface Segregation Principle (ISP)** | No client should be forced to depend on contract methods it does not use |
| **Dependency Inversion Principle (DIP)** | Concrete classes should depend on abstractions, not directly on one another |
| **Tight coupling** | A class's direct dependency on a specific concrete implementation, making that implementation difficult to swap without editing the dependent class |
| **Dependency Injection (DI)** | Supplying a class's dependencies to it from outside, typically via its constructor, rather than having the class construct them itself |
| **Constructor injection** | The specific, most common form of Dependency Injection in which dependencies are supplied as constructor parameters |
| **ABC** | Abstract Base Class. Python's mechanism, from the `abc` module, for declaring abstract methods that subclasses must implement |
| **Static type checker** | A tool such as `mypy` that reads type hints and reports type errors before the program runs, supplying the guarantee a compiler would otherwise give |

---

## Section 13: Frequently Asked Interview Questions

**1. What is the practical difference between an SRP violation and simply having a long method?**
Length alone is not the issue; a long method built from sequential steps of a single coherent algorithm can still satisfy SRP. The violation is specifically when the method carries multiple reasons to change that are unrelated to one another, such as a method that both charges payment and sends a confirmation email.

**2. How would you explain the Open/Closed Principle to someone unfamiliar with it, using the risk it is meant to avoid?**
OCP asks that a new requirement be met by adding new code rather than editing code that already works. The risk it avoids is regression: an edit made to satisfy one new case can unintentionally break other cases already covered by the same shared method, especially once that method has meaningful existing test coverage.

**3. Why does raising an exception from an overridden method, such as `Penguin.fly()`, still count as an LSP violation even though it handles the failure explicitly?**
Raising converts a silent failure into a visible one, which is an improvement over doing nothing, but it does not restore substitutability. Code that holds a `Bird` and calls `fly()` on it must still special-case Penguin, with a `try/except` or a type check, to use it safely, and that special handling is itself the signature of a broken substitution guarantee.

**4. Why does the `Square(Rectangle)` example violate LSP even though it runs without error?**
`Square` overrides `set_width()` to also change `_height`, so a caller invoking `set_width()` followed by `set_height()` on what it believes is a `Rectangle` ends up with an area it did not expect. Neither the interpreter nor `mypy` flags this; the violation is behavioral, a broken invariant the caller was relying on, not a type-level issue.

**5. How is an Interface Segregation Principle violation different from the abstract-class "Penguin problem," if both involve a subtype being forced into behavior it does not have?**
The underlying failure is identical in both cases: a type is coerced into implementing a capability it does not genuinely support. The mechanism differs: in the abstract-base-class case, an `@abstractmethod` on a base class forces every subclass to override it; in the ISP case, a single contract bundles multiple unrelated capabilities, forcing every implementer to take on all of them even if it only needs one.

**6. What specifically does Dependency Inversion Principle fix, and what does it leave unresolved?**
DIP changes what a concrete class is allowed to depend on directly, from another concrete class to a shared abstraction, typically an abstract base class. It does not, by itself, change who is responsible for constructing that dependency; a class can depend on an abstraction and still instantiate its own concrete implementation internally, which is the gap Dependency Injection closes.

**7. Is Dependency Injection one of the five SOLID principles? How would you justify the answer?**
No. SOLID is specifically five principles, and Dependency Injection is not one of them; it is presented as the natural extension of Dependency Inversion Principle. DIP addresses the direction of a dependency, depend on an abstraction rather than a concrete class, while DI addresses the mechanism by which that dependency reaches a class, supplied from outside rather than self-constructed.

**8. Why does subclassing alone become impractical for modeling multiple independent optional behaviors, such as flying, dancing, and swimming?**
Modeling n independent, optional behaviors purely through subclassing requires a distinct subclass for every combination of can/cannot across all n behaviors, which grows as 2ⁿ. Two behaviors already require four classes, and three require eight; the growth quickly outpaces what is practical to maintain, which is why capability contracts, where a class can pick up any subset of independent capabilities, scale where subclassing does not.

**9. In a design review, how would you distinguish a genuine SOLID violation from a stylistic disagreement about class structure?**
A genuine violation is typically demonstrable through a concrete failure mode: an SRP violation produces genuinely unrelated reasons to change; an OCP violation requires editing tested, working code for an unrelated new case; an LSP violation requires special-case handling for one subtype; an ISP violation forces an implementer into an empty or raising method it does not use; a DIP violation names and constructs a concrete class directly inside another concrete class. A stylistic disagreement, by contrast, usually does not point to one of these specific, demonstrable failure modes.

**10. How would you apply SRP, OCP, LSP, ISP, and DIP together to design a Notification system supporting Email, SMS, and Push channels?**
Each channel's sending logic would live in its own class inheriting a shared `NotificationSender` abstraction (addressing SRP and OCP, since a new channel becomes a new class, not an edit to existing ones), every implementation would need to be genuinely substitutable for the abstraction with no channel requiring special-case handling from the caller (LSP), the abstraction itself would expose only the one capability every channel genuinely needs, such as `send()`, rather than bundling in unrelated concerns (ISP), and the class orchestrating notifications would depend on the `NotificationSender` abstraction, with the concrete channel supplied to it from outside rather than constructed internally (DIP and DI together).

---

## Section 14: Self-Check Questions

1. In the original `fly()` method with one `if-elif` branch per bird type, list at least three genuinely unrelated reasons it might need to change, and explain why each one, on its own, is a valid SRP concern.
2. A method named `process_order()` validates an order, charges payment, updates inventory, and sends a confirmation email, all inside one method body. Identify the SRP violation and propose a split.
3. Explain, using the concept of regression, why inserting a seventh `elif` into an `apply_discount()` method that already handles six discount types is risky, even if the new branch itself is written correctly.
4. Rebuild a two-level hierarchy for a `Vehicle` domain (e.g., `Car`, `Bicycle`) using an abstract base class with one abstract method that not every vehicle can honestly support, and identify the resulting "Penguin problem" case.
5. Explain, with a concrete example distinct from `Square`/`Rectangle`, how a subtype could run without error and still violate Liskov Substitution Principle.
6. Given `n` independent optional behaviors modeled purely through subclassing, derive why the number of required subclasses grows as 2ⁿ, and state how many classes three independent behaviors would require.
7. Take the `Performable` contract from Section 7 and identify exactly which class is forced into implementing a method it does not genuinely support, and why.
8. Given `self._gateway = RazorpayGateway()` inside an `OrderService` class, explain precisely why this is a DIP violation, and rewrite it to correctly invert the dependency.
9. After inverting the dependency in Question 8, `OrderService` still constructs its own `RazorpayGateway` internally. Rewrite the class to receive its `PaymentGateway` via constructor injection instead.
10. Explain, in your own words, the precise difference between what Dependency Inversion Principle guarantees and what Dependency Injection guarantees, using the `Pigeon`/`FlyingBehaviour` example from the session.
11. Run `mypy` on the Section 6 list example with the `Penguin` line uncommented. Then delete the type hint and run it again. Explain what changed and why.

---

## Section 15: Further Reading

- **"Design Principles and Design Patterns" (Robert C. Martin):** the original paper introducing the principles that would later be organized into the SOLID acronym.
- **"Agile Software Development, Principles, Patterns, and Practices" (Robert C. Martin):** a fuller treatment of each SOLID principle, including the original Liskov Substitution Principle discussion and additional worked examples beyond today's `Bird` hierarchy.
- **"Design Patterns: Elements of Reusable Object-Oriented Software" (Gamma, Helm, Johnson, Vlissides — the "Gang of Four"):** the canonical reference for the Strategy pattern, which is the named pattern underlying today's `FlyingBehaviour` design, to be covered formally in the next class.
- **Python `abc` module documentation:** the canonical reference for `ABC`, `@abstractmethod`, and how abstract base classes are enforced at instantiation time.
- **`mypy` documentation, and PEP 544 (Protocols):** `mypy` supplies the static checking this material relies on; PEP 544 describes structural typing, an alternative to `ABC` where a class satisfies a contract simply by having the right methods, with no inheritance required.
- **Barbara Liskov's original 1987 paper, "Data Abstraction and Hierarchy":** the source of the substitutability requirement that Liskov Substitution Principle is named after.

---

## Section 16: Extra Read — Naming the Pattern Behind `FlyingBehaviour`

The design reached by the end of Section 8, an abstraction (`FlyingBehaviour`) capturing one piece of interchangeable logic, a concrete implementation of it, and a class (`Pigeon`) that holds a reference to that abstraction rather than implementing the logic itself, is a well-established design pattern in its own right: the **Strategy pattern**. Its defining idea is that a family of interchangeable algorithms, or behaviors, is extracted behind a common abstraction, so that the algorithm used by a class can be selected, or swapped, independently of the class using it.

Two points are worth previewing ahead of the next class, without going into full pattern terminology here:

- The `FlyingBehaviour` abstraction in today's session plays the role that the Strategy pattern calls the "strategy interface," and `PigeonSparrowFlyingBehaviour` plays the role of a "concrete strategy." `Pigeon` plays the role the pattern calls the "context," the class that uses a strategy without needing to know which concrete strategy it has been given.
- The constructor-injection version of `Pigeon` from Section 9 is already, in effect, the textbook form of the Strategy pattern: the context class receives its strategy from outside rather than choosing one internally. Today's session arrived at this shape by direct necessity, working through DIP and DI in sequence, rather than by naming the pattern up front. Recognizing that the two paths lead to the same design is itself useful confirmation that the underlying reasoning, not just the pattern's name, is sound.

It is worth noting that in Python the Strategy pattern often collapses further, because functions are first-class objects. A `FlyingBehaviour` with a single method can frequently be replaced by passing the function itself, `Pigeon("Oliver", 2, "grey", pigeon_sparrow_fly)`. The abstraction is still there, it has simply moved from a class to a callable. Use the class form when the strategy needs its own state or several related methods, and the function form when it genuinely is one operation.

The way a dependency-injection framework performs this same wiring automatically, resolving and constructing an entire dependency graph rather than requiring it by hand, is also a named, formal pattern (a form of Inversion of Control container), and is the second subject of the next class.

---

## Section 17: Homework

```text
1. New domain — design a Notification system (Email/SMS/Push). Apply all
   five SOLID principles. Write down explicitly which principle fixed
   which problem.

2. Extend today's Bird hierarchy with a THIRD independent behaviour
   (e.g., Swimmable). Show the class-explosion math with subclassing,
   then the contract-based fix.

3. Take your Pigeon + FlyingBehaviour code. Refactor to constructor
   injection. Note what would need to change to swap in a different
   FlyingBehaviour implementation.

4. Add mypy to the project and run it over all of the above. Fix every
   error it reports, and note which ones you would never have found by
   running the code.

5. Push to GitHub — branch: solid-lecture-complete
```
