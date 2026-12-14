#include <vector>
#include <algorithm>
#include <mpi.h>
#include "algorithms.hpp"

using namespace std;

#define THRESHOLD 32

namespace {

vector<int> add(const vector<int>& a, const vector<int>& b) {
    vector<int> result(max(a.size(), b.size()), 0);

    for (size_t i = 0; i < a.size(); i++)
        result[i] += a[i];

    for (size_t i = 0; i < b.size(); i++)
        result[i] += b[i];

    while (!result.empty() && result.back() == 0)
        result.pop_back();

    return result;
}

vector<int> subtract(const vector<int>& a, const vector<int>& b) {
    vector<int> result(max(a.size(), b.size()), 0);

    for (size_t i = 0; i < a.size(); i++)
        result[i] += a[i];

    for (size_t i = 0; i < b.size(); i++)
        result[i] -= b[i];

    while (!result.empty() && result.back() == 0)
        result.pop_back();

    return result;
}

void addTo(vector<int>& result, const vector<int>& value, size_t offset) {
    for (size_t i = 0; i < value.size(); i++)
        result[i + offset] += value[i];
}

vector<int> recursiveMPIMultiply(
    const vector<int>& a,
    const vector<int>& b,
    MPI_Comm comm
) {
    int rank, size;

    // get rank of the cur proces, and the size
    MPI_Comm_rank(comm, &rank);
    MPI_Comm_size(comm, &size);

    int n = 0;
    int m = 0;

    if (rank == 0) {
        n = static_cast<int>(a.size());
        m = static_cast<int>(b.size());
    }

    // send poly sizes to all porcesses
    MPI_Bcast(&n, 1, MPI_INT, 0, comm);
    MPI_Bcast(&m, 1, MPI_INT, 0, comm);

    if (n == 0 || m == 0)
        return {};

    vector<int> A(n);
    vector<int> B(m);

    if (rank == 0) {
        A = a;
        B = b;
    }

    // then send input data to all processes
    MPI_Bcast(A.data(), n, MPI_INT, 0, comm);
    MPI_Bcast(B.data(), m, MPI_INT, 0, comm);

    if (min(n, m) <= THRESHOLD) {
        if (rank == 0)
            return regularMultiply(A, B);

        return {};
    }

    // With fewer than three processes, process 0 does all three.
    if (size < 3) {
        if (rank == 0)
            return karatsubaMultiply(A, B);

        return {};
    }

    size_t half = max(n, m) / 2;

    // upper lower split
    size_t aSplit = min(A.size(), half);
    size_t bSplit = min(B.size(), half);

    vector<int> a0(A.begin(), A.begin() + aSplit);
    vector<int> a1(A.begin() + aSplit, A.end());

    vector<int> b0(B.begin(), B.begin() + bSplit);
    vector<int> b1(B.begin() + bSplit, B.end());

    vector<int> z0;
    vector<int> z1;
    vector<int> z2;

    // Divide the current processes into three groups.
    int base = size / 3;
    int remainder = size % 3;

    int groupStarts[3]; // the first rank of each group
    int groupSizes[3];

    for (int i = 0; i < 3; i++) {
        groupSizes[i] = base + (i < remainder ? 1 : 0);
        groupStarts[i] = i * base + min(i, remainder);
    }

    int groupId = 0;

    // determine which group each process belongs to
    for (int i = 0; i < 3; i++) {
        if (rank >= groupStarts[i] &&
            rank < groupStarts[i] + groupSizes[i]) {
            groupId = i;
            break;
        }
    }

    // Each group recursively computes one multiplication.
    MPI_Comm childComm;
    MPI_Comm_split(comm, groupId, rank, &childComm); // create a new commmunicator for each group

    vector<int> localResult;

    // recursively calc the 3 mul
    if (groupId == 0)
        localResult = recursiveMPIMultiply(a0, b0, childComm);
    else if (groupId == 1)
        localResult = recursiveMPIMultiply(
            add(a0, a1), add(b0, b1), childComm
        );
    else
        localResult = recursiveMPIMultiply(a1, b1, childComm);

    MPI_Comm_free(&childComm);

    int localSize = static_cast<int>(localResult.size());

    if (rank != groupStarts[groupId])
        localSize = 0;

    vector<int> resultSizes;

    if (rank == 0)
        resultSizes.resize(size);

    MPI_Gather(
        &localSize, 1, MPI_INT,
        rank == 0 ? resultSizes.data() : nullptr,
        1, MPI_INT,
        0, comm
    );

    vector<int> displacements;
    vector<int> gatheredResults;

    if (rank == 0) {
        displacements.resize(size);

        int totalSize = 0;

        for (int i = 0; i < size; i++) {
            displacements[i] = totalSize;
            totalSize += resultSizes[i];
        }

        gatheredResults.resize(totalSize);
    }

    MPI_Gatherv(
        localResult.data(), localSize, MPI_INT,
        rank == 0 ? gatheredResults.data() : nullptr,
        rank == 0 ? resultSizes.data() : nullptr,
        rank == 0 ? displacements.data() : nullptr,
        MPI_INT,
        0, comm
    );

    if (rank == 0) {
        // Extract the three results from their group roots.
        auto extractResult = [&](int process) {
            int resultSize = resultSizes[process];
            int start = displacements[process];

            return vector<int>(
                gatheredResults.begin() + start,
                gatheredResults.begin() + start + resultSize
            );
        };

        z0 = extractResult(groupStarts[0]);
        z1 = extractResult(groupStarts[1]);
        z2 = extractResult(groupStarts[2]);

        // z1 = (a0 + a1)(b0 + b1) - z0 - z2
        z1 = subtract(subtract(z1, z0), z2);

        vector<int> result(n + m - 1, 0);

        addTo(result, z0, 0);
        addTo(result, z1, half);
        addTo(result, z2, 2 * half);

        while (!result.empty() && result.back() == 0)
            result.pop_back();

        return result;
    }

    return {};
}

} // anon namespace

vector<int> karatsubaMPIMultiply(const vector<int>& a, const vector<int>& b) {
    return recursiveMPIMultiply(a, b, MPI_COMM_WORLD);
}
