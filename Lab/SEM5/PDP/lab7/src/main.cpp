#include <iostream>
#include <vector>
#include <string>
#include <random>
#include <iomanip>
#include <mpi.h>

#include "algorithms.hpp"

using namespace std;

void printPolynomial(const vector<int>& p) {
    for (int i = 0; i < p.size(); i++) {
        if (i > 0)
            cout << " + ";

        cout << p[i];

        if (i > 0)
            cout << "x^" << i;
    }

    cout << '\n';
}

int main(int argc, char** argv) {
    MPI_Init(&argc, &argv);

    int rank;
    MPI_Comm_rank(MPI_COMM_WORLD, &rank);

    if (argc < 2) {
        if (rank == 0)
            cerr << "Usage: ./polynomial-mpi <algorithm> [size]\n";

        MPI_Finalize();
        return 1;
    }

    string algorithm = argv[1];
    int n = argc >= 3 ? stoi(argv[2]) : 3;

    if (n < 1) {
        if (rank == 0)
            cerr << "Polynomial size must be positive.\n";

        MPI_Finalize();
        return 1;
    }

    vector<int> a(n);
    vector<int> b(n);

    if (rank == 0) {
        mt19937 generator(12345);
        uniform_int_distribution<int> distribution(1, 10);

        for (int i = 0; i < n; i++) {
            a[i] = distribution(generator);
            b[i] = distribution(generator);
        }
    }

    vector<int> result;

    double start = MPI_Wtime();

    if (algorithm == "regular") {
        if (rank == 0)
            result = regularMultiply(a, b);
    }
    else if (algorithm == "karatsuba") {
        if (rank == 0)
            result = karatsubaMultiply(a, b);
    }
    else if (algorithm == "regular-mpi") {
        result = regularMPIMultiply(a, b);
    }
    else if (algorithm == "karatsuba-mpi") {
        result = karatsubaMPIMultiply(a, b);
    }
    else {
        if (rank == 0)
            cerr << "Unknown algorithm: " << algorithm << '\n';

        MPI_Finalize();
        return 1;
    }

    double end = MPI_Wtime();

    if (rank == 0) {
        cout << fixed << setprecision(3);

        cout << "\nAlgorithm: " << algorithm << '\n';
        cout << "Polynomial size: " << n << '\n';

        if (n <= 10) {
            cout << "\nA: ";
            printPolynomial(a);

            cout << "B: ";
            printPolynomial(b);

            cout << "Result: ";
            printPolynomial(result);
        }
        else {
            cout << "Result coefficients: " << result.size() << '\n';
        }

        cout << "\nExecution time: " << (end - start) * 1000.0 << " ms\n";
    }

    MPI_Finalize();
    return 0;
}