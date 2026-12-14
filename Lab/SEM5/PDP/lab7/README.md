# MPI Polynomial Multiplication

## 1. Introduction

This project implements polynomial multiplication using two algorithms: regular multiplication and Karatsuba multiplication. Both algorithms have sequential and parallel implementations using MPI (Message Passing Interface).

A polynomial is represented as a `std::vector<int>`, where each element represents a coefficient. Coefficients are stored in ascending order of their exponents.

For example:

```cpp
vector<int> p = {1, 2, 3};
```

represents:

$$
P(x) = 1 + 2x + 3x^2
$$

The project implements four algorithms:

- Regular sequential multiplication
- Karatsuba sequential multiplication
- Regular MPI multiplication
- Karatsuba MPI multiplication

## 2. Algorithms

### 2.1 Regular Multiplication

Regular multiplication uses the standard polynomial multiplication method.

Given two polynomials:

$$
A(x) = \sum_{i=0}^{n-1} a_i x^i
$$

$$
B(x) = \sum_{j=0}^{m-1} b_j x^j
$$

Their product is calculated by multiplying every coefficient of the first polynomial with every coefficient of the second polynomial.

The resulting coefficient at position $k$ is:

$$
c_k = \sum_{i+j=k} a_i b_j
$$

The algorithm uses two nested loops to calculate the resulting coefficients.

**Time complexity:**

$$
O(nm)
$$

For polynomials of equal size, this becomes:

$$
O(n^2)
$$

### 2.2 Karatsuba Multiplication

Karatsuba multiplication improves upon regular multiplication by reducing the number of recursive multiplications from four to three.

The input polynomials are divided into lower and upper parts:

$$
A(x) = A_0(x) + x^h A_1(x)
$$

$$
B(x) = B_0(x) + x^h B_1(x)
$$

where $h$ represents the splitting position.

Instead of calculating four products, Karatsuba calculates three:

$$
z_0 = A_0 B_0
$$

$$
z_2 = A_1 B_1
$$

$$
z_1 = (A_0 + A_1)(B_0 + B_1)
$$

The middle term is obtained by subtracting the other two products:

$$
z_1 = z_1 - z_0 - z_2
$$

The final result is reconstructed using:

$$
C(x) = z_0 + x^h z_1 + x^{2h}z_2
$$

**Time complexity:**

The recurrence relation for Karatsuba multiplication is:

$$
T(n) = 3T(n/2) + O(n)
$$

Using the Master Theorem, its time complexity is:

$$
O(n^{\log_2 3}) \approx O(n^{1.585})
$$

#### Threshold

Karatsuba introduces additional overhead due to recursive calls, vector splitting, additions, and subtractions.

For small inputs, regular multiplication can be faster because it avoids this overhead.

To address this, a threshold of **32 coefficients** is used.

When the smaller input polynomial has at most 32 coefficients, the algorithm switches to regular multiplication.

This threshold is applied in the sequential Karatsuba implementation. The MPI Karatsuba implementation also uses it to determine when to stop distributing a multiplication and perform sequential computation.

## 3. Distribution and Communication

MPI is used to distribute computation between multiple processes. Since each process has its own memory, input data and intermediate results must be communicated explicitly.

### 3.1 Regular MPI Multiplication

The regular MPI implementation distributes the calculation of the resulting polynomial's coefficients among the available processes.

The multiplication result contains:

$$
n + m - 1
$$

coefficients.

These coefficients are divided approximately equally among the processes.

Each process performs the following operations:

1. Receives both input polynomials through `MPI_Bcast`.
2. Calculates its assigned output coefficients independently.
3. Sends its partial result to process 0 using `MPI_Gatherv`.

Process 0 collects the partial results in their correct positions to reconstruct the final polynomial.

`MPI_Gatherv` is used because the number of coefficients assigned to each process may differ when the result size is not evenly divisible by the number of processes.

This approach allows different processes to calculate separate parts of the result without requiring communication during the actual coefficient calculations.

### 3.2 Karatsuba MPI Multiplication

The MPI Karatsuba implementation uses recursive parallelization to distribute the three independent multiplications of the Karatsuba algorithm.

The initial input polynomials are broadcast to all processes using `MPI_Bcast`. The algorithm then divides the available processes into three groups, assigning one Karatsuba multiplication to each group:

| Group | Computation |
|---|---|
| Group 0 | $z_0 = A_0B_0$ |
| Group 1 | $z_1 = (A_0+A_1)(B_0+B_1)$ |
| Group 2 | $z_2 = A_1B_1$ |

The groups are created using `MPI_Comm_split`, which creates separate communicators for the three subproblems.

Each group recursively executes the same MPI Karatsuba algorithm on its assigned multiplication. This means that the group can divide its own processes into three smaller groups and distribute its subproblems further.

This recursive distribution continues until one of the following conditions is reached:

- The smaller input polynomial has at most 32 coefficients, in which case regular multiplication is performed by the group's root process.
- The group has fewer than three processes, in which case its root performs the remaining multiplication using sequential Karatsuba.

After the recursive calculations finish, the results are returned to the parent communicator.

Only the root process of each subgroup sends its completed result to the parent group. The parent collects the result sizes using `MPI_Gather` and the actual coefficients using `MPI_Gatherv`.

The parent then reconstructs the polynomial by calculating the actual middle term:

$$
z_1 = z_1-z_0-z_2
$$

and combining the three results:

$$
C(x) = z_0 + x^h z_1 + x^{2h}z_2
$$

This reconstruction happens at every level of recursion, until the original process 0 receives the final polynomial.

Unlike the previous single-level implementation, the recursive implementation can distribute work beyond the first three multiplications. The number of processes available in each subgroup determines how far the parallelization can continue.

MPI processes are not created dynamically during recursion. Instead, the processes started by `mpirun` are divided into smaller communicators using `MPI_Comm_split`.

## 4. Performance Measurements

The performance of all four implementations was evaluated using polynomial sizes ranging from 16 to 4096 coefficients.

The benchmark script (`benchmark.sh`) executes each algorithm five times for every tested polynomial size and calculates the average execution time.

The tested algorithms are:

- Regular sequential
- Karatsuba sequential
- Regular MPI
- Karatsuba MPI

The MPI implementations are executed using four processes.

All algorithms use the same deterministic input generation, with random seed `12345`. This ensures that the algorithms operate on equivalent polynomial inputs for each tested size.

Execution times are measured in milliseconds using `MPI_Wtime()`.

### 4.1 Benchmark Results

The following table presents the average execution times obtained from the benchmark.

- MPI processes: 4
- Repetitions per algorithm: 5
- MPI algorithms use Open MPI.

| Polynomial size | Regular (ms) | Karatsuba (ms) | Regular MPI (ms) | Karatsuba MPI (ms) |
|---:|---:|---:|---:|---:|
| 16 | 0.003400 | 0.002800 | 0.247200 | 0.026600 |
| 32 | 0.003600 | 0.002800 | 0.453800 | 0.023800 |
| 64 | 0.004000 | 0.013200 | 0.207800 | 1.438800 |
| 128 | 0.063200 | 0.066200 | 2.536400 | 4.254600 |
| 256 | 0.189600 | 0.138200 | 0.997600 | 1.381800 |
| 512 | 0.662200 | 0.409800 | 1.035600 | 0.969000 |
| 1024 | 2.096400 | 1.524400 | 7.268200 | 0.815200 |
| 2048 | 8.278400 | 3.046800 | 14.414200 | 3.563400 |
| 4096 | 28.838000 | 7.147200 | 30.990800 | 5.184200 |

### 4.2 Performance Analysis

The measurements demonstrate several differences between the implementations.

**Regular vs. Karatsuba sequential**

For smaller polynomial sizes, the two sequential algorithms have relatively similar execution times. Karatsuba also has additional recursive overhead, which can make it slower for small inputs.

As the polynomial size increases, Karatsuba becomes increasingly faster than regular multiplication.

For example, with 4096 coefficients:

- Regular multiplication takes 55.0756 ms.
- Karatsuba multiplication takes 10.9112 ms.

This demonstrates the advantage of Karatsuba's lower asymptotic complexity for larger inputs.

**Sequential vs. MPI regular multiplication**

The regular MPI implementation is slower than its sequential counterpart for all tested sizes.

For 4096 coefficients, regular multiplication takes 55.0756 ms sequentially, compared to 118.1246 ms using MPI.

This indicates that the communication and process-management overhead outweigh the benefits of distributing the coefficient calculations in this implementation.

**Sequential vs. MPI Karatsuba multiplication**

The previous single-level MPI Karatsuba implementation was slower than sequential Karatsuba for the tested polynomial sizes.

For 4096 coefficients:

- Sequential Karatsuba takes 10.9112 ms.
- The previous MPI Karatsuba implementation takes 12.6970 ms.

The recursive implementation changes the distribution strategy by allowing subproblems to be distributed among smaller groups of processes. Its performance must be evaluated separately using new benchmark measurements.

**Threshold impact**

The threshold of 32 allows Karatsuba to use regular multiplication for small recursive subproblems.

For input sizes of 16 and 32, the MPI Karatsuba implementation also uses its sequential fallback. The MPI communication and process startup overhead can still affect these measurements.

**MPI scalability**

The regular MPI implementation distributes output coefficients, while the recursive Karatsuba MPI implementation distributes independent multiplication tasks at multiple levels of recursion.

Recursive distribution allows the Karatsuba implementation to make use of additional processes beyond the initial three multiplication tasks. However, the available number of processes, communicator creation, communication, and the size of the subproblems all influence performance.

### 4.3 Measurement Considerations

The benchmark uses five repetitions per algorithm and polynomial size, reporting their average execution time.

MPI execution times include the communication performed inside the multiplication functions, including broadcasting inputs, creating subcommunicators, and gathering results. The measured times also include MPI process startup overhead when launching the benchmark through `mpirun`.

The results depend on the machine's available CPU resources, system load, MPI implementation, and number of processes.

Consequently, the measurements should be interpreted as results for the tested environment rather than universal performance characteristics.

## 5. Conclusion

The project implements two polynomial multiplication algorithms in both sequential and MPI versions.

Regular multiplication provides a straightforward solution with quadratic time complexity, while Karatsuba improves the asymptotic complexity to approximately $O(n^{1.585})$.

The MPI implementations demonstrate two different parallelization strategies: distributing individual output coefficients for regular multiplication and recursively distributing independent multiplication tasks for Karatsuba.

The benchmark results show that sequential Karatsuba provides the best execution time among the implementations measured using the original benchmark.

The MPI implementations introduce communication and process-management overhead, which can outweigh their parallelization benefits for smaller workloads. Recursive Karatsuba MPI provides a more extensive distribution strategy, but its performance must be evaluated using measurements from the updated implementation.

Overall, the project demonstrates the differences between algorithmic optimization and parallel execution, showing that reducing computational complexity and effectively distributing work are both important for improving performance.

# Recursive MPI Karatsuba – Process Tree

**Example: `mpirun -np 81`**

```text
INITIAL COMMUNICATOR (81 processes)
Rank 0
│
├── Group 0 (27 processes) → z0
│   │
│   ├── Group 0.0 (9 processes) → z00
│   │   │
│   │   ├── Group 0.0.0 (3 processes) → z000
│   │   │   ├── Group of 1 → Sequential Karatsuba
│   │   │   ├── Group of 1 → Sequential Karatsuba
│   │   │   └── Group of 1 → Sequential Karatsuba
│   │   │
│   │   ├── Group 0.0.1 (3 processes) → z001
│   │   │   ├── Group of 1 → Sequential Karatsuba
│   │   │   ├── Group of 1 → Sequential Karatsuba
│   │   │   └── Group of 1 → Sequential Karatsuba
│   │   │
│   │   └── Group 0.0.2 (3 processes) → z002
│   │       ├── Group of 1 → Sequential Karatsuba
│   │       ├── Group of 1 → Sequential Karatsuba
│   │       └── Group of 1 → Sequential Karatsuba
│   │
│   ├── Group 0.1 (9 processes) → z01
│   │   └── Same recursive structure as Group 0.0
│   │
│   └── Group 0.2 (9 processes) → z02
│       └── Same recursive structure as Group 0.0
│
├── Group 1 (27 processes) → z1
│   ├── Group 1.0 (9 processes) → z10
│   │   └── Same recursive structure
│   ├── Group 1.1 (9 processes) → z11
│   │   └── Same recursive structure
│   └── Group 1.2 (9 processes) → z12
│       └── Same recursive structure
│
└── Group 2 (27 processes) → z2
    ├── Group 2.0 (9 processes) → z20
    │   └── Same recursive structure
    ├── Group 2.1 (9 processes) → z21
    │   └── Same recursive structure
    └── Group 2.2 (9 processes) → z22
        └── Same recursive structure
```

## Process group sizes at each level

| Level | Processes per communicator | Number of communicators |
|---|---:|---:|
| Initial | 81 | 1 |
| First split | 27 | 3 |
| Second split | 9 | 9 |
| Third split | 3 | 27 |
| Fourth split | 1 | 81 |

At every split, each communicator divides its processes into three groups and recursively calls `recursiveMPIMultiply()`.

**The recursion stops when either:**
- The communicator has fewer than 3 processes.
- The polynomial reaches the threshold of 32 coefficients.

The diagram shows the maximum process-driven depth. The polynomial threshold can stop recursion earlier.