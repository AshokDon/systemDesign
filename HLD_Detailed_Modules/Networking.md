# Module 1 — Master Reference
## *What Really Happens When a Hungry User Opens Bhojan*

> **How to use this document.** This is not a summary — it is a complete
> technical reference for every concept in Module 1, written at the depth
> expected of a senior systems engineer or a candidate targeting FAANG/MAANG
> system design rounds. Read sequentially the first time. Return to individual
> sections when a later module forces you to care about that detail.
>
> Every concept in this module is a *foundation stone*. You will build
> thousands of design decisions on top of these stones. Weak foundations
> produce confident-sounding but wrong answers in interviews — and
> production incidents that hurt real users.

---

> **📌 Enhanced edition.** Every Part below now carries three additions on top of the original technical reference: a **Mermaid diagram** (renders automatically on GitHub) for instant visualization, a **🍔 Bhojan in Practice** box that grounds the concept in our food‑delivery app, and a **⚠️ Pain Points** box listing the real failures this concept causes in production — each paired with its fix. The original technical writing is unchanged; these only add to it.

# Table of Contents

1. [The Big Picture — A Request's Journey](#part-1)
2. [The Client–Server Model](#part-2)
3. [The OSI Model — The Conceptual Stack](#part-3)
4. [The Internet Protocol Suite (TCP/IP)](#part-4)
5. [DNS — The Internet's Distributed Address Book](#part-5)
6. [IP — The Network Layer](#part-6)
7. [TCP — The Reliable Transport Layer](#part-7)
8. [TLS — The Security Layer](#part-8)
9. [HTTP — The Application Protocol](#part-9)
10. [Latency and Throughput — The Core Performance Axes](#part-10)
11. [The Full Bhojan Request — Assembled with Real Numbers](#part-11)
12. [Debugging Tools Every Engineer Must Know](#part-12)
13. [Interview Framework for Module 1 Questions](#part-13)

---

<a name="part-1"></a>
# Part 1 — The Big Picture: A Request's Journey

```mermaid
sequenceDiagram
    participant U as 📱 Bhojan App
    participant D as 🌐 DNS Resolver
    participant E as ☁️ Cloudflare Edge
    participant S as 🍳 Restaurant Service
    participant R as ⚡ Redis Cache
    participant DB as 🗄️ PostgreSQL + PostGIS
    U->>D: Resolve api.bhojan.app
    D-->>U: 104.18.x.x  · TTL 60s
    U->>E: TCP handshake + TLS 1.3 · ~2 RTT
    U->>E: GET /restaurants?q=biryani
    E->>S: Forward decrypted request
    S->>R: Cached "biryani:hyderabad"?
    alt Cache hit
        R-->>S: Restaurant list · 2ms
    else Cache miss
        S->>DB: Spatial query within 3km
        DB-->>S: Rows · 50ms
        S->>R: Store · TTL 60s
    end
    S-->>E: JSON · Brotli
    E-->>U: Compressed list
    Note over U: Screen redraws · ~120ms total
```

> ### 🍔 Bhojan in Practice
> A student in Hyderabad taps **Search → "biryani"**. That single tap is not one action — it is the whole sequence above. The app must *find* `api.bhojan.app` (DNS), *open a secure line* to it (TCP + TLS), *ask the question* (HTTP), and the server must *look up biryani spots near them* (cache → database) and *send the answer back*. Your job for the rest of Module 1 is to be able to narrate every arrow in that diagram, with a latency number attached to each one.

> ### ⚠️ Pain Points
> - **Pain:** Treating the request as "the app calls the server." → **Fix:** Name every hop; interviewers filter on whether you can separate DNS, TCP, TLS, and HTTP.
> - **Pain:** Forgetting that *each added hop is a new failure point and a new latency cost.* → **Fix:** For every component you add later (cache, LB, queue), state both what it buys and what it costs.
> - **Pain:** Quoting one latency number for "the request." → **Fix:** Always distinguish the **warm path** (connection reused, cache hit → ~2ms server) from the **cold path** (full handshake + cache miss → ~120ms+).

## 1.1 The Journey in One Paragraph

A user in Hyderabad opens the Bhojan app and types "biryani." In the next
200 milliseconds, the following happens: the phone asks the internet's
naming system (DNS) to translate the domain `api.bhojan.app` into a numeric
address; it opens a reliable, ordered byte stream (TCP) to that address; it
negotiates an encrypted, authenticated channel over that stream (TLS); it
sends a structured query (HTTP) describing what it wants; a server receives
and processes the query, touching caches and databases; the server sends back
a structured response; the phone decodes it and redraws the screen. Every
word in that paragraph is a module in this course. This document is the
first module — and it is the alphabet.

## 1.2 Why This Module Comes First

System design interviews routinely begin with some variant of:

> *"Walk me through what happens, technically, when a user opens your app."*

This is not a warm-up question. It is a **filter**. The interviewer is
checking:

- Do you understand layering? Can you name the distinct responsibilities of
  DNS, TCP, TLS, and HTTP without conflating them?
- Do you understand *cost*? Can you attach latency numbers to each layer?
- Do you understand *failure modes*? DNS can be spoofed. TCP connections can
  be dropped. TLS certificates expire. HTTP requests can time out. Do you
  design for these?
- Do you understand *optimization levers*? Caches live at every layer — DNS
  cache, TCP connection pool, TLS session cache, HTTP cache. Do you know
  which lever buys what?

A junior engineer says: *"The app makes an HTTP request to the server and
gets data back."* A senior engineer says what this document teaches.

## 1.3 The Seven-Layer Map (Preview)

Before we go deep, here is the territory:

```
┌──────────────────────────────────────────────────────────┐
│  User taps "Search Biryani"                              │
│  ↓                                                       │
│  App builds HTTP/2 request                               │  ← Application (HTTP)
│  ↓                                                       │
│  TLS encrypts the bytes                                   │  ← Security (TLS)
│  ↓                                                       │
│  TCP segments the bytes, guarantees delivery              │  ← Transport (TCP)
│  ↓                                                       │
│  IP routes packets across the internet                    │  ← Network (IP)
│  ↓                                                       │
│  Ethernet/WiFi/4G carries frames over the wire            │  ← Data Link / Physical
│  ↓                                                       │
│  Packets arrive at server, reassembled in reverse         │
│  ↓                                                       │
│  Go/Gin handler runs, hits Redis cache, queries DB        │
│  ↓                                                       │
│  Response travels back the same stack                     │
│  ↓                                                       │
│  Screen redraws                                          │
└──────────────────────────────────────────────────────────┘
```

But before any of this, there is DNS — because without a numeric address,
none of the layers below can even begin.

---

<a name="part-2"></a>
# Part 2 — The Client–Server Model

```mermaid
flowchart TD
    A[📱 Mobile App<br/>thin client — UI only] --> B[☁️ API Gateway / ALB<br/>entry tier]
    B --> C1[Order Service]
    B --> C2[Restaurant Service]
    B --> C3[Payment Service]
    C1 & C2 & C3 --> D[🗄️ Databases · ⚡ Caches · 📨 Queues<br/>data tier]
    Note1[Each tier is a SERVER to the tier above<br/>and a CLIENT to the tier below]
```

> ### 🍔 Bhojan in Practice
> Bhojan's mobile app is a **thin client**: it draws screens but holds no business logic — that lives on the server, so Bhojan can change pricing rules without shipping a new app build. Notice the role-swapping: the **Restaurant Service** is a *server* to the mobile app, but a *client* to PostgreSQL. The labels "client" and "server" are roles in a conversation, not fixed identities.

> ### ⚠️ Pain Points
> - **Pain:** Building a **fat client** (discount logic inside the app). → **Fix:** Keep logic server‑side; otherwise every promo change needs an app‑store release and old app versions compute wrong totals.
> - **Pain:** The mobile app talking *directly* to the database. → **Fix:** Always route through a service tier — direct DB access leaks credentials and couples the app to your schema.
> - **Pain:** Treating "two‑tier" as good enough at scale. → **Fix:** Multi‑tier lets each service scale independently (Module 2); a monolith forces you to scale everything together.

## 2.1 What the Model Actually Is

The client–server model is an **architectural pattern** that divides
computation into two distinct roles:

- A **client** initiates communication and consumes a service.
- A **server** listens passively for requests and provides the service.

This sounds obvious in 2024, but it is a design *choice*, and understanding
why it was chosen illuminates when it is the wrong choice.

## 2.2 History and Why It Won

**Before client–server: mainframe/terminal model (1960s–1980s)**

All computation happened on a central mainframe. Terminals were dumb — they
had no CPU of their own and only displayed what the mainframe sent. The
mainframe was both the logic and the storage. Scaling meant buying a bigger
mainframe. This is now called **vertical scaling** — and as Module 2 will
show, it has hard limits.

**The shift: personal computers and LAN (1980s)**

When PCs appeared, clients had real CPUs. The network (LAN) connected them.
The question became: *where does computation happen?* Three answers emerged:

1. **Thin client:** all logic on the server; client only renders. (The
   mainframe model with a network instead of cables.) Web browsers are the
   modern thin client.
2. **Fat client:** logic on the client; server is just a data store. Desktop
   apps like Microsoft Word. Fast but hard to update and sync.
3. **Two-tier client-server:** client has the UI logic; server has the
   business logic and data. The dominant model from 1990–2005.

**The multi-tier evolution (2000s–present)**

Modern systems are multi-tier:

```
Mobile App (client)
    ↓
API Gateway / Load Balancer (entry tier)
    ↓
Microservices: Order, User, Restaurant, Payment... (logic tier)
    ↓
Databases, Caches, Message Queues (data tier)
```

Each tier is a client to the next tier. The Order service is a *server* to
the mobile app but a *client* to the PostgreSQL database. The labels are
relative, not absolute.

## 2.3 The Request–Response Paradigm

The client-server model typically uses **request–response**: the client
sends a request; the server sends exactly one response; the exchange ends.
HTTP is the dominant protocol embodying this pattern.

Properties of request–response:

- **Synchronous by default:** the client blocks (or registers a callback)
  waiting for the response.
- **Stateless by default (HTTP):** each request is independent. The server
  has no memory of prior requests. This is a deliberate design choice — it
  makes servers easy to replicate and scale.
- **Client-initiated:** the server never pushes unsolicited data. This breaks
  for real-time use cases like "show the rider's dot moving." Module 8 covers
  WebSockets, which invert this.

## 2.4 The Statefulness Problem — Your First Design Decision

HTTP is stateless by design (RFC 7230 §5.6). But users need to stay logged
in across requests. This creates an immediate architectural problem: **how
does the server know request #2 comes from the same authenticated user as
request #1?**

**Option A: Server-side sessions**

The server creates a session object, assigns it a random ID (`sess_xK7bPq`),
stores it in memory, and sends the ID to the client in a cookie. On every
subsequent request, the client sends the cookie, and the server looks up the
session in memory.

**The problem:** sessions are pinned to one server. If you have 10 servers
and a load balancer, the user's next request might hit a different server
that has no session in memory. The user appears logged out.

**Solutions to the multi-server session problem:**
- **Sticky sessions:** configure the load balancer to always route the same
  user to the same server (using the client IP or a cookie). Works, but
  breaks when that server dies — and creates uneven load distribution.
- **Centralized session store:** put all sessions in Redis. Every server
  looks up `sess_xK7bPq` in Redis on every request. Adds one network hop but
  makes all servers stateless. This is the standard industry approach.
- **JWT (JSON Web Token):** encode the session *into* the cookie/token itself.
  The server issues a cryptographically signed token containing the user ID
  and claims. On every request, the server just verifies the signature —
  no lookup required. Truly stateless. But: you cannot invalidate a JWT
  before it expires without maintaining a token blacklist (which is a session
  store again). This is why Dealance uses short-lived access tokens (15
  minutes) with rotating refresh tokens.

This three-way choice — sticky, centralized store, or JWT — is a canonical
system design trade-off that appears in almost every interview. Understand
all three cold.

## 2.5 Alternatives to Client–Server

Knowing when *not* to use client–server makes you a better designer:

**Peer-to-peer (P2P):** every node is both client and server. Examples:
BitTorrent, early Napster, WebRTC. Advantage: no central server to fail or
scale. Disadvantage: discovering peers, maintaining consistency, and
enforcing policy are all harder. Bhojan cannot use P2P — it needs central
authority over payments, fraud detection, and restaurant data.

**Message-passing / actor model:** components communicate by sending messages
to mailboxes, not by calling functions on servers. Erlang, Akka. Eliminates
tight coupling — producers and consumers don't know about each other. Bhojan
uses this pattern internally via Kafka (Module 7) for post-order events.

**Serverless / FaaS:** Functions run in response to events, stateless,
billed per execution. AWS Lambda, Google Cloud Functions. The "server" is
abstracted away entirely. Good for bursty, stateless workloads like image
resizing or push notifications. Bhojan could use this for the receipt-email
consumer from Module 7.

---

<a name="part-3"></a>
# Part 3 — The OSI Model: The Conceptual Stack

```mermaid
flowchart TD
    L7[Layer 7 · Application<br/>HTTP — GET /restaurants] --> L6[Layer 6 · Presentation<br/>TLS encryption · JSON · Brotli]
    L6 --> L5[Layer 5 · Session<br/>TLS session · connection state]
    L5 --> L4[Layer 4 · Transport<br/>TCP — ports · reliability]
    L4 --> L3[Layer 3 · Network<br/>IP — routing packets]
    L3 --> L2[Layer 2 · Data Link<br/>WiFi / 4G frames]
    L2 --> L1[Layer 1 · Physical<br/>radio waves · fiber]
```

> ### 🍔 Bhojan in Practice
> When a Bhojan request leaves the phone it travels *down* this stack (HTTP → TLS → TCP → IP → WiFi), crosses the internet as raw signal, then climbs *up* the same stack on the server. Each layer only talks to the one directly above and below it — which is exactly why you can swap WiFi for 4G mid‑order and the HTTP request never notices.

> ### ⚠️ Pain Points
> - **Pain:** Debugging the wrong layer — blaming the API when the real fault is DNS (L7‑adjacent) or a dropped TCP connection (L4). → **Fix:** Diagnose top‑down: is it resolving (DNS)? connecting (TCP)? handshaking (TLS)? responding (HTTP)?
> - **Pain:** Saying "it's a network issue" with no layer. → **Fix:** Name the layer. "Packet loss at L3" and "TLS cert mismatch at L6" are completely different fixes.
> - **Pain:** Assuming OSI maps 1:1 to real protocols. → **Fix:** It's a *teaching* model; the real stack is TCP/IP (next Part), where L5–L7 are collapsed.

## 3.1 Why You Must Know This

The OSI (Open Systems Interconnection) model is a **conceptual framework**
that divides network communication into seven layers. It is not a protocol —
nothing is actually implemented "in OSI." But it is the vocabulary that every
networking conversation uses. When an interviewer says "that's an L4 problem,"
they mean Layer 4 (Transport). When they say "L7 load balancing," they mean
the load balancer reads HTTP headers (Layer 7) to make routing decisions.

## 3.2 The Seven Layers

```
┌─────────────────────────────────────────────────────────────────┐
│  Layer 7 — Application    HTTP, DNS, SMTP, FTP, gRPC            │
│  Layer 6 — Presentation   TLS/SSL, data encoding, compression   │
│  Layer 5 — Session        Session establishment (rarely used)    │
│  Layer 4 — Transport      TCP, UDP, QUIC — ports, reliability    │
│  Layer 3 — Network        IP — routing between machines          │
│  Layer 2 — Data Link      Ethernet, WiFi — frames, MAC addresses │
│  Layer 1 — Physical       Bits on a wire, fiber, radio          │
└─────────────────────────────────────────────────────────────────┘
```

**Key principle: encapsulation.** As data travels down the stack on the
sender's side, each layer wraps the data from the layer above with its own
header. On the receiver's side, each layer unwraps its header and passes the
payload up.

```
App data: "GET /api/restaurants HTTP/1.1\r\n..."
  → TLS: [TLS record header | encrypted HTTP data]
  → TCP: [TCP header (src port, dst port, seq, ack) | TLS record]
  → IP:  [IP header (src IP, dst IP, TTL, protocol) | TCP segment]
  → Eth: [Ethernet frame header | IP packet | Ethernet FCS]
  → Physical: bits transmitted as electrical/optical/radio signals
```

## 3.3 Layer 4 vs Layer 7 — The Critical Distinction for HLD

In system design, you will repeatedly encounter L4 vs L7:

**L4 (Transport layer) load balancer / firewall:**
- Operates on IP addresses and TCP/UDP ports only.
- Cannot read HTTP headers, URLs, or cookies.
- Very fast — minimal processing.
- Routes based on: source IP, destination IP, protocol, port.
- Example: AWS Network Load Balancer (NLB).
- Use case: routing to payment servers by IP/port; extremely high throughput.

**L7 (Application layer) load balancer / proxy:**
- Can read HTTP headers, URLs, cookies, request body.
- Can route `/api/payments` to one server pool and `/api/restaurants` to
  another — even if they share the same domain.
- Can terminate TLS, add headers, compress responses, authenticate requests.
- Slightly slower due to packet inspection.
- Example: AWS Application Load Balancer (ALB), Nginx, Envoy.
- Use case: Bhojan's main load balancer — routes to 11 different services.

**Why this matters for Bhojan:** Bhojan has 11 microservices on ports
8080–8090. The L7 load balancer reads the URL path:
- `/api/auth/*` → auth service (port 8080)
- `/api/orders/*` → order service (port 8083)
- `/api/wallet/*` → wallet service (port 8085)

An L4 load balancer cannot do this — it doesn't see URLs.

## 3.4 The TCP/IP Model — What's Actually Implemented

The real internet uses the **TCP/IP model** (4 layers), not OSI (7 layers).
The OSI layers 5, 6, 7 are collapsed into "Application" in TCP/IP. OSI is
the teaching model; TCP/IP is the production model.

```
OSI                         TCP/IP
Layer 7 — Application  ─┐
Layer 6 — Presentation ─┤─→  Application (HTTP, DNS, TLS lives here)
Layer 5 — Session      ─┘
Layer 4 — Transport    ───→  Transport (TCP, UDP, QUIC)
Layer 3 — Network      ───→  Internet (IP, ICMP, BGP)
Layer 2 — Data Link    ─┐
Layer 1 — Physical     ─┘─→  Network Access (Ethernet, WiFi, 4G)
```

---

<a name="part-4"></a>
# Part 4 — The Internet Protocol Suite

```mermaid
flowchart LR
    subgraph TCPIP[TCP/IP Model — what actually runs]
        direction TB
        A[Application<br/>HTTP · DNS · TLS] --> B[Transport<br/>TCP · UDP]
        B --> C[Internet<br/>IP · ICMP]
        C --> D[Link<br/>Ethernet · WiFi · 4G]
    end
```

> ### 🍔 Bhojan in Practice
> Every Bhojan protocol slots into one of these four layers. The biryani search is **HTTP** (Application) over **TCP** (Transport) over **IP** (Internet) over **WiFi** (Link). When you later choose between TCP and UDP for live rider tracking, you are choosing a *Transport‑layer* tool while everything above and below stays the same.

> ### ⚠️ Pain Points
> - **Pain:** Conflating TCP and IP. → **Fix:** IP *finds the route* (best‑effort, can drop packets); TCP *guarantees delivery and order* on top of it.
> - **Pain:** Defaulting to TCP for everything. → **Fix:** Live location pings that tolerate loss can use UDP and skip TCP's overhead — know when each fits.
> - **Pain:** Ignoring the Link layer until WiFi/4G handoff drops a connection mid‑payment. → **Fix:** Make requests idempotent and retryable (Module 9) so a dropped link doesn't double‑charge.

## 4.1 IP — The Universal Language of the Internet

Every device connected to the internet has at least one **IP address** —
a numeric label that identifies it uniquely (within its scope). IP is a
**best-effort, connectionless, unreliable** protocol:

- **Best-effort:** it tries to deliver packets, but makes no guarantees.
- **Connectionless:** each packet is routed independently; two consecutive
  packets from the same source can take different paths.
- **Unreliable:** packets can be dropped, duplicated, or arrive out of order.
  IP does not care.

Reliability is the job of the layer above: TCP.

## 4.2 IPv4 — The Dominant Standard (But Running Out)

An IPv4 address is 32 bits, written as four decimal octets:
`143.12.88.4`. 2^32 = ~4.3 billion addresses.

This seemed like enough in 1981. It was not — the internet grew beyond 4.3
billion connected devices. The workarounds that kept IPv4 alive are important
for system design:

**NAT (Network Address Translation):** your home router has one public IPv4
address. Your phone, laptop, and smart TV each have a *private* address
(e.g., `192.168.1.5`). The router translates private→public on outbound
packets and public→private on inbound. The public internet only sees the
router's IP. This allows thousands of devices to share one public IP.

**Private address ranges (RFC 1918):**
- `10.0.0.0/8` — ~16.7 million addresses. Used by AWS VPCs, corporate LANs.
- `172.16.0.0/12` — ~1 million addresses. Docker default bridge network.
- `192.168.0.0/16` — ~65,000 addresses. Home routers.

These addresses are **not routable on the public internet.** Traffic to
`192.168.x.x` from the internet is dropped. Bhojan's internal microservices
communicate over private addresses inside a VPC (Virtual Private Cloud) —
the rider service at `10.0.1.45:8080` is never exposed to the public internet.

**CIDR notation:** `143.12.88.0/24` means the first 24 bits are the network
prefix; the last 8 bits identify hosts. So this is the range
`143.12.88.0` to `143.12.88.255` — 256 addresses. This is how subnet
allocation works in cloud VPCs.

## 4.3 IPv6 — The Long-Term Solution

An IPv6 address is 128 bits, written as eight groups of four hex digits:
`2001:0db8:85a3:0000:0000:8a2e:0370:7334`. 2^128 ≈ 3.4 × 10^38 addresses —
enough to give every atom on Earth its own address several times over.

IPv6 eliminates NAT entirely — every device gets a globally unique address.
It has built-in support for stateless address autoconfiguration (SLAAC),
improved multicast, and mandatory IPSec support.

Adoption has been slow due to infrastructure inertia. As of 2024, ~45% of
Google traffic is IPv6. Bhojan should support dual-stack (IPv4 + IPv6) — the
mobile-first Indian market has significant IPv6 penetration through Jio and
Airtel.

## 4.4 Ports — The Service Multiplexer

An IP address identifies a *machine*. A **port** (0–65535) identifies a
specific *service* on that machine. The combination (IP + port) is called a
**socket address** or **endpoint**.

**Well-known ports (0–1023):** reserved by IANA for standard services:
- 80: HTTP
- 443: HTTPS
- 53: DNS
- 22: SSH
- 25: SMTP

**Registered ports (1024–49151):** conventionally assigned to applications:
- 5432: PostgreSQL
- 6379: Redis
- 9092: Kafka
- 27017: MongoDB

**Ephemeral (dynamic) ports (49152–65535):** assigned by the OS to
client-side connections. When your phone opens a TCP connection to
`143.12.88.4:443`, the OS assigns your phone's side an ephemeral port, say
`52847`. The full 4-tuple uniquely identifies the connection:

```
(src IP: 192.168.1.5, src port: 52847, dst IP: 143.12.88.4, dst port: 443)
```

A server at port 443 can handle thousands of simultaneous connections because
each connection has a unique 4-tuple — even if all clients are on the same
network (behind NAT) and appear to have the same IP, their ephemeral ports
differ.

## 4.5 Routing — How Packets Find Their Way

Between your phone and Bhojan's server, packets cross dozens of routers.
Each router maintains a **routing table** — a list of IP prefixes and which
interface to forward packets through to reach them. This is decided by
routing protocols:

**BGP (Border Gateway Protocol):** the protocol that connects autonomous
systems (AS) — large networks operated by ISPs, cloud providers, enterprises.
When AWS announces that `143.12.88.0/16` is reachable through their AS, every
BGP router on the internet learns this. BGP is why the internet self-heals
when a cable is cut — BGP finds alternate paths.

**OSPF (Open Shortest Path First) and IS-IS:** used *inside* large networks
(within an AS). AWS uses these internally to route between datacenters.

For system design interviews, you rarely need BGP depth. But you must
understand that packets traverse many hops (15–30 is typical across the
internet), and each hop adds latency (~1ms per hop, more for long-distance).

---

<a name="part-5"></a>
# Part 5 — DNS: The Internet's Distributed Address Book

```mermaid
sequenceDiagram
    participant App as 📱 Bhojan App
    participant Stub as OS Stub Resolver
    participant Rec as Recursive Resolver 1.1.1.1
    participant Root as Root Server
    participant TLD as .app TLD Server
    participant Auth as Bhojan Authoritative NS
    App->>Stub: api.bhojan.app?
    Stub->>Rec: api.bhojan.app?
    Rec->>Root: who handles .app?
    Root-->>Rec: ask the .app TLD servers
    Rec->>TLD: who handles bhojan.app?
    TLD-->>Rec: ask Bhojan's nameservers
    Rec->>Auth: api.bhojan.app?
    Auth-->>Rec: 104.18.x.x · TTL 60s
    Rec-->>Stub: 104.18.x.x
    Stub-->>App: 104.18.x.x · cached 60s
```

> ### 🍔 Bhojan in Practice
> The first user of the day pays the full "cold" DNS cost (~30–50ms walking root → TLD → authoritative). The next thousand users in that 60‑second window get the answer from cache in **under 1ms**. This is why DNS TTL is a real product decision: short TTL = fast failover but more lookups; long TTL = cheap and fast but slow to react when you move servers.

> ### ⚠️ Pain Points
> - **Pain:** TTL set to 24h, then Bhojan migrates servers — users hit the dead IP for hours. → **Fix:** Lower TTL to 60s *before* a planned migration, raise it after.
> - **Pain:** A single DNS provider goes down (this has taken down major sites). → **Fix:** Use an anycast provider and configure a secondary resolver (1.1.1.1 primary, 8.8.8.8 fallback).
> - **Pain:** Forgetting DNS in the latency budget. → **Fix:** Count the cold‑lookup cost for first‑request and post‑deploy scenarios.

## 5.1 The Problem DNS Solves

Before DNS existed (pre-1983), the entire internet's host-to-address mapping
lived in a single file called `HOSTS.TXT`, maintained by Stanford Research
Institute and downloaded manually by every host. When the internet had 400
machines, this was manageable. As it grew to thousands, it became impossible
— the file was always stale, updates took days to propagate, and it was a
single point of failure.

Paul Mockapetris designed DNS in 1983 (RFC 882, later 1034/1035) to replace
`HOSTS.TXT` with a **distributed, hierarchical, delegated** naming system.

The core insight: **delegate authority downward.** The root of the hierarchy
knows who manages `.com`, `.in`, `.app`, etc. The `.app` registry knows who
manages `bhojan.app`. Bhojan itself manages what `api.bhojan.app` resolves to.
No single entity needs to know everything.

## 5.2 The DNS Namespace Hierarchy

DNS names are read **right to left**, each label separated by a dot:

```
api.bhojan.app.
│    │      │  └── Root (the implicit trailing dot)
│    │      └───── Top-Level Domain (TLD): .app
│    └──────────── Second-Level Domain: bhojan
└───────────────── Subdomain: api
```

**The root (`.`):** There is an invisible dot at the end of every domain name.
`bhojan.app` is actually `bhojan.app.` The root has 13 named root server
clusters (`a.root-servers.net` through `m.root-servers.net`), each operated
by a different organization (Verisign, NASA, ICANN, etc.). Each of the 13 is
actually hundreds of physical servers sharing one IP address via **anycast**
(see §5.8).

**TLDs:** Two types:
- **gTLDs (generic):** `.com`, `.org`, `.net`, `.app`, `.io`, `.dev`
  Managed by ICANN-accredited registries (`.com` is Verisign).
- **ccTLDs (country code):** `.in`, `.uk`, `.de`
  Managed by national registries (`.in` is managed by NIXI for India).

**Second-level domains:** `bhojan`, `google`, `amazon` — registered by
organizations through a domain registrar (GoDaddy, Namecheap, Cloudflare).
Registration creates an entry in the TLD's zone delegating authority to the
registrant's nameservers.

## 5.3 The Full Resolution Chain — Step by Step

When you type `api.bhojan.app` and your phone has no cached answer:

### Step 1: Local OS Cache Check

The OS maintains its own DNS cache (in memory, surviving until the TTL
expires or the OS restarts). On macOS/iOS, `scutil --dns` shows the resolver
config. On Android, each app has its own DNS cache. If the answer is cached
here, resolution completes in **<0.1ms** — the fastest possible outcome.

### Step 2: Stub Resolver → Recursive Resolver

The app delegates DNS to the OS's **stub resolver** — a minimal DNS client
that just forwards queries. The stub resolver's first question: *where is my
recursive resolver?* This comes from DHCP (your network's router tells your
phone on connect) or a static config (`8.8.8.8`, `1.1.1.1`).

The stub resolver sends a query to the recursive resolver:

```
Query:  api.bhojan.app. IN A
(IN = Internet class, A = IPv4 address record)
```

**Recursive resolver choices:**
- **ISP resolver:** Jio, Airtel, BSNL — free, but often slower, may have
  smaller cache hit rates, may log queries.
- **Google Public DNS (8.8.8.8):** fast, globally anycast, DNSSEC-validating.
- **Cloudflare (1.1.1.1):** fastest globally (Cloudflare has 300+ PoPs),
  privacy-preserving, DNSSEC-validating, DoH/DoT-capable.
- **Self-hosted (Pi-hole, Unbound):** for privacy and ad-blocking.

The recursive resolver checks its own cache first (shared across all its
clients — a large ISP resolver may have millions of queries per second and
a very high cache hit rate for popular domains like `google.com`).

### Step 3: Root Server Query

If not cached, the recursive resolver starts the **iterative resolution
walk**:

```
Recursive Resolver → Root Server (a.root-servers.net):
  Query:  api.bhojan.app. IN A
  Answer: I don't know, but the .app TLD is at:
          ns1.nic.google. 192.5.6.30
          ns2.nic.google. 192.5.6.31
          (REFERRAL, not an answer)
```

The root servers know only where TLD nameservers are. They don't know where
`bhojan.app` is. The response is a **referral**.

### Step 4: TLD Nameserver Query

```
Recursive Resolver → .app TLD Nameserver:
  Query:  api.bhojan.app. IN A
  Answer: I don't know, but bhojan.app is delegated to:
          ns1.cloudflare.com. 173.245.58.77
          ns2.cloudflare.com. 173.245.59.77
          (REFERRAL with NS records)
```

### Step 5: Authoritative Nameserver Query

```
Recursive Resolver → ns1.cloudflare.com:
  Query:  api.bhojan.app. IN A
  Answer: api.bhojan.app. 300 IN A 143.12.88.4
          (AUTHORITATIVE ANSWER, TTL=300 seconds)
```

The recursive resolver now has the answer. It:
1. Caches it for 300 seconds (the TTL)
2. Returns it to the stub resolver
3. The OS caches it
4. The app has the IP address

**Total time for a full cold resolution:** 50–200ms.
**Total time for a warm (cached) resolution:** <1ms.

This enormous difference is why TTL tuning is a real engineering decision,
not an afterthought.

## 5.4 DNS Message Format

A DNS message is a binary packet with five sections:

```
┌──────────────────────────────────────┐
│ Header (12 bytes)                    │
│   ID: 0x7A3C  (matches query/reply)  │
│   Flags: QR=1 (response), AA=1       │
│   (authoritative), RCODE=0 (no err) │
│   QDCOUNT=1  ANCOUNT=1               │
│   NSCOUNT=0  ARCOUNT=1               │
├──────────────────────────────────────┤
│ Question Section                     │
│   QNAME: api.bhojan.app.             │
│   QTYPE: A (0x0001)                  │
│   QCLASS: IN (0x0001)                │
├──────────────────────────────────────┤
│ Answer Section                       │
│   NAME: api.bhojan.app.              │
│   TYPE: A    CLASS: IN               │
│   TTL: 300                           │
│   RDLENGTH: 4                        │
│   RDATA: 143.12.88.4                 │
├──────────────────────────────────────┤
│ Authority Section (NS records)       │
│ Additional Section (glue records)    │
└──────────────────────────────────────┘
```

DNS typically uses **UDP port 53** for queries (fast, no connection overhead
for the typical <512-byte response). It falls back to **TCP port 53** for:
- Large responses (zone transfers, DNSSEC responses with signatures)
- EDNS0 allows up to 4096 bytes over UDP with path MTU discovery

## 5.5 Complete DNS Record Reference

Every DNS zone is a collection of **Resource Records (RRs)**. Here is
every record type relevant to a production web service:

### A Record — IPv4 Address Mapping
```
api.bhojan.app.    300    IN    A    143.12.88.4
```
- TTL=300: answers are valid for 5 minutes.
- Multiple A records for the same name = DNS-level load balancing. The
  resolver returns all of them; the client typically picks the first. Different
  resolvers return them in different orders (round-robin DNS).

### AAAA Record — IPv6 Address Mapping
```
api.bhojan.app.    300    IN    AAAA    2001:db8::1
```
Same as A but for IPv6. A dual-stack client queries for both A and AAAA and
uses whichever responds first (Happy Eyeballs algorithm, RFC 6555).

### CNAME Record — Canonical Name (Alias)
```
www.bhojan.app.    3600    IN    CNAME    bhojan.app.
```
`www.bhojan.app` is an alias for `bhojan.app`. The resolver follows the
chain — it resolves `bhojan.app` and returns that IP.

**Critical CNAME rules:**
- A CNAME cannot coexist with other records of the same name. You cannot
  have a CNAME and an A record for `bhojan.app.` at the same time.
- The **zone apex** (the root domain `bhojan.app.`) cannot be a CNAME (per
  RFC). This is why Cloudflare's **CNAME flattening / ALIAS records** exist
  — they resolve the CNAME at query time and return the resulting A record,
  allowing CDN/LB integration at the apex.

### MX Record — Mail Exchange
```
bhojan.app.    3600    IN    MX    10    mail1.bhojan.app.
bhojan.app.    3600    IN    MX    20    mail2.bhojan.app.
```
Routes email for `@bhojan.app` addresses. Priority (10, 20) — lower number
is preferred. If `mail1` is unavailable, senders try `mail2`.

### TXT Record — Arbitrary Text
```
bhojan.app.    3600    IN    TXT    "v=spf1 include:_spf.google.com ~all"
bhojan.app.    3600    IN    TXT    "google-site-verification=abc123"
```
Used for:
- **SPF:** Sender Policy Framework — specifies which servers can send email
  for `bhojan.app`. Prevents email spoofing.
- **DKIM:** cryptographic signing key for outbound email.
- **DMARC:** policy for what to do with SPF/DKIM failures.
- **Domain ownership verification:** Google, AWS, Apple all use TXT records
  to verify you own a domain before granting access.

### NS Record — Name Server
```
bhojan.app.    86400    IN    NS    ns1.cloudflare.com.
bhojan.app.    86400    IN    NS    ns2.cloudflare.com.
```
Delegates authority for `bhojan.app` to Cloudflare's nameservers. Long TTL
(86400 = 24 hours) because nameserver changes are rare and catastrophic if
cached wrong.

### SOA Record — Start of Authority
```
bhojan.app.    3600    IN    SOA    ns1.cloudflare.com. admin.bhojan.app. (
                                    2024010101   ; Serial
                                    7200         ; Refresh
                                    900          ; Retry
                                    1209600      ; Expire
                                    300          ; Minimum TTL
                                    )
```
Contains metadata about the DNS zone:
- **Serial:** incremented every time the zone is updated. Secondary
  nameservers check this to know if they need to refresh.
- **Refresh:** how often secondaries check for updates.
- **Retry:** how long to wait if the primary is unreachable.
- **Expire:** how long to serve stale data if primary stays unreachable.
- **Minimum TTL:** default TTL for negative responses (NXDOMAIN).

### SRV Record — Service Location
```
_grpc._tcp.internal.bhojan.app.    300    IN    SRV    10 5 8080 order.bhojan.app.
```
Encodes a service's protocol, priority, weight, port, and hostname in DNS.
Used by gRPC service discovery, Kubernetes, and other service meshes to
find services without hardcoding ports in code.

### PTR Record — Reverse DNS (IP → Name)
```
4.88.12.143.in-addr.arpa.    3600    IN    PTR    api.bhojan.app.
```
The reverse of an A record. Used by email servers to verify that an IP
address's reverse DNS matches its forward DNS (a spam filtering heuristic).

### CAA Record — Certification Authority Authorization
```
bhojan.app.    3600    IN    CAA    0 issue "letsencrypt.org"
```
Restricts which CAs are allowed to issue TLS certificates for `bhojan.app`.
Any CA not listed will refuse to issue. A critical security record — without
CAA, *any* CA can issue a certificate for your domain if a CA is compromised.

## 5.6 DNS Caching: The Hierarchy of Caches

Understanding *where* DNS results are cached determines how fast changes
propagate and what you can do when something goes wrong:

```
┌─────────────────────────────────────────────────┐
│ 1. Browser Cache (Chrome: chrome://net-internals/#dns)
│    TTL: up to 60 seconds regardless of DNS TTL  │
│    Scope: per-tab, per-browser                  │
├─────────────────────────────────────────────────┤
│ 2. OS Cache (nscd, systemd-resolved, mDNSResponder)
│    TTL: respects DNS TTL                        │
│    Scope: system-wide, all apps                 │
├─────────────────────────────────────────────────┤
│ 3. Recursive Resolver Cache (8.8.8.8, 1.1.1.1) │
│    TTL: respects DNS TTL                        │
│    Scope: all clients using that resolver       │
├─────────────────────────────────────────────────┤
│ 4. TLD Nameserver Cache                         │
│    TTL: typically 24–48 hours for NS records    │
│    Scope: all recursive resolvers               │
└─────────────────────────────────────────────────┘
```

**The propagation problem:** when you update an A record for `api.bhojan.app`
to point to a new server, old answers live in every cache until their TTL
expires. If your TTL was 3600 (1 hour), some users will still reach the old
server for up to 1 hour after you update DNS.

**The TTL trade-off:**
- **High TTL (86400s = 24h):** fewer DNS queries, lower DNS infrastructure
  cost, faster resolution for users (usually cached). **Risk:** long
  propagation time when you need to change an IP (disaster recovery, IP
  rotation).
- **Low TTL (60s):** near-instant propagation. **Risk:** more DNS queries
  (higher DNS server load), if DNS is down and cache expires, users get
  resolution failures.

**Best practice for production services:**
- Normal operation: TTL = 3600 (1 hour).
- Planning a migration: lower TTL to 60 (1 minute) *at least 24 hours before*
  the migration (so all caches expire the old high-TTL records), do the
  migration, then raise TTL again.

## 5.7 Negative Caching (NXDOMAIN)

What happens when a domain doesn't exist? The authoritative nameserver
responds with **NXDOMAIN** (Non-Existent Domain). Recursive resolvers cache
NXDOMAIN responses for the duration specified by the SOA minimum TTL.

This matters for Bhojan: if the app tries `api.bhojan.app` and gets NXDOMAIN,
retrying immediately is useless — the resolver serves the cached NXDOMAIN.
Applications must handle NXDOMAIN gracefully and implement backoff.

## 5.8 Anycast DNS — How 13 Root Servers Serve the Whole World

The 13 root server clusters each have a single, globally announced IP address
— but that IP is **anycasted**: hundreds of physical machines in different
cities each advertise the same IP through BGP. The internet's routing
protocols deliver each query to the **nearest** machine advertising that IP.

```
Your phone in Hyderabad queries a.root-servers.net (198.41.0.4)
↓
BGP routes to the nearest anycast node
↓
Lands on a physical machine in Mumbai, not in Washington D.C.
```

The result: root server queries from India take ~10ms (to a regional PoP),
not ~200ms (to the US). Cloudflare, Google Public DNS, and most large DNS
providers use anycast for the same reason.

**For system design:** anycast is also how CDNs work (Module 3) and how
DDoS mitigation services absorb attacks — the attack traffic is spread
across many machines globally.

## 5.9 GeoDNS — Returning Different IPs to Different Users

Bhojan has servers in Mumbai, Chennai, and Delhi. A user in Hyderabad should
reach the Mumbai server (lowest latency). A user in Delhi should reach the
Delhi server. GeoDNS implements this:

```
Recursive Resolver in Hyderabad → Authoritative Nameserver:
  Query:  api.bhojan.app IN A
  Answer: 143.12.88.4  (Mumbai server)

Recursive Resolver in Delhi → Authoritative Nameserver:
  Query:  api.bhojan.app IN A
  Answer: 52.66.12.1  (Delhi server)
```

The authoritative nameserver detects the query's source IP and returns the
geographically appropriate answer. This is implemented by:
- **AWS Route 53 Latency-Based Routing:** measures actual latency from each
  region and routes to the lowest-latency endpoint.
- **Cloudflare Load Balancing:** with geographic steering.

**The EDNS Client Subnet (ECS) problem:** GeoDNS detects the *recursive
resolver's* IP, not the user's IP. A user in Hyderabad using Google's
`8.8.8.8` (located in the US) would appear to be in the US, and get routed
to a US server — terrible latency. ECS (RFC 7871) solves this by having the
recursive resolver forward a truncated version of the client's IP (e.g.,
`/24` subnet) to the authoritative nameserver.

## 5.10 DNSSEC — Cryptographic Authentication of DNS Responses

DNS was designed with no security. An attacker performing **DNS cache
poisoning** can inject a forged answer into a recursive resolver's cache:
*"api.bhojan.app resolves to 192.0.2.1"* — the attacker's server. All users
of that resolver are sent to the fake server (a **DNS hijack**).

DNSSEC (DNS Security Extensions, RFC 4033–4035) adds cryptographic signatures
to DNS responses. The chain of trust mirrors the DNS hierarchy:

```
Root Zone (IANA)
  Signs: .app zone's public key (DS record)
  ↓
.app Zone
  Signs: bhojan.app zone's public key (DS record)
  ↓
bhojan.app Zone
  Signs: every resource record in the zone (RRSIG records)
```

A validating resolver walks up this chain, verifying each signature. If any
signature is invalid or missing, the resolver returns SERVFAIL — not the
potentially forged data. The root zone's **root trust anchor** (public key)
is pre-installed in validating resolvers.

**DNSSEC record types:**
- `RRSIG`: the signature over a set of RRs.
- `DNSKEY`: the public key used to verify signatures.
- `DS (Delegation Signer)`: hash of a child zone's DNSKEY, stored in the
  parent zone to create the chain.
- `NSEC/NSEC3`: authenticated denial of existence (proves a name doesn't
  exist without revealing all names in the zone).

**DNSSEC does NOT encrypt DNS.** It only authenticates. For encryption, you
need DoH or DoT (§5.11).

**DNSSEC deployment:** as of 2024, DNSSEC is supported by all major TLDs
and registrars. For a fintech like Dealance, deploying DNSSEC is mandatory —
DNS hijacking against a payment service is a catastrophic attack vector.

## 5.11 DNS over HTTPS (DoH) and DNS over TLS (DoT)

Traditional DNS is **plaintext UDP/TCP on port 53**. Your ISP (or anyone on
your network path) can see every domain you look up — even if the subsequent
connections are HTTPS. This is a significant privacy and security concern.

**DNS over TLS (DoT, RFC 7858):**
- Wraps DNS queries in TLS on port 853.
- ISP can see you're making DNS queries (port 853 is distinctive) but not
  the content.
- Supported by Cloudflare (1.1.1.1), Google (8.8.8.8), and others.

**DNS over HTTPS (DoH, RFC 8484):**
- Wraps DNS queries in HTTPS on port 443.
- Indistinguishable from normal HTTPS traffic — ISP cannot tell you're making
  DNS queries at all.
- Used by Firefox (by default, routes through Cloudflare), Chrome, Android.
- Query is a standard HTTP POST with Content-Type: `application/dns-message`.

**DoH vs DoT trade-off:**

| Property | DoH | DoT |
|---|---|---|
| Port | 443 (blends in) | 853 (distinctive) |
| Privacy from ISP | High (looks like HTTPS) | Partial (ISP sees port 853) |
| Firewall bypass | Yes (can't block without breaking HTTPS) | No (can block port 853) |
| Protocol | HTTP/2 (multiplexed) | TLS (one connection) |
| Standard | RFC 8484 | RFC 7858 |
| Browser support | Chrome, Firefox, Edge | Some OS-level support |

**QUIC-based DNS (DoQ, RFC 9250):** DNS over QUIC — faster than DoT
(0-RTT resumption), lower head-of-line blocking. Cloudflare supports it.

## 5.12 DNS Attack Taxonomy

Every engineer dealing with internet-facing services must understand these:

### DNS Cache Poisoning (Kaminsky Attack)
An attacker sends many forged DNS responses to a recursive resolver with
random transaction IDs, trying to guess the 16-bit ID used for a pending
query. First described by Dan Kaminsky in 2008. Defense: **randomize source
ports** (adds 16 bits of entropy → 2^32 combinations instead of 2^16), plus
DNSSEC.

### DNS Spoofing / Man-in-the-Middle
On a local network (coffee shop WiFi), an attacker intercepts DNS queries and
responds with a forged IP. Defense: DoH/DoT (encrypted DNS), DNSSEC.

### DNS Amplification (DDoS)
Attacker sends a small DNS query with a spoofed source IP (victim's IP) to
many open resolvers. The resolvers send large responses to the victim
(amplification factor of up to 70x). Defense: BCP38 (ingress filtering to
prevent IP spoofing), rate-limiting DNS responses, DNSSEC-signing (larger
responses but authenticated).

### DNS Hijacking
Attacker compromises the registrar or DNS provider account and changes NS
records to point to attacker-controlled servers. Defense: registrar 2FA,
**registry lock** (requires out-of-band verification for NS changes),
DNSSEC (hijacked responses fail signature verification).

### NXDOMAIN Hijacking
ISPs return a custom IP (their own landing page with ads) for NXDOMAIN
queries instead of the standard negative response. Breaks applications that
rely on NXDOMAIN for service discovery. Defense: use your own resolver (DoH
to 1.1.1.1).

### Subdomain Takeover
`staging.bhojan.app` points to a CNAME for a third-party service that
Bhojan cancelled (e.g., `bhojan.herokuapp.com`). If the Heroku app is deleted
but the DNS record remains, an attacker can register a new Heroku app with
the same name and serve content under `staging.bhojan.app`. Defense: remove
DNS records when decommissioning services.

## 5.13 DNS in Bhojan's Production Architecture

Bhojan's DNS setup would look like this in production:

```
Registrar: Cloudflare (both registrar + DNS provider — single pane)
  
Public DNS Records:
  bhojan.app.          A      → Cloudflare WAF/Proxy (Cloudflare IP)
  api.bhojan.app.      A      → Cloudflare WAF/Proxy (Cloudflare IP)
  
  [Cloudflare proxies all traffic, hides origin server IPs]
  
Cloudflare → Origin (private):
  Origin pool 1: Mumbai ALB (10.0.0.5)  ← primary
  Origin pool 2: Chennai ALB (10.1.0.5) ← failover
  
Internal DNS (for microservices, within VPC):
  order.internal.      A      → 10.0.1.45  (order service)
  wallet.internal.     A      → 10.0.2.12  (wallet service)
  postgres.internal.   A      → 10.0.3.1   (primary PostgreSQL)

DNS TTLs:
  Public A records:      60s  (Cloudflare proxied, actual origin IP hidden)
  Internal A records:    30s  (fast failover)
  NS records:          86400s (stable)
  CAA records:          3600s (security)
```

**Why hide behind Cloudflare's IPs?** If your origin IP is public, attackers
can bypass Cloudflare's WAF and DDoS protection by hitting your origin
directly. By keeping the origin IP private and routing all traffic through
Cloudflare, you force all traffic through the WAF.

## 5.14 Debugging DNS — The Essential Toolkit

Every engineer must know these commands:

### dig — The Gold Standard DNS Debugging Tool

```bash
# Basic A record query
dig api.bhojan.app

# Query a specific nameserver
dig @8.8.8.8 api.bhojan.app

# Query for a specific record type
dig api.bhojan.app AAAA
dig bhojan.app MX
dig bhojan.app TXT

# Short output (just the answer)
dig +short api.bhojan.app

# Trace the full resolution chain
dig +trace api.bhojan.app

# Check DNSSEC validation
dig +dnssec api.bhojan.app

# Check NS records (who is authoritative)
dig bhojan.app NS

# Reverse DNS lookup
dig -x 143.12.88.4

# Query over DoH
dig @https://cloudflare-dns.com/dns-query api.bhojan.app
```

### Reading dig output:

```
; <<>> DiG 9.16.1 <<>> api.bhojan.app
;; QUESTION SECTION:
;api.bhojan.app.        IN  A         ← What was asked

;; ANSWER SECTION:
api.bhojan.app.  300 IN  A   143.12.88.4   ← The answer (TTL=300)

;; AUTHORITY SECTION:
bhojan.app.  86400 IN  NS  ns1.cloudflare.com.   ← Who answered

;; Query time: 12 msec                           ← How long it took
;; SERVER: 8.8.8.8#53(8.8.8.8)                  ← Which resolver answered
;; MSG SIZE rcvd: 87                             ← Response size in bytes
```

### nslookup (less capable, available everywhere)
```bash
nslookup api.bhojan.app
nslookup api.bhojan.app 8.8.8.8   # specific resolver
```

### systemd-resolve (Linux)
```bash
systemd-resolve api.bhojan.app
systemd-resolve --statistics    # cache stats
systemd-resolve --flush-caches  # force flush
```

### Flushing DNS Cache by Platform:
```bash
# macOS
sudo dscacheutil -flushcache && sudo killall -HUP mDNSResponder

# Windows
ipconfig /flushdns

# Linux (systemd-resolved)
sudo systemd-resolve --flush-caches

# Chrome browser
chrome://net-internals/#dns → Clear host cache
```


<a name="part-6"></a>
# Part 6 — TCP: The Reliable Transport Layer

```mermaid
sequenceDiagram
    participant C as 📱 Bhojan App
    participant S as ☁️ Bhojan Edge
    C->>S: SYN (seq = x)
    S->>C: SYN-ACK (seq = y, ack = x+1)
    C->>S: ACK (ack = y+1)
    Note over C,S: Connection established · 1 RTT
    C->>S: HTTP request bytes
    S-->>C: HTTP response bytes
    C->>S: FIN
    S->>C: ACK + FIN
    C->>S: ACK
    Note over C,S: Connection closed
```

> ### 🍔 Bhojan in Practice
> Every fresh Bhojan connection spends one full round trip just saying hello (SYN → SYN‑ACK → ACK) *before* any biryani data flows. That is why Bhojan keeps connections **alive and pooled**: reusing an open connection skips this handshake entirely, turning a 3‑round‑trip cold start into a 1‑round‑trip warm request.

> ### ⚠️ Pain Points
> - **Pain:** Opening a new TCP connection per request. → **Fix:** Use HTTP keep‑alive / connection pooling / HTTP‑2 multiplexing to amortize the handshake.
> - **Pain:** TCP **head‑of‑line blocking** — one lost packet stalls every stream on that connection. → **Fix:** HTTP/3 (QUIC over UDP) gives independent streams; consider it for high‑loss mobile networks.
> - **Pain:** Connection‑pool exhaustion under load → requests queue and time out. → **Fix:** Size pools to peak concurrency and set sane connect timeouts.

## 6.1 TCP vs UDP — The Foundational Choice

Before going deep into TCP internals, you must understand **why TCP exists**
by understanding what UDP gives you — and what it doesn't.

### UDP (User Datagram Protocol)

UDP is the **bare minimum** above IP. It adds only:
- Source and destination ports (multiplexing)
- A length field
- An optional checksum

UDP gives you **nothing else.** No connection setup. No ordering. No
retransmission. No flow control. No congestion control. If a packet is lost,
UDP doesn't know and doesn't care. The application is entirely responsible
for handling these issues.

**When UDP is the right choice:**
- **Speed matters more than reliability.** A VoIP call: a dropped audio packet
  is better replaced with silence than retransmitted 200ms later (the
  retransmitted packet would arrive too late to be useful).
- **The application handles retries.** DNS: the stub resolver retries failed
  queries itself.
- **Loss is acceptable.** Live video streaming: a dropped frame is fine;
  stutter from retransmission is not.
- **Broadcast/Multicast.** TCP is point-to-point; UDP can broadcast to
  multiple recipients (e.g., DHCP discovery).

**Services on UDP:** DNS (port 53), DHCP (67/68), TFTP (69), SNMP (161),
NTP (123), QUIC/HTTP/3 (443), game state updates, media streaming.

### TCP (Transmission Control Protocol)

TCP builds on IP to provide:
- **Reliable delivery:** every byte is acknowledged; lost segments are
  retransmitted.
- **Ordered delivery:** bytes arrive in the exact sequence they were sent.
- **Error detection:** checksum on every segment.
- **Flow control:** receiver tells sender how much buffer space it has.
- **Congestion control:** sender adapts to network conditions.
- **Full-duplex:** simultaneous bidirectional communication.

**Services on TCP:** HTTP/HTTPS (80/443), SMTP (25/587), SSH (22),
PostgreSQL (5432), Redis (6379), Kafka (9092), everything that needs data
integrity.

**The central trade-off:** TCP's guarantees cost latency (the handshake,
retransmissions, head-of-line blocking). UDP's lack of guarantees buys
speed. This is why HTTP/3 switched from TCP to QUIC (a UDP-based protocol
that reimplements TCP's reliability without TCP's head-of-line blocking).

## 6.2 The TCP Segment Structure

Every piece of data sent over TCP is wrapped in a **TCP segment** (often
called a "TCP packet," though "packet" technically refers to the IP layer).

```
 0                   1                   2                   3
 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|          Source Port          |       Destination Port        |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|                        Sequence Number                        |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|                    Acknowledgment Number                      |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|  Data |       |C|E|U|A|P|R|S|F|                               |
| Offset|Rsrvd  |W|C|R|C|S|S|Y|I|            Window            |
|       |       |R|E|G|K|H|T|N|N|                               |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|           Checksum            |         Urgent Pointer        |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|                    Options                    |    Padding    |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|                             data                              |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
```

**Key fields:**

- **Source Port, Destination Port (16 bits each):** identify the sending and
  receiving endpoints. Together with the source/destination IPs (from IP
  header), they form the 4-tuple uniquely identifying this connection.

- **Sequence Number (32 bits):** the byte offset of the first byte of data in
  this segment, relative to the Initial Sequence Number (ISN). If ISN=1000
  and we've sent 500 bytes, the next segment's sequence number is 1500.

- **Acknowledgment Number (32 bits):** when ACK flag is set, this is the
  sequence number of the **next byte the receiver expects**. It acknowledges
  all bytes up to this number minus one. ACK 1501 means "I have received
  everything up through byte 1500; send me byte 1501 next."

- **Control Flags:**
  - `SYN` — synchronize sequence numbers (connection establishment)
  - `ACK` — acknowledgment number is valid
  - `FIN` — no more data from sender (connection termination)
  - `RST` — reset connection (abort)
  - `PSH` — push data to application immediately (don't buffer)
  - `URG` — urgent data (rarely used)
  - `ECE`, `CWR` — Explicit Congestion Notification flags

- **Window Size (16 bits):** the receive window — how many bytes the receiver
  is willing to accept. Expanded to 30 bits by Window Scale Option (§6.9).

- **Checksum (16 bits):** one's complement sum over a "pseudo-header" (source
  IP, dest IP, protocol, segment length) + the TCP segment. Detects
  corruption.

## 6.3 The Three-Way Handshake — In Complete Detail

### Why connections must be established

TCP is a **stateful protocol**. Before data can flow, both sides must agree on:
1. Initial Sequence Numbers (ISNs) — so each side knows what byte number to
   expect first.
2. Window sizes — so each side knows how much data the other can buffer.
3. TCP options — maximum segment size, window scaling, etc.

This negotiation is the handshake.

### Step-by-step with actual values

```
Client ISN chosen randomly: 1847362910
Server ISN chosen randomly: 3928471623

TIME →

Client (C)                          Server (S)
  │                                     │
  │─── SYN ────────────────────────────►│
  │    seq=1847362910                   │
  │    SYN flag=1, ACK flag=0           │
  │    Window=65535                     │
  │    MSS option=1460                  │
  │                                     │
  │    [C: SYN_SENT state]              │
  │                                     │  [S: SYN_RECEIVED state]
  │◄─── SYN-ACK ────────────────────────│
  │     seq=3928471623                  │
  │     ack=1847362911  (C's ISN + 1)   │
  │     SYN flag=1, ACK flag=1          │
  │     Window=65535                    │
  │     MSS option=1460                 │
  │                                     │
  │    [C: ESTABLISHED state]           │
  │─── ACK ────────────────────────────►│
  │    seq=1847362911                   │
  │    ack=3928471624  (S's ISN + 1)    │
  │    ACK flag=1                       │
  │                                     │  [S: ESTABLISHED state]
  │                                     │
  │    [Connection ready for data]      │
```

**Why are ISNs random?** If ISNs were predictable (e.g., always starting
at 0), an attacker could forge TCP segments with correct sequence numbers —
a **TCP sequence number attack**. RFC 793 originally specified a clock-based
ISN; modern OSes use cryptographically random ISNs.

**The SYN flag's dual role:** SYN *consumes* one sequence number even though
it carries no data. That's why the ACK of the SYN-ACK is ISN+1, not ISN.
Similarly, FIN consumes one sequence number.

### Why three messages and not two?

Consider a two-message handshake: C sends SYN, S responds with SYN-ACK. The
problem: C never acknowledges S's SYN. How does S know C received its SYN-ACK?

Without the third ACK, S cannot know if C is reachable. S would have to
send data and hope it gets through. The third ACK confirms to S that C
received the SYN-ACK, bidirectionality is established, and S can trust that
data will reach C.

The three-message handshake also defeats **SYN flood attacks** (§6.10) when
combined with SYN cookies — the server doesn't allocate memory until the
third ACK arrives.

### Connection setup latency cost

A TCP handshake adds exactly **1 RTT** before the first byte of application
data (HTTP) can be sent. In HTTP/1.1, this meant:
- RTT 1: TCP handshake
- RTT 2: TLS handshake (2 messages in TLS 1.2, 1 in TLS 1.3)
- RTT 3+: HTTP request + response

HTTP/2 reduces this by reusing the same TCP connection for many requests.
HTTP/3 (QUIC) merges the transport and security handshakes into 1 RTT.
TCP Fast Open (§6.11) allows data in the first SYN — 0 RTT for the TCP
setup itself.

## 6.4 Sequence Numbers, Acknowledgements, and Retransmission

### The byte stream model

TCP presents both sides with the abstraction of a **reliable, ordered byte
stream**. From the application's perspective, writing 1000 bytes to a TCP
socket delivers exactly those 1000 bytes, in order, to the reader on the
other end — even if the underlying IP layer fragmented them into 10 packets
that arrived out of order, some of which had to be retransmitted.

The sequence number is a **byte offset** into this stream, not a packet
counter. A segment with seq=5001 and 500 bytes of data contains bytes 5001
through 5500.

### Cumulative acknowledgements

TCP uses **cumulative ACKs**: ACK N means "I have received all bytes up to
N-1; I want byte N next." Receiving ACK 5501 acknowledges the 500 bytes
from the example above in a single message.

**Out-of-order segments and the receive buffer:**
If segment B arrives before segment A (A and B are out of order), the receiver
stores B in its receive buffer but does NOT advance the acknowledgment number.
It ACKs the last in-order byte received. When A arrives, both A and B can be
delivered to the application, and the ACK advances past both.

**Duplicate ACKs (DupACKs):** if A is lost and B, C, D arrive, the receiver
sends duplicate ACKs (all saying "I want A"). Three DupACKs trigger **Fast
Retransmit** (§6.7) — the sender retransmits A without waiting for a timeout.

### Retransmission timeout (RTO)

The sender keeps a timer for every unacknowledged segment. If the timer
expires before an ACK is received, the segment is retransmitted.

**How long is the timeout?** Too short → unnecessary retransmissions; too
long → high latency penalty for loss. The answer: **adaptive RTT estimation.**

The sender tracks a smoothed RTT estimate (SRTT) using an exponential weighted
moving average:
```
SRTT = (1 - α) * SRTT + α * RTT_sample    (α = 0.125 per RFC 6298)
```

The deviation is also tracked (RTTVAR). The RTO is:
```
RTO = SRTT + 4 * RTTVAR
```

After each retransmission (timeout), RTO is **doubled** (**exponential
backoff**) — this prevents retransmission storms when the network is congested.

## 6.5 Flow Control — The Receive Window

**The problem:** the sender might transmit data faster than the receiver can
process it. The receiver's kernel buffers incoming data until the application
reads it. If the buffer fills, new data is dropped.

**The solution: the receive window (rwnd).** The receiver advertises in every
ACK how many bytes of buffer space it has available. The sender must not
have more than `rwnd` unacknowledged bytes outstanding at any time.

```
Receiver buffer: 65535 bytes total
Application has read up to offset 3000
Data received up to offset 5000
Buffer used: 5000 - 3000 = 2000 bytes
rwnd = 65535 - 2000 = 63535 bytes  ← advertised in ACK

Sender can have at most 63535 bytes in flight (sent but not acked)
```

If the application is slow to read (e.g., busy processing), rwnd shrinks.
If rwnd reaches 0, the sender stops transmitting and polls periodically with
"window probe" segments until rwnd grows.

**Window Scale Option (RFC 7323):** the original 16-bit window field allows
a maximum rwnd of 65535 bytes. On a 10 Gbps link with 100ms RTT, the
bandwidth-delay product (BDP) is:
```
10 Gbps * 0.1s = 1 Gbps = 125 MB
```
A 64 KB window would throttle throughput to 64 KB / 0.1s = 640 KB/s — 
a factor of ~200 below link speed. The Window Scale Option multiplies the
window field by a power of 2 (1 to 14), allowing windows up to 1 GB.

## 6.6 Congestion Control — The Internet's Self-Regulation Mechanism

Flow control prevents the **receiver** from being overwhelmed. Congestion
control prevents the **network** from being overwhelmed. These are separate
problems.

The fundamental challenge: how does a TCP sender know the network is congested?
It can't see the routers' queue depths. It can only observe **packet loss**
and **increased RTT** — indirect signals.

### Phase 1: Slow Start

When a connection is first established (or after a timeout), the sender
doesn't know the network's capacity. It starts with a **Congestion Window
(cwnd)** of 1–10 MSS (Maximum Segment Size, typically 1460 bytes on Ethernet).

In Slow Start, cwnd **doubles every RTT** (for every ACK received, cwnd
increases by 1 MSS — if 10 segments are in flight and all 10 are ACKed,
cwnd grows by 10):
```
RTT 1: cwnd = 1 MSS  → send 1 segment
RTT 2: cwnd = 2 MSS  → send 2 segments
RTT 3: cwnd = 4 MSS  → send 4 segments
RTT 4: cwnd = 8 MSS  → send 8 segments
...
```

This is exponential growth — counterintuitively named "Slow Start" because
it starts slowly (1 MSS) but grows quickly. It continues until cwnd reaches
`ssthresh` (slow start threshold).

### Phase 2: Congestion Avoidance

Above `ssthresh`, cwnd grows linearly: +1 MSS per RTT (instead of doubling).
The sender probes for more capacity cautiously.

### Congestion Detection and Response

**3 Duplicate ACKs (Fast Retransmit / Fast Recovery):**
The sender detects a single lost packet. Response (Reno):
```
ssthresh = cwnd / 2
cwnd = ssthresh + 3  (the 3 DupACKs indicate 3 segments left the network)
Retransmit the lost segment
```
Then continue in congestion avoidance. This is relatively mild — capacity
drops by 50%.

**Timeout (severe congestion):**
A timeout means the network is severely congested or the path is broken.
Response:
```
ssthresh = max(cwnd / 2, 2 MSS)
cwnd = 1 MSS
Restart Slow Start
```
This aggressively reduces the send rate to near zero and rebuilds slowly.

### Modern Congestion Control Algorithms

The classical algorithms (TCP Tahoe, TCP Reno, TCP NewReno) all detect
congestion via **packet loss** — they react to a problem after it occurs.
Modern algorithms try to be more proactive:

**TCP CUBIC (default in Linux since 2.6.19):**
Uses a cubic function to probe for bandwidth. After a loss event, CUBIC
reduces cwnd and then increases it aggressively toward the previous maximum,
using a cubic curve. Much better than Reno for high-bandwidth, high-latency
links (e.g., inter-datacenter). Most of the internet runs CUBIC.

**BBR (Bottleneck Bandwidth and Round-trip propagation time, Google, 2016):**
Instead of reacting to loss, BBR models the network path by estimating:
1. **BtlBw:** the bottleneck bandwidth (maximum delivery rate observed).
2. **RTprop:** the minimum RTT (the propagation delay without queuing).

BBR keeps sending at BtlBw and avoids filling router queues unnecessarily.
It dramatically reduces latency and improves throughput on lossy links (like
mobile). YouTube moved to BBR and saw significant bandwidth improvements.
BBR is now the default on Cloudflare and Google's infrastructure.

**QUIC's congestion control:** QUIC (used by HTTP/3) can implement any
congestion control algorithm. Currently uses CUBIC or BBR. Because QUIC is
in userspace (not kernel), it can be updated without OS upgrades — a major
practical advantage.

## 6.7 Fast Retransmit and Fast Recovery

These optimizations avoid the catastrophic restart-from-1 behavior of a
timeout:

**Fast Retransmit:** upon receiving 3 DupACKs, immediately retransmit the
missing segment without waiting for the RTO to expire. The 3 DupACK threshold
reduces false positives from reordering (1 DupACK happens naturally from
reordering; 3 consecutive DupACKs reliably indicate loss).

**Fast Recovery (RFC 2001):** after Fast Retransmit, instead of going back
to Slow Start, enter Congestion Avoidance with:
```
ssthresh = cwnd / 2
cwnd = ssthresh + 3 MSS
```
Then for each additional DupACK received (indicating more data left the
network, buffered at receiver): `cwnd += 1 MSS`. When the retransmitted
segment is ACKed (a new ACK), set `cwnd = ssthresh` and enter Congestion
Avoidance.

Fast Recovery dramatically improves recovery from isolated single-packet
loss, which is the most common case on a stable network.

## 6.8 TCP Connection Termination — The 4-Way Handshake

TCP connections are **full-duplex** — each direction is independent. Closing
requires shutting down each direction separately:

```
Client (C)                              Server (S)
  │                                         │
  │─── FIN (seq=X) ────────────────────────►│  "C is done sending"
  │    [C: FIN_WAIT_1]                      │  [S: CLOSE_WAIT]
  │◄─── ACK (ack=X+1) ──────────────────────│  "Got it"
  │    [C: FIN_WAIT_2]                      │
  │                                         │  [S can still send data]
  │                                         │  (half-close state)
  │◄─── FIN (seq=Y) ────────────────────────│  "S is also done sending"
  │    [C: TIME_WAIT]                       │  [S: LAST_ACK]
  │─── ACK (ack=Y+1) ──────────────────────►│  "Got it"
  │                                         │  [S: CLOSED]
  │    [C waits 2*MSL = 60s–240s]           │
  │    [C: CLOSED]                          │
```

**Why TIME_WAIT exists and lasts 2*MSL (Maximum Segment Lifetime, 60–120s):**
Two reasons:
1. The final ACK might be lost. The server would retransmit its FIN. The
   client in TIME_WAIT can respond with another ACK. If the client were
   already closed, it would respond with RST — confusing the server.
2. Old "wandering duplicate" segments from a previous connection on the same
   4-tuple might still be in the network. TIME_WAIT ensures they expire
   (max lifetime of any IP packet is 255 hops, roughly 120 seconds) before
   a new connection with the same 4-tuple is established.

**TIME_WAIT accumulation:** on a high-traffic server, thousands of TIME_WAIT
sockets are normal and expected. Each is ~280 bytes. Problems arise if you
exhaust ephemeral ports (with `SO_REUSEADDR` or `SO_REUSEPORT` you can
reuse them sooner).

**Simultaneous close:** both sides can send FIN simultaneously, leading to
both entering the FIN_WAIT_1 state simultaneously and a slightly different
state machine traversal. Handled correctly by TCP but unusual in practice.

## 6.9 TCP Options — The Extensions

TCP options are negotiated during the handshake and provide critical
extensions:

### MSS (Maximum Segment Size)
Each side announces the largest segment it can receive:
```
MSS = MTU - IP header (20 bytes) - TCP header (20 bytes)
Ethernet MTU = 1500 bytes → MSS = 1460 bytes
```
Prevents fragmentation at the IP layer. If paths through the network have
smaller MTUs (VPNs, tunnels add headers), PMTUD (Path MTU Discovery) adjusts.

### Window Scale
Multiplies the 16-bit window field by 2^n (0 ≤ n ≤ 14). Negotiated in SYN
and SYN-ACK:
```
SYN:     Window Scale = 8   (rwnd scaled by 256)
SYN-ACK: Window Scale = 6   (rwnd scaled by 64)
```
Allows windows up to 65535 * 2^14 ≈ 1 GB.

### Selective Acknowledgment (SACK)
Standard cumulative ACKs can only say "I have everything up to byte N."
SACK allows the receiver to say "I have bytes 1001–2000 and 3001–4000 but
missing 2001–3000." The sender can then retransmit ONLY the missing range
instead of everything after the first loss.

SACK dramatically improves recovery when multiple packets are lost in one
window. Enabled by default in modern OSes.

### Timestamps (RFC 7323)
Each segment carries a timestamp value. The receiver echoes it back. This
enables:
- **Accurate RTT measurement** (even across retransmissions — no Karn's
  paradox).
- **PAWS (Protection Against Wrapped Sequence Numbers):** prevents old
  duplicate segments with the same sequence number from being accepted if
  the 32-bit sequence number has wrapped around.

## 6.10 SYN Flooding and SYN Cookies

A **SYN flood** attack sends many SYNs with spoofed source IPs. The server
allocates a half-open connection entry in the SYN queue for each, waiting
for the third ACK that never comes. When the SYN queue fills, legitimate
connections are refused.

**SYN Cookies:** instead of allocating memory when a SYN arrives, the server
encodes the connection parameters into the SYN-ACK's sequence number using
a cryptographic hash:
```
ISN = SHA1(secret, client_IP, client_port, server_IP, server_port, timestamp)
```

The server sends the SYN-ACK and forgets about the connection entirely.
If the client (the legitimate party) sends the third ACK, its ACK number
encodes the original ISN. The server recomputes the hash to verify it's
legitimate, then reconstructs the connection state from scratch.

**Cost of SYN cookies:** you can't use TCP options (MSS, window scale, SACK)
in SYN cookie mode because the server discards the SYN's options before
the third ACK arrives. Many Linux systems fall back to SYN cookies only when
the SYN queue is full.

## 6.11 TCP Fast Open (TFO)

TCP Fast Open (RFC 7413) allows sending application data **in the first SYN
packet**, eliminating the 1-RTT handshake cost for repeat connections.

**Mechanism:**
1. First connection: normal 3-way handshake. Server issues a **TFO cookie**
   (a MAC keyed by server secret + client IP) in the SYN-ACK.
2. Client stores the cookie.
3. Subsequent connections: client sends SYN + data + TFO cookie. Server
   validates the cookie and processes the data immediately, sending the
   response in the SYN-ACK.

**Result: 0-RTT for the TCP layer** on reconnects (data begins processing
as soon as the SYN arrives, before the handshake completes).

**Risks:** TFO data can be replayed (an attacker replays the SYN + TFO
cookie to trigger a server-side action). Only idempotent requests (GET,
not POST /pay) are safe in TFO. This is the same constraint as TLS 1.3 0-RTT.

## 6.12 Nagle's Algorithm — Small Packet Aggregation

Nagle's Algorithm (RFC 896) prevents the network from being flooded with
tiny packets (e.g., one byte per keypress over SSH sending to a remote shell).

**Rule:** only send a new segment if:
- There is a full MSS of data to send, OR
- All previously sent data has been acknowledged (no unacked data outstanding).

Otherwise, buffer the data until one of these conditions is true.

**For Bhojan's API:** HTTP responses are large; Nagle is irrelevant. But for
interactive protocols (SSH, database clients), Nagle causes `~40ms delay`
when combined with delayed ACKs (the receiver waits up to 40ms before sending
an ACK, hoping to piggyback data). The combination of Nagle + delayed ACK
creates a deadlock:
- Sender: "I have data but no ACK and data is < MSS — I'll wait."
- Receiver: "I have data but no piggybacked data — I'll delay ACK 40ms."
Result: 40ms stall.

**Disabling Nagle:** `TCP_NODELAY` socket option. Recommended for
latency-sensitive, low-volume protocols (PostgreSQL client, Redis client,
interactive SSH). Not needed for bulk data transfer (HTTP).

## 6.13 Connection Pooling — Amortizing Handshake Cost

Every new TCP connection pays the handshake cost: 1 RTT for TCP + 1–2 RTTs
for TLS. For Bhojan's order service making 1000 database queries per second,
opening a new TCP+TLS connection for every query would be catastrophic:
- Each connection costs ~30ms (Mumbai-to-Mumbai is still ~1ms RTT for TCP
  + TLS)
- 1000 connections/sec * 30ms overhead = crushing overhead

**Connection pools** maintain a set of pre-established, authenticated
connections that queries can reuse:

```
Order Service                          PostgreSQL
    │                                      │
    │  [Pool: 20 connections pre-warmed]   │
    │                                      │
    │  Query 1 arrives                     │
    │  ← picks connection #7 from pool     │
    │──── SELECT * FROM orders ───────────►│
    │◄─── results ────────────────────────│
    │  → returns connection #7 to pool     │
    │                                      │
    │  Query 2 arrives (simultaneously)    │
    │  ← picks connection #12             │
    │──── SELECT * FROM restaurants ──────►│
    ...
```

**Pool parameters to tune:**
- **min_connections:** connections created at startup (warm pool).
- **max_connections:** upper bound. Must be ≤ DB's `max_connections`.
- **idle_timeout:** how long a connection can sit idle before being closed.
- **max_lifetime:** maximum age of a connection (prevents accumulated state,
  catches dead connections to a failed DB).
- **acquisition_timeout:** how long to wait if all connections are busy.

**Go (database/sql package):** `db.SetMaxOpenConns(20)`, `db.SetMaxIdleConns(10)`,
`db.SetConnMaxLifetime(time.Hour)`.

**The pool sizing problem:** `max_connections` should not greatly exceed the
database's connection capacity. PostgreSQL spawns a process per connection;
with 200 application server threads each holding a pool of 20 = 4000
connections, you need either PgBouncer (connection pooler) or a careful
analysis.

## 6.14 TCP State Machine — Complete Reference

Every TCP endpoint moves through a well-defined state machine:

```
CLOSED
  │ [passive open]              [active open, SYN sent]
  ▼                                      ▼
LISTEN ──────[SYN received]──────► SYN_RECEIVED ──[ACK]──► ESTABLISHED
                                                              │       │
                              [app calls close, FIN sent] ◄──┘       │[FIN received]
                                        │                             ▼
                                   FIN_WAIT_1                   CLOSE_WAIT
                                        │                             │
                              [ACK received]               [app calls close, FIN sent]
                                        │                             ▼
                                   FIN_WAIT_2                    LAST_ACK
                                        │                             │
                              [FIN received]                          │
                                        │                     [ACK received]
                                        ▼                             ▼
                                   TIME_WAIT  ──[2*MSL timeout]──► CLOSED
```

`ESTABLISHED` is where all data transfer happens. Every other state is
setup or teardown. In a healthy server, `netstat -an | grep ESTABLISHED`
shows your active connections; a large number of `TIME_WAIT` is normal; a
large number of `CLOSE_WAIT` indicates your application isn't calling
`close()` promptly (a connection leak).


<a name="part-7"></a>
# Part 7 — TLS: The Security Layer

```mermaid
sequenceDiagram
    participant C as 📱 Bhojan App
    participant S as ☁️ Bhojan Edge
    C->>S: ClientHello + key share + cipher list
    S->>C: ServerHello + key share + Certificate + Finished
    Note over C,S: Both derive the same secret via ECDHE
    C->>S: Finished (encrypted)
    Note over C,S: Secure channel ready · 1 RTT in TLS 1.3
```

> ### 🍔 Bhojan in Practice
> TLS gives Bhojan three things at once: **confidentiality** (nobody on the café WiFi can read the user's address or card), **integrity** (the order can't be tampered with in transit), and **authentication** (the app proves it's really talking to Bhojan, not an imposter). TLS 1.3 does this in a single round trip, and with **forward secrecy** the session keys are thrown away afterward — so a future key leak can't decrypt today's orders.

> ### ⚠️ Pain Points
> - **Pain:** Certificate expires → *every* user gets a scary security error and Bhojan is effectively down. → **Fix:** Automate renewal (ACME / cert‑manager) and alert 30 days out.
> - **Pain:** TLS handshake latency on every cold connection. → **Fix:** Session resumption / 0‑RTT for returning clients; terminate TLS at a nearby edge.
> - **Pain:** Saying only "TLS is for security." → **Fix:** In interviews, name *which* security (confidentiality + integrity + authentication) and how the key exchange works.

## 7.1 Why TLS Is Not Optional

TLS (Transport Layer Security) provides three guarantees that are
non-negotiable for any production service:

1. **Confidentiality:** data is encrypted. An ISP, coffee shop attacker,
   government surveillance system, or anyone intercepting packets sees only
   ciphertext — computationally infeasible to decrypt without the key.

2. **Integrity:** every byte is authenticated with a Message Authentication
   Code (MAC). Any modification of the data in transit is immediately
   detected, and the connection is aborted.

3. **Authentication:** the server proves it holds the private key corresponding
   to a certificate signed by a trusted CA. You are talking to the *real*
   `api.bhojan.app`, not a man-in-the-middle.

Without TLS, every Bhojan API request — including auth tokens, payment
amounts, and personal data — travels as plaintext. A passive observer on any
network segment between the user's phone and the server can read everything.
In India, mobile operators, ISPs, and anyone on shared WiFi (hotel, airport,
café) would have full access.

This is not theoretical. **SSL Strip attacks** (Moxie Marlinspike, 2009)
demonstrated that a man-in-the-middle can downgrade HTTPS to HTTP without
the user noticing (if the site doesn't use HSTS). Bhojan must use TLS for
every endpoint, enforce TLS via HSTS, and never serve a mix of HTTP and
HTTPS resources.

## 7.2 Symmetric vs Asymmetric Cryptography — The Core Tension

**Symmetric cryptography:** same key encrypts and decrypts. Examples: AES,
ChaCha20. Extremely fast — modern CPUs with AES-NI instructions encrypt at
multi-Gbps speeds. The problem: **key distribution**. If client and server
share a key, how did they exchange it? They can't send it over the network
(plaintext), so an eavesdropper would capture it.

**Asymmetric (public-key) cryptography:** two mathematically linked keys.
Anything encrypted with the **public key** can only be decrypted with the
**private key**, and vice versa. The public key can be freely distributed.
Examples: RSA, ECDSA, Ed25519. The problem: **speed**. RSA is ~1000x slower
than AES for bulk data.

**TLS uses both, cleverly.** The asymmetric handshake (RSA or ECDH) securely
establishes a shared symmetric key. The symmetric key (AES) is then used for
all application data. This combines the key distribution advantage of
asymmetric with the speed advantage of symmetric.

## 7.3 The Public Key Infrastructure (PKI) — The Trust System

The critical security question: how does your phone know that the public key
in `api.bhojan.app`'s certificate *actually belongs* to Bhojan, and not to
an attacker claiming to be Bhojan?

The answer: **Certificate Authorities (CAs) and the chain of trust.**

### What a certificate contains

An X.509 certificate (the standard format) contains:
```
Subject:            CN=api.bhojan.app, O=Bhojan Technologies Pvt Ltd
Issuer:             CN=R3, O=Let's Encrypt, C=US
Serial Number:      03:b2:a7:...
Validity:           Not Before: 2024-01-01
                    Not After:  2024-04-01 (90 days — Let's Encrypt default)
Subject Alt Names:  api.bhojan.app, bhojan.app, *.bhojan.app
Public Key:         ECDSA P-256 key
Signature:          [Let's Encrypt's signature over all of the above]
```

The **Issuer's signature** is the crucial part. Let's Encrypt signed this
certificate — meaning Let's Encrypt verified that the requestor controls
`api.bhojan.app` and put its cryptographic stamp on the certificate.

### The chain of trust

Your phone's OS comes pre-installed with **root CA certificates** — the trust
anchors. These are the ~150 CAs that Apple, Google, Mozilla, and Microsoft
have decided to trust (after extensive auditing).

Let's Encrypt is not a root CA — it is an **intermediate CA**, signed by
ISRG Root X1 (which IS a root CA, trusted by all major OS vendors). The
chain:

```
ISRG Root X1 (root CA — self-signed, trusted by your phone's OS)
  └─ Let's Encrypt R3 (intermediate CA — signed by ISRG Root X1)
       └─ api.bhojan.app certificate (end-entity cert — signed by R3)
```

Your phone verifies:
1. `api.bhojan.app` cert is signed by R3's key → valid
2. R3 cert is signed by ISRG Root X1's key → valid
3. ISRG Root X1 is in the phone's trust store → TRUSTED

If any link in this chain is broken (expired, revoked, wrong domain), the
verification fails with a certificate error.

### Certificate validation steps

When TLS connects to `api.bhojan.app`, the client verifies:

1. **Signature:** is each cert in the chain signed by the next cert's key?
2. **Validity period:** is the current time between `Not Before` and
   `Not After`?
3. **Subject match:** does the certificate's Subject or Subject Alternative
   Names include `api.bhojan.app`? (Wildcards like `*.bhojan.app` match
   one level: `api.bhojan.app` yes, `internal.api.bhojan.app` no.)
4. **Trust anchor:** does the chain end at a CA in the trust store?
5. **Revocation:** has the certificate been revoked? (Checked via CRL or
   OCSP — see §7.9.)
6. **Key Usage:** is the certificate allowed to be used for TLS server auth?
7. **Certificate Transparency:** is the cert logged in a public CT log?
   (§7.10)

## 7.4 The TLS 1.2 Handshake — Complete Detail

TLS 1.2 (RFC 5246) was the standard from 2008 until TLS 1.3 (2018). You
will encounter 1.2 in legacy systems and must understand it to appreciate
why 1.3 is better.

### Full TLS 1.2 Handshake

```
Client                                              Server
   │                                                   │
   │──── ClientHello ─────────────────────────────────►│
   │  TLS version: 1.2                                 │
   │  Client Random: 28 random bytes + timestamp       │
   │  Cipher Suites (preference ordered list):         │
   │    TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256          │
   │    TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384          │
   │    TLS_RSA_WITH_AES_128_GCM_SHA256                │
   │    ...                                            │
   │  Extensions:                                      │
   │    SNI: api.bhojan.app                            │
   │    ALPN: h2, http/1.1                             │
   │    Supported elliptic curves: P-256, X25519       │
   │    Session ID: (if resuming) abc123...            │
   │                                                   │
   │◄─── ServerHello ─────────────────────────────────│
   │  TLS version: 1.2                                 │
   │  Server Random: 28 random bytes                   │
   │  Chosen Cipher: TLS_ECDHE_RSA_WITH_AES_128_GCM   │
   │  Session ID: xyz789... (new or resumed)           │
   │                                                   │
   │◄─── Certificate ─────────────────────────────────│
   │  [api.bhojan.app cert + intermediate CA cert]     │
   │                                                   │
   │◄─── ServerKeyExchange ────────────────────────────│
   │  [For ECDHE: server's ephemeral ECDH public key, │
   │   signed with the private key from the cert]     │
   │                                                   │
   │◄─── ServerHelloDone ─────────────────────────────│
   │                                                   │
   │  [Client validates cert chain]                    │
   │  [Client generates its own ephemeral ECDH key]    │
   │  [Both compute shared secret via ECDH]            │
   │  [Both derive session keys from shared secret     │
   │   + Client Random + Server Random]                │
   │                                                   │
   │──── ClientKeyExchange ───────────────────────────►│
   │  [Client's ephemeral ECDH public key]             │
   │                                                   │
   │──── ChangeCipherSpec ────────────────────────────►│
   │  "I'm switching to the negotiated cipher now"     │
   │                                                   │
   │──── Finished (encrypted) ────────────────────────►│
   │  MAC over all handshake messages so far           │
   │  [Server verifies this to detect tampering]       │
   │                                                   │
   │◄─── ChangeCipherSpec ─────────────────────────────│
   │◄─── Finished (encrypted) ─────────────────────────│
   │  [Client verifies]                                │
   │                                                   │
   │  [Encrypted application data flows]               │
```

**Cost: 2 RTTs** (ServerHello + Certificate + SKE + SHD = 1 RTT;
ClientKeyExchange + CCS + Finished wait for server Finished = 2nd RTT).

Plus the 1 RTT for TCP handshake = **3 RTTs total** before HTTP data flows.

### Key derivation

Session keys are derived using a **Pseudo-Random Function (PRF)** applied to:
- The **pre-master secret** (derived from ECDH)
- The **master secret** = PRF(pre_master_secret, "master secret",
  ClientRandom + ServerRandom)
- From the master secret: 4 keys are derived (client write key, server write
  key, client MAC key, server MAC key).

**Why both Client Random and Server Random?** To prevent replay attacks. An
attacker cannot replay a captured TLS session because the server chooses a
fresh Server Random each time, producing different session keys.

## 7.5 Cipher Suites — The Negotiated Algorithm Set

A cipher suite is a named combination of algorithms:

```
TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256

TLS_          ← Protocol
ECDHE_        ← Key Exchange: Elliptic Curve Diffie-Hellman Ephemeral
RSA_          ← Authentication: RSA (verifies the cert's signature)
WITH_         ← separator
AES_128_GCM_  ← Symmetric Encryption: AES-128 in Galois/Counter Mode
SHA256        ← HMAC algorithm for integrity (in GCM, this is for PRF)
```

**Algorithm breakdown:**

**Key Exchange (ECDHE vs RSA):**
- ECDHE: Elliptic Curve Diffie-Hellman Ephemeral. Each session uses fresh
  key pairs → **forward secrecy.** If the server's private key is
  compromised tomorrow, past sessions cannot be decrypted.
- RSA (key exchange, not auth): client encrypts pre-master secret with
  server's RSA public key. No forward secrecy — if the server's key is
  ever compromised, ALL past sessions can be decrypted. **Forbidden in
  TLS 1.3.**

**Symmetric Encryption:**
- AES-128-GCM: AES (Advanced Encryption Standard), 128-bit key,
  Galois/Counter Mode. GCM provides both encryption AND authentication
  (AEAD — Authenticated Encryption with Associated Data). Very fast with
  AES-NI hardware acceleration.
- AES-256-GCM: 256-bit key. Marginally more secure, ~25% slower. Preferred
  by government standards (FIPS 140-2).
- ChaCha20-Poly1305: an alternative to AES-GCM optimized for CPUs without
  AES-NI (mobile devices, IoT). Preferred by Google and Cloudflare for
  mobile clients.

**TLS 1.3 mandated cipher suites** (only 5, all AEAD):
```
TLS_AES_128_GCM_SHA256
TLS_AES_256_GCM_SHA384
TLS_CHACHA20_POLY1305_SHA256
TLS_AES_128_CCM_SHA256
TLS_AES_128_CCM_8_SHA256
```
Note: no key exchange or auth algorithms in the name — TLS 1.3 mandated
ECDHE and removed RSA key exchange. The auth algorithm is now separate from
the cipher suite.

## 7.6 TLS 1.3 — The Complete Redesign

TLS 1.3 (RFC 8446, 2018) is a ground-up redesign motivated by:
- Eliminating all weak and legacy algorithms.
- Reducing handshake to 1 RTT (from 2).
- Enabling 0-RTT resumption.
- Mandatory forward secrecy.
- Simpler, more analyzable design.

### The TLS 1.3 Handshake

```
Client                                             Server
   │                                                  │
   │──── ClientHello ────────────────────────────────►│
   │  Version: TLS 1.3                                │
   │  Client Random                                   │
   │  Supported cipher suites                         │
   │  Key Share: [X25519 public key, P-256 public key]│
   │  (Client guesses which group server will pick    │
   │   and pre-sends key material for it)             │
   │                                                  │
   │◄─── ServerHello ─────────────────────────────────│
   │  Server Random                                   │
   │  Selected cipher suite                           │
   │  Key Share: [Server's X25519 public key]         │
   │                                                  │
   │  [BOTH SIDES NOW COMPUTE SHARED SECRET]          │
   │  [Session keys derived immediately]              │
   │                                                  │
   │◄─── EncryptedExtensions (encrypted) ─────────────│
   │◄─── Certificate (encrypted) ──────────────────── │
   │◄─── CertificateVerify (encrypted) ───────────────│
   │  [Server signs the handshake transcript with     │
   │   its private key — authentication]              │
   │◄─── Finished (encrypted) ────────────────────────│
   │  [Client verifies everything]                    │
   │                                                  │
   │──── Application data (encrypted) ───────────────►│
   │  (Client can send data NOW, without waiting)     │
   │                                                  │
   │──── Finished (encrypted) ───────────────────────►│
```

**Cost: 1 RTT** (vs 2 RTT for TLS 1.2). TCP handshake + TLS 1.3 = 2 RTTs.

**Key insight:** the client pre-computes its key share based on which
elliptic curve it thinks the server will use (a "guess"). If the guess is
correct (X25519 is now the universal first choice), the server has everything
it needs to compute the shared secret and start encrypting after the first
message pair.

**What TLS 1.3 removed:**
- RSA key exchange (no forward secrecy)
- DHE without elliptic curves (too slow, weak if group size is small)
- AES-CBC (vulnerable to BEAST, Lucky Thirteen attacks)
- RC4, 3DES (known broken)
- MD5, SHA-1 (broken hash functions)
- Compression (vulnerable to CRIME attack)
- Renegotiation (complex, vulnerable to protocol-level attacks)

**Certificate in encrypted extension:** in TLS 1.2, the certificate was sent
in cleartext. An observer could see which server you're connecting to via
the certificate's subject name. In TLS 1.3, the certificate is encrypted —
though the SNI extension (which the client sends in the ClientHello) still
reveals the hostname in plaintext. **Encrypted Client Hello (ECH, formerly
ESNI)** is the ongoing standardization effort to fix this.

## 7.7 Forward Secrecy — Why Ephemeral Keys Matter

**The problem with RSA key exchange (no FS):**
- A passive adversary records encrypted TLS sessions today.
- Years later, a law enforcement order, a data breach, or a mathematical
  breakthrough exposes the server's RSA private key.
- The adversary decrypts ALL historical sessions using the private key.

**Forward secrecy (FS, also called Perfect Forward Secrecy, PFS):** even if
the server's long-term private key is compromised, past sessions cannot be
decrypted because they used **ephemeral** keys that no longer exist.

**How ECDHE provides FS:**
1. Client generates an ephemeral keypair (e_c_pub, e_c_priv).
2. Server generates an ephemeral keypair (e_s_pub, e_s_priv).
3. Both exchange their public keys.
4. Both compute the shared secret: `secret = e_c_priv * e_s_pub = e_s_priv * e_c_pub`
   (ECDH math: scalar × point on an elliptic curve).
5. Session keys are derived from `secret`.
6. After the session: BOTH SIDES DISCARD their ephemeral private keys.

Now if the server's certificate private key (used only for authentication,
not key exchange) is compromised, an attacker can verify the Certificate's
signature but cannot recover the session keys — the ephemeral keys are gone.

**TLS 1.3 mandates ECDHE.** There is no FS-less option.

## 7.8 Session Resumption — Avoiding Repeat Handshakes

For users who have recently connected, doing the full handshake again is
wasteful. TLS provides two resumption mechanisms:

### Session IDs (TLS 1.2)
The server assigns a session ID. On reconnect, the client sends the session
ID. If the server still has the session state in memory, it skips most of
the handshake. **Limitation:** server must cache the session state — doesn't
scale across server farm.

### Session Tickets (TLS 1.2, RFC 5077)
The server sends the session state (encrypted with a server-side session
ticket key) to the client. On reconnect, the client sends the ticket. The
server decrypts it and resumes. Session state is stored **on the client** —
scales across server farm.

**Limitation:** tickets have no forward secrecy — if the session ticket key
is compromised, all tickets encrypted with it can be decrypted.

### Pre-Shared Keys (PSK) in TLS 1.3
TLS 1.3 replaces both mechanisms with PSK. After a full handshake, the server
issues a **NewSessionTicket** message to the client (encrypted and
authenticated). On reconnect, the client includes this PSK in the ClientHello,
reducing the handshake to 1-RTT (or 0-RTT).

## 7.9 TLS 1.3 0-RTT — Zero Round-Trip Resumption

**Mechanism:** the client includes application data (the HTTP request) in
the first TLS message, along with the PSK from a previous session. The server
processes the data immediately, before the handshake completes. The HTTP
response can begin before the TLS Finished messages are exchanged.

**Result: 0 RTTs** of TLS overhead for repeat connections. Combined with
TCP Fast Open, the total overhead for a repeat connection is 0 RTTs.

**The security trade-off — Replay Attacks:**
0-RTT data is not protected against replay. An attacker who captures the
client's 0-RTT message can send it again to the server — the server has no
way to distinguish the replay from the original (the session ticket has not
yet been used; the nonce protection only activates after the handshake).

**When 0-RTT is safe:** GET requests, read-only queries — these are
idempotent. A replayed `GET /restaurants?lat=17.38` just returns the same
restaurant list twice. No harm done.

**When 0-RTT is UNSAFE:** POST /order, POST /pay — creating a duplicate
order or duplicate payment is catastrophic. Bhojan must explicitly mark these
endpoints as 0-RTT-unsafe in the TLS configuration or use idempotency keys
(Module 9) at the application layer.

## 7.10 OCSP and Certificate Revocation

What if a certificate is compromised before it expires? CAs publish
**Certificate Revocation Lists (CRLs)** — lists of revoked serial numbers.
But CRLs grow large and must be downloaded, checked, and cached.

**OCSP (Online Certificate Status Protocol):** a real-time revocation check.
The client sends the certificate's serial number to the CA's OCSP responder;
the responder says "Good", "Revoked", or "Unknown."

**Problems with OCSP:**
- Adds ~50–200ms latency per connection (querying the CA server).
- Privacy leak: the CA learns which sites you visit.
- If the OCSP responder is unavailable, most clients **fail-open** (proceed
  anyway) — making revocation nearly useless.

**OCSP Stapling (RFC 6066):** the server fetches the OCSP response itself,
caches it (valid 24–48 hours), and sends it to the client during the TLS
handshake ("stapled" to the Certificate message). The client verifies the
OCSP response's signature. No separate query needed; no privacy leak.

**OCSP Must-Staple:** a certificate extension that tells clients to reject
the certificate if no OCSP staple is provided. Solves the fail-open problem.
Recommended for high-value certificates (banking, payments).

## 7.11 Certificate Transparency (CT)

**The problem:** a rogue or compromised CA can issue fraudulent certificates
for any domain. This has happened (DigiNotar 2011 — all certificates
revoked; ANSSI 2013 — issued fake Google certs; Symantec 2016–2018 —
multiple incidents). The CA system's single point of failure is any CA being
compromised.

**Certificate Transparency (RFC 6962):** all publicly trusted certificates
must be logged in publicly auditable, append-only logs before issuance. The
logs use Merkle trees — any addition is provable, and no modification of
past entries is possible without detection.

When a CA issues a certificate, it submits it to at least two CT logs and
receives a **Signed Certificate Timestamp (SCT)** — proof that the cert was
logged. The server includes SCTs in the TLS handshake. The client verifies
them.

**Why this matters for Bhojan:** if someone fraudulently obtains a certificate
for `bhojan.app` (from a compromised CA), the CT log records it. Bhojan can
monitor CT logs (using tools like **crt.sh**) for unauthorized certificates
and immediately revoke or take action. Any modern browser would also detect
that the fraudulent cert has no valid SCTs and reject it.

## 7.12 HTTP Strict Transport Security (HSTS)

**The problem:** a user types `bhojan.app` (without `https://`). The browser
might first try `http://bhojan.app`. An attacker can intercept this cleartext
request and return a fake page — the SSL Strip attack. Even with a redirect
to HTTPS, the initial HTTP request is visible.

**HSTS (RFC 6797):** the server sends the header:
```
Strict-Transport-Security: max-age=31536000; includeSubDomains; preload
```

After the first HTTPS visit, the browser caches this policy for 31536000
seconds (1 year). For the duration, the browser will **only** connect to
`bhojan.app` over HTTPS, converting any `http://` URL to `https://`
internally before making any network request — no plaintext request ever leaves
the device.

- `includeSubDomains`: also applies to `api.bhojan.app`, `static.bhojan.app`.
- `preload`: submits the domain to the HSTS preload list, built into browsers.
  Users who visit for the first time (before ever receiving an HSTS header)
  are also protected.

**HSTS preload list:** `bhojan.app` can be submitted to
`hstspreload.org`. Browsers ship with a hardcoded list of HSTS domains.
This protects even first-time visitors. Once on the preload list, removal
takes months (all browser versions must be updated). Submit only domains
you're fully committed to HTTPS on.

## 7.13 SNI — Server Name Indication

**The problem:** a single IP address may host many virtual servers
(`api.bhojan.app`, `bhojan.app`, `static.bhojan.app`). The server needs to
know which certificate to present in the ServerHello — but the ClientHello
arrives *before* the server sends its certificate. How does the server know
which cert to send?

**SNI (Server Name Indication, RFC 6066):** the client includes the target
hostname in the ClientHello, *before* any encryption:
```
ClientHello Extension:
  server_name: api.bhojan.app
```

The server reads this, selects the matching certificate, and proceeds.

**The privacy problem:** SNI is sent in cleartext. Any observer (ISP,
network admin, government surveillance) can see which hostname you're
connecting to, even if the actual content is encrypted. This undermines
TLS's confidentiality for the hostname itself.

**Encrypted Client Hello (ECH):** the ongoing IETF solution. The ClientHello
is split into an "outer" ClientHello (connecting to a Cloudflare-like
intermediary, using its public key) and an inner, encrypted ClientHello
(with the actual target hostname). The intermediary decrypts the inner hello
and forwards to the origin. Only the intermediary (which presumably has a
different privacy posture than an ISP) learns the actual destination.
Cloudflare deployed ECH in 2023; Firefox supports it.

## 7.14 Certificate Pinning

**The problem:** HSTS protects against HTTP downgrade, but what about a
fraudulent CA issuing a certificate for `bhojan.app`? Any CA can issue for
any domain — a compromised CA in a country where regulators can pressure CAs
could issue fraudulent Bhojan certificates.

**Certificate Pinning:** the application hard-codes the expected certificate
fingerprint (hash of the DER-encoded certificate) or the expected public key
fingerprint. On connection, if the server presents a certificate that doesn't
match the pinned value, the connection is aborted — regardless of CA trust.

**Types:**
- **Certificate pinning:** pin the exact certificate. Breaks on certificate
  renewal. Very brittle.
- **Public key pinning (HPKP):** pin the public key. Survives certificate
  renewal as long as the key pair is reused. Less brittle but still risky.
- **Pin the intermediate CA:** pin the CA certificate (e.g., Let's Encrypt R3).
  Survives end-entity cert rotation as long as the same intermediate is used.

**HPKP (HTTP Public Key Pinning, RFC 7469):** HTTP header-based pinning.
Now deprecated and removed from all major browsers — too many production
outages from misconfigured pins that locked users out.

**Recommendation for Bhojan's mobile app:**
- Pin the intermediate CA or CA set (Let's Encrypt + DigiCert as backup).
- Ship backup pins for the alternate CA.
- Implement a "report-only" mode first to detect issues.
- Build a pin update mechanism (app update, or a remote config endpoint with
  its own pin).

## 7.15 The TLS Attack Landscape

Understanding attacks sharpens why TLS is designed as it is:

### BEAST (Browser Exploit Against SSL/TLS, 2011)
Exploited a flaw in CBC mode in TLS 1.0/1.1. Allowed IV prediction, enabling
chosen-plaintext attacks. **Fix:** use TLS 1.2+ with GCM mode (not CBC),
or prepend random data (the 1/n-1 record splitting mitigation).

### POODLE (Padding Oracle On Downgraded Legacy Encryption, 2014)
SSL 3.0 (not TLS) had a CBC padding oracle. Since browsers fell back to SSL
3.0 on error, an attacker could force a downgrade. **Fix:** disable SSL 3.0.

### CRIME and BREACH (2012)
Exploited TLS compression to recover secrets (session tokens) byte by byte
by observing ciphertext length. **Fix:** TLS 1.3 removed compression
entirely. HTTP/2 disabled header compression with secrets.

### Heartbleed (2014, CVE-2014-0160)
A buffer over-read in OpenSSL's heartbeat extension allowed reading up to
64KB of server memory per request — potentially exposing private keys,
session tokens, and passwords. 17% of the internet was vulnerable at
discovery. **Fix:** patch OpenSSL; rotate all keys, certificates, and
passwords.

### DROWN (Decrypting RSA with Obsolete and Weakened eNcryption, 2016)
If a server supported SSLv2 (even on a different port, e.g., email), an
attacker could use SSLv2 export-grade crypto to attack modern TLS connections
sharing the same RSA key. **Fix:** disable SSLv2 everywhere.

### LUCKY THIRTEEN (2013)
A timing side-channel in CBC-mode HMAC verification. A network adversary
could distinguish different amounts of HMAC computation time, enabling a
padding oracle. **Fix:** constant-time HMAC verification; GCM mode (no
padding).

**The pattern:** every major TLS attack exploits complexity, legacy
compatibility, or implementation bugs. TLS 1.3 eliminates most attack
surface by removing all legacy options and mandating AEAD ciphers with
forward secrecy. The lesson for system design: **legacy compatibility is a
security liability.**


<a name="part-8"></a>
# Part 8 — HTTP: The Application Protocol

```mermaid
flowchart LR
    subgraph V1[HTTP/1.1]
        direction TB
        A1[Req 1] --> A2[Req 2] --> A3[Req 3]
    end
    subgraph V2[HTTP/2 · multiplexed]
        direction TB
        B0[One TCP connection] --> B1[Stream 1]
        B0 --> B2[Stream 2]
        B0 --> B3[Stream 3]
    end
    subgraph V3[HTTP/3 · QUIC over UDP]
        direction TB
        C0[One QUIC connection] --> C1[Independent stream 1]
        C0 --> C2[Independent stream 2]
    end
```

> ### 🍔 Bhojan in Practice
> A restaurant page needs ~30 thumbnail images plus the menu JSON. Over **HTTP/1.1** the browser fetches them in a few serial lanes — slow. Over **HTTP/2** all 30 ride one connection in parallel streams. Over **HTTP/3** a dropped packet for image #7 no longer freezes images #8–30, because QUIC's streams are independent — a real win on flaky mobile networks.

> ### ⚠️ Pain Points
> - **Pain:** Many small requests on HTTP/1.1 → head‑of‑line blocking and connection churn. → **Fix:** HTTP/2 multiplexing, or bundle/sprite assets.
> - **Pain:** Ignoring HTTP semantics — using GET for an action that changes state. → **Fix:** GET is safe/idempotent (cacheable); POST/PUT change state. Mismatches break caches and retries.
> - **Pain:** Not setting cache headers on menus/images. → **Fix:** `Cache-Control` + `ETag` turn repeat loads into cheap 304s (ties into Module 3).

## 8.1 HTTP's History — Why the Current Design Is What It Is

HTTP (HyperText Transfer Protocol) was designed by Tim Berners-Lee in 1989
at CERN to share research documents. Understanding the evolutionary pressure
that shaped each version explains why HTTP/2 and HTTP/3 look the way they do.

### HTTP/0.9 (1991)
Literally one line: `GET /page.html`. No headers, no status codes, no method
specification. The server responds with the HTML and closes the connection.
This was fine for a handful of researchers but obviously doesn't scale.

### HTTP/1.0 (RFC 1945, 1996)
Added: headers (Host, Content-Type, Content-Length), status codes, the POST
method, and the ability to request/serve non-HTML resources. Crucially: still
**one request per connection.** Every resource (HTML, image, stylesheet,
script) required opening a new TCP connection — at least 2 RTTs of overhead
each time.

A 1996 web page with 10 images required 11 TCP connections. As pages grew
to include 100+ resources, this became untenable.

### HTTP/1.1 (RFC 2616, 1997; RFC 7230–7235, 2014)
The breakthrough version that has served the web for 25+ years:
- **Persistent connections (keep-alive):** a TCP connection can be reused
  for multiple requests. The default changed from "close after each request"
  to "keep open."
- **Pipelining:** send multiple requests without waiting for responses. In
  theory reduces latency; in practice, **head-of-line blocking** (if request 1
  is slow, requests 2, 3, 4 must all wait) made it rarely useful. Most
  browsers disabled pipelining.
- **Host header:** mandatory. Allows virtual hosting — multiple domains on
  one IP.
- **Chunked transfer encoding:** send body in chunks without knowing total
  size upfront (streaming).
- **Content negotiation:** client declares what it accepts (encoding, language,
  type); server responds appropriately.

**The fundamental HTTP/1.1 performance problem: Head-of-Line (HOL) Blocking.**
Even with keep-alive, only one request can be in flight per connection. A
browser workaround: open 6 parallel TCP connections per origin. This means
6x the TCP overhead, and is still limited by the 6-connection cap.

### HTTP/2 (RFC 7540, 2015)
A complete redesign of the wire format while keeping the HTTP semantics
(methods, headers, status codes) identical. Key additions:

**Binary framing layer:** HTTP/1.1 is text-based (human-readable). HTTP/2
uses a binary framing layer — more efficient to parse, harder to debug
manually. Each HTTP message is split into frames:

```
+-----------------------------------------------+
|                 Length (24)                   |
+---------------+---------------+---------------+
|   Type (8)    |   Flags (8)   |
+-+-------------+---------------+-------------------------------+
|R|                 Stream Identifier (31)                      |
+=+=============================================================+
|                   Frame Payload (0...)                    ....|
+---------------------------------------------------------------+
```

Frame types: DATA, HEADERS, PRIORITY, RST_STREAM, SETTINGS, PUSH_PROMISE,
PING, GOAWAY, WINDOW_UPDATE, CONTINUATION.

**Multiplexing:** multiple request/response pairs share a single TCP
connection, interleaved at the frame level. Stream 1 can be receiving a
large image while streams 3 and 5 are receiving API responses — no HOL
blocking at the HTTP layer. A single TCP connection per origin replaces
the browser's 6-connection workaround.

**HPACK header compression:** HTTP headers are repetitive (the same
`Authorization`, `Accept`, `Content-Type` headers appear on every request).
HPACK uses a static table of 61 predefined common headers plus a dynamic
table built up during the connection. A header seen before can be referenced
by index — a 32-byte header becomes 1–3 bytes.

**Server Push:** the server can proactively send resources the client will
need (e.g., the server knows the HTML will reference `main.css`, so it pushes
it before the client requests it). Sounded good; proved hard to use correctly
in practice; removed in HTTP/3.

**Stream prioritization:** clients can hint which streams are more important.
The server can use these hints to schedule frame delivery. In practice,
implementations varied and priority support was inconsistent.

**HTTP/2 and TLS:** while HTTP/2 is technically optional over TLS, every
major browser requires TLS for HTTP/2 (via the ALPN extension negotiating
"h2"). In practice: HTTP/2 = TLS.

**The remaining HTTP/2 problem: TCP Head-of-Line Blocking.** HTTP/2
eliminated application-layer HOL blocking, but TCP's layer still causes
problems. A single lost packet blocks ALL streams on the connection until
it's retransmitted — because TCP delivers data in order. This is a fundamental
limitation of running multiplexed streams over a single TCP byte stream.

On a 1% packet loss network (not unusual on mobile), HTTP/2 can actually
perform *worse* than HTTP/1.1 (with 6 connections) because all 6 connections
don't all get blocked simultaneously — only the one that lost a packet does.

### HTTP/3 (RFC 9114, 2022) and QUIC
HTTP/3 solves TCP HOL blocking by replacing TCP with **QUIC** (Quick UDP
Internet Connections, RFC 9000), a transport protocol built on UDP.

QUIC:
- Implements reliable delivery, congestion control, and ordered delivery
  **per stream** rather than globally. A lost packet only blocks its own
  stream.
- Merges TCP + TLS 1.3 into a single handshake: **1 RTT** to establish a
  secure connection (vs 2 RTTs for TCP + TLS 1.3).
- Supports **connection migration:** a QUIC connection is identified by a
  Connection ID, not an IP+port 4-tuple. When a mobile user switches from
  WiFi to 4G (IP changes), the connection continues without interruption.
  TCP would break.
- Implemented in **userspace** (not the kernel). Each application can use
  a different QUIC version without OS upgrades. Bug fixes and improvements
  are deployable as library updates.

**HTTP/3 over QUIC:**
- Streams are QUIC streams (not TCP streams).
- QPACK replaces HPACK for header compression — works with QUIC's
  out-of-order delivery (HPACK is order-dependent, which QUIC can't guarantee
  without adding HOL blocking itself).
- Server Push is removed (wasn't useful enough to justify the complexity).

As of 2024, ~30% of web traffic is HTTP/3. Google, Cloudflare, Facebook all
use HTTP/3 for their services. Bhojan should support HTTP/3 at the edge
(Cloudflare handles this transparently) and use HTTP/2 internally.

## 8.2 HTTP Request Anatomy — Every Field

```
POST /api/v1/orders HTTP/2
Host: api.bhojan.app
Content-Type: application/json
Content-Length: 247
Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...
Accept: application/json
Accept-Encoding: gzip, br
User-Agent: BhojanApp/3.2.1 (iPhone; iOS 17.4; Scale/3.00)
X-Request-ID: 7b4d8f2a-3e91-4c55-b017-2e6a9c8f1d3a
X-Idempotency-Key: ord_idem_user123_1704067200_abc
X-Device-ID: dev_8f2b3c1a-4d5e-6f7g-8h9i
Accept-Language: en-IN, hi;q=0.9

{
  "restaurant_id": "rest_00123",
  "items": [
    {"item_id": "item_456", "quantity": 2, "price": 199.00},
    {"item_id": "item_789", "quantity": 1, "price": 89.50}
  ],
  "delivery_address_id": "addr_9812",
  "payment_method": "wallet"
}
```

**Request line:** method, path (including query string if GET), protocol
version.

**Host header:** mandatory in HTTP/1.1+. Enables virtual hosting. In HTTP/2,
this is the `:authority` pseudo-header.

**Content-Type:** describes the format of the request body. For JSON APIs:
`application/json`. For file uploads: `multipart/form-data`. For HTML forms:
`application/x-www-form-urlencoded`.

**Content-Length:** the exact byte length of the body. Allows the server to
know when the request body ends. Alternatively, `Transfer-Encoding: chunked`
allows streaming without knowing the length upfront.

**Authorization:** carries credentials. Common formats:
- `Bearer <JWT>` — stateless JWT (Bhojan's approach)
- `Basic <base64(user:password)>` — HTTP Basic auth (never use over non-TLS)
- `Digest <...>` — digest auth
- `AWS4-HMAC-SHA256 <...>` — AWS Signature V4

**Accept:** content negotiation. `Accept: application/json` tells the server
the client wants JSON. `Accept: application/json, text/html;q=0.9` says JSON
preferred, HTML acceptable with lower quality (q-value).

**Accept-Encoding:** compression negotiation. `gzip, br` means the client
can decompress gzip or Brotli responses. If the server supports Brotli (better
compression ratio than gzip, especially for text), it should use it.

**User-Agent:** identifies the client software. Servers use this for analytics,
debugging, and occasionally (unfortunately) browser compatibility shims.

**X-Request-ID:** a UUID generated by the client for this request. The server
logs it and includes it in the response. If the user reports a bug, they give
you this ID and you can trace the exact request through all your logs and
traces. Essential for debugging distributed systems.

**X-Idempotency-Key:** a unique key for this business action (placing this
order). The server stores it; if the same key arrives again (network retry),
the server returns the original result without re-processing. Module 9 covers
this in detail.

## 8.3 HTTP Response Anatomy — Every Field

```
HTTP/2 200 OK
Content-Type: application/json; charset=utf-8
Content-Length: 183
Content-Encoding: br
Cache-Control: no-store
X-Request-ID: 7b4d8f2a-3e91-4c55-b017-2e6a9c8f1d3a
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 97
X-RateLimit-Reset: 1704067260
Strict-Transport-Security: max-age=31536000; includeSubDomains; preload
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
X-XSS-Protection: 1; mode=block

{
  "order_id": "ord_00456789",
  "status": "confirmed",
  "estimated_delivery_minutes": 35,
  "total_amount": 487.50,
  "rider": null
}
```

**Status Line:** HTTP version + status code + reason phrase.

**Content-Encoding:** `br` = Brotli compressed. The client decompresses
before passing to the application. Brotli typically achieves 20–26% better
compression than gzip on text data.

**Cache-Control: no-store:** tells every cache (client, CDN, proxy) not to
cache this response. Correct for dynamic, user-specific data like order
confirmations. (See §8.9 for complete Cache-Control reference.)

**X-RateLimit-*:** rate limit information — how many requests per window, how
many remaining, when the window resets (Unix timestamp). The client can use
this to self-throttle. Module 9 covers rate limiting.

**Security headers:**
- `X-Content-Type-Options: nosniff` — prevents MIME sniffing (browsers
  executing a response as a different type than declared).
- `X-Frame-Options: DENY` — prevents the page from being embedded in an
  iframe (clickjacking protection).
- `X-XSS-Protection: 1; mode=block` — legacy XSS filter (modern browsers
  use CSP instead).

## 8.4 HTTP Methods — Complete Semantics

| Method | Idempotent | Safe | Body | Typical Use |
|---|---|---|---|---|
| GET | Yes | Yes | No | Fetch resource |
| HEAD | Yes | Yes | No | Fetch headers only (check cache validity) |
| POST | No | No | Yes | Create resource, trigger action |
| PUT | Yes | No | Yes | Replace resource entirely |
| PATCH | No | No | Yes | Partially modify resource |
| DELETE | Yes | No | No | Remove resource |
| OPTIONS | Yes | Yes | No | CORS preflight, capability query |
| CONNECT | No | No | No | Tunnel (used for HTTPS through HTTP proxy) |
| TRACE | Yes | Yes | No | Diagnostic echo (typically disabled in prod) |

**Idempotent:** calling the method N times has the same effect as calling it
once. PUT replaces the resource — doing it twice leaves the same state.
DELETE removes the resource — if it's already gone, the result is the same
(404 or 204). POST creates a new resource each time — not idempotent. **This
is the foundation of Module 9's idempotency discussion.**

**Safe:** the method does not change server state. GET and HEAD must never
have side effects (they're cacheable for this reason). A crawler that
follows every link shouldn't accidentally create orders.

### PUT vs PATCH — The Real Difference

**PUT replaces the entire resource:**
```json
PUT /restaurants/123
{ "name": "Biryani Paradise", "cuisine": "Indian", "hours": "10am-11pm", "rating": 4.5 }
```
If the server's existing resource has additional fields not in your PUT body,
they are removed. PUT requires the complete resource.

**PATCH modifies only the specified fields:**
```json
PATCH /restaurants/123
{ "hours": "10am-midnight" }
```
Only `hours` is updated; `name`, `cuisine`, `rating` are unchanged. More
efficient for partial updates, but requires the server to handle merge logic.

### POST vs PUT — Creating Resources

**POST to a collection (server assigns ID):**
```
POST /orders
→ 201 Created, Location: /orders/456
```

**PUT to a specific URL (client specifies ID):**
```
PUT /restaurants/my-chosen-slug/menu
→ 200 OK (if existed) or 201 Created (if new)
```

## 8.5 HTTP Status Codes — Complete Reference for System Design

Status codes are grouped by their first digit. Knowing them cold is a
system design interview baseline.

### 1xx — Informational
- **100 Continue:** server acknowledges the request headers; client can send
  the body. Used when the client sends `Expect: 100-continue` before sending
  a large body — avoids wasting bandwidth if the server would reject the
  request based on headers alone.
- **101 Switching Protocols:** server agrees to switch (e.g., to WebSocket
  or HTTP/2). Response to `Upgrade: websocket`.

### 2xx — Success
- **200 OK:** standard success. Body contains the response.
- **201 Created:** resource was created. Response includes `Location` header
  pointing to the new resource's URL.
- **202 Accepted:** request received but processing is async (e.g., image
  processing job queued). The client should poll or receive a webhook.
- **204 No Content:** success, but no body (e.g., DELETE, or a PUT that
  returns nothing). Do NOT use for successful GET — the client expects a body.
- **206 Partial Content:** response to a `Range` request. Used by video
  streaming and download managers to fetch file ranges.

### 3xx — Redirection
- **301 Moved Permanently:** resource moved; the new URL is in `Location`.
  **Cacheable by default** — browsers will permanently use the new URL and
  not check back. Use for permanent URL changes (old API path → new).
- **302 Found (temporary redirect):** resource temporarily at `Location`.
  The original URL may come back. Not cached by default.
- **303 See Other:** after POST, redirect to GET the result. Used after form
  submissions to prevent the "resubmit form" browser warning on back.
- **304 Not Modified:** response to a conditional GET (`If-None-Match` or
  `If-Modified-Since`). The cached version is still fresh — don't send the
  body. The most important caching status code.
- **307 Temporary Redirect:** like 302, but guarantees the method is
  preserved (POST stays POST). Use 307 if you need to redirect a POST.
- **308 Permanent Redirect:** like 301, but method-preserving.

### 4xx — Client Errors
- **400 Bad Request:** malformed request (invalid JSON, missing required
  field). Always include a descriptive error body explaining what's wrong.
- **401 Unauthorized:** authentication required or failed. Misleadingly named
  — it's an authentication error, not authorization.
- **403 Forbidden:** authenticated but not authorized. You're logged in but
  don't have permission.
- **404 Not Found:** resource doesn't exist. Can also be used to hide
  existence (security consideration — don't reveal that an admin resource
  exists but is forbidden, just return 404).
- **405 Method Not Allowed:** the method is not supported for this resource.
  Response includes `Allow: GET, POST` header.
- **408 Request Timeout:** client was too slow sending the request.
- **409 Conflict:** conflict with current state (e.g., trying to create a
  resource that already exists, or optimistic concurrency lock conflict).
- **410 Gone:** resource previously existed but is permanently deleted. More
  definitive than 404 — useful for decommissioned API endpoints.
- **413 Payload Too Large:** request body exceeds server limit. Send
  `Retry-After` if the limit is temporary.
- **415 Unsupported Media Type:** server can't process the request body's
  content type.
- **422 Unprocessable Entity:** request is syntactically valid (good JSON) but
  semantically wrong (the order item ID doesn't exist). Often used for
  validation errors.
- **429 Too Many Requests:** rate limit exceeded. Response should include
  `Retry-After` header.

### 5xx — Server Errors
- **500 Internal Server Error:** generic catch-all for unexpected server errors.
  Should include a correlation ID for debugging. **Never include stack traces
  in production responses** — they reveal implementation details to attackers.
- **502 Bad Gateway:** the server, acting as a proxy/gateway, received an
  invalid response from an upstream. Often means the upstream microservice
  crashed.
- **503 Service Unavailable:** server is temporarily unable to handle requests
  (overloaded, in maintenance). Include `Retry-After`. Circuit breakers
  (Module 10) return 503 to callers when tripped.
- **504 Gateway Timeout:** the proxy/gateway timed out waiting for the
  upstream. Indicates a slow or hung microservice.

**System design interview pattern:** the 5xx rate on your service is the
primary health metric. A circuit breaker trips when the 5xx rate of a
dependency exceeds a threshold. SLOs are typically specified as "99.9% of
requests return 2xx within 200ms."

## 8.6 HTTP Headers — Security and Caching Deep Dive

### Content Security Policy (CSP)
```
Content-Security-Policy: default-src 'self';
  script-src 'self' https://cdn.bhojan.app;
  img-src 'self' data: https://images.bhojan.app;
  connect-src 'self' https://api.bhojan.app
```

CSP defines which resources the browser is allowed to load. Scripts must
come from `self` (same origin) or `cdn.bhojan.app`. If a cross-site scripting
(XSS) attack injects a script, the browser blocks it because it doesn't come
from an approved source.

CSP is the modern replacement for `X-XSS-Protection`. It's far more powerful
— it controls scripts, stylesheets, images, fonts, connect URLs, workers,
frames, and more.

### HTTP Caching Headers — The Complete Model

HTTP caching is controlled by a family of headers. This is critical for
Module 3 (caching) and must be understood precisely:

```
Cache-Control: public, max-age=86400, stale-while-revalidate=3600
ETag: "bfc13a64729c4290ef5b2c2730249c88ca92d82d"
Last-Modified: Sat, 03 Feb 2024 10:00:00 GMT
Vary: Accept-Encoding, Accept-Language
```

**Cache-Control directives:**
- `public`: response may be cached by any cache (CDN, proxy, browser).
- `private`: may only be cached by the browser (not CDNs). User-specific data.
- `no-cache`: can be cached, but must revalidate with the server before
  serving. (Confusingly named — it doesn't mean "don't cache.")
- `no-store`: do not cache at all. No copy anywhere. Use for sensitive data
  (payment responses, session tokens).
- `max-age=N`: response is fresh for N seconds from the Date header.
- `s-maxage=N`: like max-age but only for shared caches (CDNs). Overrides
  max-age for CDNs. Use this to set CDN TTL independently from browser TTL.
- `stale-while-revalidate=N`: serve stale content immediately while
  revalidating in the background. The "next" request gets fresh content.
  Eliminates the latency of a synchronous revalidation.
- `stale-if-error=N`: serve stale content if the origin returns a 5xx error,
  for up to N seconds. **Resilience pattern** — cached content serves as a
  fallback during origin outages.
- `must-revalidate`: once stale, must revalidate before serving (never serve
  stale-if-error).
- `immutable`: resource will never change; no revalidation needed for the
  max-age period. Use for versioned static assets (`/js/app.v3.2.1.js`).

**ETag (Entity Tag):** a hash of the resource content. The server sends it
with the response. On the next request, the client sends `If-None-Match:
"bfc13a64..."`. If the content hasn't changed, the server returns `304 Not
Modified` with no body — saves bandwidth. If changed, a full `200 OK` with
the new ETag.

**Last-Modified / If-Modified-Since:** the older, less precise alternative
to ETag. Less reliable because modification time can be wrong (e.g., a file
copied with an old timestamp but different content).

**Vary:** tells caches that the response varies based on these request headers.
`Vary: Accept-Encoding` means "I may have served a gzip version or a Brotli
version — cache them separately."

### Caching Strategy Per Resource Type in Bhojan

| Resource | Cache-Control | Rationale |
|---|---|---|
| User's order history | `no-store` | Sensitive, always current |
| Wallet balance | `no-store` | Financial, must be real-time |
| Restaurant menu | `public, max-age=300, stale-while-revalidate=600` | Rarely changes, can be 5min stale |
| Restaurant photos | `public, max-age=86400, immutable` | Content-addressed URLs, never change |
| Search results | `private, max-age=30` | User-specific, semi-current |
| App static assets | `public, max-age=31536000, immutable` | Versioned filename, permanent cache |
| API docs | `public, max-age=3600` | Slow-changing |

## 8.7 REST, GraphQL, and gRPC — Choosing the Right API Style

### REST (Representational State Transfer)

REST is an architectural style (not a protocol) centered on **resources**
identified by URLs and manipulated using standard HTTP methods.

**REST principles:**
1. **Resource-based URLs:** `/users/123`, `/orders/456/items`. The URL
   identifies a noun (resource), not a verb (action).
2. **Uniform interface:** GET to read, POST to create, PUT/PATCH to update,
   DELETE to remove. The interface is consistent across all resources.
3. **Stateless:** each request is self-contained. No server-side session.
4. **Cacheable:** GET responses are cacheable (with Cache-Control).
5. **Layered system:** client doesn't need to know if it's talking directly
   to the origin or through a CDN/load balancer.
6. **HATEOAS (optional, rarely implemented):** responses include links to
   related actions. "The next pages is at /orders?page=2."

**REST is great for:**
- Public APIs (human-readable, discoverable)
- Simple CRUD operations
- Caching (GET is standard HTTP cacheable)

**REST's weaknesses:**
- **Over-fetching:** GET /users/123 returns the full user object even if you
  only need the name.
- **Under-fetching:** displaying a feed requires GET /posts, then GET
  /users/{id} for each post's author — N+1 queries.
- **No real-time:** REST is request-response; pushing updates requires SSE or
  polling.

### GraphQL (Facebook, 2015)

GraphQL is a query language where the **client specifies exactly what data
it needs** in a single query, regardless of how it's organized on the server.

```graphql
query {
  restaurant(id: "rest_123") {
    name
    cuisine
    rating
    menu {
      items(category: "biryani") {
        name
        price
        available
      }
    }
    reviews(limit: 3) {
      text
      stars
      user { name }
    }
  }
}
```

This single request returns exactly what was requested — no more, no less.
The server resolves each field using a **resolver** function.

**GraphQL is great for:**
- Clients with varying data needs (mobile needs less than desktop)
- Aggregating data from multiple backends (the GraphQL server is a BFF)
- Rapidly changing frontends (add new fields without new endpoints)

**GraphQL's weaknesses:**
- HTTP caching is hard (everything is POST to /graphql)
- Resolver efficiency (N+1 problem — each user in a list might trigger a DB
  query unless using DataLoader batching)
- No native file upload support
- Rate limiting is harder (one query can do enormous work)
- Requires careful authorization per field (not just per endpoint)

### gRPC (Google, 2015)

gRPC is a high-performance RPC framework using **Protocol Buffers** for
serialization and **HTTP/2** for transport.

```protobuf
// Service definition
service OrderService {
  rpc PlaceOrder(PlaceOrderRequest) returns (PlaceOrderResponse);
  rpc TrackOrder(TrackOrderRequest) returns (stream OrderStatus);
  rpc GetOrderHistory(GetOrderHistoryRequest) returns (GetOrderHistoryResponse);
}

message PlaceOrderRequest {
  string restaurant_id = 1;
  repeated OrderItem items = 2;
  string delivery_address_id = 3;
  PaymentMethod payment_method = 4;
}
```

**Protocol Buffers:** a binary serialization format. A 200-byte JSON object
might serialize to 50 bytes in protobuf — 4x smaller, faster to parse.
Strict typing with backwards-compatible versioning (add fields without
breaking old clients).

**gRPC is great for:**
- Internal service-to-service communication (Bhojan's 11 microservices
  talking to each other)
- High-throughput, low-latency calls (binary, multiplexed over HTTP/2)
- Streaming (client, server, or bidirectional streaming — built into gRPC)
- Strongly-typed contracts enforced by protobuf

**gRPC's weaknesses:**
- Not browser-native (browsers can't send gRPC directly — requires gRPC-Web
  proxy or Connect-Web)
- Binary format is hard to debug (use `grpc_cli` or Postman with proto imports)
- Code generation required (protobuf compiler — adds build complexity)

**Bhojan's API strategy:**
- **Mobile/web clients → Bhojan API:** REST or GraphQL over HTTPS. Human-
  friendly, cacheable, works with any HTTP client.
- **Between microservices:** gRPC over mTLS. Type-safe, fast, streaming
  support, internal only.

## 8.8 CORS — Cross-Origin Resource Sharing

**The browser's same-origin policy:** a webpage from `bhojan.app` cannot make
JavaScript `fetch()` calls to `api.bhojan.app` (different subdomain =
different origin). Without this restriction, any malicious site could make
API calls using the victim's session cookies.

**CORS** allows the server to explicitly permit cross-origin requests from
specific origins:

```
Bhojan web frontend (bhojan.app) makes request to api.bhojan.app:

1. Browser sends preflight (OPTIONS) request:
   OPTIONS /api/v1/orders HTTP/2
   Origin: https://bhojan.app
   Access-Control-Request-Method: POST
   Access-Control-Request-Headers: Authorization, Content-Type

2. Server responds:
   Access-Control-Allow-Origin: https://bhojan.app
   Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS
   Access-Control-Allow-Headers: Authorization, Content-Type, X-Request-ID
   Access-Control-Max-Age: 86400  ← Cache preflight response for 24 hours
   Access-Control-Allow-Credentials: true

3. Browser allows the actual POST request to proceed.
```

**`Access-Control-Allow-Credentials: true`** is required if the request
includes cookies. Combined with `Access-Control-Allow-Origin` (must be a
specific origin, not `*`) — this is how CORS works with authentication.

**Why CORS is a backend configuration, not a frontend fix:** CORS headers
must be set by the server. A frontend developer "fixing" CORS by using a
proxy is masking a real security boundary that should be explicitly configured.


<a name="part-9"></a>
# Part 9 — WebSockets, SSE, and Long Polling

```mermaid
flowchart TD
    Q{What does Bhojan need?}
    Q -->|Two-way, live — rider on map| WS[WebSocket<br/>full duplex, persistent]
    Q -->|Server push only — order status| SSE[Server-Sent Events<br/>one-way stream]
    Q -->|Occasional updates, simplest infra| LP[Long Polling<br/>hold the request open]
    Q -->|One-off ask and answer| REQ[Plain HTTP<br/>request / response]
```

> ### 🍔 Bhojan in Practice
> Bhojan uses the right tool per feature: the **live rider dot** moving on the map is two‑way and constant → **WebSocket**. The **order status** ("Preparing → Out for delivery") only flows server→client → **SSE** is simpler and cheaper. Searching for biryani is a one‑off ask → **plain HTTP**. Choosing WebSockets for everything would waste huge numbers of open connections.

> ### ⚠️ Pain Points
> - **Pain:** Polling every second for order status → thousands of wasted requests. → **Fix:** Push with SSE/WebSocket; let the server speak only when something changes.
> - **Pain:** WebSockets are stateful — they don't load‑balance like stateless HTTP. → **Fix:** Sticky routing + a shared pub/sub backend (e.g. Redis) so any node can reach any connection.
> - **Pain:** Forgetting that mobile networks drop persistent connections. → **Fix:** Auto‑reconnect with backoff and resume from the last known state.

## 9.1 Why Request–Response Breaks for Real-Time

HTTP's request–response model has a fundamental asymmetry: **the client
speaks first, always.** The server can only respond — it cannot initiate
communication. For Bhojan's "watch your rider's dot move in real-time"
feature, this model breaks:

- The rider's location changes every 2 seconds.
- With pure REST, the app must poll: `GET /orders/456/rider-location` every
  2 seconds. Each poll is a full round trip. At 10 million active orders,
  that's 5 million requests/second just for location polling. It's wasteful
  and still 2 seconds stale.
- What you want: the server to push updates to the client the instant they
  arrive.

Three progressively better solutions exist:

## 9.2 Short Polling

The client sends a request every N seconds:
```
Client                   Server
  │──── GET /location ──────►│
  │◄─── 200 (lat, lon) ──────│
  │ [wait 2 seconds]         │
  │──── GET /location ──────►│
  │◄─── 200 (lat, lon) ──────│
```

**Cost:** N requests per second per client. Latency up to N seconds. Simple
to implement. Acceptable for slowly changing data (status: "cooking" →
"out for delivery") but terrible for real-time location.

## 9.3 Long Polling

The client sends a request and the server **holds it open** until new data
is available (or a timeout):
```
Client                         Server
  │──── GET /location ─────────►│
  │                              │  [Server blocks, waiting for update]
  │                              │  [Rider moves — update available!]
  │◄─── 200 (new lat, lon) ──────│
  │──── GET /location ─────────►│  [Immediately re-establish]
  │                              │  [Server blocks again...]
```

**Improvement:** no delay between an event and the client learning of it.
But: each server connection is held open, consuming a thread/goroutine.
With Go's goroutine model this is manageable (goroutines are ~2KB vs threads
at ~2MB), but still requires careful resource management.

Long polling is used by many chat applications (early Facebook Chat, early
Slack) and is still acceptable for moderate-frequency updates.

## 9.4 Server-Sent Events (SSE)

SSE is a browser standard (W3C) where the server opens a persistent
connection and pushes a stream of text events to the client:

```http
GET /api/orders/456/stream HTTP/1.1
Host: api.bhojan.app
Accept: text/event-stream

HTTP/1.1 200 OK
Content-Type: text/event-stream
Cache-Control: no-cache
X-Accel-Buffering: no  ← Tell Nginx not to buffer

data: {"lat":17.38,"lon":78.48}\n\n
data: {"lat":17.382,"lon":78.481}\n\n
event: status_change
data: {"status":"arrived"}\n\n
```

SSE is:
- **Unidirectional:** server → client only. If the client needs to send data,
  it uses a separate regular HTTP request.
- **HTTP/1.1 compatible:** no special upgrade needed.
- **Auto-reconnecting:** the browser EventSource API automatically reconnects
  with `Last-Event-ID` header if the connection drops.
- **Text-only:** binary data must be base64 encoded.

**Use cases:** live order status updates, notification feeds, dashboard
metrics — any server-to-client push with no client-to-server messaging
needed.

## 9.5 WebSockets — Full Duplex Real-Time

WebSocket (RFC 6455) upgrades an HTTP connection to a persistent, full-duplex
message channel:

```
Client                                  Server
  │──── HTTP Upgrade Request ───────────►│
  │  GET /ws/orders/456 HTTP/1.1         │
  │  Upgrade: websocket                  │
  │  Connection: Upgrade                 │
  │  Sec-WebSocket-Key: base64random     │
  │  Sec-WebSocket-Protocol: bhojan-v1   │
  │                                      │
  │◄─── 101 Switching Protocols ─────────│
  │  Upgrade: websocket                  │
  │  Sec-WebSocket-Accept: SHA1(key+GUID)│
  │                                      │
  │  [TCP connection now speaks WebSocket]
  │                                      │
  │◄─── {event:"location", lat:17.38} ───│ Server pushes
  │──── {action:"cancel_order"} ─────────►│ Client sends
  │◄─── {event:"order_cancelled"} ───────│ Server responds
  │◄─── {event:"location", lat:17.382} ──│ Server pushes
```

The `Sec-WebSocket-Accept` is the SHA-1 of the client's random key +
`"258EAFA5-E914-47DA-95CA-C5AB0DC85B11"` (a fixed GUID). This prevents
non-WebSocket servers from accidentally accepting WebSocket connections.

**WebSocket frame format:**
- 2-byte minimum header: 1-bit FIN (last fragment), 3 reserved bits, 4-bit
  opcode, 1-bit MASK (client→server must be masked), 7-bit payload length.
- Opcodes: 0x0 continuation, 0x1 text, 0x2 binary, 0x8 close, 0x9 ping,
  0xA pong.

**Client→server masking:** all frames from client to server must be XOR-masked
with a 4-byte random masking key sent in the frame header. This prevents
"cache poisoning" attacks against HTTP intermediaries that don't understand
WebSocket framing.

**WebSocket is great for:**
- Live chat (bidirectional, low latency)
- Multiplayer games (high frequency, bidirectional)
- Collaborative editing (Google Docs-style — bidirectional, low latency)
- Live order tracking in Bhojan (rider sends location; user receives it)

**WebSocket's operational challenges:**
- Stateful connections — if a server restarts, all clients must reconnect.
  Requires sticky sessions or a publish-subscribe system (Redis Pub/Sub,
  Kafka) where any server can receive any event and forward to the connected
  client.
- Load balancers must support WebSocket (HTTP upgrade passthrough).
- Firewall and proxy issues — some enterprise proxies don't support
  WebSocket upgrades and terminate the connection.
- No built-in reconnection logic (unlike SSE's EventSource).

**Module 8 will cover WebSocket infrastructure for Bhojan's chat service.**

---

<a name="part-10"></a>
# Part 10 — Latency and Throughput: The Core Performance Axes

```mermaid
flowchart LR
    DNS[DNS<br/>~1ms warm] --> SETUP[TCP + TLS<br/>~40ms cold · 0 reused]
    SETUP --> NET[Network RTT<br/>~30ms] --> SRV[Server<br/>2ms hit · 50ms miss] --> REND[Decode + render]
    SRV --> P[p50 = 80ms<br/>p99 = 400ms ← the tail that hurts]
```

> ### 🍔 Bhojan in Practice
> Bhojan's biryani search runs at **p50 = 80ms** but **p99 = 400ms**. The average looks fine; the slowest 1% — often the user who's hungry, impatient, and about to uninstall — is the real problem. That tail comes from GC pauses and cold spatial‑index page‑cache misses, not from the typical path. *You optimize the percentile your users feel, not the average.*

> ### ⚠️ Pain Points
> - **Pain:** Reporting only the average latency. → **Fix:** Track p50/p95/p99; the tail is where churn and timeouts live.
> - **Pain:** Confusing latency with throughput. → **Fix:** Latency = one request's time; throughput = requests/second. Batching raises throughput but *hurts* latency.
> - **Pain:** Running servers near 100% utilization. → **Fix:** Queues explode past ~80% utilization (Little's Law) — leave headroom or latency spikes nonlinearly.

## 10.1 Definitions — Precise, Not Vague

Engineers use "performance" loosely. System designers must be precise:

### Latency

**Definition:** the time elapsed between a stimulus and its response.
Specifically: the time between a client sending a request and receiving the
first byte of the response.

Measured in: milliseconds (ms) or microseconds (μs) for fast systems.

**Component latencies:**
- **Propagation delay:** time for a signal to travel the physical distance.
  Light in fiber travels at ~200,000 km/s (about 2/3 the speed of light in
  vacuum). Hyderabad to Mumbai = ~700 km → minimum propagation delay ≈ 3.5ms
  one-way. RTT ≈ 7ms. This is the **floor** — you cannot go faster than
  physics.
- **Transmission delay:** time to push all bits of a packet onto the wire.
  A 1500-byte packet on a 100 Mbps link: `1500 * 8 / 100,000,000 = 0.12ms`.
  On a 1 Gbps link: 0.012ms. Usually negligible for modern links.
- **Processing delay:** time the router/switch/server takes to process the
  packet (look up routing table, decode, encrypt). Usually submillisecond
  for routers; tens of milliseconds for application servers with DB queries.
- **Queueing delay:** time a packet waits in a router's queue. This is
  **variable** and the dominant source of latency variability. When a link
  is congested, queues fill. This is why latency spikes under load — the
  system wasn't slow before, it just wasn't overloaded.

**Total latency = propagation + transmission + processing + queueing.**

### Throughput

**Definition:** the number of operations completed per unit of time.

Measured in: requests per second (RPS), transactions per second (TPS),
messages per second (MPS), bytes per second (bps).

**Throughput ≠ bandwidth.** Bandwidth is the theoretical maximum capacity of
a link (1 Gbps). Throughput is what you actually achieve. Throughput ≤
bandwidth always. The gap is caused by protocol overhead, retransmissions,
flow control, and application processing.

### The Difference Matters

A database query that takes 10ms but can handle 10,000 concurrent queries:
- **Latency:** 10ms (good for most use cases).
- **Throughput:** 10,000 * 1/10ms = 1,000,000 queries/second.

A database query that takes 1ms but only handles 10 concurrent queries:
- **Latency:** 1ms (better individual experience).
- **Throughput:** 10 * 1/1ms = 10,000 queries/second.

For Bhojan's search endpoint: both latency and throughput matter. 500ms
search latency is unacceptable (user notices). 100 RPS throughput on a
service with 1 million active users is catastrophic. You must optimize both.

## 10.2 Little's Law — The Fundamental Queueing Theorem

**Little's Law:** in any stable system (arrivals = departures):

```
L = λ × W
```

Where:
- **L** = average number of requests in the system (concurrency)
- **λ** (lambda) = average arrival rate (requests per second)
- **W** = average time each request spends in the system (latency)

**This is a mathematical law, not an approximation.** It holds for any
queueing system, any arrival distribution, any service time distribution.

**Practical application for Bhojan:**

If the search service handles 1,000 RPS and each request takes 200ms:
```
L = 1,000 req/s × 0.2s = 200 concurrent requests in flight
```
The server must be able to handle 200 concurrent goroutines/connections.

If you want to handle 10,000 RPS at the same 200ms latency:
```
L = 10,000 × 0.2 = 2,000 concurrent requests
```
You need 10x the concurrency capacity.

If you reduce latency to 50ms (via caching):
```
L = 10,000 × 0.05 = 500 concurrent requests
```
Same 10,000 RPS but only 500 concurrent requests — 4x fewer resources needed.

**The insight:** **reducing latency reduces resource requirements at the same
throughput.** Caching (Module 3) reduces latency, which reduces concurrency
needed, which reduces server cost.

## 10.3 The Bandwidth-Delay Product — Why Latency Constrains Throughput

```
BDP = Bandwidth × RTT
```

This is the amount of data "in flight" on the network at steady state.
TCP's congestion window must be at least BDP to fully utilize the link.

**Example calculations:**

| Link | RTT | BDP | Max TCP throughput if window ≤ 64KB |
|---|---|---|---|
| Within datacenter | 0.1ms | 12.5 KB | 1.25 GB/s (no bottleneck) |
| Mumbai to Hyderabad | 10ms | 1.25 MB | 52 MB/s → 6.4x below 1 Gbps |
| India to US | 200ms | 25 MB | 2.6 MB/s → 96x below 1 Gbps |
| Satellite (LEO) | 40ms | 5 MB | 13 MB/s |
| Satellite (GEO) | 600ms | 75 MB | 0.85 MB/s |

**Why this matters for Bhojan:**
- Internal service-to-service calls (within VPC): latency is 0.1–1ms. The
  BDP is tiny. Full bandwidth utilization is easy. TCP handshake cost (1ms)
  dominates — use connection pooling.
- Mobile API calls (4G, 30–80ms RTT): BDP is 375KB–1MB. TCP window scaling
  is critical. HTTP/2 multiplexing eliminates HOL blocking.
- CDN to origin (Mumbai to Hyderabad): 10ms RTT, 100Mbps link → BDP=125KB.
  Well within standard TCP window size. Not a bottleneck.

## 10.4 Tail Latency — The Hidden Performance Problem

Averages lie. A service with mean latency 50ms might have p99 latency of
2,000ms. 1 in 100 users wait 2 seconds. At 10 million requests/day, that's
100,000 terrible experiences.

**Percentile terminology:**
- **p50 (median):** 50% of requests are faster than this. The "typical" user.
- **p90:** 90% of requests are faster. The "usually fast" bar.
- **p95:** 95% faster. Common SLO target.
- **p99:** 99% faster. The "tail" begins here. Common SLO for critical paths.
- **p99.9 (p999):** 99.9% faster. 1 in 1,000 is slower. Target for payments.
- **p99.99:** 1 in 10,000 is slower. Target for healthcare, financial settlement.

**Why tail latency is disproportionately important:**

A user's experience of a complex page depends on the *maximum* latency of
all its requests. If a page makes 20 API calls in parallel, and each has
1% chance of being slow (p99), the probability that AT LEAST ONE is slow is:
```
1 - (1 - 0.01)^20 = 1 - 0.99^20 ≈ 18%
```
18% of page loads will have at least one slow request — even though each
individual request is only 1% slow.

**Causes of tail latency:**
- **Garbage collection pauses:** JVM/Go GC pauses stop all request processing.
  A 100ms GC pause adds to every request in flight at that moment.
- **Lock contention:** if request A holds a lock and requests B, C, D are
  waiting for it, they all get delayed by A's processing time.
- **CPU scheduling jitter:** in a VM or container sharing a physical CPU,
  you may be preempted by the hypervisor (a "noisy neighbor" effect).
- **Disk I/O spikes:** a log flush, a checkpoint, a compaction — all cause
  temporary I/O saturation.
- **Connection pool exhaustion:** if all DB connections are busy, new queries
  queue. The queue wait is unbounded.
- **DNS resolution:** a cache miss at a critical moment adds 50–200ms.
- **TLS handshake:** a new connection (cache evicted) adds 1–2 RTTs.

**The "fan-out" amplification:** microservices fan out requests to multiple
dependencies. Each dependency's tail latency compounds. The Restaurant
service may call: MenuDB (p99=50ms), ReviewDB (p99=30ms), ImageCDN
(p99=20ms). The combined p99 is not 50+30+20=100ms — it's higher because
any of the three can independently hit its 1% slow case.

**Hedged requests (latency tails cutting strategy):** after waiting 50ms for
a backend response, send a second identical request to a different replica.
Use whichever responds first. This duplicates ~1% of requests (the slow ones)
but dramatically reduces p99. Used by Google Bigtable for reads. Requires
idempotent operations.

**Timeout budgets:** every RPC in a microservices chain should have a timeout.
If the payment service gives itself 2000ms, and it calls the wallet service
(timeout: 1500ms), which calls the fraud service (timeout: 1000ms) — the
chain stays within budget. Without explicit timeout propagation (deadline
propagation), a slow leaf service can cause cascading timeouts up the chain.
Module 10 covers this in detail.

## 10.5 Latency Numbers Every Engineer Must Know Cold

These numbers (approximate, order-of-magnitude correct) are a universal
system design currency. You must recite them without hesitation:

```
Operation                               Latency
─────────────────────────────────────────────────────────────────
L1 cache reference                      ~0.5 ns
Branch misprediction                    ~5 ns
L2 cache reference                      ~7 ns
Mutex lock/unlock                       ~25 ns
Main memory reference (RAM)             ~100 ns
Compress 1 KB with snappy               ~3 μs (3,000 ns)
Send 1 KB over 1 Gbps network           ~10 μs
Read 4 KB randomly from SSD             ~150 μs
Read 1 MB sequentially from memory      ~250 μs
Round trip within same datacenter       ~0.5 ms
Read 1 MB sequentially from SSD         ~1 ms
Disk seek (HDD)                         ~10 ms
Read 1 MB sequentially from disk (HDD) ~30 ms
Send packet India → USA → India (RTT)  ~200 ms
───────────────────────────────────────────────────────────────────

Derived implications:
- Memory is 200x faster than SSD for sequential reads.
- SSD is 200x faster than HDD for random reads.
- Network within datacenter (~0.5ms) ≈ 5,000 main memory accesses.
- Redis (in-memory) round trip: ~0.5ms (within DC). vs DB disk read: ~10ms+.
  → Caching provides ~20x latency improvement for data-heavy operations.
```

**In context for Bhojan's restaurant search:**

```
Without optimization:
  - Parse HTTP request:          ~0.1 ms
  - Auth JWT verification:       ~0.5 ms
  - Redis cache check (miss):    ~0.5 ms
  - PostgreSQL geo query:        ~50 ms   ← dominant cost
  - Serialize 50 restaurants:   ~5 ms
  - Total:                       ~56 ms

With optimization:
  - Parse HTTP request:          ~0.1 ms
  - Auth JWT verification:       ~0.5 ms
  - Redis cache check (HIT):     ~0.5 ms  ← skip DB entirely
  - Deserialize cached result:   ~1 ms
  - Total:                       ~2 ms

  Speedup: 28x
```

This is why Module 3 (caching) is not a nice-to-have but a fundamental
architectural requirement.

## 10.6 Throughput Limits — Finding the Bottleneck

Every system has a **bottleneck** — the single resource that limits
throughput. Adding resources elsewhere doesn't help until the bottleneck
is addressed.

**Amdahl's Law:** if P% of the system is parallelizable, the maximum speedup
from N processors is:
```
Speedup = 1 / ((1 - P) + P/N)
```

If 90% of Bhojan's request processing is parallelizable (can be split across
servers) and 10% is serial (single DB write), maximum speedup with infinite
servers:
```
Speedup = 1 / (0.1 + 0/∞) = 1/0.1 = 10x
```

No matter how many servers you add, you can't go faster than 10x because
10% is serial. **The serial fraction dominates at scale.** The lesson:
eliminate serial bottlenecks before scaling horizontally.

**USL (Universal Scalability Law, Neil Gunther):** a refinement of Amdahl's
that adds a **coherency** penalty for distributed systems. As you add more
nodes, they must synchronize state — this synchronization overhead eventually
makes throughput *decrease* with more nodes. The USL predicts an optimal
node count beyond which scaling hurts. This is why "just add more servers"
has limits.

**Practical bottleneck identification for Bhojan:**

Throughput bottlenecks occur where:
1. **CPU saturation:** a service is CPU-bound (heavy cryptographic operations,
   image processing, complex computation). Solution: vertical scaling (bigger
   CPU), offloading to specialized hardware (GPU, crypto accelerator), or
   caching computed results.
2. **Memory saturation:** the process's working set exceeds RAM, causing
   swapping — catastrophically slow. Solution: larger instances, or reduce
   in-memory state.
3. **I/O saturation:** the database disk can't keep up with query rate.
   Solution: SSD upgrade, read replicas, caching, denormalization.
4. **Network saturation:** NICs are maxed out. Solution: larger instances with
   25Gbps+ NICs, or sharding across more nodes.
5. **Lock contention:** requests serialized waiting for a lock. Solution:
   reduce critical section size, use lock-free data structures, partition data
   to reduce lock scope.
6. **Connection pool exhaustion:** more concurrent requests than pool capacity.
   Solution: increase pool size, reduce query latency, add PgBouncer.
7. **Third-party API limits:** payment gateway limits 100 TPS. Solution:
   rate-limit incoming orders, queue excess requests, negotiate higher limits.

**The queue theorem:** when a resource's utilization approaches 100%, latency
approaches infinity. At 80% utilization, queueing theory predicts moderate
latency increases. At 90%, significant. At 95%+, the system is effectively
broken — queue length grows unboundedly.

```
Latency multiplier ≈ 1 / (1 - utilization)

At 50% utilization:  multiplier = 2x base latency
At 80% utilization:  multiplier = 5x
At 90% utilization:  multiplier = 10x
At 95% utilization:  multiplier = 20x
At 99% utilization:  multiplier = 100x
```

Design target: keep peak CPU utilization below 70% to have headroom for
traffic spikes. This is why capacity planning (Module 11) models at 2x
expected peak.

## 10.7 SLAs, SLOs, and SLIs — The Vocabulary of Reliability

**SLI (Service Level Indicator):** a specific, measurable metric that
characterizes the health of your service. Examples:
- Request success rate: `(non-5xx responses) / (total requests)`
- Latency: p99 response time for `/api/restaurants/search`
- Availability: `(time service was up) / (total time)`
- Error rate: `(failed orders) / (total order attempts)`

**SLO (Service Level Objective):** an internal target for an SLI. Examples:
- Availability SLO: 99.9% (allows ~8.7 hours downtime/year)
- Latency SLO: p99 < 500ms
- Error rate SLO: < 0.1% of orders fail

**SLA (Service Level Agreement):** a contractual commitment (with a customer
or partner) to meet certain SLOs, with penalties for failure. An SLA is
business/legal; an SLO is technical/operational. SLAs should be less
aggressive than SLOs — you don't contract to something you can only barely
achieve internally.

**Error Budget:** the flip side of an availability SLO. 99.9% availability
= 0.1% allowed downtime = 8.7 hours/year = 43.2 minutes/month.

This 43.2 minutes/month is your "error budget." You can spend it on:
- Planned maintenance windows
- Risky deployments
- Experiment failures

If you burn your error budget early in the month, you must freeze risky
changes until the budget resets. This is the SRE (Site Reliability
Engineering) model pioneered by Google. It aligns engineering incentives
(deploy frequently, take risk) with reliability requirements (don't break
users) into a quantitative framework.

**Bhojan's target SLOs:**

| Service | Availability | p99 Latency | Error Rate |
|---|---|---|---|
| Search/Browse | 99.9% | 300ms | 0.1% |
| Order placement | 99.95% | 500ms | 0.01% |
| Payment processing | 99.99% | 1000ms | 0.001% |
| Live tracking | 99.5% | 200ms | 1% |
| Chat | 99.5% | 100ms | 1% |
| Admin console | 99.0% | 2000ms | 1% |

**Why payment has the tightest SLO:** a failed payment directly costs money
and trust. 0.001% of failed payments at 100,000 orders/day = 1 failed payment
per day — still unacceptable but far less common than a 0.1% failure rate
for search, where a failed search just means trying again.

## 10.8 Measuring Latency Correctly

### The Coordinated Omission Problem

Most naive benchmarks suffer from **coordinated omission**: if you send one
request per second and measure response time, but at second 10 the server
takes 5 seconds to respond — you only sent one request during that 5-second
stall. The benchmark doesn't account for the 4 additional requests that
would have been sent if the server wasn't slow.

**Gil Tene's fix (HDR Histogram):** measure latency from the *scheduled*
start time of each request, not the actual start time. This captures the
full waiting time for any request that was waiting in the queue.

**HdrHistogram** is the standard tool for collecting high-dynamic-range
latency histograms. It's used by Kafka, Cassandra, and most JVM services.
For Go, the `HDRHistogram` package provides the same.

### Measuring in Production

**Synthetic monitoring (active):** a separate agent sends requests to your
API every minute and measures latency. Tells you about availability and
baseline latency. Does not reflect actual user experience.

**Real User Monitoring (RUM, passive):** instrument the actual client (mobile
app, web app) to report latency for every real request. This is what users
actually experience — includes app startup time, DNS, TCP, TLS, HTTP, and
render time. Bhojan should send RUM metrics to a monitoring backend (Datadog,
New Relic, or a custom InfluxDB pipeline).

**Distributed tracing (OpenTelemetry):** instrument every service to emit
spans. A span records: service name, operation, start time, duration, parent
span ID. All spans from one request share a trace ID. Visualize in Jaeger or
Zipkin: see exactly where time is spent across the entire request path.

Example trace for "Search Biryani":
```
[Request: 287ms total]
├── [Auth middleware: 3ms]
├── [Cache lookup: 1ms - MISS]
├── [PostgreSQL geo query: 270ms]  ← 94% of time here
│   ├── [Parse SQL: 0.1ms]
│   ├── [Execute: 269ms]  ← BOTTLENECK: missing spatial index
│   └── [Fetch results: 0.9ms]
├── [Serialize JSON: 8ms]
└── [Compress (gzip): 5ms]
```

This trace immediately reveals that `PostgreSQL geo query` at 270ms is the
bottleneck. Adding a PostGIS spatial index would collapse this to <10ms,
taking the total from 287ms to ~27ms. This is the value of distributed
tracing — without it, you'd guess at the bottleneck.

## 10.9 The Latency–Throughput Trade-off

These axes are not independent. They interact in ways that matter for design:

### Batching: Throughput ↑, Latency ↑

Kafka consumers process messages in batches of 500 instead of one at a time:
- **Throughput:** 500 DB writes in one transaction vs 500 separate transactions.
  Transaction overhead amortized. Dramatically higher TPS.
- **Latency:** the 500th message waited for 499 others before being processed.
  Latency increases by the batch fill time.

**Right choice when:** the workload is background/async. Notification sending,
analytics events, audit log writes — users don't experience the latency
directly.

**Wrong choice when:** order confirmation. The user is waiting. Processing
one order immediately (1ms processing vs waiting for a full batch of 500
orders to fill, which might take 10 seconds) is correct.

### Caching: Latency ↓, Throughput ↑ (usually)

Cache hits are fast (0.5ms vs 50ms DB read) AND consume fewer resources.
Both axes improve simultaneously. This is why caching is the most powerful
optimization available.

The trade-off: cache introduces **staleness**. A restaurant that changes its
menu may show the old menu to users for up to `cache TTL` seconds. This is
an accuracy trade-off, not a latency–throughput trade-off. The TTL must be
calibrated per data type.

### Synchronous vs Asynchronous: Latency ↓, Throughput ↑ (for async)

Asynchronous processing (Kafka, Module 7) dramatically increases throughput
by not blocking the request handler. The order placement API writes to Kafka
and returns 202 immediately — the actual processing (fraud check, inventory
reservation, restaurant notification) happens in background workers.

But the user doesn't know if their order is confirmed until the background
processing completes and a push notification arrives. The *perceived* latency
(time from tap to confirmation) may actually be higher than synchronous
processing for simple cases, but the system can handle far more concurrent
orders.

### Connection Pooling: Latency ↓, Throughput ↑

Reusing established TCP+TLS connections eliminates handshake overhead.
Both axes improve. The only cost is memory for keeping connections open.
A reasonable trade-off for any service with persistent dependencies.

---

<a name="part-11"></a>
# Part 11 — The Full Bhojan Request, Assembled with Real Numbers

```mermaid
sequenceDiagram
    participant U as 📱 App · Hyderabad
    participant DNS as DNS
    participant CF as ☁️ Cloudflare Edge
    participant ALB as ALB
    participant SVC as Restaurant Svc · Go
    participant RDS as ⚡ Redis
    participant PG as 🗄️ PostgreSQL + PostGIS
    U->>DNS: resolve api.bhojan.app · 0–1ms warm
    U->>CF: TCP handshake · ~1 RTT
    U->>CF: TLS 1.3 handshake · ~1 RTT
    U->>CF: GET /restaurants?q=biryani&lat&lng
    CF->>ALB: forward · TLS terminated at edge
    ALB->>SVC: route to a healthy instance
    SVC->>SVC: verify JWT
    SVC->>RDS: GET biryani:hyderabad:geohash
    alt Cache hit · ~2ms
        RDS-->>SVC: restaurant list
    else Cache miss · ~50ms
        SVC->>PG: spatial query within 3km
        PG-->>SVC: rows
        SVC->>RDS: SET · TTL 60s
    end
    SVC-->>CF: JSON · Brotli
    CF-->>U: response
    Note over U: ~120ms cold · ~2ms warm server path
```

> ### 🍔 Bhojan in Practice
> This is the whole module in one picture — the real Bhojan stack with real numbers. Have students *trace one request aloud*: where is the 400ms p99 hiding? (Answer: the cache‑miss branch into PostGIS, made worse after a deploy when the spatial index isn't yet in page cache.) Being able to point at the exact arrow that causes the tail is the senior‑engineer move.

> ### ⚠️ Pain Points
> - **Pain:** Assuming every request is a cache hit. → **Fix:** Design and measure the miss path too; that's where your p99 lives.
> - **Pain:** Cold caches after every deploy. → **Fix:** Pre‑warm Redis and the spatial index with common geo queries during rollout.
> - **Pain:** No tracing, so you can't tell which hop is slow. → **Fix:** Distributed tracing (OpenTelemetry) to attribute latency per hop.

## 11.1 Scenario Setup

**User:** Priya, in Hyderabad, 4G connection (Jio, ~50ms RTT to Mumbai).
**Action:** taps "Search Biryani" in the Bhojan app.
**State:** app already installed, previously used (warm DNS, valid JWT, no
  cached restaurant results for the current location).

## 11.2 The Complete Timeline

```
T+0.0ms    User lifts finger from screen
           iOS UIKit delivers the tap event to BhojanApp

T+0.1ms    Event handler runs: constructs request parameters
           lat=17.3850, lon=78.4867, query="biryani", radius=3km

T+0.2ms    App checks in-memory LRU cache
           Cache miss (location changed since last search)

T+0.3ms    App retrieves JWT from iOS Keychain
           (AES-256-GCM decryption under Secure Enclave key)

T+0.5ms    App constructs HTTP/2 request headers
           Adds X-Request-ID, X-Idempotency-Key

T+1.0ms    OS DNS resolver checks cache
           HIT: api.bhojan.app → 104.21.88.4 (Cloudflare edge, cached 290s ago)
           [Saves 50-200ms of cold DNS resolution]

T+1.1ms    OS checks TCP connection pool
           HIT: a persistent TLS 1.3 connection to 104.21.88.4:443 exists
           (HTTP/2 keepalive — this connection was last used 45 seconds ago)
           [Saves 2 RTTs of TCP+TLS handshake = ~100ms]

T+1.5ms    HTTP/2 HEADERS frame sent over existing connection
           Stream ID: 7 (previous streams on this connection were 1, 3, 5)
           [Other streams could be multiplexed if needed]

           [Packet travels: Priya's phone → Jio 4G tower → Jio core →
            internet exchange → Cloudflare edge PoP in Mumbai]

T+26ms     Request arrives at Cloudflare Mumbai edge (RTT/2 ≈ 25ms)

T+26.5ms   Cloudflare WAF processes request
           Checks IP reputation: clean
           Checks rate limit: 3/100 requests this minute for this JWT
           WAF rules: no injection patterns, no anomaly

T+27ms     Cloudflare terminates TLS at edge (TLS is already established)
           Forwards decrypted request to origin (Bhojan Mumbai VPC)
           [Cloudflare→origin: internal Cloudflare Argo tunnel, ~1ms]

T+28ms     AWS ALB (Application Load Balancer) receives request
           Reads Host header: api.bhojan.app, Path: /api/v1/restaurants/search
           Routes to: Restaurant Service pod pool (8 pods in this AZ)
           Selects pod via least-connections: pod-restaurant-7

T+29ms     Pod-restaurant-7 (Go/Gin): request enters router

T+29.1ms   Gin router matches route: GET /api/v1/restaurants/search
           Middleware chain begins:

T+29.5ms   [Middleware 1: Request logging]
           Logs X-Request-ID, method, path, user-agent, start time

T+30ms     [Middleware 2: JWT authentication]
           Extracts Bearer token from Authorization header
           Verifies RS256 signature (using cached public key from JWKS)
           Checks exp claim: valid until T+15min
           Checks iss, aud claims: correct
           Extracts user_id: "user_00123456"
           Sets user context in Gin context

T+30.5ms   [Middleware 3: Rate limiting]
           Calls Redis: INCR ratelimit:user:user_00123456:1704067200
           Returns: 4 (4th request this minute, limit=100)
           [Redis round trip within VPC: ~0.3ms]

T+31ms     [Middleware 4: KYC gate — skipped for restaurant search]
           Search does not require KYC, gate passes

T+31.1ms   Handler begins:
           Parse query params: lat, lon, query, radius, page, limit
           Validate: lat∈[-90,90], lon∈[-180,180], radius∈[0.5,20]

T+31.5ms   Cache key computed:
           SHA256("restaurants:search:17.385:78.487:biryani:3km:page1")
           → "c8e4f2..."

T+32ms     Redis GET c8e4f2...
           [Redis round trip: ~0.3ms]
           MISS: no cached result

T+32.5ms   PostgreSQL query begins:
           Connection acquired from pool (pool: 20 conns, 7 currently in use)

T+32.6ms   Query sent to PostgreSQL:
           SELECT r.id, r.name, r.cuisine, r.rating, r.delivery_time,
                  ST_Distance(r.location, ST_Point(78.487, 17.385)) as distance
           FROM restaurants r
           WHERE ST_DWithin(r.location::geography,
                            ST_Point(78.487, 17.385)::geography,
                            3000)   -- 3km radius
           AND r.status = 'active'
           AND r.cuisines @> ARRAY['Indian']
           AND EXISTS (
             SELECT 1 FROM menu_items mi
             WHERE mi.restaurant_id = r.id
             AND mi.name ILIKE '%biryani%'
             AND mi.available = true
           )
           ORDER BY r.rating DESC, distance ASC
           LIMIT 20

T+32.7ms   [PostgreSQL executes]:
           Uses spatial index (GiST on location column)
           → Spatial index prunes candidate set to ~200 restaurants in 3km
           Applies rating filter → 180 restaurants
           Text index search on menu items → 42 match 'biryani'
           Sort → top 20 returned
           [Query execution: 45ms — this is the dominant cost]

T+78ms     PostgreSQL returns 20 rows to application

T+78.5ms   Connection returned to pool

T+79ms     Enrich results:
           For each restaurant, fetch average delivery time (Redis hash):
           HMGET delivery_times rest_001 rest_002 ... rest_020
           [Single Redis pipeline call: 0.5ms]
           HIT for all 20 (delivery times are cached)

T+79.5ms   Check restaurant availability status from Redis sorted set
           (availability updated by restaurant service every 30s)
           ZMSCORE availability:restaurants rest_001 rest_002 ... rest_020
           [Redis pipeline: 0.3ms]

T+80ms     Compute distance in human-readable form ("2.3 km away")

T+80.5ms   Marshal to JSON: 20 restaurant objects
           Result: 6.2 KB of JSON

T+81ms     Compress with Brotli (quality 4, fast mode):
           6.2 KB → 1.8 KB (71% compression)
           [Compression: ~0.5ms at quality 4]

T+81.5ms   Store in Redis with TTL=60s:
           SET c8e4f2... [1.8KB compressed] EX 60
           [Redis SET: 0.3ms]

T+82ms     HTTP/2 response headers prepared:
           Status: 200 OK
           Content-Type: application/json
           Content-Encoding: br
           Content-Length: 1843
           Cache-Control: private, max-age=30
           X-Request-ID: 7b4d8f2a-...
           X-Cache: MISS (first request — no Redis hit)

T+82.5ms   Response sent as HTTP/2 DATA frames back through:
           → AWS ALB → Cloudflare Argo → Cloudflare Mumbai edge
           → Jio 4G network → Priya's phone

           [Response transit time: 25ms]

T+107ms    First byte of response arrives at phone

T+108ms    HTTP/2 DATA frames fully received (1.8 KB at 4G speeds: ~0.5ms)

T+108.5ms  App decompresses Brotli: 1.8 KB → 6.2 KB

T+109ms    JSON deserialization into Swift Decodable structs

T+112ms    App updates @ObservableObject state

T+115ms    SwiftUI diffing: old state vs new state

T+120ms    Core Animation commits UI update to render tree

T+137ms    GPU renders frame (60fps = 16.7ms frame budget)

T+137ms    Pixels appear on Priya's screen

TOTAL:     137ms from tap to pixels
```

## 11.3 Where the Time Goes

```
DNS resolution:                0ms  (warm cache)
TCP+TLS setup:                 0ms  (existing connection)
Request transmission:          25ms (propagation to Cloudflare edge)
WAF + ALB:                     3ms
Middleware (auth, ratelimit):  2ms
Redis cache check:             0.3ms
PostgreSQL query:              45ms  ← 33% of total time
Result enrichment (Redis):     1ms
JSON + Brotli:                 2ms
Redis cache write:             0.3ms
Response transmission:         25ms
Decompression + parse:         2ms
UI render:                     17ms (1 GPU frame)
─────────────────────────────────────
TOTAL:                         ~137ms

Dominant costs:
  1. Network propagation (50ms total, physics floor)
  2. PostgreSQL query (45ms — optimization target)
  3. GPU render (17ms — UI optimization target)
```

## 11.4 Cold Start — What Happens When Everything Is Uncached

If Priya's DNS cache is empty AND there's no existing connection:

```
DNS cold resolution:           150ms (root → TLD → authoritative)
TCP handshake (to Cloudflare): 25ms  (1 RTT)
TLS 1.3 handshake:             25ms  (1 RTT)
HTTP request transit:          25ms
Server processing:             50ms
Response transit:              25ms
Parse + render:                20ms
─────────────────────────────────────
TOTAL:                         ~320ms
```

Still under 500ms. With TLS 1.2 (2 RTT TLS):
```
320ms + 25ms extra TLS RTT = 345ms
```

With HTTP/1.1 (no multiplexing, connection per request — worst case):
```
Would need new connection for each of 3 API calls on home screen:
3 × (25+25) ms handshakes = 150ms extra = 495ms
```

This is why HTTP/2 (reuses connections) and TLS 1.3 (1 RTT) matter.

## 11.5 What Happens on Subsequent Requests

On the NEXT user's search in the same area (within 60 seconds):

```
Redis cache:                   HIT: 0.3ms  ← entire response served from cache
Total server time:             5ms
Total end-to-end:              ~60ms
Speedup vs first request:      ~2.3x (from 137ms to 60ms)
```

At scale, if 80% of searches are cache hits (Bhojan's cities have geographic
hotspots — Old City, Banjara Hills, Jubilee Hills are searched constantly):

```
Effective throughput without caching:   1000 RPS → 1000 PostgreSQL queries/s
Effective throughput with 80% cache:    1000 RPS → 200 PostgreSQL queries/s
DB load reduction:                      5x
```

---

<a name="part-12"></a>
# Part 12 — Debugging Tools Every Engineer Must Know

```mermaid
flowchart TD
    S{Symptom?}
    S -->|Domain won't resolve| DIG[dig / nslookup<br/>check records + TTL]
    S -->|Connection refused or slow| NC[telnet / nc / ss<br/>check TCP + ports]
    S -->|Cert or TLS error| SSL[openssl s_client<br/>check chain + expiry]
    S -->|HTTP slow or failing| CURL[curl -v -w timing<br/>inspect headers + status]
    S -->|Which hop is slow?| TRACE[traceroute + tracing<br/>find the slow link]
    S -->|DB query slow| EXP[EXPLAIN ANALYZE<br/>index scan vs seq scan]
```

> ### 🍔 Bhojan in Practice
> "Search is slow today." A senior engineer doesn't guess — they walk the path with tools: `dig api.bhojan.app` (is DNS fine?) → `curl -w` the endpoint (where's the time going — connect, TLS, or server?) → `EXPLAIN ANALYZE` the PostGIS query (is it using the spatial index or doing a sequential scan?). Each tool isolates one layer of the diagram in Part 11.

> ### ⚠️ Pain Points
> - **Pain:** Guessing the cause instead of measuring. → **Fix:** Reproduce with `curl -w "%{time_namelookup} %{time_connect} %{time_starttransfer}"` to split the latency.
> - **Pain:** A query silently doing a sequential scan after data growth. → **Fix:** `EXPLAIN ANALYZE` in CI/staging; alert if a hot query stops using its index.
> - **Pain:** No logs/metrics, so 2 AM incidents are blind. → **Fix:** Structured logs + dashboards + tracing *before* you need them (Module 10).

## 12.1 dig — DNS Debugging

### Full diagnostic workflow

```bash
# Step 1: What does the world think api.bhojan.app is?
dig api.bhojan.app

# Step 2: Trace the full resolution chain
dig +trace api.bhojan.app

# Step 3: Ask the authoritative nameserver directly
# (bypass recursive resolver, get ground truth)
dig @ns1.cloudflare.com api.bhojan.app

# Step 4: Check all nameservers agree
dig @ns1.cloudflare.com api.bhojan.app +short
dig @ns2.cloudflare.com api.bhojan.app +short

# Step 5: Check DNSSEC
dig api.bhojan.app +dnssec
# Look for: ad flag in header (Authenticated Data) = DNSSEC validated

# Step 6: Check CAA record (which CAs can issue certs)
dig bhojan.app CAA

# Step 7: Reverse lookup (confirm PTR record)
dig -x 143.12.88.4

# Step 8: Check SOA (zone freshness)
dig bhojan.app SOA
```

### Reading the +trace output

```
.                       518400  IN  NS  a.root-servers.net.    ← Root servers
;; Received 239 bytes from 8.8.8.8#53(8.8.8.8) in 5 ms         ← Resolver responded

app.                    172800  IN  NS  ns-tld1.charlestonroadregistry.com.
;; Received 802 bytes from 198.41.0.4#53(a.root-servers.net) in 20 ms  ← Root replied

bhojan.app.             3600    IN  NS  ns1.cloudflare.com.    ← TLD replied
;; Received 611 bytes from 216.239.32.105#53(...) in 15 ms

api.bhojan.app.         300     IN  A   143.12.88.4            ← Auth replied
;; Received 64 bytes from 173.245.58.77#53(ns1.cloudflare.com) in 12 ms
```

Total resolution: 5+20+15+12 = 52ms cold. This is what a user with empty
cache pays.

## 12.2 curl — HTTP Debugging

```bash
# Basic request with timing breakdown
curl -w "\n--- Timing ---\n\
DNS lookup:         %{time_namelookup}s\n\
TCP connect:        %{time_connect}s\n\
TLS handshake:      %{time_appconnect}s\n\
TTFB:               %{time_starttransfer}s\n\
Total:              %{time_total}s\n\
Downloaded:         %{size_download} bytes\n\
Speed:              %{speed_download} B/s\n" \
-s -o /dev/null https://api.bhojan.app/health

# Verbose TLS inspection
curl -v --tlsv1.3 https://api.bhojan.app/health 2>&1 | grep -E "TLS|SSL|cert|cipher"

# Send a POST with JWT auth
curl -X POST https://api.bhojan.app/api/v1/restaurants/search \
  -H "Authorization: Bearer eyJ..." \
  -H "Content-Type: application/json" \
  -H "X-Request-ID: $(uuidgen)" \
  -d '{"lat":17.385,"lon":78.487,"query":"biryani","radius":3}' \
  -w "\nHTTP status: %{http_code}\n"

# HTTP/2 (force HTTP/2)
curl --http2 https://api.bhojan.app/api/v1/restaurants

# HTTP/3 (if curl compiled with QUIC support)
curl --http3 https://api.bhojan.app/api/v1/restaurants

# Follow redirects, show headers
curl -L -I https://bhojan.app

# Test a specific IP (bypass DNS — test origin directly)
curl -H "Host: api.bhojan.app" https://143.12.88.4/health \
  --resolve api.bhojan.app:443:143.12.88.4
```

### Interpreting curl timing

```
time_namelookup:   0.001s  ← DNS from cache (0.001s). Good.
time_connect:      0.025s  ← TCP: 25ms. One RTT to Mumbai. Expected.
time_appconnect:   0.050s  ← TLS added 25ms. TLS 1.3. Expected.
time_starttransfer:0.095s  ← Server took 45ms (0.095-0.050). Check DB.
time_total:        0.100s  ← Response body: 5ms for 1.8KB. Expected.
```

If `time_appconnect - time_connect > 50ms`: TLS overhead is high.
Check if TLS 1.3 is negotiated (should be 1 RTT = 25ms max).

If `time_starttransfer - time_appconnect > 100ms`: server is slow.
Check application logs, DB query times, cache hit rate.

## 12.3 traceroute — Mapping the Network Path

```bash
# Standard traceroute (ICMP)
traceroute api.bhojan.app

# TCP traceroute (better for firewalled paths, same port as target)
traceroute -T -p 443 api.bhojan.app

# Paris-traceroute (consistent path hashing — prevents load-balancer confusion)
paris-traceroute api.bhojan.app

# MTR (My TraceRoute — combines ping + traceroute, live updates)
mtr --report --report-cycles=100 api.bhojan.app
```

### Reading traceroute output

```
traceroute to api.bhojan.app (143.12.88.4), 30 hops max
 1  192.168.1.1 (192.168.1.1)    1.2ms  1.1ms  1.0ms   ← Home router
 2  10.10.1.1                    5.2ms  5.1ms  5.3ms   ← Jio CGNAT
 3  103.87.124.1                 8.1ms  8.0ms  8.2ms   ← Jio core Hyderabad
 4  * * *                                               ← Filtered (ICMP dropped)
 5  103.87.125.8                12.5ms 12.3ms 12.4ms   ← Jio peering point
 6  104.21.1.1                  24.8ms 24.9ms 25.0ms   ← Cloudflare PoP Mumbai
 7  * * *                                               ← Cloudflare internal (filtered)
```

**Key observations:**
- Hop 1–3: 8ms to Jio's core. Good.
- Hop 5→6: 12ms → 24ms. 12ms jump is the Hyderabad→Mumbai physical
  propagation. Expected.
- `* * *`: ICMP is filtered at this hop — doesn't mean the path is broken,
  just that ICMP replies are dropped. If the final destination responds,
  the path is fine.

**What to look for:**
- **Large latency jump between two hops:** identifies where the long path is.
- **RTT jumping to 200ms suddenly:** possible satellite link or severely
  congested inter-provider link.
- **Path asymmetry:** traceroute only shows the forward path. The reverse
  path may be completely different.

## 12.4 tcpdump — Packet-Level Debugging

```bash
# Capture all HTTP traffic to/from api.bhojan.app
sudo tcpdump -i eth0 host api.bhojan.app and port 443 -w capture.pcap

# Capture with ASCII output (cleartext protocols only)
sudo tcpdump -i eth0 host api.bhojan.app -A

# Capture DNS queries
sudo tcpdump -i eth0 port 53

# Read a saved capture
tcpdump -r capture.pcap

# Watch TCP handshakes (SYN, SYN-ACK, ACK)
sudo tcpdump -i eth0 'tcp[tcpflags] & (tcp-syn) != 0'

# Watch for RST packets (connection resets — often indicates problems)
sudo tcpdump -i eth0 'tcp[tcpflags] & (tcp-rst) != 0'

# Capture with timestamps and verbose output
sudo tcpdump -i eth0 -tttt -v host api.bhojan.app
```

**For TLS (encrypted) traffic:** tcpdump shows TLS record types (ClientHello,
ServerHello, etc.) but not the decrypted content. To decrypt in Wireshark,
you need the TLS session keys (set `SSLKEYLOGFILE` environment variable in
the application and load the file in Wireshark).

## 12.5 Wireshark — GUI Packet Analysis

Wireshark is the GUI complement to tcpdump. Import the `.pcap` file from
tcpdump. Key features for TLS/HTTP debugging:

**Follow TCP Stream:** right-click any packet → Follow → TCP Stream. Shows
the entire conversation in human-readable form. For HTTP/1.1 (cleartext),
you see full request/response headers and body.

**Filter expressions:**
```
http.request.uri contains "biryani"     ← HTTP requests matching path
tcp.flags.syn == 1 && tcp.flags.ack == 0  ← All SYN packets (new connections)
tls.handshake.type == 1               ← All ClientHello packets
tcp.analysis.retransmission           ← All retransmitted segments
tcp.analysis.zero_window              ← Zero window (receiver buffer full)
frame.time_delta > 0.1                ← Gaps > 100ms between packets
```

**Statistics → TCP Stream Graphs → Time-Sequence (Stevens):** visualizes
which segments were sent when and when ACKs arrived. A flat line on the
sequence number axis = data stopped flowing (waiting for ACK, flow control,
or congestion).

## 12.6 netstat / ss — Connection State Inspection

```bash
# All TCP connections with process info
ss -tupn
# or
netstat -tupn

# Count connections by state
ss -an | awk '{print $2}' | sort | uniq -c | sort -rn

# Watch live connection count to PostgreSQL (port 5432)
watch -n1 'ss -an | grep :5432 | wc -l'

# Show ESTABLISHED connections to our API port
ss -tn state established dport :8083

# Show TIME_WAIT connections (normal post-connection cleanup)
ss -tn state time-wait | head -20

# Show listen sockets
ss -tlnp

# Show connection memory usage (helpful for tuning)
ss -m -tn state established
```

**Diagnosing connection pool exhaustion:**
```bash
# Count ESTABLISHED connections from app to DB
ss -tn state established dst :5432 | wc -l
# If this equals your pool size, the pool is saturated.

# Check if connections are in CLOSE_WAIT (application bug — not closing connections)
ss -tn state close-wait | grep :5432 | wc -l
# Non-zero CLOSE_WAIT to DB = connection leak in application code
```

## 12.7 openssl s_client — TLS Certificate Inspection

```bash
# Inspect TLS handshake and certificate chain
openssl s_client -connect api.bhojan.app:443 -servername api.bhojan.app

# Show only certificate info
openssl s_client -connect api.bhojan.app:443 \
  -servername api.bhojan.app < /dev/null | \
  openssl x509 -noout -text

# Check certificate expiry date
openssl s_client -connect api.bhojan.app:443 \
  -servername api.bhojan.app < /dev/null | \
  openssl x509 -noout -dates

# Check if a specific TLS version is supported
openssl s_client -tls1_2 -connect api.bhojan.app:443
openssl s_client -tls1_3 -connect api.bhojan.app:443

# Check OCSP stapling
openssl s_client -connect api.bhojan.app:443 \
  -servername api.bhojan.app -status < /dev/null 2>&1 | grep "OCSP"

# Verify certificate chain
openssl verify -CAfile /etc/ssl/certs/ca-certificates.crt cert.pem
```

**Key things to check in the output:**
- `Verify return code: 0 (ok)` — certificate chain is valid.
- `Protocol: TLSv1.3` — confirm TLS 1.3 is negotiated.
- `Cipher: TLS_AES_128_GCM_SHA256` — a strong TLS 1.3 cipher.
- `OCSP Response Status: successful (0x0)` — OCSP stapling working.
- `Serial Number:` + `Not After:` — don't let certs expire! (Let's Encrypt
  certs expire every 90 days — automate renewal with `certbot` or `acme.sh`.)

## 12.8 Prometheus + Grafana — Production Metrics

In production, interactive tools (curl, tcpdump) are too slow and too manual.
You need **always-on metrics collection**:

**Metrics to instrument in every Bhojan service:**
```go
// In Go/Gin, using Prometheus client library

var (
  requestsTotal = prometheus.NewCounterVec(prometheus.CounterOpts{
    Name: "http_requests_total",
    Help: "Total HTTP requests",
  }, []string{"method", "path", "status_code"})

  requestDuration = prometheus.NewHistogramVec(prometheus.HistogramOpts{
    Name:    "http_request_duration_seconds",
    Help:    "Request duration in seconds",
    Buckets: []float64{.005, .01, .025, .05, .1, .25, .5, 1, 2.5, 5, 10},
  }, []string{"method", "path"})

  dbQueryDuration = prometheus.NewHistogramVec(prometheus.HistogramOpts{
    Name:    "db_query_duration_seconds",
    Buckets: []float64{.001, .005, .01, .025, .05, .1, .25, .5, 1, 2.5},
  }, []string{"query_name"})

  cacheHits = prometheus.NewCounterVec(prometheus.CounterOpts{
    Name: "cache_hits_total",
  }, []string{"cache", "hit"})
)
```

**Key Grafana dashboards to build:**
1. **Golden Signals dashboard:** Latency (p50/p99), Traffic (RPS), Errors
   (5xx rate), Saturation (CPU/memory/connection pool utilization).
2. **Database dashboard:** Query rate, p99 query duration per query type,
   connection pool utilization, deadlocks, replication lag.
3. **Cache dashboard:** Hit rate per cache key prefix, eviction rate, memory
   usage, Redis CPU.
4. **Network dashboard:** Bytes in/out per service, TCP connections, DNS
   resolution time.

---

<a name="part-13"></a>
# Part 13 — Interview Framework for Module 1 Questions

```mermaid
flowchart TD
    Q["'Walk me through what happens when a user opens Bhojan'"]
    Q --> L1[Layer 1 · The clear narrative<br/>DNS → TCP → TLS → HTTP → server → cache/DB → response]
    L1 --> L2[Layer 2 · Add numbers + components<br/>RTTs, p50/p99, Redis, ALB, PostGIS]
    L2 --> L3[Layer 3 · Tail latency + failure modes<br/>GC pauses, circuit breakers, DNS failover]
```

> ### 🍔 Bhojan in Practice
> Rehearse the answer in three escalating layers, all on the Bhojan example. Start with the clean story (Layer 1). If the interviewer leans in, add real numbers and named components (Layer 2). If they push to staff level, talk tail latency and failure modes (Layer 3). The same biryani search carries all three depths — you just go as deep as they probe.

> ### ⚠️ Pain Points
> - **Pain:** Jumping straight to deep internals before giving the clear narrative. → **Fix:** Always lead with the simple end‑to‑end story, then deepen on demand.
> - **Pain:** Reciting components with no numbers. → **Fix:** Attach a latency figure to each hop — it's what separates senior from junior.
> - **Pain:** Stopping at the happy path. → **Fix:** Volunteer one failure mode per layer (DNS failover, TCP timeout, cert expiry, cache miss) to show production maturity.

## 13.1 The Classic Question: "Walk Me Through What Happens When a User Opens Bhojan"

This question has no single correct answer — it's a **depth probe.** The
interviewer will let you go as deep as you want, then probe further. The
goal is to understand where your knowledge ends and where you're guessing.

### Structure your answer in layers

**Layer 1 (mandatory, ~2 minutes):**
> "The app first needs an IP address for our API domain, so it queries DNS —
> using the OS resolver, which may use a cached answer or do a full recursive
> resolution through root servers, TLD, and our authoritative nameserver. Once
> it has the IP, it opens a TCP connection — a 3-way SYN/SYN-ACK/ACK
> handshake costing one RTT. Layered over TCP is TLS 1.3, which adds another
> RTT for the security handshake and certificate verification. Then the HTTP
> request is sent — we use HTTP/2 so multiple requests can multiplex over
> the same connection. The server receives it, processes through auth
> middleware, checks a Redis cache, queries PostgreSQL if cache misses, and
> returns a JSON response. The app decompresses, deserializes, and renders."

**Layer 2 (differentiation, another 3 minutes):**
> "On the DNS side, we use GeoDNS — a user in Hyderabad gets routed to our
> Mumbai Cloudflare edge, not a US server. Our TLS uses forward secrecy via
> ECDHE, so even if our certificate's private key is compromised, past sessions
> are safe. We have HSTS preloaded so there's no cleartext HTTP ever. On the
> HTTP side, our Cache-Control headers are tuned per response type — restaurant
> lists cache for 60 seconds, but order status is `no-store`. For the DB
> query, it uses a PostGIS spatial index for the geo radius search, which
> keeps it under 10ms for most queries."

**Layer 3 (if probed — senior/staff level):**
> "The interesting latency challenge is tail latency. Our p50 search is 80ms,
> but p99 is 400ms. The spike comes from GC pauses in our Go service at high
> heap pressure — we're tuning `GOGC` and using off-heap caching for the
> hot restaurant data to reduce GC frequency. We've also added distributed
> tracing with OpenTelemetry to identify which hop causes the tail — it turns
> out to be the PostGIS query when the spatial index has page cache misses,
> which happens after a DB restart. We're pre-warming the index by running
> common geo queries during deployment."

## 13.2 Common Follow-up Questions and Model Answers

### "Why not use UDP instead of TCP for the API?"

> "UDP would eliminate the 3-way handshake and the reliability overhead —
> faster connection setup. But HTTP APIs require reliable, ordered delivery.
> If a JSON response is fragmented across multiple packets and one is dropped,
> the JSON is incomplete and unparseable. We'd have to reimplement TCP's
> reliability in our application layer — which is essentially what QUIC does.
> For HTTP/3, we actually do use UDP via QUIC, which reimplements reliability
> per stream, solving TCP's head-of-line blocking. But for HTTP/2, TCP's
> reliability guarantees are what we need."

### "How would you reduce the latency of that PostgreSQL query?"

> "Several approaches in order of increasing invasiveness:
> First, verify the spatial index exists and is being used — `EXPLAIN ANALYZE`
> should show an index scan, not a sequential scan.
> Second, add a read replica for search queries — the primary handles writes;
> the replica handles reads. This doesn't reduce per-query latency but
> increases throughput.
> Third, pre-compute geospatial cells — partition the city into hexagonal
> cells (H3/Uber's library) and maintain a Redis list of restaurant IDs per
> cell. Searching 3km means querying ~7 cells from Redis, then fetching
> restaurant details by IDs. This replaces a DB geo query with Redis lookups.
> Fourth, for the absolute fastest path: pre-build a full in-memory spatial
> index in the application (R-tree, or a simple grid) updated from DB changes
> via CDC (Change Data Capture). This reduces search to a nanosecond-scale
> in-memory lookup. Complexity cost is high — only worth it above 10,000 RPS
> on the search endpoint."

### "What if the DNS server is down?"

> "There are multiple layers of fallback. The OS cache has the answer for the
> TTL duration (up to 60s for Bhojan with our current TTL). The app can
> hardcode fallback IPs (though this is brittle if we change servers — better
> done as a remote config value fetched at startup). Most DNS client libraries
> have a negative TTL for failed lookups — they'll retry after a few seconds.
> We'd also configure the app to use multiple DNS resolvers (Cloudflare 1.1.1.1
> as primary, Google 8.8.8.8 as fallback). In practice, DNS infrastructure
> (especially with anycast providers like Cloudflare) is extremely reliable —
> the DNS failure scenario is much less likely than a DB or API outage."

### "What is the difference between latency and throughput?"

> "Latency is how long a single operation takes — the time from request
> to response for one user. Throughput is how many operations the system
> completes per second in total — across all users simultaneously. They're
> related through Little's Law: L = λW, where L is concurrent requests, λ is
> throughput, and W is latency. Reducing latency at the same throughput reduces
> required concurrency. They can be in tension: batching increases throughput
> but increases latency for items waiting in the batch. Caching improves
> both — it reduces latency (cache hits are fast) and increases throughput
> (fewer DB queries per second). The key insight is that you need to specify
> *which* metric you're optimizing for when making architectural decisions."

### "What happens during the TLS handshake?"

> "In TLS 1.3: the client sends a ClientHello with its supported cipher suites
> and a key share — its half of an ephemeral Elliptic Curve Diffie-Hellman
> exchange. The server picks the cipher suite, sends its key share, and both
> sides can now independently compute the shared secret. The server then sends
> its certificate (encrypted) and signs the handshake transcript with its
> private key — that's the authentication step. The client verifies the cert
> chain against its trusted CA store, verifies the signature, and the
> connection is established. All in one round trip. The session keys are
> ephemeral — ECDH keys are discarded after the session. If the server's
> certificate key is ever compromised, past sessions can't be decrypted.
> That's forward secrecy."

## 13.3 Red Flags That Fail Interviews

**Conflating TCP and HTTP:** "TCP handles the HTTP request" is wrong. TCP
is the transport; HTTP is the application protocol. They are separate layers
with separate concerns.

**Not knowing what DNS does:** saying "the phone connects to the server" and
skipping DNS entirely signals you've never debugged a DNS issue in production.

**Saying "TLS/SSL is for security"** without being able to say what kind
of security (confidentiality, integrity, authentication) or how the key
exchange works.

**Confusing latency and throughput:** "We have good performance — our API
handles 10,000 requests" is meaningless without a unit. 10,000 per second?
10,000 per hour? With what latency?

**Using vague filler:** "It goes through some load balancer and gets to
the server." Name the component. Nginx? AWS ALB? What does it do? L4 or L7?
How does it choose the backend?

**Treating caching as optional:** not mentioning Redis or CDN caching when
discussing latency optimization is a significant miss. Caching is the single
biggest latency lever.

**Not knowing failure modes:** "What if the DB is slow?" A senior engineer
answers with: circuit breaker, timeout, degraded mode (serve from cache),
retry with exponential backoff. Not "the request fails."

## 13.4 The One-Minute Summary (For When You Need to Be Concise)

> "When a user taps search, the OS resolves our domain via DNS — GeoDNS
> routes them to the nearest Cloudflare edge. A TCP connection is established
> in one RTT, TLS 1.3 in another RTT. The HTTP/2 request multiplexes over
> the existing connection. Cloudflare terminates TLS at the edge, our ALB
> routes the decrypted request to the restaurant service. The service verifies
> the JWT, checks Redis for a cached result, falls back to PostgreSQL with a
> spatial index query if cache misses. The response is JSON-serialized,
> Brotli-compressed, and cached in Redis for 60 seconds. Typical path:
> 100–150ms. Cache miss path: 50ms server processing. Cache hit path: 2ms."

---

# Module 1 — Complete Summary

```
What this module teaches:
┌─────────────────────────────────────────────────────────────────┐
│  DNS:     Name → IP, hierarchical, cached, 50ms cold / <1ms warm │
│  TCP:     Reliable stream, 1 RTT handshake, congestion control   │
│  TLS:     Auth + confidentiality, 1 RTT (TLS 1.3), forward sec  │
│  HTTP:    Request/response, methods/status/headers, /2 mux /3 UDP│
│  Latency: Propagation + processing + queueing; p99 matters most  │
│  Throughput: RPS/TPS; Little's Law; queue at 80% utilization     │
│                                                                   │
│  The optimization hierarchy:                                      │
│  1. Connection reuse (pool, keep-alive, HTTP/2) → save 2 RTTs    │
│  2. Cache (Redis, CDN) → turn 50ms DB into 0.5ms memory read     │
│  3. Compression (Brotli) → 6.2KB → 1.8KB, less transmission time│
│  4. Edge deployment (GeoDNS, CDN) → reduce propagation delay     │
│  5. Database indexing → turn 500ms table scan into 5ms index scan │
│  6. Async processing (Kafka) → decouple latency-sensitive path    │
│                                                                   │
│  The failure-mode hierarchy:                                      │
│  1. DNS poisoning → DNSSEC, DoH                                  │
│  2. TLS MITM → HSTS, cert pinning, CT logs                       │
│  3. TCP SYN flood → SYN cookies, rate limiting                   │
│  4. HTTP abuse → rate limiting, WAF, auth middleware              │
│  5. Overload → circuit breaker, timeout budget, auto-scaling      │
└─────────────────────────────────────────────────────────────────┘

What comes next:
  Module 2: When one server isn't enough → load balancers, horizontal
            scaling, statelessness, session management
  Module 3: Caching at every layer → Redis, CDN, HTTP cache, DB cache
  Module 4: The database → indexes, query planning, replication, sharding
```

---

*End of Module 1*
*Document version: 1.0 | ~28,000 words | Covers: DNS, TCP, TLS, HTTP, Latency/Throughput*
*Next: Module 2 — Horizontal Scaling and the Load Balancer*
