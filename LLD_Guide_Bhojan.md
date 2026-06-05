# Low-Level Design (LLD) — A Mentor-Guided Course

### Same app, zoomed in: the *code and objects* inside **Bhojan**, a food delivery service

---

## How to read this guide

In the HLD course we stood far back and drew boxes — load balancers, queues, databases. Now we zoom *all the way in*, past the boxes, into a single service, and ask: **what classes live in here, and how do they talk to each other?**

This is the interview round where they hand you a marker (or a code editor) and say *"design the Order system"* or *"design a parking lot,"* and expect clean object-oriented code in 45–90 minutes. In many FAANG loops — especially for SDE-1/SDE-2 and across Indian tech offices and product companies — this is a **separate, weighted round**. Memorising patterns won't save you; *recognising when to apply them* will.

We'll keep teaching through **Bhojan**, so the two courses reinforce each other: the HLD "Order Service" box becomes the LLD `Order`, `OrderState`, and `PaymentStrategy` classes.

> **The same rule applies:** every time I ask a question, answer it before reading on. And whenever you reach for a design pattern, ask *"what change am I trying to make cheap?"* — patterns exist to make a likely future change painless, nothing more.

**Each module follows the same rhythm:**
🎬 The scene → ❓ I ask you → 🧗 The challenge → 🧠 The decision → ⚖️ The trade-off → 🍳 Analogy → 📘 Concept → 🔗 Resources

---

## Module 1 — Thinking in objects: modelling the Bhojan world

🎬 **The scene.** Your interviewer says: "Forget servers. Just model Bhojan's core domain in classes." You stare at a blank page.

❓ **I ask you:** What are the *nouns* in Bhojan? (User, Restaurant, MenuItem, Cart, Order, Payment, Rider, Address…) Which nouns *own* which? Does a `Cart` make sense without a `User`? Can an `OrderItem` exist without an `Order`?

🧗 **The challenge.** List the core entities, their key attributes, and how they relate — before writing a single method.

🧠 **The decision.** Start every LLD by identifying **entities** and their **relationships**. A `User` *has* many `Address`es; a `Restaurant` *has* a `Menu` of `MenuItem`s; a `Cart` *holds* `CartItem`s; placing a cart *creates* an `Order`; an `Order` *has one* `Payment` and *is assigned* a `Rider`. Get the nouns and relationships right and the methods almost write themselves.

⚖️ **The trade-off.** Modelling too granularly (a class for everything) drowns you in boilerplate; too coarsely (one giant `Order` class doing everything) creates an unmaintainable blob. The art is choosing the right *level of abstraction* for the scope you were given.

🍳 **Analogy.** Before cooking, a chef does *mise en place* — laying out every ingredient in its bowl. Identifying entities is your mise en place; you don't start chopping (coding) until everything's laid out.

📘 **Concept in brief.** Object-oriented thinking, identifying entities/attributes/behaviours, abstraction, encapsulation.

🔗 **Resources**
- awesome-low-level-design (OOP fundamentals + UML): https://github.com/ashishps1/awesome-low-level-design
- Hello Interview — Low-Level Design hub: https://www.hellointerview.com/

---

## Module 2 — SOLID: the five rules that keep Bhojan's code from rotting

🎬 **The scene.** Six months in, Bhojan's `Order` class is 2,000 lines. It calculates totals, charges cards, sends SMS, *and* writes to the database. Every small change breaks something unrelated.

❓ **I ask you:** Should *one* class know how to talk to Stripe *and* Razorpay *and* format an invoice? When you add a new payment provider, should you have to *edit* tested, working code — or just *add* a new class?

🧗 **The challenge.** Refactor the god-class so that new requirements mean *adding* code, not *editing* fragile code.

🧠 **The decision.** Apply **SOLID**, illustrated in Bhojan:
- **S**ingle Responsibility — `Order` holds order data; a separate `PaymentProcessor`, `InvoiceFormatter`, and `OrderRepository` each do one job.
- **O**pen/Closed — adding "UPI" means a new `UpiPayment` class, not editing the existing ones.
- **L**iskov Substitution — any `PaymentMethod` subtype must work wherever `PaymentMethod` is expected, no surprises.
- **I**nterface Segregation — a `Rider` shouldn't be forced to implement `refund()`; keep interfaces small and focused.
- **D**ependency Inversion — `Order` depends on a `PaymentMethod` *interface*, not on `RazorpayGateway` directly.

⚖️ **The trade-off.** SOLID code is flexible and testable, but it introduces *more classes and indirection*. Applied dogmatically to a tiny script, it's over-engineering. Applied to a growing codebase, it's what keeps you sane.

🍳 **Analogy.** A good kitchen has stations: the grill cook doesn't also wash dishes and take reservations. One responsibility each. Adding a sushi station doesn't require retraining the grill cook (open/closed).

📘 **Concept in brief.** The five SOLID principles, with refactoring smells (god class, rigid code, shotgun surgery).

🔗 **Resources**
- Refactoring Guru — design principles & SOLID: https://refactoring.guru/design-patterns
- Baeldung — a clear SOLID guide with examples: https://www.baeldung.com/solid-principles

---

## Module 3 — Creating objects cleanly: the creational patterns

🎬 **The scene.** Bhojan now supports many payment methods, and building a complex custom pizza order (size, crust, 6 toppings, extra cheese) with a giant constructor is a nightmare of optional arguments.

❓ **I ask you:** When the user picks "UPI," who decides *which* payment class to instantiate — and should that decision be sprinkled across the codebase? How do you build a pizza with 10 optional parts without a 10-argument constructor?

🧗 **The challenge.** Centralise object creation and make complex objects readable to build.

🧠 **The decision.**
- **Factory / Factory Method** — a `PaymentFactory.create("upi")` returns the right `PaymentMethod`; creation logic lives in one place.
- **Builder** — `new PizzaBuilder().size(L).crust(THIN).addTopping(MUSHROOM).build()` makes complex construction readable and immutable.
- **Singleton** — one shared `AppConfig` or `ConnectionPool` (use sparingly — it's global state in disguise).

⚖️ **The trade-off.** Factories decouple creation from use but add a layer of indirection. Builders are verbose for simple objects. Singletons are convenient but are *global mutable state* — they make testing harder and can hide dependencies; reach for them only when you truly need exactly one instance.

🍳 **Analogy.** A Factory is the order counter: you say "one veg combo," and the kitchen decides exactly what goes on the tray. A Builder is the build-your-own-bowl line where you add ingredients step by step, then "checkout."

📘 **Concept in brief.** Factory Method, Abstract Factory, Builder, Singleton, Prototype.

🔗 **Resources**
- Refactoring Guru — creational patterns (with diagrams + code): https://refactoring.guru/design-patterns/creational-patterns
- awesome-low-level-design — pattern catalogue: https://github.com/ashishps1/awesome-low-level-design

---

## Module 4 — Composing objects: the structural patterns

🎬 **The scene.** Bhojan integrates three payment gateways with *different* APIs. Separately, users add "extras" to a dish — extra cheese, dip, gift-wrap — each adding cost, in any combination.

❓ **I ask you:** How do you talk to three gateways that each have a different method signature, without `if/else` chains everywhere? How do you keep stacking "extras" onto an item without creating a class for every combination (CheesePizzaWithDipAndGiftWrap…)?

🧗 **The challenge.** Make incompatible interfaces work together, and add behaviour to objects dynamically.

🧠 **The decision.**
- **Adapter** — wrap each gateway in a class implementing Bhojan's common `PaymentGateway` interface, so the rest of the code is gateway-agnostic.
- **Decorator** — wrap a `MenuItem` in `ExtraCheeseDecorator`, then `DipDecorator`, each adding to `getCost()` — combine freely at runtime.
- **Facade** — a single `OrderPlacementFacade.placeOrder(cart)` hides the messy coordination of inventory, payment, and notification behind one clean call.

⚖️ **The trade-off.** Adapters add wrapper classes (more files, but isolation from third-party churn). Decorators are powerful but a deep stack of wrappers is hard to debug. A Facade simplifies the caller's life but can become a god-object if you let it absorb logic instead of just delegating.

🍳 **Analogy.** An Adapter is a universal travel plug — your laptop doesn't care which country's socket it's in. A Decorator is the barista adding shots, syrup, and foam to a base coffee, each on top of the last.

📘 **Concept in brief.** Adapter, Decorator, Facade, Proxy, Composite, Bridge.

🔗 **Resources**
- Refactoring Guru — structural patterns: https://refactoring.guru/design-patterns/structural-patterns
- SourceMaking — patterns reference: https://sourcemaking.com/design_patterns

---

## Module 5 — Behaviour & change over time: the behavioral patterns

🎬 **The scene.** An order moves through stages: PLACED → CONFIRMED → PREPARING → OUT_FOR_DELIVERY → DELIVERED (or CANCELLED). Right now this is a swamp of boolean flags and `if` statements, and illegal jumps (DELIVERED → PLACED) keep slipping through. Separately, when an order's status changes, the user, the restaurant, and analytics all need to know. And Bhojan runs many discount types: flat, percentage, BOGO, festival.

❓ **I ask you:** Where do the *rules* for "what can happen next" belong — scattered in `if`s, or owned by each state? When status changes, should the `Order` class know about every system that cares? How do you swap "10% off" for "buy-one-get-one" without touching the checkout code?

🧗 **The challenge.** Model the order lifecycle safely, notify many listeners cleanly, and make pricing rules pluggable.

🧠 **The decision.**
- **State** — each status is a class (`PreparingState`) that knows its own legal transitions; illegal jumps become impossible by construction.
- **Observer** — `Order` keeps a list of subscribers (`UserNotifier`, `RestaurantDashboard`, `Analytics`); on change it notifies all, knowing nothing about them.
- **Strategy** — a `PricingStrategy` / `DiscountStrategy` interface with interchangeable implementations; checkout just calls `strategy.apply(cart)`.

⚖️ **The trade-off.** State pattern eliminates messy conditionals but multiplies classes (one per state). Observer decouples beautifully but can make control flow hard to trace ("who updated this?"). Strategy makes behaviour swappable at the cost of more small classes and the caller choosing the right one.

🍳 **Analogy.** State is a board game where each square tells you which moves are legal from *here*. Observer is a newsletter — the order publishes, subscribers react, and the publisher never needs the subscriber list to change. Strategy is choosing a route in a maps app: same start and end, swappable algorithm.

📘 **Concept in brief.** State, Observer, Strategy, Command, Template Method, Chain of Responsibility, Iterator.

🔗 **Resources**
- Refactoring Guru — behavioral patterns: https://refactoring.guru/design-patterns/behavioral-patterns
- awesome-low-level-design — patterns + worked problems: https://github.com/ashishps1/awesome-low-level-design

---

## Module 6 — Drawing the picture: UML & relationships

🎬 **The scene.** The interviewer says, "Sketch the class diagram." You need to show, at a glance, who owns whom and who can live without whom.

❓ **I ask you:** What's the difference between a `Restaurant` *having* `Review`s (they survive on their own) and an `Order` *having* `OrderItem`s (delete the order, the items are meaningless)? How do you *draw* that difference?

🧗 **The challenge.** Communicate the design visually and precisely, fast.

🧠 **The decision.** Learn just enough **UML** to be fluent on a whiteboard: **class diagrams** (boxes with attributes/methods) and the relationship types — **association** (uses), **aggregation** (has-a, parts survive independently: Restaurant–Review), **composition** (owns-a, parts die with the whole: Order–OrderItem), **inheritance** (is-a), and **dependency**. A quick **sequence diagram** for "place order" shows the call flow over time.

⚖️ **The trade-off.** UML communicates intent instantly, but over-detailed diagrams waste precious interview minutes. Draw enough to be clear, not a textbook-perfect spec. Talk *while* you draw.

🍳 **Analogy.** UML is the architect's blueprint. You don't need every nail drawn — you need the rooms, doors, and load-bearing walls clear enough that the builder (or interviewer) gets it.

📘 **Concept in brief.** Class diagrams, sequence diagrams; association vs aggregation vs composition vs inheritance vs dependency.

🔗 **Resources**
- awesome-low-level-design — dedicated UML section: https://github.com/ashishps1/awesome-low-level-design
- Refactoring Guru — relations between objects: https://refactoring.guru/design-patterns

---

## Module 7 — When two riders grab one order: concurrency in LLD

🎬 **The scene.** Two riders tap "Accept" on the same order in the same instant. Or a flash sale: 1,000 users try to claim 100 coupons simultaneously. Naïve code hands the order to both riders, or gives out 1,000 coupons.

❓ **I ask you:** What part of this code is the "critical section" only one thread may enter at a time? Is locking the *whole* order object overkill? What breaks if you check "is it available?" and then assign in two separate steps?

🧗 **The challenge.** Make order assignment and coupon claiming correct under concurrent access.

🧠 **The decision.** Identify the **critical section** and protect it: use a **lock/mutex** or, better, an **atomic compare-and-set** (`if status == AVAILABLE then set ASSIGNED`) so the check-and-act is one indivisible step. Prefer the smallest possible locked region; use thread-safe collections; understand the lifecycle of threads you spawn.

⚖️ **The trade-off.** Coarse locks are simple but kill throughput (everyone waits). Fine-grained locks scale but risk **deadlock** and are hard to reason about. Atomic operations are fast and lock-free but only work for simple check-and-set logic. More concurrency = more correctness hazards.

🍳 **Analogy.** A single bathroom key at a café: whoever holds it is the only one inside (mutex). An atomic claim is the "occupied" sign flipping in one motion — there's no in-between moment where two people both think it's free.

📘 **Concept in brief.** Threads vs processes, race conditions, critical sections, locks/mutexes, atomic operations, deadlock, thread-safe collections.

🔗 **Resources**
- awesome-low-level-design — concurrency & multithreading section + problems: https://github.com/ashishps1/awesome-low-level-design
- Hello Interview — Low-Level Design concepts: https://www.hellointerview.com/

---

## Module 8 — The LLD interview framework, applied to "Design Bhojan's Order system"

🎬 **The scene.** 60 minutes. "Design the food-ordering system. Working code, please." Where do you start?

❓ **I ask you:** Should you write code first, or agree on scope and entities first? Which patterns from Modules 3–5 does *this* problem actually need (hint: State for order status, Strategy for pricing, Observer for notifications)?

🧗 **The challenge.** Deliver clean, working, extensible code in the time given — and narrate why.

🧠 **The decision.** Follow a repeatable flow:
1. **Clarify scope** — what's in (cart, order, pricing, status), what's out (don't build payments *and* search *and* delivery routing unless asked).
2. **Identify entities & relationships** (Module 1).
3. **Define the public API / key methods** — `addToCart`, `placeOrder`, `updateStatus`.
4. **Apply patterns deliberately** — State (status), Strategy (pricing/discount), Factory (payment), Observer (notifications) — and *say why* each.
5. **Write clean code** — small classes, good names, SOLID.
6. **Walk an example** — trace one order end to end; mention concurrency and edge cases.

⚖️ **The trade-off.** Coding before clarifying builds the wrong thing; over-planning leaves no time to code. Forcing a pattern where it isn't needed is a red flag — interviewers reward *appropriate* simplicity over pattern bingo.

🍳 **Analogy.** A chef plating a dish for judges: confirm the brief, lay out components, cook with technique, then present and explain the choices. Silent cooking scores poorly even if the dish is fine.

📘 **Concept in brief.** The LLD interview process; mapping requirements to patterns; communicating trade-offs.

🔗 **Resources**
- awesome-low-level-design — "Online Food Delivery (like Swiggy)" is a worked problem in this exact theme: https://github.com/ashishps1/awesome-low-level-design
- AlgoMaster LLD write-ups: https://blog.algomaster.io

---

## Module 9 — Practice problems (Bhojan-flavoured + the classics)

🎬 **The scene.** Skill transfers only through reps. Here's a graded set, starting in our theme so the domain is familiar, then branching to the canonical interview classics.

🧗 **The problems** (each: identify entities → relationships → patterns → code → concurrency/edge cases):

**Bhojan-themed (warm, familiar domain):**
1. **Shopping Cart** — add/remove items, compute totals (Strategy for pricing). *Easy.*
2. **Order State Machine** — the full PLACED→DELIVERED lifecycle (State). *Medium.*
3. **Discount/Pricing Engine** — flat, %, BOGO, festival, stackable rules (Strategy + Decorator). *Medium.*
4. **Notification System** — push/SMS/email on status change (Observer + Factory). *Medium.*
5. **Restaurant Search/Filter** — by cuisine, rating, distance, veg/non-veg. *Medium.*
6. **Rider Assignment** — match nearest free rider; handle the two-riders-one-order race (concurrency). *Hard.*

**Canonical classics (expected in FAANG/Indian-company LLD rounds):**
7. **Parking Lot** — the rite-of-passage problem. *Medium.*
8. **Elevator System** — scheduling logic + State. *Medium/Hard.*
9. **Vending Machine** — a clean State-pattern showcase. *Medium.*
10. **Rate Limiter** — token bucket as objects (mirrors HLD Module 9). *Medium.*
11. **LRU Cache** — classic; data structures + design. *Medium.*
12. **Splitwise / BookMyShow seat booking** — concurrency + money. *Hard.*

⚖️ **Coaching note.** Don't let students chase quantity. Five problems done *deeply* — alternative designs, trade-offs spoken aloud, edge cases — beats twenty memorised. After each, ask them: "What would you change if requirement X arrived next week?"

🔗 **Resources**
- awesome-low-level-design — problem set with solutions (parking lot, elevator, vending machine, Swiggy, and more): https://github.com/ashishps1/awesome-low-level-design/tree/main/problems
- Refactoring Guru — look up the pattern each problem needs: https://refactoring.guru/design-patterns

---

## Module 10 — Mock plan & polish

🧠 **The plan.** 1 timed LLD mock per week for 4–6 weeks. Alternate: (a) student designs out loud + codes on a shared editor; (b) student reviews a peer's design and critiques the trade-offs. Record the sessions; the replay is where the learning happens.

**Red flags to coach out:**
- Jumping to code before clarifying scope and entities.
- "Pattern bingo" — forcing patterns where plain code is clearer.
- A god-class that ignores Single Responsibility.
- Ignoring concurrency and edge cases entirely.
- Coding in silence.

**Green flags to build:**
- Naming entities and relationships first.
- Choosing a pattern *and saying what future change it makes cheap*.
- Small, well-named, single-responsibility classes.
- Proactively raising concurrency and edge cases.

🔗 **Resources**
- Hello Interview — Low-Level Design guide & practice: https://www.hellointerview.com/
- awesome-low-level-design — full curriculum to work through: https://github.com/ashishps1/awesome-low-level-design
- Refactoring Guru — keep this open as a lifelong reference: https://refactoring.guru

---

### One last word from your mentor
HLD and LLD are the same skill at two zoom levels: *make deliberate decisions and own the trade-offs.* In HLD you trade consistency for availability; in LLD you trade simplicity for flexibility. When a student can look at Bhojan and say *"I used the State pattern here because order statuses have strict legal transitions, and it cost me a few extra classes — worth it"* — they're not memorising. They're designing.
