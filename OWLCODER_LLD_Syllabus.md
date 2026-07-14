# Backend Low-Level Design for AI-Ready Systems

**Object-Oriented Design · Design Patterns · Machine Coding**

Low-Level Design is where a vague requirement becomes clean, working, extensible code. This track takes you from the object-oriented foundations, through the reusable principles and patterns that keep a codebase easy to change, and finally into full machine-coding builds under interview conditions. Throughout, the focus stays on **AI-ready systems** — code that can add a new model, a new provider, or a new guardrail by *adding* a class, not by rewriting old ones.

**Structure:** 3 modules · 36 sessions · 3 contests as checkpoints.

---

## Module 1 — Foundations of Object-Oriented Design & Scalable Systems

Build the object-oriented thinking and concurrency foundations that every scalable, AI-ready backend rests on. By the end of this module you can turn a real-world problem into a clean class model, and reason clearly about code that runs many things at once.

**Session 1 · [Intro to LLD for Scalable & AI-Ready Systems](https://www.scaler.com/academy/mentee-dashboard/class/552453)**
Why low-level design matters. How to turn vague requirements into clean, extensible object models that survive real traffic and new AI features — and why this is a separate, weighted interview round.

**Session 2 · [OOP-1: Abstraction, Classes, Objects & Three Pillars Overview](https://www.scaler.com/academy/mentee-dashboard/class/552437)**
The building blocks: modelling real entities as classes and objects, and a map of the pillars you will master over the next sessions.

**Session 3 · [OOP-2: Encapsulation & Inheritance — Deep Dive](https://www.scaler.com/academy/mentee-dashboard/class/552461)**
Hiding internal state behind a clean interface, and reusing behaviour safely through inheritance — plus when inheritance is the wrong tool.
*Practice: 3 assignments · 7 problems*

**Session 4 · [OOP-3: Polymorphism, Abstract Classes & Interfaces](https://www.scaler.com/academy/mentee-dashboard/class/552445)**
One interface, many implementations. This is the idea that lets you swap parts of a system — like switching from one AI provider to another — without touching the rest.
*Practice: 4 assignments · 8 problems*

**Session 5 · [OOP-4: Lab — Designing a Library Management System](https://www.scaler.com/academy/mentee-dashboard/class/552469)**
Your first full design. Take a real-world problem and work it end to end: entities, attributes, relationships, and methods.
*Practice: 4 assignments · 6 problems*

**Session 6 · [Concurrency-1: Introduction to Processes and Threads](https://www.scaler.com/academy/mentee-dashboard/class/552493)**
What actually runs in parallel, and why a server needs it to serve many users at the same time.
*Practice: 9 assignments · 5 problems*

**Session 7 · [Concurrency-2: Executors and Callables](https://www.scaler.com/academy/mentee-dashboard/class/552397)**
Managing pools of workers instead of raw threads — the practical way real backends run parallel work without drowning in complexity.
*Practice: 8 assignments · 2 problems*

**Session 8 · [Concurrency-3: Introduction to Synchronization](https://www.scaler.com/academy/mentee-dashboard/class/552405)**
The bugs that appear when two threads touch the same data at once — race conditions and critical sections — and how to reason about them.
*Practice: 7 assignments · 6 problems*

**Session 9 · [Concurrency-4: Synchronization with Semaphores](https://www.scaler.com/academy/mentee-dashboard/class/552421)**
Controlling how many workers may enter a critical section at once — the tool behind safe access to shared resources.
*Practice: 8 assignments · 4 problems*

**Session 10 · [Java Advanced Concepts 1: Generics](https://www.scaler.com/academy/mentee-dashboard/class/552413)**
Writing type-safe, reusable code that works across many types without duplication.
*Practice: 9 assignments · 4 problems*

**Session 11 · [Java Advanced Concepts 2: Generics & Collections Lab](https://www.scaler.com/academy/mentee-dashboard/class/552485)**
Hands-on with the collection types you will use every day, made type-safe with generics.
*Practice: 8 assignments · 11 problems*

**Session 12 · [Java Advanced Concepts 3: Streams and Lambdas](https://www.scaler.com/academy/mentee-dashboard/class/552429)**
Expressing data transformations cleanly — the functional style that modern backends and AI data pipelines lean on.

---

## Module 2 — Design Principles & Patterns for Extensible Systems

Learn the reusable blueprints and principles that keep a growing codebase — including its AI integrations — easy to change. By the end of this module you can look at a requirement and know which pattern makes the next likely change cheap.

**Session 1 · [SOLID Principles for Extensible Systems with AI Integrations](https://www.scaler.com/academy/mentee-dashboard/class/552557)**
The five rules that decide whether adding a feature — or a new AI model — means writing a new class, or breaking working code. The backbone of every pattern that follows.

**Session 2 · [Design Patterns: Introduction & Singleton](https://www.scaler.com/academy/mentee-dashboard/class/552541)**
What a design pattern really is, and when *not* to use one. The Singleton — one shared instance — for things like config and model clients, and why to reach for it carefully.

**Session 3 · [Design Patterns: Builder](https://www.scaler.com/academy/mentee-dashboard/class/552549)**
Constructing complex objects step by step, readably — for example, assembling a multi-parameter AI request without a giant constructor.

**Session 4 · [Design Patterns: Prototype & Registry](https://www.scaler.com/academy/mentee-dashboard/class/552565)**
Cloning ready-made objects instead of rebuilding them, and looking them up by name from a central registry.

**Session 5 · [Design Patterns: Factory for Service Abstraction](https://www.scaler.com/academy/mentee-dashboard/class/552501)**
One place that decides which implementation to create. In AI work this is how you pick GPT, Claude, or a local model behind a single interface — the rest of the code never knows which one it got.

**Session 6 · [Design Patterns: Adapter & Facade](https://www.scaler.com/academy/mentee-dashboard/class/552525)**
Wrapping mismatched third-party APIs — payment gateways, or different AI providers — behind one clean interface (Adapter), and hiding a messy subsystem behind one simple entry point (Facade).

**Session 7 · [Design Patterns: Decorator & Flyweight](https://www.scaler.com/academy/mentee-dashboard/class/552517)**
Adding behaviour by wrapping objects — logging, caching, or AI guardrails layered on without changing the core (Decorator) — and sharing memory across huge numbers of similar objects (Flyweight).

**Session 8 · [Design Patterns: Behavioural Design Patterns](https://www.scaler.com/academy/mentee-dashboard/class/552509)**
Strategy, Observer, State and their family — the patterns that manage how objects change and talk to each other over time. Strategy alone is how you make pricing, scoring, or model choice swappable at runtime.

**Session 9 · [UML Diagrams](https://www.scaler.com/academy/mentee-dashboard/class/552533)**
Communicating a design fast and precisely — class and sequence diagrams — the shared language for whiteboards, interviews, and teams.

**Session 10 · [Contest 2: Design Principles & Design Patterns](https://www.scaler.com/academy/mentee-dashboard/class/552573)**
A timed checkpoint. Apply SOLID and the patterns to fresh problems, under pressure.

---

## Module 3 — Applied Design & Machine Coding

Put it all together under interview conditions. Each build starts from plain requirements and ends in working, extensible code — the exact skill a machine-coding round tests. By the end of this module you can walk into a 60–90 minute design round and ship clean code with reasons for every choice.

**Session 1 · [Machine Coding 1: How to Approach Design Problems](https://www.scaler.com/academy/mentee-dashboard/class/552645)**
The repeatable framework: clarify the scope, find the entities, define the key methods, choose patterns deliberately, then code — and narrate why.

**Session 2 · [Machine Coding 2: Design TicTacToe](https://www.scaler.com/academy/mentee-dashboard/class/552597)**
A gentle first build. Model the board, players, moves, and win logic as clean entities before writing any code.

**Session 3 · [Machine Coding 3: Code TicTacToe — Part 1](https://www.scaler.com/academy/mentee-dashboard/class/552613)**
Turn the design into working, well-structured code.

**Session 4 · [Machine Coding 4: Code TicTacToe — Part 2](https://www.scaler.com/academy/mentee-dashboard/class/552637)**
Finish and refine: edge cases, clean interfaces, and making the design easy to extend.

**Session 5 · [Machine Coding 5: Design Parking Lot](https://www.scaler.com/academy/mentee-dashboard/class/552653)**
The classic interview problem. Model levels, spots, tickets, and pricing properly — and defend the abstractions.

**Session 6 · [Machine Coding 6: Code Parking Lot](https://www.scaler.com/academy/mentee-dashboard/class/552685)**
Turn the parking-lot design into production-grade code.

**Session 7 · [Machine Coding 7: Design BookMyShow](https://www.scaler.com/academy/mentee-dashboard/class/552589)**
A harder domain: shows, seats, and bookings — with the real concurrency problem of many users grabbing the same seat at once.

**Session 8 · [Machine Coding 8: Code BookMyShow — Part 1](https://www.scaler.com/academy/mentee-dashboard/class/552621)**
Core entities and the booking flow.

**Session 9 · [Machine Coding 9: Code BookMyShow — Part 2](https://www.scaler.com/academy/mentee-dashboard/class/552629)**
Seat selection and locking — making sure two users can never book the same seat.

**Session 10 · [Machine Coding 10: Code BookMyShow — Part 3](https://www.scaler.com/academy/mentee-dashboard/class/552661)**
Payments, edge cases, and the finishing touches that separate a demo from a product.

**Session 11 · [Machine Coding 11: Design Splitwise](https://www.scaler.com/academy/mentee-dashboard/class/552669)**
Modelling shared expenses and balances. Money is involved, so correctness and clarity matter more than ever.

**Session 12 · [Machine Coding 12: Code Splitwise — Part 1](https://www.scaler.com/academy/mentee-dashboard/class/552677)**
Users, groups, expenses, and the core split logic.

**Session 13 · [Machine Coding 13: Code Splitwise — Part 2](https://www.scaler.com/academy/mentee-dashboard/class/552605)**
Settling balances and simplifying who-owes-whom.

**Session 14 · [Contest 3: Machine Coding](https://www.scaler.com/academy/mentee-dashboard/class/552581)**
The final timed build: a full problem from requirements to working code, on the clock.

---

## The arc at a glance

| Module | Focus | Sessions | You walk out able to |
|---|---|---|---|
| **1 — Foundations** | OOP + concurrency | 12 | Model a real problem as clean classes, and reason about parallel code |
| **2 — Principles & Patterns** | SOLID + design patterns + UML | 10 | Pick the pattern that makes the next change cheap, and diagram it |
| **3 — Applied Machine Coding** | Full builds under interview conditions | 14 | Ship clean, extensible code from plain requirements, on the clock |

**The through-line:** every principle and pattern here exists to answer one question — *"what change am I trying to make cheap?"* For an AI-ready backend, that change is usually a new model, a new provider, or a new safety rule. Design it well, and each of those is a new class you add. Design it badly, and each is a rewrite.
