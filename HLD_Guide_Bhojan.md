# High-Level Design (HLD) — A Mentor-Guided Course

### Built around one app: **Bhojan**, a food delivery service (think Swiggy / Zomato / DoorDash)

---

## How to read this guide

I'm going to teach you the way a senior engineer teaches a junior over many lunches: I take a real situation in our app's life, I ask *you* questions, I throw a challenge at you, and only *then* do we land on a decision — and I'll always tell you what that decision **cost** us. There is no free lunch in system design, only trade-offs you chose on purpose.

We will grow **Bhojan** from a weekend project serving one neighbourhood into a system serving millions of hungry people across cities. Every concept enters the story *exactly when the app's growth forces it to*. Don't skip ahead — each module is a problem the previous module created.

> **A rule for the whole course:** whenever I ask you a question, *actually stop and answer it in your head* before reading on. The engineers who get FAANG offers are the ones who can think out loud, not the ones who memorised answers.

**Each module follows the same rhythm:**
🎬 The scene → ❓ I ask you → 🧗 The challenge → 🧠 The decision → ⚖️ The trade-off → 🍳 Analogy → 📘 Concept → 🔗 Resources

---

## Module 1 — What *really* happens when a hungry user opens Bhojan

🎬 **The scene.** It's launch day. One user, one phone, one server in a closet. They open the app and search "biryani near me."

❓ **I ask you:** Between tapping the icon and seeing biryani on screen, how many *hops* does that request make? Where does the app even find your server? What travels over the wire?

🧗 **The challenge.** Draw the full path of a single request, naming every layer. If you can't, you can't design anything bigger — this is the alphabet.

🧠 **The decision.** The path is: phone → **DNS** (turns `bhojan.app` into an IP address) → **TCP** connection + **TLS** handshake (secure channel) → **HTTP request** to our server → server queries a database → **HTTP response** comes back → app renders it. Each hop adds latency, and we will spend the rest of this course attacking those hops.

⚖️ **The trade-off.** Every layer of indirection we add later (caches, load balancers, queues) buys us scale but adds a hop, and hops add latency. Keep that tension in mind from now on.

🍳 **Analogy.** Ordering at a restaurant: you ask the waiter (request), the waiter walks to the kitchen (server), the kitchen checks the pantry (database), and the food walks back to you (response). DNS is just *finding which restaurant* in the city to walk into.

📘 **Concept in brief.** Client–server model, DNS, TCP/UDP, TLS, the HTTP request/response lifecycle, and the difference between **latency** (how long one trip takes) and **throughput** (how many trips per second).

🔗 **Resources**
- System Design Primer — start at the README: https://github.com/donnemartin/system-design-primer
- Hello Interview, "System Design in a Hurry" (core concepts): https://www.hellointerview.com/learn/system-design/in-a-hurry/introduction
- Gaurav Sen (great fundamentals, simple analogies): https://www.youtube.com/@gkcs

---

## Module 2 — The first scaling pain: one server can't feed a city

🎬 **The scene.** Bhojan went viral in your college town. At lunch, the single server pegs at 100% CPU, requests time out, students rage-tweet.

❓ **I ask you:** Do you buy a *bigger* server, or *more* servers? If you add more servers, how does a user's request know which one to hit? And if a user is "logged in" on server A, what happens when their next request lands on server B?

🧗 **The challenge.** Get Bhojan to survive the lunch rush without a single server melting — and without users getting logged out randomly.

🧠 **The decision.** Put a **load balancer** in front and run *many* identical app servers behind it (horizontal scaling). Crucially, make the servers **stateless** — store session data in a shared store (e.g. Redis), not in server memory — so any server can handle any request. Use **L7 (application-layer)** load balancing so we can route by path later (e.g. `/payments` to a special pool).

⚖️ **The trade-off.** Horizontal scaling gives near-limitless headroom and fault tolerance, but you *lose* the simplicity of in-memory state, you add a network hop, and the load balancer itself becomes something you must make redundant (or it's a single point of failure).

🍳 **Analogy.** One overworked chef vs. a kitchen of ten interchangeable line cooks with a head waiter (load balancer) assigning each order to whoever's free. The cooks can't keep private notes — all order tickets live on a shared rail anyone can read.

📘 **Concept in brief.** Vertical vs. horizontal scaling, stateless services, load balancing (L4 vs L7, round-robin / least-connections), eliminating single points of failure.

🔗 **Resources**
- System Design Primer → "Load balancer" and "Application layer" sections: https://github.com/donnemartin/system-design-primer
- ByteByteGo (visual breakdowns): https://www.youtube.com/@ByteByteGo

---

## Module 3 — The menu loads slowly: caching and the CDN

🎬 **The scene.** Every time *anyone* opens a restaurant, we hit the database for the same menu, the same photos, the same prices. The menu hasn't changed in a week, yet we re-fetch it 50,000 times an hour.

❓ **I ask you:** What in Bhojan changes *rarely* but is read *constantly*? Where is the closest place you could keep a copy so you don't bother the database? And when the restaurant *does* change a price — how does the world find out?

🧗 **The challenge.** Make menu and restaurant pages feel instant, globally, without hammering the database — and without showing a ₹200 dish at last week's ₹150.

🧠 **The decision.** Layer your caches: a **CDN** for images and static assets (served from a server physically near the user), and an in-memory cache (Redis/Memcached) for hot menu data with a **TTL** and a **cache-aside** read pattern. For price changes, invalidate the cache key on write.

⚖️ **The trade-off.** Caching trades **freshness for speed**. A cached price might be slightly stale (the cost of the TTL). The hardest problem in computing lives here: **cache invalidation**. Get the TTL wrong and you either serve stale data or you stampede the database when many keys expire at once (the "thundering herd").

🍳 **Analogy.** A CDN is a chain of neighbourhood kitchens so your food travels 2 km, not 2000. A cache is the specials board at the front — written once, read by everyone — but someone has to remember to wipe it when the special changes.

📘 **Concept in brief.** CDN, cache layers (client/CDN/app/DB), cache-aside vs write-through, eviction (LRU/LFU), TTLs, cache invalidation, thundering herd.

🔗 **Resources**
- System Design Primer → "Caching" section: https://github.com/donnemartin/system-design-primer
- ByteByteGo on caching strategies: https://www.youtube.com/@ByteByteGo
- Hussein Nasser (deep backend/infra): https://www.youtube.com/@hnasr

---

## Module 4 — The database is the new bottleneck: SQL vs NoSQL

🎬 **The scene.** Orders, users, restaurants, menus, payments, reviews — all in one relational database. Reads are cached now, but *writes* (every order, every status update) are piling up, and some queries crawl.

❓ **I ask you:** Which Bhojan data is highly relational and needs strong guarantees (hint: money)? Which is huge, simple, and write-heavy (hint: location pings, logs)? Should *all* of it live in the same kind of database? What's actually making the slow query slow?

🧗 **The challenge.** Pick the right storage for each kind of Bhojan data and make the slow queries fast.

🧠 **The decision.** Use the right tool per job: a **relational (SQL)** database for orders and payments (you need **ACID** transactions — you cannot half-charge someone), and **NoSQL** where it fits (a document store for flexible menus, a wide-column or key-value store for high-volume rider location pings). Add **indexes** on the columns you filter and join by; understand that an index speeds reads but slows writes and costs space.

⚖️ **The trade-off.** SQL gives you transactions and rich queries but is harder to scale horizontally. NoSQL scales out easily and is flexible, but you often give up joins and strong consistency. Indexes speed reads at the cost of write throughput and storage. There is no "best database," only the best *fit*.

🍳 **Analogy.** SQL is a strict accountant's ledger — every entry balances, nothing is lost. NoSQL is a wall of sticky notes — fast to slap up and grab, but don't ask it to reconcile your books. An index is the tabbed thumb-index on a fat cookbook: finding a recipe is instant, but every new recipe means re-tabbing.

📘 **Concept in brief.** SQL vs NoSQL (key-value, document, wide-column, graph), ACID, normalization vs denormalization, indexing and its costs.

🔗 **Resources**
- System Design Primer → "Databases" (SQL & NoSQL) section: https://github.com/donnemartin/system-design-primer
- *Designing Data-Intensive Applications* — the foundational book (Ch. 2–3): https://dataintensive.net
- Arpit Bhayani / Asli Engineering (database internals, first-principles): https://www.youtube.com/@AsliEngineering

---

## Module 5 — One database box can't hold a nation: replication & sharding

🎬 **The scene.** Bhojan is in 30 cities. The single primary database is at its disk and memory limit, and if it dies, *all of Bhojan* goes dark.

❓ **I ask you:** If you want to survive a database crash, what's the minimum you need? If one machine can't *hold* all the data, how do you split it — and what do you split it *by*? What happens if every order in Bangalore lands on the same shard at 1 PM?

🧗 **The challenge.** Make the database survive a node failure *and* hold more data than one machine can, without creating a "hot" shard that melts.

🧠 **The decision.** **Replicate** (leader–follower) for availability and read scaling — followers serve reads, and one can be promoted if the leader dies. **Shard (partition)** to split data across machines. Choose the shard key carefully: sharding orders by `city` is intuitive but creates hot shards in big cities; **consistent hashing** on `user_id` or `order_id` spreads load evenly and minimises reshuffling when you add nodes.

⚖️ **The trade-off.** Replication introduces **replication lag** — a follower might serve a slightly old read (you ordered, hit refresh, and the order isn't there yet). Sharding kills cross-shard queries and transactions (joining data across cities is now painful). A bad shard key is one of the most expensive mistakes you can make — fixing it later means re-sharding live.

🍳 **Analogy.** Replication is photocopying the ledger so a coffee spill doesn't lose your business. Sharding is opening branch offices, each holding one region's records — fast locally, but "show me every customer nationwide" now means calling every branch.

📘 **Concept in brief.** Replication (leader-follower, leaderless), replication lag, partitioning/sharding (range vs hash), consistent hashing, hot spots.

🔗 **Resources**
- System Design Primer → "Database replication" & "Sharding": https://github.com/donnemartin/system-design-primer
- ByteByteGo on consistent hashing: https://www.youtube.com/@ByteByteGo
- *Designing Data-Intensive Applications*, Ch. 5–6: https://dataintensive.net

---

## Module 6 — The deepest fork in the road: consistency vs availability

🎬 **The scene.** A network partition splits our datacenters. A user in Hyderabad places an order. Do we accept it (risking that two nodes disagree on stock) or reject it (annoying the user) until the network heals?

❓ **I ask you:** For Bhojan's *wallet balance*, would you rather show a wrong number or show nothing? For the *restaurant menu*, is being a few seconds stale acceptable? Should every part of the app make the same choice?

🧗 **The challenge.** Decide the consistency model **per feature** — and defend each choice.

🧠 **The decision.** Apply **CAP**: during a partition you choose Consistency *or* Availability. Money (wallet, payment) → choose **strong consistency** (better to fail than to double-spend). Menu, restaurant rating, "people also ordered" → **eventual consistency** is fine (speed and availability matter more than being a second out of date). Use **PACELC** to remember that even with no partition, you still trade latency vs consistency every day.

⚖️ **The trade-off.** Strong consistency costs latency and availability — coordinating nodes is slow and fails closed. Eventual consistency is fast and always-on but can briefly show conflicting data. The senior-engineer move is recognising that *different data deserves different guarantees*, and saying so explicitly.

🍳 **Analogy.** A shared bank account between spouses: you both must agree before spending (strong, slow, safe). A group chat about where to eat: messages can arrive slightly out of order and it's fine (eventual, fast). You wouldn't run your bank like a group chat.

📘 **Concept in brief.** CAP theorem, PACELC, consistency models (strong, eventual, read-your-writes, causal).

🔗 **Resources**
- System Design Primer → "Consistency patterns" & "CAP theorem": https://github.com/donnemartin/system-design-primer
- Hello Interview core concepts: https://www.hellointerview.com/learn/system-design/in-a-hurry/core-concepts
- *Designing Data-Intensive Applications*, Ch. 9: https://dataintensive.net

---

## Module 7 — Decoupling the kitchen: message queues & async processing

🎬 **The scene.** When an order is placed, Bhojan must: charge the card, notify the restaurant, find a rider, send the user a push, update analytics, email a receipt. Doing all of that *synchronously* makes "Place Order" take 6 seconds — and if the email service is down, the whole order fails.

❓ **I ask you:** Which of those steps must finish *before* we tell the user "Order placed"? Which can happen a moment later? What should happen if the rider-matching service is temporarily down — fail the order, or retry?

🧗 **The challenge.** Make "Place Order" feel instant and survive a downstream service being slow or briefly offline.

🧠 **The decision.** Confirm the order and payment **synchronously**, then drop an `OrderPlaced` event onto a **message queue / event stream** (e.g. Kafka/RabbitMQ). Independent **consumers** handle notifications, rider matching, analytics, and email **asynchronously**. If a consumer is down, messages wait in the queue and get processed when it recovers.

⚖️ **The trade-off.** Async buys you responsiveness, resilience, and independent scaling — at the cost of **complexity** and **eventual consistency** (the receipt email arrives a few seconds later). You now must handle retries, ordering, and duplicate deliveries (which sets up the next module).

🍳 **Analogy.** A restaurant kitchen with an order rail: the waiter clips the ticket and immediately goes back to customers (async). The grill, the fryer, and the dessert station each pick up tickets at their own pace. Nobody stands frozen waiting for dessert before taking the next table.

📘 **Concept in brief.** Message queues vs event streaming, producers/consumers, pub-sub, async processing, backpressure, sync-vs-async decision-making.

🔗 **Resources**
- System Design Primer → "Asynchronism" & "Message queues": https://github.com/donnemartin/system-design-primer
- Hussein Nasser on messaging systems: https://www.youtube.com/@hnasr
- ByteByteGo on Kafka / event-driven design: https://www.youtube.com/@ByteByteGo

---

## Module 8 — "Where's my rider?": real-time location & proximity

🎬 **The scene.** Users want to watch their rider's dot move on the map. Riders' phones ping their GPS every few seconds. And when an order drops, we must find the *nearest available* riders, fast.

❓ **I ask you:** How do you push a moving dot to a phone — does the phone keep asking, or does the server push? How do you answer "which riders are within 2 km of this restaurant" without scanning every rider in the country?

🧗 **The challenge.** Track thousands of moving riders and match the nearest ones to new orders in milliseconds.

🧠 **The decision.** Use **WebSockets** (a persistent connection) to push live location to the user instead of constant polling. For "nearest riders," index locations with a **geospatial scheme** — geohashing or a quadtree/R-tree (e.g. Redis GEO commands) — so a proximity query touches only the relevant cells, not the whole dataset.

⚖️ **The trade-off.** WebSockets give true real-time updates but hold open many connections (state to manage, harder to load-balance). Geo-indexes make proximity queries cheap but add write cost on every location update and require choosing a cell granularity (too coarse = too many candidates; too fine = lots of cells to scan near borders).

🍳 **Analogy.** Polling is a kid asking "are we there yet?" every 10 seconds. A WebSocket is the parent just *telling* them when something changes. Geohashing is dividing the city into a grid so the dispatcher only radios drivers in *this* square, not the whole city.

📘 **Concept in brief.** Polling vs long-polling vs WebSockets vs SSE, geospatial indexing (geohash, quadtree), proximity search.

🔗 **Resources**
- System Design Primer (real-world architectures & "Communication"): https://github.com/donnemartin/system-design-primer
- Gaurav Sen — designing location/ride systems: https://www.youtube.com/@gkcs
- Hello Interview — "Proximity-Based Services" pattern: https://www.hellointerview.com/learn/system-design/in-a-hurry/patterns

---

## Module 9 — Never charge twice: idempotency, rate limiting, coordination

🎬 **The scene.** A user with bad signal taps "Pay" twice. The retry from Module 7's queue re-delivers the same `ChargeCard` event. Meanwhile a bot is hammering our coupon endpoint 1000 times a second.

❓ **I ask you:** If the *same* charge request arrives twice, how do you make sure money moves only once? Two riders accept the same order at the same instant — who wins? How do you stop the bot without hurting real users?

🧗 **The challenge.** Guarantee "charge exactly once," let only one rider win a contested order, and throttle abuse.

🧠 **The decision.** **Idempotency keys**: the client sends a unique key with the payment; the server records it, so a duplicate request returns the original result instead of charging again. For the contested order, use a **distributed lock** or an atomic conditional update (compare-and-set on `order.status`). For abuse, apply a **rate limiter** (token bucket / sliding window) at the gateway.

⚖️ **The trade-off.** Idempotency adds storage and a lookup on every write. Distributed locks add latency and a new failure mode (what if the lock holder dies still holding it?) — so prefer atomic DB operations when you can. Rate limiting protects you but risks blocking legitimate bursts (a flash sale looks a lot like an attack).

🍳 **Analogy.** Idempotency is a coat-check ticket: hand in the same ticket twice and you still get one coat, not two. The order lock is a single "claimed" stamp on a ticket — first rider to stamp it wins. The rate limiter is the bouncer letting in a fixed number of guests per minute.

📘 **Concept in brief.** Idempotency, at-least-once vs exactly-once, distributed locks, optimistic vs pessimistic concurrency, rate limiting algorithms (token bucket, leaky bucket, sliding window).

🔗 **Resources**
- System Design Primer (talking points & trade-offs throughout): https://github.com/donnemartin/system-design-primer
- Arpit Bhayani on idempotency & rate limiting (first-principles): https://www.youtube.com/@AsliEngineering
- Hello Interview — "Dealing with Contention" pattern: https://www.hellointerview.com/learn/system-design/in-a-hurry/patterns

---

## Module 10 — Keeping Bhojan alive at 2 AM: reliability, observability, estimation

🎬 **The scene.** It's 2 AM, you're on call, and orders are failing in one city. You don't know *why*, *where*, or *how many*. Before that, an interviewer asked you, "How much storage does Bhojan need per year?" and you froze.

❓ **I ask you:** If a payment fails, how would you even *find out* before users tweet about it? If one dependency is slow, how do you stop it dragging the whole app down? And quickly — how many orders/second is 10 million orders/day?

🧗 **The challenge.** Make failures visible and contained, and learn to estimate capacity on the spot.

🧠 **The decision.** Build the three pillars of **observability**: structured **logs**, **metrics** (dashboards + alerts on error rate, latency, throughput), and **distributed tracing** (follow one order across services). Add resilience patterns — **circuit breakers**, timeouts, retries with backoff, and **graceful degradation** (if recommendations are down, still let people order). And practice **back-of-the-envelope estimation**: 10M orders/day ≈ 116/sec average, but design for the **peak** (lunch/dinner spikes are several times the average).

⚖️ **The trade-off.** Observability and redundancy cost money and engineering time, and over-alerting causes fatigue (people start ignoring pages). Retries can amplify an outage into a self-inflicted DDoS if you don't add backoff. Estimation is deliberately rough — precision is a trap; the goal is the right *order of magnitude*.

🍳 **Analogy.** A restaurant without a thermometer, a clock, or a complaints book is flying blind. Observability is those instruments. A circuit breaker is the fuse that trips so one bad appliance doesn't burn down the kitchen.

📘 **Concept in brief.** Logging/metrics/tracing, SLAs/SLOs, redundancy & failover, circuit breakers, retries/backoff, graceful degradation, capacity estimation (QPS, storage, bandwidth).

🔗 **Resources**
- System Design Primer → "Performance vs scalability," "Availability," estimation cheatsheet: https://github.com/donnemartin/system-design-primer
- Hello Interview — numbers to know: https://www.hellointerview.com/learn/system-design/in-a-hurry/key-technologies
- ByteByteGo on observability & resiliency: https://www.youtube.com/@ByteByteGo

---

## Module 11 — Putting it together: the interview framework, applied to "Design Bhojan"

🎬 **The scene.** Interview day. The prompt: "Design a food delivery app." You have 45 minutes and a blank whiteboard. You now know every building block — but knowledge isn't the test. *Structure* is.

❓ **I ask you:** What's the very first thing you should do — draw boxes, or ask questions? If you had to cut to ONE component to go deep on, which earns the most points?

🧗 **The challenge.** Run a clean, time-boxed design of Bhojan that an interviewer can follow without getting lost.

🧠 **The decision.** Follow a repeatable 6-step flow:
1. **Clarify requirements** — functional (browse, order, pay, track) + non-functional (scale, latency, availability). Scope it; don't try to build everything.
2. **Estimate** — users, orders/sec at peak, storage, bandwidth.
3. **API + data model** — define `placeOrder`, `getRestaurants`, the core entities.
4. **High-level architecture** — clients → load balancer → services (order, restaurant, payment, location, notification) → datastores + queue + cache.
5. **Deep dive** — pick 1–2 areas the interviewer steers toward (rider matching, exactly-once payment) and go deep.
6. **Bottlenecks & trade-offs** — name what breaks at 10×, and what you'd do.

⚖️ **The trade-off.** Spending too long clarifying eats your design time; skipping it builds the wrong system. The skill is *timeboxing* each phase and **narrating your reasoning** — interviewers score how you think, not whether you recite the "right" diagram.

🍳 **Analogy.** A good chef doesn't start cooking the moment a table is seated — they confirm allergies and the number of guests first (requirements), plan the courses (architecture), then cook the signature dish with care (deep dive).

📘 **Concept in brief.** The end-to-end interview framework; driving the conversation; managing scope and time.

🔗 **Resources**
- Hello Interview — the delivery framework & "how to prepare": https://www.hellointerview.com/learn/system-design/in-a-hurry/how-to-prepare
- System Design Primer — worked solutions (study the *structure*, in your own words): https://github.com/donnemartin/system-design-primer/tree/master/solutions

---

## Module 12 — Going further: variant problems & a mock plan

🎬 **The scene.** You can design Bhojan. But interviewers vary the prompt. Can you transfer the skill?

🧗 **The challenge.** Notice that most FAANG prompts are *recombinations* of the patterns you already learned in Bhojan.

🧠 **The mapping** (so students see the transfer):
- **News feed (Twitter/Instagram)** = the fan-out & async patterns from Module 7.
- **Uber/Lyft** = the geo & real-time matching from Module 8.
- **URL shortener / rate limiter** = the storage, hashing & throttling from Modules 5 & 9.
- **WhatsApp** = WebSockets & message queues from Modules 7 & 8.
- **YouTube/Netflix** = CDN & blob storage from Module 3, scaled up.

**Mock plan:** 1 timed mock per week for 4–6 weeks, alternating "design out loud to a peer" and "watch a strong mock and critique it." Common red flags to coach out: jumping to boxes before clarifying, ignoring non-functional requirements, going silent, and over-engineering.

🔗 **Resources**
- System Design Primer — full question bank with solutions: https://github.com/donnemartin/system-design-primer
- Hello Interview — guided practice & company question lists: https://www.hellointerview.com/
- High Scalability — real-world architecture case studies: http://highscalability.com
- Arpit Bhayani's free System Design playlist: https://arpitbhayani.me/sys-design

---

### One last word from your mentor
Don't let students *memorise* Bhojan. Make them rebuild it from a blank page, defending every choice and naming every trade-off out loud. The day they can say *"I chose eventual consistency for the menu but strong consistency for payments, and here's what each cost me,"* they're ready.
