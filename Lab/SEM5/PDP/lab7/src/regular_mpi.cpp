#include <vector>
#include <mpi.h>

#include <algorithm>

using namespace std;

vector<int> regularMPIMultiply(const vector<int>& a, const vector<int>& b) {
    int rank, size;

    MPI_Comm_rank(MPI_COMM_WORLD, &rank); // gets the rank of the Process
    MPI_Comm_size(MPI_COMM_WORLD, &size); // nr of total proceses

    int n = (int)a.size();
    int m = (int)b.size();

    // broadcast the polynomial sizes to each process
    MPI_Bcast(&n, 1, MPI_INT, 0, MPI_COMM_WORLD); 
    MPI_Bcast(&m, 1, MPI_INT, 0, MPI_COMM_WORLD);

    vector<int> A(n);
    vector<int> B(m);

    if (rank == 0) {
        A = a;
        B = b;
    }

    // broadcast both input polynomials
    MPI_Bcast(A.data(), n, MPI_INT, 0, MPI_COMM_WORLD);
    MPI_Bcast(B.data(), m, MPI_INT, 0, MPI_COMM_WORLD);

    // calc. which process gets what coeff.
    int resultSize = n + m - 1;

    int base = resultSize / size;
    int remainder = resultSize % size;

    int localSize = base + (rank < remainder ? 1 : 0);
    int start = rank * base + min(rank, remainder);

    vector<int> localResult(localSize, 0);

    for (int k = start; k < start + localSize; k++) {
        for (int i = 0; i < n; i++) {
            int j = k - i;

            if (j >= 0 && j < m) {
                localResult[k - start] += A[i] * B[j];
            }
        }
    }

    // how much data to gather and where to put
    vector<int> counts(size);
    vector<int> displacements(size);

    for (int i = 0; i < size; i++) {
        counts[i] = base + (i < remainder ? 1 : 0);
        displacements[i] = i * base + min(i, remainder);
    }

    vector<int> result;

    if (rank == 0)
        result.resize(resultSize);

    // gather all partial results from all processes in one vector in process 0
    MPI_Gatherv(
        localResult.data(),
        localSize,
        MPI_INT,
        rank == 0 ? result.data() : nullptr,
        counts.data(),
        displacements.data(),
        MPI_INT,
        0,
        MPI_COMM_WORLD
    );

    return result;
}