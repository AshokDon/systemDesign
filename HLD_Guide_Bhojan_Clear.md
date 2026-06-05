# High-Level Design (HLD) — A Clear, Beginner-Friendly Course

### Built around one app: **Bhojan**, a food delivery service (like Swiggy / Zomato / DoorDash)

---

## How to read this guide

We will grow one app, **Bhojan**, from a tiny weekend project into a system that serves millions of people. Each module adds one new idea, and that idea always appears *because the app grew and forced us to need it*. So read the modules in order — each one solves a problem the previous one created.

Every module is written the same simple way:

- **What this module teaches** — the point, in one sentence.
- **The situation** — what is happening in Bhojan right now, in plain words.
- 💡 **Real-world example** — a concrete example shown as a flow (`A → B → C`), plus the one key idea to remember.
- **Think about it** — a question or two to pause on.
- **What we do** — the decision, in plain words.
- **The trade-off** — what that decision costs us (there is always a cost).
- **Simple analogy** — the idea explained with something familiar.
- **Key words** — every technical word, defined in plain language.
- **Learn more** — links to good, free resources.

There is no perfect design, only trade-offs you choose on purpose. By the end, a student should be able to explain not just *what* they would build, but *why*, and *what it costs*.

---

## Module 1 — Following one search through the system

**What this module teaches:** What actually happens, step by step, when a single user searches for food.

**The situation:** It's Bhojan's first day. Everything is as small as it can be — one person, holding one phone, opening the app. Behind the app there is just one computer, called a **server**, that receives requests and answers them. The user searches "biryani near me." We are going to follow that *one* search through the system and name every stop it makes.

> 💡 **Real-world example: one biryani search**
> `user taps search → phone sends the request over the internet → DNS looks up the server's address → a secure connection opens (TCP + TLS) → server receives the request → database looks up nearby biryani restaurants → results travel back → the list appears on screen`
> The key point: even the simplest action is not one step — it's a chain of stops, and each stop adds a little delay. Everything later in this course is about making this chain faster and able to handle millions of users at once.

**Think about it:** When the user taps search, how does their phone even know *which* computer to talk to? Which stop in the chain do you think is slowest?

**What we do:** Nothing fancy yet — one server answers the request directly. The goal here is just to *understand the chain* before we start improving it.

**The trade-off:** Every stop we add later buys us speed or scale, but each one is also a new place where things can slow down or break. Keep that balance in mind for the whole course.

**Simple analogy:** Ordering at a restaurant. You ask the waiter (the request), the waiter walks to the kitchen (the server), the kitchen checks the pantry (the database), and your food walks back to you (the response). DNS is just *finding which restaurant in the city to walk into.*

**Key words:** *Server* = a computer that runs the app and answers requests. *DNS* = the internet's phone book; turns a name like `bhojan.app` into a numeric address. *TCP + TLS* = opening a connection and making it secure. *Latency* = how long one trip takes. *Throughput* = how many trips happen per second.

**Learn more:** System Design Primer — https://github.com/donnemartin/system-design-primer · Hello Interview — https://www.hellointerview.com/learn/system-design/in-a-hurry/introduction · Gaurav Sen (simple videos) — https://www.youtube.com/@gkcs

---

## Module 2 — Handling many users at once (load balancing)

**What this module teaches:** How to keep the app working when one server is no longer enough.

**The situation:** Bhojan became popular. At lunchtime, thousands of people open the app at the same moment. The single server runs out of capacity, requests time out, and users get error screens.

> 💡 **Real-world example: surviving the lunch rush**
> `10,000 users → load balancer (a traffic director) → sends each request to whichever server is free → Server 1 / Server 2 / Server 3 (all identical) → any of them can answer`
> The key point: instead of one big server, we run *many identical servers* and put a **load balancer** in front to spread the work. For this to work, no single server is allowed to "remember" a user privately — shared information (like login sessions) is kept in one common place all servers can read.

**Think about it:** Should we buy one *bigger* server, or *more* servers? If a user's first request is handled by Server 1, what happens when their next request goes to Server 2?

**What we do:** Run many identical servers and place a load balancer in front of them (this is called **scaling horizontally**). Make the servers **stateless**, meaning they keep no private memory of a user — session data lives in a shared store (such as Redis) so any server can handle any request.

**The trade-off:** This gives us almost unlimited room to grow and survives a server crashing. But it adds complexity, and the load balancer itself must be backed up — otherwise it becomes the single thing that, if it fails, takes down everything.

**Simple analogy:** One exhausted cook can't feed a packed restaurant. So we hire ten identical cooks and add a host (the load balancer) who sends each new order to whichever cook is free. The cooks can't keep private notes — every order ticket sits on a shared rail that any cook can read.

**Key words:** *Load balancer* = a traffic director that spreads requests across servers. *Horizontal scaling* = adding more servers (vs. *vertical scaling* = making one server bigger). *Stateless* = a server keeps no private memory between requests.

**Learn more:** System Design Primer ("Load balancer") — https://github.com/donnemartin/system-design-primer · ByteByteGo — https://www.youtube.com/@ByteByteGo

---

## Module 3 — Making it fast (caching and the CDN)

**What this module teaches:** How to stop doing the same slow work over and over.

**The situation:** Every time anyone opens a restaurant page, Bhojan asks the database for the same menu, the same photos, the same prices. The menu hasn't changed in a week, yet we fetch it tens of thousands of times an hour. This is slow and wasteful.

> 💡 **Real-world example: loading a menu instantly**
> `user opens a restaurant → app checks the cache first → if the menu is there (a "hit") → return it instantly → if it is not there (a "miss") → fetch from the database, then save a copy in the cache for next time`
> The key point: a **cache** is a small, fast store that keeps copies of things people ask for often, so we rarely bother the slow database. Photos and other files are served from a **CDN** — copies kept on computers physically near the user.

**Think about it:** What in Bhojan changes *rarely* but is read *constantly*? And when a restaurant *does* change a price, how do we make sure people stop seeing the old one?

**What we do:** Keep frequently-read data (like menus) in a fast in-memory cache, and serve images and files from a CDN close to the user. Give cached items a time limit (a **TTL**, "time to live"), and clear the cached copy whenever the real data changes.

**The trade-off:** Caching trades **freshness for speed**. A cached price might be a little out of date. The hardest part is knowing *when* to clear the cache — clear too rarely and people see stale data; clear too often and you lose the benefit.

**Simple analogy:** A **CDN** is a chain of neighbourhood kitchens, so the food travels 2 km instead of 2000 km. A **cache** is the "specials board" at the front of the restaurant — written once, read by everyone — but someone must remember to wipe it when the special changes.

**Key words:** *Cache* = a small, fast store of frequently-used copies. *CDN (Content Delivery Network)* = servers near the user that serve files quickly. *TTL* = how long a cached copy is allowed to live before it's refreshed. *Hit/Miss* = whether the data was found in the cache or not.

**Learn more:** System Design Primer ("Caching") — https://github.com/donnemartin/system-design-primer · ByteByteGo — https://www.youtube.com/@ByteByteGo

---

## Module 4 — Storing the data (SQL vs NoSQL)

**What this module teaches:** How to choose the right *kind* of database for each *kind* of data.

**The situation:** Right now, everything — users, orders, payments, menus, reviews, rider locations — lives in one database. Some of this data needs perfect accuracy (money). Some of it is enormous and simple (a rider's location, sent every few seconds). Treating them the same is causing slow queries.

> 💡 **Real-world example: two kinds of data, two kinds of storage**
> `a new order with a payment → needs to be exact and reliable (never charge half) → store in a SQL database`
> `a rider's GPS location, sent every 3 seconds → huge volume, very simple → store in a NoSQL database`
> The key point: **SQL** databases give strong guarantees (perfect for money), while **NoSQL** databases are simpler and grow more easily (perfect for huge, simple, fast-changing data). There is no "best" database — only the best *fit* for each job.

**Think about it:** Which Bhojan data must *never* be wrong, even a little? Which data is so large and simple that strict rules would just slow it down?

**What we do:** Use a SQL database for orders and payments (because it guarantees that money operations either fully happen or fully don't — this guarantee is called **ACID**). Use NoSQL where it fits, such as a fast store for rider locations. Add an **index** (a lookup shortcut) on columns we search by, so queries are fast.

**The trade-off:** SQL is reliable and powerful for complex questions, but harder to spread across many machines. NoSQL spreads out easily and is flexible, but usually gives up some guarantees. An index makes reading faster but makes writing a little slower and uses extra space.

**Simple analogy:** SQL is a strict accountant's ledger — every entry must balance, nothing is ever lost. NoSQL is a wall of sticky notes — fast to add and grab, but don't ask it to balance your books. An **index** is the tabbed thumb-index on a thick cookbook: finding a recipe is instant, but every new recipe means re-tabbing.

**Key words:** *SQL database* = strict, table-based, strong guarantees. *NoSQL database* = flexible, easy to scale, fewer guarantees. *ACID* = the promise that a money operation fully happens or fully doesn't. *Index* = a shortcut that makes searches fast.

**Learn more:** System Design Primer ("Databases") — https://github.com/donnemartin/system-design-primer · Book: *Designing Data-Intensive Applications* — https://dataintensive.net · Arpit Bhayani — https://www.youtube.com/@AsliEngineering

---

## Module 5 — Growing beyond one database (replication and sharding)

**What this module teaches:** How to survive a database crash, and how to store more data than one machine can hold.

**The situation:** Bhojan is now in 30 cities. The single database is full, and worse — if that one machine dies, *all* of Bhojan goes dark.

> 💡 **Real-world example: copies and splits**
> Replication: `every change to the main database → instantly copied to backup databases → if the main one dies → a backup takes over`
> Sharding: `users with names A–M → stored on Database 1` and `users N–Z → stored on Database 2 → the load is split in half`
> The key point: **replication** makes copies so a crash doesn't lose data. **Sharding** splits the data across machines so no single machine has to hold it all.

**Think about it:** To survive one machine dying, what is the least you need? And if you split orders by *city*, what happens to the machine holding a very large city at 1 PM?

**What we do:** **Replicate** the database (keep live backup copies) so we survive crashes and can read from backups. **Shard** (split) the data across machines. Choose the split carefully — splitting by city overloads big cities, so we usually split using a method that spreads everyone evenly (this even-spreading method is called **consistent hashing**).

**The trade-off:** A backup copy can be a moment behind the original (called **replication lag**), so a user might place an order and not see it for a second. Splitting data makes "ask across all machines" questions slow. And choosing the *wrong* split key is one of the most expensive mistakes to fix later.

**Simple analogy:** **Replication** is photocopying the ledger so a coffee spill doesn't destroy your business. **Sharding** is opening branch offices, each holding one region's records — fast locally, but "show me every customer in the country" now means phoning every branch.

**Key words:** *Replication* = keeping live backup copies of the database. *Replication lag* = a backup being slightly behind. *Sharding (partitioning)* = splitting data across machines. *Hot spot* = one overloaded machine because the split was uneven.

**Learn more:** System Design Primer ("Replication", "Sharding") — https://github.com/donnemartin/system-design-primer · ByteByteGo (consistent hashing) — https://www.youtube.com/@ByteByteGo

---

## Module 6 — Choosing between correctness and staying online (CAP)

**What this module teaches:** When the network breaks between machines, you must choose to be either *correct* or *available* — and the right choice is different for different features.

**The situation:** The connection between two of Bhojan's data centers breaks for a few seconds. During this break, the two sides can't talk. A user tries to act. Do we let them (risking that the two sides disagree), or stop them until the network heals?

> 💡 **Real-world example: same outage, two different choices**
> `payment request during the outage → choose correctness → refuse the action, because charging twice is worse than waiting`
> `menu view request during the outage → choose availability → show the menu even if it might be a few seconds old, because being online matters more here`
> The key point: this is the **CAP** idea — during a network break you pick **Consistency** (always correct) or **Availability** (always responding). Money chooses correct. Browsing chooses available. Don't use one rule for everything.

**Think about it:** For a user's wallet balance, is it better to show a possibly-wrong number, or to show nothing for a moment? For the restaurant menu, is a few seconds of staleness a real problem?

**What we do:** Decide the rule *per feature*. Money and payments → choose **strong consistency** (better to fail safely than to be wrong). Menus, ratings, "people also ordered" → choose **eventual consistency** (it's fine to be a moment out of date if we stay fast and online).

**The trade-off:** Strong consistency is safe but slower and can refuse requests during problems. Eventual consistency is fast and always-on but can briefly show slightly old data. The skilled move is saying out loud *which* you chose for *which* feature, and why.

**Simple analogy:** A **shared bank account** between two people: both must agree before spending (safe, slow). A **group chat** about where to eat: messages can arrive slightly out of order and nobody is harmed (fast, relaxed). You would never run your bank like a group chat.

**Key words:** *CAP* = during a network break, choose Consistency or Availability. *Strong consistency* = always shows the correct, latest value. *Eventual consistency* = may be briefly out of date, but catches up.

**Learn more:** System Design Primer ("Consistency patterns", "CAP theorem") — https://github.com/donnemartin/system-design-primer · Hello Interview — https://www.hellointerview.com/learn/system-design/in-a-hurry/core-concepts

---

## Module 7 — Doing slow work in the background (queues and async)

**What this module teaches:** How to make an action feel instant by doing the extra work *afterwards* instead of all at once.

**The situation:** When a user places an order, Bhojan must do many things: charge the card, tell the restaurant, find a rider, send a push notification, email a receipt, update analytics. If we do all of these *before* saying "Order placed," the button takes 6 seconds — and if the email service is down, the whole order fails.

> 💡 **Real-world example: place order, then handle the rest later**
> `user taps "Place order" → order and payment confirmed immediately → an "OrderPlaced" message is dropped into a queue → separate workers pick it up and, at their own pace, → notify the restaurant / find a rider / send the push / email the receipt / update analytics`
> The key point: a **message queue** is a waiting line for tasks. The user is told "done" right away, and the slower tasks happen in the background. If one background task's service is briefly down, its message simply waits in the queue until the service is back.

**Think about it:** Which of those tasks must truly finish *before* we tell the user "Order placed"? Which can safely happen a moment later? If the rider-matching service is down for 10 seconds, should the whole order fail?

**What we do:** Confirm the order and payment immediately (this part is **synchronous** — it happens right away). Put a message on a **queue** for everything else, and let independent **workers** handle those tasks **asynchronously** (later, in the background).

**The trade-off:** This makes the app feel instant and keeps it working even when a background service hiccups. The cost is more moving parts, and some results arrive a little later (the receipt email might come a few seconds after the order).

**Simple analogy:** A restaurant's order rail. The waiter clips your ticket and immediately goes back to serving other tables (asynchronous). The grill, the fryer, and the dessert station each grab tickets when they're ready. Nobody freezes, waiting for dessert before taking the next table.

**Key words:** *Synchronous* = happens right now, the user waits for it. *Asynchronous* = happens later, in the background. *Message queue* = a waiting line of tasks to be done. *Worker* = a process that picks tasks off the queue and does them.

**Learn more:** System Design Primer ("Asynchronism", "Message queues") — https://github.com/donnemartin/system-design-primer · Hussein Nasser — https://www.youtube.com/@hnasr

---

## Module 8 — Live location and finding the nearest rider (geo + real-time)

**What this module teaches:** How to track many moving riders, and quickly find the nearest one for a new order.

**The situation:** Users want to watch their rider's dot move on the map. Riders' phones report their location every few seconds. And when a new order appears, we must instantly find the *nearest free* riders — without checking every rider in the whole country.

> 💡 **Real-world example: matching a rider, fast**
> `rider's phone reports its location every few seconds → saved in a location index that groups the map into small squares (called geohashing) → a new order appears at a restaurant → we only check riders in the nearby squares → return the closest free ones`
> And for the live map: `rider moves → server pushes the new position to the user's phone over a kept-open connection (a WebSocket) → the dot moves`
> The key point: don't scan everyone — divide the map into squares and only look at nearby ones. And to show live movement, let the server *push* updates instead of the phone constantly asking.

**Think about it:** To show a moving dot, should the phone keep asking "where is the rider now?" every second, or should the server just *tell* it when there's a change? And how do you find nearby riders without scanning the entire country?

**What we do:** Use a kept-open connection called a **WebSocket** to push live location to the user (instead of the phone asking again and again). Store rider locations in a **geo-index** (like geohashing), so a "who's nearby?" question only checks the relevant map squares.

**The trade-off:** WebSockets give true real-time updates but hold many connections open at once, which is more to manage. Geo-indexes make "who's nearby" cheap, but every location update has a cost, and you must pick a good square size (too big = too many candidates; too small = many squares to check near edges).

**Simple analogy:** Constantly asking is a child in the car saying "are we there yet?" every 10 seconds. A WebSocket is the parent simply *telling* them when something changes. Geohashing is dividing the city into a grid so the dispatcher only radios drivers in *this* square, not the whole city.

**Key words:** *WebSocket* = a connection that stays open so the server can push updates instantly. *Polling* = the phone repeatedly asking for updates. *Geohashing / geo-index* = dividing the map into squares to find nearby things fast.

**Learn more:** Gaurav Sen (location/ride design) — https://www.youtube.com/@gkcs · Hello Interview ("Proximity-Based Services") — https://www.hellointerview.com/learn/system-design/in-a-hurry/patterns

---

## Module 9 — Never charge twice, and stop abuse (idempotency and rate limiting)

**What this module teaches:** How to make sure a repeated request doesn't cause a repeated effect, and how to block floods of requests.

**The situation:** A user with a weak signal taps "Pay" twice. Also, the background system from Module 7 might re-send the same "charge card" message after a retry. Separately, a bot is hammering our coupon page 1,000 times per second.

> 💡 **Real-world example: one tap, then one more by accident**
> `user taps Pay twice → both requests carry the same unique "idempotency key" → the server sees that key was already used → it returns the original result and charges only once`
> For the bot: `bot sends 1,000 coupon requests per second → a rate limiter allows, say, 5 per second per user → the rest are blocked`
> The key point: an **idempotency key** is a unique stamp on a request, so doing it twice has the same effect as doing it once. A **rate limiter** caps how many requests someone can make in a time window.

**Think about it:** If the *same* charge request arrives twice, how do you make sure money moves only once? If two riders tap "Accept" on the same order at the same instant, who should win? How do you block a bot without blocking real users?

**What we do:** Use **idempotency keys** so repeated requests are recognized and not repeated. For two riders racing for one order, use a single atomic "claim" step so only the first succeeds. Put a **rate limiter** at the entrance to throttle abuse.

**The trade-off:** Idempotency keys add a little storage and a lookup on every action. Rate limiting protects you, but if set too strictly it can accidentally block real bursts of traffic (a flash sale can look like an attack).

**Simple analogy:** An idempotency key is a **coat-check ticket** — hand in the same ticket twice and you still get one coat, not two. A rate limiter is a **bouncer** who lets in only so many guests per minute.

**Key words:** *Idempotency* = doing something twice has the same result as doing it once. *Idempotency key* = a unique stamp that makes that possible. *Rate limiter* = a cap on requests per time window.

**Learn more:** Arpit Bhayani (idempotency, rate limiting) — https://www.youtube.com/@AsliEngineering · Hello Interview ("Dealing with Contention") — https://www.hellointerview.com/learn/system-design/in-a-hurry/patterns

---

## Module 10 — Keeping it running and knowing when it breaks (reliability and observability)

**What this module teaches:** How to notice failures early, stop one failure from spreading, and estimate how big the system needs to be.

**The situation:** It's 2 AM and orders are failing in one city. Right now you have no way to know *why*, *where*, or *how many*. Earlier, an interviewer asked, "How much traffic is 10 million orders a day?" and you froze.

> 💡 **Real-world example: a payment fails at 2 AM**
> `payment fails → the failure is written to a log → a metrics dashboard shows the error rate spike → an alert pages the on-call engineer → a trace shows exactly which service failed → a "circuit breaker" stops calling the broken service so the rest of the app keeps working`
> Estimation example: `10,000,000 orders per day ÷ 86,400 seconds in a day ≈ 116 orders per second on average → but design for the peak (lunch/dinner are several times the average)`
> The key point: you can't fix what you can't see. **Observability** (logs, metrics, alerts, traces) makes failures visible, and a **circuit breaker** contains them so one broken part doesn't drag down everything.

**Think about it:** If a payment fails right now, how would you even find out before users complain? If one service becomes slow, how do you stop it from freezing the whole app?

**What we do:** Build **observability**: write **logs** (records of what happened), track **metrics** (numbers like error rate and response time on a dashboard, with alerts), and use **tracing** (follow one order across services to see where it failed). Add **circuit breakers** (automatically stop calling a service that's failing), timeouts, and retries. And practice quick **back-of-the-envelope estimation** of traffic and storage.

**The trade-off:** Observability and backups cost money and effort, and too many alerts make people start ignoring them. Retries can make an outage worse if you retry instantly and flood the failing service — so you wait a bit longer between each retry.

**Simple analogy:** A kitchen with no thermometer, no clock, and no complaints book is flying blind. Observability is those instruments. A **circuit breaker** is the electrical fuse that trips so one faulty appliance doesn't burn down the whole kitchen.

**Key words:** *Observability* = being able to see what your system is doing (logs, metrics, traces). *Alert* = an automatic warning when something looks wrong. *Circuit breaker* = automatically stop calling a failing service so it can't take everything down. *Estimation* = rough math for traffic, storage, and bandwidth.

**Learn more:** System Design Primer ("Availability", estimation) — https://github.com/donnemartin/system-design-primer · Hello Interview (numbers to know) — https://www.hellointerview.com/learn/system-design/in-a-hurry/key-technologies

---

## Module 11 — How to answer in the interview (the framework)

**What this module teaches:** A repeatable, step-by-step way to design *any* system on the spot, so you never freeze.

**The situation:** It's interview day. The question is "Design a food delivery app." You have 45 minutes and a blank whiteboard. You now know every building block — but the test is whether you can present it in a clear order.

> 💡 **Real-world example: designing Bhojan in 6 steps**
> `1. Clarify what's needed (browse, order, pay, track) and how big (users, traffic) → 2. Estimate the scale (orders per second, storage) → 3. Design the main API and data (how an order is placed and stored) → 4. Draw the high-level picture (clients → load balancer → services → databases + cache + queue) → 5. Go deep on one piece the interviewer cares about (e.g. finding the nearest rider) → 6. Discuss what breaks at 10× the traffic and how you'd fix it`
> The key point: always start by *asking questions*, not by drawing boxes. The interviewer is scoring *how you think*, not whether you recite a memorized diagram.

**Think about it:** What is the very first thing you should do — draw boxes, or ask clarifying questions? If you only had time to go deep on one component, which would earn the most credit?

**What we do:** Follow the same six steps every time: clarify → estimate → API and data → high-level design → deep dive → trade-offs. Keep time for each step, and *talk out loud* as you go.

**The trade-off:** Spend too long clarifying and you run out of time to design; skip clarifying and you build the wrong thing. The skill is keeping each step short and narrating your reasoning.

**Simple analogy:** A good chef doesn't start cooking the second guests sit down. First they confirm how many guests and any allergies (clarify), plan the courses (architecture), then cook the signature dish with care (deep dive).

**Key words:** *Functional requirements* = what the app must *do*. *Non-functional requirements* = how well it must do it (fast, reliable, scalable). *Deep dive* = explaining one component in detail.

**Learn more:** Hello Interview (the framework) — https://www.hellointerview.com/learn/system-design/in-a-hurry/how-to-prepare · System Design Primer (worked solutions) — https://github.com/donnemartin/system-design-primer/tree/master/solutions

---

## Module 12 — The same building blocks build other systems

**What this module teaches:** That most interview questions are just *new combinations* of the ideas you already learned while building Bhojan.

**The situation:** You can design Bhojan now. But interviewers ask many different questions. The good news: you don't need to learn each one from scratch.

> 💡 **Real-world example: reusing Bhojan's parts**
> `Bhojan's background queue + notifications → becomes a Twitter/Instagram feed`
> `Bhojan's nearest-rider matching → becomes Uber / Lyft`
> `Bhojan's live WebSocket + message queue → becomes WhatsApp`
> `Bhojan's CDN + file storage → becomes YouTube / Netflix`
> The key point: you learned *patterns*, not just one app. When you get a new question, ask "which Bhojan parts does this look like?"

**Think about it:** A question asks you to design Twitter's feed. Which Bhojan modules already gave you most of the answer?

**What we do:** Practice by *transferring* patterns. For each new problem, identify the familiar pieces first, then adjust the details.

**A simple practice plan:** Do one timed mock interview per week for 4–6 weeks. Alternate between (a) designing out loud to a partner, and (b) watching a strong mock interview and critiquing it. Watch out for these common mistakes: jumping to boxes before asking questions, ignoring scale and reliability, going silent, and over-complicating the design.

**Learn more:** System Design Primer (question bank) — https://github.com/donnemartin/system-design-primer · Hello Interview (practice + company questions) — https://www.hellointerview.com/ · High Scalability (real systems) — http://highscalability.com · Arpit Bhayani (free playlist) — https://arpitbhayani.me/sys-design

---

### A final note for the teacher

Don't let students memorize Bhojan. Ask them to rebuild it from a blank page, explaining each choice and naming each cost out loud. The day a student can say *"I chose eventual consistency for the menu but strong consistency for payments, and here's what each one cost me"* — they truly understand system design.
