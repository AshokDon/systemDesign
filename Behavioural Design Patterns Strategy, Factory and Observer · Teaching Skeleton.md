# Behavioural Design Patterns: Strategy, Factory and Observer · Teaching Skeleton

Dec 9, 2026 · @Kiran

## 1. Types of design patterns

| Type | Deals with | Examples |
| --- | --- | --- |
| Creational | Creating objects | Factory, Singleton |
| Structural | Structure and relationships between classes and objects | Adapter, Decorator, Facade |
| Behavioural | Behaviour and functionality: the algorithmic part | Strategy, Observer |

Today: **Strategy** (with **Factory**) and **Observer**, both behavioural.

## 2. The Google Maps problem

Go from a source to a destination by walk, car or train. Is the algorithm that calculates time and distance the same for all three? No: walking uses footpaths, a car uses roads and traffic, a train uses a timetable.

- There are **multiple algorithms for one task**, and the user's input decides which one runs.
- **Adding a new algorithm should not touch the existing ones.**

## 3. Brute force: if/else in one class

```java
public class GoogleMap {
    public Path calculatePath(String mode, String source, String destination) {
        if (mode.equals("car")) {
            System.out.println("Car algorithm: roads, traffic, tolls...");
            return new Path(5, 2.5);
        } else if (mode.equals("walk")) {
            System.out.println("Walk algorithm: footpaths, shortcuts...");
            return new Path(6, 3.4);
        }
        // train? bike? bus? -> open this method again and add another else-if
        throw new IllegalArgumentException("mode not supported: " + mode);
    }
}
```

**The pain:**

- **OCP violation:** adding train means editing a method that already works for car and walk.
- **SRP violation:** one class holds every travel algorithm, and each one will grow.
- Two teams (car and walk) edit the same file.
- To test walking, you load the car code too.

**Think:**

1. To add train, how many existing lines do you touch?
2. Who should know *how* walking works: `GoogleMap`, or something walking-specific?
3. What do car, walk and train have in common? (All "calculate a path from A to B".)

When we have OCP and SRP problems, we start with **abstraction and an interface**.

## 4. Strategy pattern (without factory)

One interface, one class per algorithm. `GoogleMap` is **given** an algorithm instead of knowing them all.

```java
public interface PathCalculator {
    Path calculate(String source, String destination);
}

public class CarPathCalculator implements PathCalculator {
    public Path calculate(String source, String destination) {
        System.out.println("Travelling via car");
        return new Path(5, 2.5);
    }
}

public class GoogleMap {
    private final PathCalculator pathCalculator;

    public GoogleMap(PathCalculator pathCalculator) {
        this.pathCalculator = pathCalculator;
    }

    public Path calculatePath(String source, String destination) {
        return pathCalculator.calculate(source, destination);   // using strategy
    }
}
```

**Strategy = a family of interchangeable algorithms behind one interface; the caller picks one at runtime.**

**The pain left:** the if/else on `mode` didn't disappear; it **moved to the client**. Ten screens that open a map = ten copies of it.

```java
PathCalculator calculator;
if (mode.equals("car")) calculator = new CarPathCalculator();
else if (mode.equals("walk")) calculator = new WalkPathCalculator();
else throw new IllegalArgumentException("mode not supported: " + mode);
GoogleMap googleMap = new GoogleMap(calculator);
```

**Think:**

1. Whose job is "turn the word *car* into a `CarPathCalculator` object"?
2. If we put that if/else in one class, what would we call it?

## 5. Strategy + simple factory

```java
public class PathCalculatorFactory {
    public static PathCalculator getPathCalculator(String mode) {
        if (mode.equals("car")) {
            return new CarPathCalculator();
        } else if (mode.equals("walk")) {
            return new WalkPathCalculator();
        }
        throw new IllegalArgumentException("mode not supported: " + mode);
    }
}

public class GoogleMap {
    private final PathCalculator pathCalculator;

    public GoogleMap(String mode) {
        this.pathCalculator = PathCalculatorFactory.getPathCalculator(mode);   // using factory
    }

    public Path calculatePath(String source, String destination) {
        return pathCalculator.calculate(source, destination);                  // using strategy
    }
}
```

| Factory | Strategy |
| --- | --- |
| Deals with **object creation** | Deals with **which algorithm runs**, based on user input |
| "Give me the right object for *car*" | "Calculate the path, whatever object I was given" |

Factory and Strategy are almost always **used together**: the factory creates the strategy object.

**Think:** train arrives. What do we still edit? (The factory's if/else: one place now, but still an edit.)

## 6. Registry factory

```java
public class PathCalculatorFactory {
    private static final Map<String, PathCalculator> registry = new HashMap<>();

    static {
        registry.put("car", new CarPathCalculator());
        registry.put("walk", new WalkPathCalculator());
        registry.put("train", new TrainPathCalculator());   // new mode: one line
    }

    public static PathCalculator getPathCalculator(String mode) {
        PathCalculator calculator = registry.get(mode);
        if (calculator == null) {
            throw new IllegalArgumentException("mode not supported: " + mode);
        }
        return calculator;
    }
}
```

Adding train = **one new class + one `put` line**. No existing algorithm is touched.

The map hands out the **same** object every time. That is safe because calculators keep no state; a strategy that stores per-request data needs a new object per call.

## 7. Strategy in real AI systems: LLM model router

Engineers build wrappers on top of LLM APIs. A simple question like *"Where is Delhi?"* doesn't need the expensive pro model; the basic one answers it fast and cheap. A trip plan needs the pro model.

**Think:** you have a cheap model and a costly model. Which pattern picks between them? (Factory picks the model; Strategy runs it.)

```java
public interface LLMModel {
    String execute(String query);
}

public class TravelTech {
    public String answerQuery(String query) {
        String level = getLevel(query);                 // 1. classify the query
        LLMModel model = ModelFactory.getModel(level);  // 2. factory picks the model
        return model.execute(query);                    // 3. strategy runs it
    }

    // toy rule; real systems use a small classifier model here
    private String getLevel(String query) {
        return query.split(" ").length <= 4 ? "simple" : "complex";
    }
}
```

```text
[basic model] answer to: Where is Delhi?
[pro model] detailed plan for: Plan a 5 day Kerala trip under 40000 rupees with kids
```

`TravelTech` has the same shape as `GoogleMap`: swap "car / walk" for "basic / pro model". A third model is one class + one registry entry.

## 8. Observer: the polling problem

You ordered biryani on Zomato. How does the app know the order went from *placed* to *cooking*? The app asks the server again and again: this is **polling**.

```java
public class OrderServer {
    private String status = "PLACED";
    public String getStatus() { return status; }      // like GET /orders/42/status
    public void setStatus(String status) { this.status = status; }
}

// client side: ask every few seconds
for (int tick = 0; tick < realChanges.length; tick++) {
    if (realChanges[tick] != null) server.setStatus(realChanges[tick]);
    String status = server.getStatus();   // poll: "any change?"
    System.out.println("app: status = " + status);
}
```

**The pain:** 7 requests for 2 real changes. With 1 crore phones, the server spends most of its time saying "no change". Polling puts load on the server and is not scalable; it is fine only for small things.

**Think:** instead of everyone asking the server, what if the server told everyone?

That is the **push mechanism**, also called the **pub-sub model**: the publisher (server) tells its subscribers that something changed. Subscribers are **observers**: they observe, they don't poll.

&#91;embedded content: polling vs push · steps 6 and 8\]

## 9. Push, brute force

```java
public class WeatherService {
    private int temp;
    private final IphoneUI iphoneUI;   // hard-wired
    private final MacUI macUI;         // hard-wired; Android? Watch? -> edit this class

    public void updateTemp() {
        temp += 5;
        iphoneUI.showTemp(temp);            // every screen has its own method name
        macUI.displayTemperature(temp);
    }
}
```

**The pain:** it pushes, but the service knows every screen's class and method. Android or a smartwatch = edit `WeatherService` again (OCP). A screen can't stop listening without a code change.

**Think:** what one thing do all screens have in common? (They all want to hear about a new temperature.)

## 10. Observer pattern

```java
public interface WeatherSubscriber {
    void onUpdateWeather(int newTemp);
}

public class WeatherService {
    private int temp;
    private final List<WeatherSubscriber> subscribers = new ArrayList<>();

    public void subscribe(WeatherSubscriber s)   { subscribers.add(s); }
    public void unsubscribe(WeatherSubscriber s) { subscribers.remove(s); }

    private void notifyAllSubs() {
        for (WeatherSubscriber s : subscribers) s.onUpdateWeather(temp);
    }

    public void updateTemp() { temp += 5; notifyAllSubs(); }
}

public class IphoneUI implements WeatherSubscriber {
    public IphoneUI(WeatherService service) { service.subscribe(this); }

    public void onUpdateWeather(int newTemp) {
        System.out.println("Weather updated on IphoneUI: " + newTemp);
    }
}
```

```text
Weather updated on IphoneUI: 35
Weather updated on MacUI: 35
Weather updated on AndroidUI: 35
-- MacUI unsubscribes --
Weather updated on IphoneUI: 40
Weather updated on AndroidUI: 40
```

Adding `AndroidUI` is one new class; `WeatherService` is not touched.

**Observer = when one object changes, every object that subscribed is told automatically, without the publisher knowing who they are.**

## 11. Amazon place order: brute force

When an order is placed, inventory must drop, an email must go out and an invoice must be made. Then the loyalty team (Flipkart-style SuperCoins) asks to add their call too: an extra, not core ordering logic.

```java
public class OrderService {
    private final InventoryService ims = new InventoryService();
    private final EmailService ems = new EmailService();
    private final InvoiceService invoiceService = new InvoiceService();
    private final CoinsService coinsService = new CoinsService();   // loyalty team asked
    // analytics? SMS? seller dashboard? -> every team edits THIS file

    public void placeOrder(String orderId) {
        System.out.println("Order " + orderId + " placed");
        ims.updateInventory(orderId);
        ems.sendEmail(orderId);
        invoiceService.generateInvoice(orderId);
        coinsService.addCoins(orderId);
    }
}
```

**The pain** (adding everything to the same facade):

- Every extra becomes **mandatory** for ordering, and the class keeps getting bulkier.
- **Every team must edit this one file** to add their call.
- **SRP violation:** `OrderService` places orders *and* coordinates four other teams.

**Think:**

1. If coins fail, should the order fail?
2. Many services want to know "an order was placed". Does `OrderService` need to know their names?
3. Which pattern handles "many listeners, one event"?

## 12. Amazon place order: Observer

```java
public interface OrderPlacedListener {
    void onOrderPlaced(String orderId);
}

public class OrderService {
    private final List<OrderPlacedListener> listeners = new ArrayList<>();

    public void subscribe(OrderPlacedListener l) { listeners.add(l); }

    public void placeOrder(String orderId) {
        System.out.println("Order " + orderId + " placed");
        for (OrderPlacedListener l : listeners) l.onOrderPlaced(orderId);
    }
}

// client
orders.subscribe(new InventoryService());
orders.subscribe(new EmailService());
orders.subscribe(new InvoiceService());
orders.subscribe(new CoinsService());   // loyalty team plugs in; OrderService untouched
```

`OrderService` only places the order and announces it. Each team's service listens. SRP is back.

**Real world:** Kafka / RabbitMQ topics (order-placed event), Android `LiveData`, JavaScript `addEventListener`, GitHub webhooks.

## 13. Observer in AI systems

When an LLM agent finishes a step ("tool call done", "answer streamed"), the logger, the cost tracker and the UI all want to know. Agent frameworks expose **callbacks / event hooks**: that is Observer. Streaming tokens to a chat screen is push, not polling.

## 14. Summary

|  | Strategy (+ Factory) | Observer |
| --- | --- | --- |
| Problem | Many algorithms for one task | Many objects want to know when one thing changes |
| Brute smell | if/else on a mode inside one class | Publisher calls each listener by its class |
| Principles fixed | OCP, SRP | OCP, SRP |
| Key idea | Pick **one** algorithm, run it | Tell **all** subscribers |
| Examples | Google Maps, LLM model router | Weather app, Amazon place order |

### Interview questions

1. Strategy vs Factory: which creates, which runs?
2. Why is a registry (map) factory better than an if/else factory?
3. Polling vs push: when is polling still acceptable?
4. In Observer, who owns the list of subscribers? What happens if one subscriber throws?
5. How is Strategy related to the Dependency Inversion Principle?

### Homework

- [ ] Add `BikePathCalculator` to the registry factory by adding one class and one `put` line only.
- [ ] Payment app: UPI, card and wallet as strategies, chosen by a factory.
- [ ] Cricket score app: `ScoreBoard` publishes; `MobileApp`, `TVTicker` and `CommentaryBot` subscribe.
- [ ] Amazon order: make one listener throw, and wrap the notify loop so the others still run.
