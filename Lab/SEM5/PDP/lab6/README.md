# Hamiltonian Cycle Search — C++ and Java

The project implements a Hamiltonian cycle search algorithm for directed graphs.

A Hamiltonian cycle is a cycle that visits every vertex exactly once and returns to the starting vertex.

The project has two implementations:

- **C++:** Uses `std::async`, `std::future`, `std::atomic`, and `std::mutex` for parallel execution.
- **Java:** Uses `ForkJoinPool`, `RecursiveTask`, and `AtomicBoolean` for parallel execution.

Both implementations also contain a sequential backtracking algorithm.

### Configuration

The original configuration uses:

| Constant | Value | Description |
|---|---:|---|
| `NO_VERTICES` | 18 | Number of graph vertices |
| `NO_THREADS` | 8 | Number of threads allocated to parallel execution |

Vertices are represented by integers from `0` to `numVertices - 1`.

---

# 2. C++ Implementation

## 2.1. Requirements

- A C++ compiler supporting C++17 or newer.
- POSIX threads support (`pthread`), available with GCC on Linux.

## 2.2. Compilation and execution

Assuming the source file is named `main.cpp`:

Compile:

```bash
g++ -O2 -std=c++17 -pthread main.cpp -o hamiltonian
```

Run:

```bash
./hamiltonian
```

The program generates a graph containing a Hamiltonian cycle, executes the parallel algorithm, and prints the resulting cycle and execution time.

Example output:

```text
[0, 5, 12, 3, 8, 1, 14, 2, 7, 11, 4, 9, 15, 6, 13, 10, 16, 17]
Elapsed: 2.341 ms
```

The actual cycle and execution time depend on the randomly generated graph and machine.

## 2.3. Classes and functions

### DirectedGraph

Represents a directed graph using adjacency lists and additional data structures.

**Attributes:**

| Attribute | Description |
|---|---|
| `numVertices` | Number of vertices |
| `adj` | Adjacency list containing outgoing neighbors |
| `hasEdge` | Matrix indicating whether an edge exists |
| `inDegree` | Number of incoming edges for each vertex |
| `outDegree` | Number of outgoing edges for each vertex |

**Functions:**

#### `DirectedGraph(int numVertices)`

Constructor that initializes the graph and its data structures.

#### `addEdge(int u, int v)`

Adds a directed edge from vertex `u` to vertex `v`.

It checks that:
- The edge is not a self-loop.
- The edge does not already exist.

It also updates the adjacency list and degree arrays.

#### `getNeighbors(int u)`

Returns all outgoing neighbors of vertex `u`.

#### `generateWithCycle()`

Generates a directed graph guaranteed to contain a Hamiltonian cycle.

Steps:
1. Creates a random permutation of all vertices.
2. Connects consecutive vertices in the permutation, including the last vertex to the first.
3. Adds additional random edges.
4. Ensures every vertex has an in-degree and out-degree of at least `(numVertices + 1) / 2`.
5. Shuffles adjacency lists.

The degree condition is based on the Ghouila-Houri theorem, which guarantees a Hamiltonian cycle in a simple directed graph when every vertex has in-degree and out-degree at least half the number of vertices.

#### `generateWithoutCycle()`

Generates a directed graph that cannot contain a Hamiltonian cycle.

Steps:
1. Randomly divides vertices into two unequal sets.
2. Adds edges only between vertices belonging to different sets.

Since the sets have unequal sizes, a cycle that alternates between the two sets cannot visit every vertex exactly once.

### `solveSequential()`

Implements recursive backtracking to find a Hamiltonian cycle.

Parameters:
- `graph`: Graph being searched.
- `start`: Starting vertex.
- `curr`: Current vertex.
- `step`: Current position in the path.
- `path`: Current sequence of visited vertices.
- `visited`: Indicates which vertices have already been visited.
- `found`: Atomic flag indicating whether a solution has been found.

Algorithm:
1. Checks whether another execution has already found a solution.
2. Iterates through the current vertex's outgoing neighbors.
3. Skips vertices that have already been visited.
4. Marks the next vertex as visited and adds it to the path.
5. If all vertices have been visited, checks whether an edge exists from the last vertex back to the starting vertex.
6. Otherwise, recursively explores the next vertex.
7. Backtracks by marking the vertex as unvisited when its branch fails.

Returns the Hamiltonian cycle if one is found, or an empty vector otherwise.

### `solveParallel()`

Implements parallel backtracking using `std::async` and `std::future`.

It receives the same search information as the sequential algorithm, together with:
- `threadsNo`: Available logical thread budget.
- `solution`: Shared vector containing the discovered solution.
- `solMutex`: Mutex protecting access to the shared solution.

It first collects all unvisited neighbors of the current vertex.

Depending on the available thread budget and the number of possible next vertices, it uses one of three cases.

**Case A: No thread budget left or only one choice**

Condition:

```cpp
threadsNo <= 1 || m == 1
```

The algorithm switches to sequential backtracking.

**Case B: More or equal threads than unvisited neighbors**

Condition:

```cpp
threadsNo >= m
```

The algorithm:
1. Divides the thread budget between the available neighbors.
2. Calculates `chunk` and `rest`.
3. Creates an independent path and visited array for each branch.
4. Launches asynchronous tasks for all neighbors except the last.
5. Processes the last neighbor directly.
6. Waits for the asynchronous tasks using `future.get()`.

**Case C: Fewer threads than unvisited neighbors**

Condition:

```cpp
1 < threadsNo && threadsNo < m
```

The algorithm divides the neighbors into approximately equal-sized chunks.

Each asynchronous task:
1. Receives a range of neighbor indices.
2. Copies the current path and visited array.
3. Iterates through its assigned neighbors.
4. Uses sequential backtracking for each neighbor.
5. Stops if a solution has been found.

The three cases allow the algorithm to distribute work without creating more asynchronous branches than the available logical thread budget.

### `runSequential()`

Initializes the data structures for sequential execution.

- Creates the initial path.
- Creates the visited array.
- Marks the starting vertex as visited.
- Calls `solveSequential()`.

### `runParallel()`

Initializes the parallel search.

- Creates the initial path.
- Creates the visited array.
- Initializes the atomic `found` flag.
- Creates the shared solution vector and mutex.
- Calls `solveParallel()`.

### `printCycle()`

Prints the discovered Hamiltonian cycle or reports that no cycle was found.

### `main()`

Entry point of the application.

It:
1. Creates a graph.
2. Generates a graph containing a Hamiltonian cycle.
3. Measures execution time.
4. Executes the parallel solver.
5. Prints the result and execution time.

---

# 3. Java Implementation

## 3.1. Requirements

- JDK 17 or newer.
- No external libraries are required.

## 3.2. Project structure

```text
src/
└── main/
    └── java/
        └── org/
            └── example/
                ├── Main.java
                ├── DirectedGraph.java
                ├── HamiltonianSequential.java
                └── HamiltonianParallel.java
```

All classes use the package:

```java
package org.example;
```

## 3.3. Compilation and execution

Run:

```bash
gradle run
```

The output has the same purpose as the C++ implementation: display the discovered cycle and execution time.

## 3.4. Classes and functions

### DirectedGraph

Represents the directed graph.

**Attributes:**

| Attribute | Description |
|---|---|
| `numVertices` | Number of vertices |
| `adj` | Adjacency list |
| `hasEdge` | Matrix indicating whether an edge exists |
| `inDegree` | Incoming edge count for each vertex |
| `outDegree` | Outgoing edge count for each vertex |

**Functions:**

#### `DirectedGraph(int numVertices)`

Initializes the graph and its data structures.

#### `addEdge(int u, int v)`

Adds a directed edge if it is not a self-loop or duplicate edge.

Updates the adjacency list and degree arrays.

#### `getNeighbors(int u)`

Returns the outgoing neighbors of a vertex.

#### `hasEdge(int u, int v)`

Checks whether a directed edge exists between two vertices.

#### `generateWithCycle()`

Generates a graph containing a guaranteed Hamiltonian cycle.

Uses the same generation strategy as the C++ implementation:
1. Randomly shuffles the vertices.
2. Creates a cycle connecting them.
3. Adds random edges.
4. Ensures minimum in-degree and out-degree.
5. Shuffles adjacency lists.

#### `generateWithoutCycle()`

Divides the vertices into two unequal sets and creates edges only between the sets.

This guarantees that no Hamiltonian cycle exists.

### HamiltonianSequential

Contains the sequential backtracking algorithm.

#### `solve()`

Recursively searches for a Hamiltonian cycle.

Parameters have the same meaning as in the C++ implementation.

It:
1. Checks the atomic `found` flag.
2. Iterates through unvisited neighbors.
3. Marks the next vertex as visited.
4. Updates the path.
5. Checks whether the last vertex connects back to the starting vertex.
6. Recursively explores other vertices when necessary.
7. Backtracks when a branch fails.

Returns a `List<Integer>` containing the solution or an empty list.

#### `runSequential()`

Initializes the path, visited array, and atomic flag before calling `solve()`.

### HamiltonianParallel

Contains the parallel backtracking implementation.

Uses Java's Fork/Join framework.

#### `SolveTask`

Extends:

```java
RecursiveTask<List<Integer>>
```

Represents a recursive parallel search task.

Its `compute()` method implements Cases A, B and C.

**Case A**

Switches to sequential backtracking when there is no thread budget left or only one possible neighbor.

**Case B**

When there are enough threads for the available neighbors:
1. Divides the thread budget using `chunk` and `rest`.
2. Creates independent paths and visited arrays.
3. Forks tasks for all neighbors except the last.
4. Computes the last task directly.
5. Collects the results using `join()`.

**Case C**

When there are fewer threads than available neighbors:
1. Divides the neighbors into chunks.
2. Creates one `ChunkTask` for each chunk.
3. Forks all chunk tasks.
4. Joins the tasks and returns a discovered solution.

#### `ChunkTask`

Also extends:

```java
RecursiveTask<List<Integer>>
```

Processes a specific range of neighbors sequentially.

Its `compute()` method:
1. Copies the path and visited array.
2. Iterates through its assigned range.
3. Calls the sequential solver for each neighbor.
4. Returns immediately when a solution is found.

#### `runParallel()`

Initializes the search and creates a `ForkJoinPool` with the requested parallelism.

It invokes the initial `SolveTask` and shuts down the pool after completion.

### Main

Entry point of the Java application.

It:
1. Defines the number of vertices and threads.
2. Creates the graph.
3. Generates a graph containing a Hamiltonian cycle.
4. Measures execution time.
5. Calls the parallel solver.
6. Prints the result and execution time.

---

# 4. Parallelism: C++ vs Java

The two implementations use different concurrency mechanisms.

| Concept | C++ | Java |
|---|---|---|
| Asynchronous execution | `std::async` | `ForkJoinTask.fork()` |
| Waiting for task completion | `future.get()` | `RecursiveTask.join()` |
| Task result | `std::vector<int>` | `List<Integer>` |
| Atomic flag | `std::atomic<bool>` | `AtomicBoolean` |
| Mutual exclusion | `std::mutex` | Not required for returned task results |
| Thread management | `std::async` runtime | `ForkJoinPool` |
| Task representation | Lambda function | `RecursiveTask` subclass |

### Important differences

**C++**

Each asynchronous task is launched using `std::async(std::launch::async, ...)`.

The shared solution vector requires a mutex because multiple tasks can discover a solution.

**Java**

Tasks return their results directly through `RecursiveTask<List<Integer>>`.

The Fork/Join framework manages worker threads through a shared pool.

The algorithm still uses an atomic flag to communicate that a solution has been found.

In both implementations, every parallel branch receives its own path and visited data structures to prevent concurrent modifications.

---

# 5. Benchmarking Sequential vs Parallel

## 5.1. Objective

The objective is to compare the execution time of:

1. Sequential C++.
2. Parallel C++.
3. Sequential Java.
4. Parallel Java.

The comparison should use the same graph for sequential and parallel execution within each trial.

This is important because graph generation is random, and different graphs can require significantly different amounts of backtracking.

## 5.2. Benchmark configuration

Use the following initial configuration:

| Parameter | Value |
|---|---:|
| Number of vertices | 18 |
| Parallelism | 8 |
| Warm-up iterations | 2 |
| Measured iterations | 10 |
| Graph generation | `generateWithCycle()` |
| Starting vertex | 0 |

For a more comprehensive experiment, repeat the benchmark with different vertex counts and thread counts.

## 5.3. C++ benchmark

Replace the existing `main()` function with:

```cpp
int main() {
    DirectedGraph graph(NO_VERTICES);
    graph.generateWithCycle();

    constexpr int WARMUP = 2;
    constexpr int RUNS = 10;

    // Warm-up
    for (int i = 0; i < WARMUP; i++) {
        DirectedGraph::runSequential(graph, 0);
        DirectedGraph::runParallel(graph, 0, NO_THREADS);
    }

    double sequentialTotal = 0.0;
    double parallelTotal = 0.0;

    for (int i = 0; i < RUNS; i++) {

        auto t1 = std::chrono::high_resolution_clock::now();

        auto sequentialResult =
            DirectedGraph::runSequential(graph, 0);

        auto t2 = std::chrono::high_resolution_clock::now();

        auto parallelResult =
            DirectedGraph::runParallel(graph, 0, NO_THREADS);

        auto t3 = std::chrono::high_resolution_clock::now();

        double sequentialMs =
            std::chrono::duration<double, std::milli>(t2 - t1).count();

        double parallelMs =
            std::chrono::duration<double, std::milli>(t3 - t2).count();

        if (sequentialResult.empty() || parallelResult.empty()) {
            std::cout << "Error: no cycle found.\n";
            return 1;
        }

        sequentialTotal += sequentialMs;
        parallelTotal += parallelMs;

        std::cout << "Run " << i + 1
                  << " | Sequential: " << sequentialMs
                  << " ms | Parallel: " << parallelMs
                  << " ms\n";
    }

    double sequentialAverage = sequentialTotal / RUNS;
    double parallelAverage = parallelTotal / RUNS;

    std::cout << "\nAverage results:\n";

    std::cout << "Sequential: "
              << sequentialAverage << " ms\n";

    std::cout << "Parallel: "
              << parallelAverage << " ms\n";

    std::cout << "Speedup: "
              << sequentialAverage / parallelAverage << "x\n";

    return 0;
}
```

## 5.4. Java benchmark

Replace the existing `main()` method in `Main.java` with:

```java
public static void main(String[] args) {

    DirectedGraph graph = new DirectedGraph(NO_VERTICES);
    graph.generateWithCycle();

    final int WARMUP = 2;
    final int RUNS = 10;

    // Warm-up
    for (int i = 0; i < WARMUP; i++) {
        HamiltonianSequential.runSequential(graph, 0);
        HamiltonianParallel.runParallel(graph, 0, NO_THREADS);
    }

    double sequentialTotal = 0.0;
    double parallelTotal = 0.0;

    for (int i = 0; i < RUNS; i++) {

        long t1 = System.nanoTime();

        List<Integer> sequentialResult =
                HamiltonianSequential.runSequential(graph, 0);

        long t2 = System.nanoTime();

        List<Integer> parallelResult =
                HamiltonianParallel.runParallel(graph, 0, NO_THREADS);

        long t3 = System.nanoTime();

        double sequentialMs = (t2 - t1) / 1_000_000.0;
        double parallelMs = (t3 - t2) / 1_000_000.0;

        if (sequentialResult.isEmpty() || parallelResult.isEmpty()) {
            System.out.println("Error: no cycle found.");
            return;
        }

        sequentialTotal += sequentialMs;
        parallelTotal += parallelMs;

        System.out.printf(
                "Run %d | Sequential: %.3f ms | Parallel: %.3f ms%n",
                i + 1, sequentialMs, parallelMs
        );
    }

    double sequentialAverage = sequentialTotal / RUNS;
    double parallelAverage = parallelTotal / RUNS;

    System.out.println("\nAverage results:");

    System.out.printf("Sequential: %.3f ms%n", sequentialAverage);
    System.out.printf("Parallel: %.3f ms%n", parallelAverage);

    System.out.printf(
            "Speedup: %.2fx%n",
            sequentialAverage / parallelAverage
    );
}
```

The imports already used by the original `Main.java` are sufficient.

## 5.5. Understanding the benchmark

### Execution time

Both implementations measure the time spent inside the solver, excluding graph generation.

C++ uses:

```cpp
std::chrono::high_resolution_clock
```

Java uses:

```java
System.nanoTime()
```

### Average execution time

For ten measured executions:

\[
T_{avg} = \frac{\sum_{i=1}^{10} T_i}{10}
\]

Calculate this independently for sequential and parallel execution.

### Speedup

Speedup measures how much faster the parallel algorithm is compared to the sequential algorithm.

\[
Speedup = \frac{T_{sequential}}{T_{parallel}}
\]

Examples:

| Sequential | Parallel | Speedup |
|---:|---:|---:|
| 100 ms | 50 ms | 2x |
| 100 ms | 25 ms | 4x |
| 100 ms | 100 ms | 1x |
| 100 ms | 150 ms | 0.67x |

Interpretation:

- Speedup greater than 1: parallel execution is faster.
- Speedup equal to 1: both executions take approximately the same time.
- Speedup below 1: parallel execution is slower.

Parallel execution can be slower for small graphs because task creation, synchronization, scheduling, and copying data structures introduce overhead.

---

# 6. Recommended Experiments

To evaluate the algorithms, change the number of vertices and available threads.

### Experiment A: Number of vertices

Keep the thread count fixed at 8.

| Test | Vertices | Threads |
|---|---:|---:|
| 1 | 12 | 8 |
| 2 | 14 | 8 |
| 3 | 16 | 8 |
| 4 | 18 | 8 |
| 5 | 20 | 8 |

This shows how the algorithms behave as the search space increases.

### Experiment B: Number of threads

Keep the number of vertices fixed at 18.

| Test | Vertices | Threads |
|---|---:|---:|
| 1 | 18 | 1 |
| 2 | 18 | 2 |
| 3 | 18 | 4 |
| 4 | 18 | 8 |
| 5 | 18 | 16 |

This shows how increasing the available parallelism affects execution time.

Note that the C++ implementation's `std::async` implementation does not guarantee a fixed number of worker threads, whereas Java's `ForkJoinPool` has an explicit parallelism setting.

### Experiment C: Graph without a Hamiltonian cycle

Replace:

```cpp
graph.generateWithCycle();
```

with:

```cpp
graph.generateWithoutCycle();
```

And in Java:

```java
graph.generateWithoutCycle();
```

This tests a graph where the algorithm must exhaust the search space before concluding that no Hamiltonian cycle exists.

This experiment can become significantly more expensive as the number of vertices increases.

---

# 7. Benchmarking Considerations

Nr of therads: 8
Nr of cores: 4

| Language | Graph | Vertices | Sequential avg (ms) | Parallel avg (ms) |
|---|---|---|---|---|
| cpp | with | 10 | 0.0088 | 2.0379 |
| cpp | with | 12 | 0.0072 | 1.8297 |
| cpp | with | 14 | 0.0049 | 1.8709 |
| cpp | with | 16 | 0.0043 | 1.5184 |
| cpp | with | 18 | 0.0120 | 1.8615 |
| cpp | without | 10 | 0.1125 | 2.2587 |
| cpp | without | 12 | 0.4105 | 2.8400 |
| cpp | without | 14 | 15.6429 | 12.8566 |
| cpp | without | 16 | 65.7916 | 21.5243 |
| cpp | without | 18 | 6477.8982 | 2865.7154 |
| java | with | 10 | 3.0630 | 8.0252 |
| java | with | 12 | 3.7230 | 9.6205 |
| java | with | 14 | 2.7996 | 9.8287 |
| java | with | 16 | 3.7644 | 8.9572 |
| java | with | 18 | 3.1700 | 10.2999 |
| java | without | 10 | 7.2004 | 12.3804 |
| java | without | 12 | 10.8945 | 18.8595 |
| java | without | 14 | 65.3001 | 73.5160 |
| java | without | 16 | 353.9545 | 300.1483 |
| java | without | 18 | 21053.0409 | 10512.7422 |


# 8. Expected Results

The expected behavior is:

- Sequential execution has less overhead and can perform better on small graphs.
- Parallel execution can reduce search time when there are enough independent branches.
- Increasing the number of threads does not necessarily improve performance indefinitely.
- Larger graphs generally increase the amount of backtracking required.
- Graphs without Hamiltonian cycles can require substantially more search than graphs where a solution is found early.

The main performance metric is speedup, calculated using the average sequential and parallel execution times.

