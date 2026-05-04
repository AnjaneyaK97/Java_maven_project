# Concurrent Banking System
### Advanced Java — Multithreading & Concurrency

**Submitted by:** Anjaneya  
**Course:** Java / OOP  

---

## Overview

A fully concurrent banking system that simulates real-world bank operations with thread safety at every layer — from balance reads/writes down to transaction logging and fraud detection.

---

## Advanced Java Concurrency Concepts Used

| Concept | Class / Location | Purpose |
|---|---|---|
| `ReentrantReadWriteLock` | `BankAccount.java` | Multiple threads read balance simultaneously; exclusive write lock for deposit/withdraw |
| `AtomicLong` | `BankAccount`, `Transaction` | Lock-free, CAS-based ID generation — no synchronized block needed |
| `ConcurrentHashMap` | `BankingService.java` | Thread-safe account store with segment-level locking |
| **Deadlock Prevention** (Ordered Locking) | `BankingService.transfer()` | Always acquires account locks in ascending ID order — eliminates circular wait |
| `Semaphore` | `BankingService.java` | Limits simultaneous high-value transfers to 3 (compliance gate) |
| `ExecutorService` (Fixed Thread Pool) | `ConcurrentTransactionProcessor` | Bounded concurrency for batch transaction processing |
| `Callable` + `Future` | `ConcurrentTransactionProcessor` | Async tasks that return results and handle exceptions |
| `CountDownLatch` | `ConcurrentTransactionProcessor` | Main thread waits until all batch workers complete |
| `ScheduledExecutorService` | `InterestScheduler.java` | Periodic background interest crediting (cron-like) |
| `CompletableFuture` | `ReportGenerator.java` | Two async sub-reports run in parallel, merged with `thenCombine()` |
| `parallelStream()` | `FraudDetector.java` | ForkJoinPool-based parallel fraud scan across all transactions |
| `CopyOnWriteArrayList` | `FraudDetector.java` | Thread-safe alert log: copy-on-write, zero lock on iteration |
| `BlockingQueue` | `TransactionLedger.java` | Thread-safe transaction logging queue |
| `volatile` | `BankAccount.java` | Ensures balance visibility across threads without full synchronization |
| Custom `ThreadFactory` | `InterestScheduler`, `ConcurrentTransactionProcessor` | Named daemon threads for easier debugging |

---

## Project Structure

```
BankingSystem/
├── pom.xml
└── src/
    ├── main/java/com/bank/
    │   ├── app/        BankingApp.java          ← Entry point / demo
    │   ├── model/      BankAccount.java          ← RWLock, volatile, AtomicLong
    │   │               AccountType.java
    │   ├── service/    BankingService.java       ← ConcurrentHashMap, Semaphore, deadlock-safe transfer
    │   │               FraudDetector.java        ← parallelStream, CopyOnWriteArrayList
    │   │               ReportGenerator.java      ← CompletableFuture
    │   ├── transaction/ Transaction.java         ← AtomicLong, Builder pattern
    │   │                TransactionLedger.java   ← BlockingQueue
    │   └── concurrent/ ConcurrentTransactionProcessor.java  ← ExecutorService, Callable, Future, CountDownLatch
    │                   InterestScheduler.java    ← ScheduledExecutorService, ThreadFactory
    └── test/java/com/bank/
        └── BankingServiceTest.java               ← JUnit 5 tests incl. concurrency test
```

---

## How to Build & Run

```bash
# Compile
mvn compile

# Run tests
mvn test

# Run the demo
mvn exec:java -Dexec.mainClass="com.bank.app.BankingApp"

# Build jar
mvn package
java -jar target/BankingSystem-1.0.0.jar
```

---

## Key Highlight — Deadlock Prevention

The most important concurrency challenge in any banking system is the **transfer deadlock**:

```
Thread A: transfer(Acc1 → Acc2)  →  locks Acc1, then waits for Acc2
Thread B: transfer(Acc2 → Acc1)  →  locks Acc2, then waits for Acc1
→ DEADLOCK: both threads wait forever
```

**Solution — Ordered Locking:**  
Always acquire locks in ascending account ID order. Both threads lock the lower-ID account first, eliminating circular waits entirely.

```java
BankAccount first  = getOrThrow(Math.min(fromId, toId));
BankAccount second = getOrThrow(Math.max(fromId, toId));
synchronized (first) {
    synchronized (second) {
        // safe transfer
    }
}
```

---

*Java 17 | Maven 3.x | JUnit 5*
