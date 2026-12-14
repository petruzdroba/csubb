#include <algorithm>
#include <atomic>
#include <chrono>
#include <future>
#include <iostream>
#include <mutex>
#include <numeric>
#include <random>
#include <vector>
#include <iomanip>
#include <string>

using namespace std;

constexpr int NO_VERTICES = 18;
constexpr int NO_THREADS = 8;

class DirectedGraph {
private:
    int numVertices;
    vector<vector<int>> adj;
    vector<vector<bool>> hasEdge;
    vector<int> inDegree;
    vector<int> outDegree;

    void addEdge(int u, int v) {
        if (u != v && !hasEdge[u][v]) {
            hasEdge[u][v] = true;
            adj[u].push_back(v);
            outDegree[u]++;
            inDegree[v]++;
        }
    }

    const vector<int>& getNeighbors(int u) const {
        return adj[u];
    }

    static vector<int> solveSequential(
        const DirectedGraph& graph,
        int start,
        int curr,
        int step,
        vector<int>& path,
        vector<bool>& visited,
        atomic<bool>& found
    ) {
        if (found.load()) return {};

        for (int next : graph.getNeighbors(curr)) {
            if (!visited[next]) {
                visited[next] = true;
                path[step] = next;

                if (step == graph.numVertices - 1) {
                    bool expected = false;
                    if (graph.hasEdge[next][start] && found.compare_exchange_strong(expected, true)) {
                        return path;
                    }
                } else {
                    vector<int> result = solveSequential(graph, start, next, step + 1, path, visited, found);
                    if (!result.empty()) return result;
                }

                visited[next] = false;
            }
        }

        return {};
    }

    static void solveParallel(
        const DirectedGraph& graph,
        int start,
        int curr,
        int step,
        const vector<int>& path,
        const vector<bool>& visited,
        int threadsNo,
        atomic<bool>& found,
        vector<int>& solution,
        mutex& solMutex
    ) {
        if (found.load()) return;

        vector<int> unvisited;
        for (int n : graph.getNeighbors(curr)) {
            if (!visited[n]) {
                unvisited.push_back(n);
            }
        }

        if (unvisited.empty()) return;

        int m = static_cast<int>(unvisited.size());

        // Case A: no thread budget left or single choice
        if (threadsNo <= 1 || m == 1) {
            vector<int> localPath = path;
            vector<bool> localVisited = visited;
            vector<int> result = solveSequential(graph, start, curr, step, localPath, localVisited, found);
            if (!result.empty()) {
                lock_guard<mutex> lock(solMutex);
                solution = move(result);
            }
            return;
        }

        // Case B: more (or equal) threads than unvisited neighbors
        if (threadsNo >= m) {
            int chunk = threadsNo / m;
            int rest = threadsNo % m;
            vector<future<void>> futures;
            futures.reserve(m - 1);

            for (int i = 0; i < m; i++) {
                int allocatedThreads = chunk + (i < rest ? 1 : 0);
                vector<int> nextPath = path;
                vector<bool> nextVisited = visited;
                int next = unvisited[i];

                nextPath[step] = next;
                nextVisited[next] = true;

                // Launch async tasks for all except the last neighbor
                if (i < m - 1) {
                    futures.push_back(async(
                        launch::async,
                        [&graph, start, next, step,
                         nextPath = move(nextPath),
                         nextVisited = move(nextVisited),
                         allocatedThreads, &found, &solution, &solMutex]() {
                            solveParallel(graph, start, next, step + 1, nextPath, nextVisited,
                                          allocatedThreads, found, solution, solMutex);
                        }
                    ));
                } else {
                    solveParallel(graph, start, next, step + 1, nextPath, nextVisited,
                                  allocatedThreads, found, solution, solMutex);
                }
            }

            for (auto& f : futures) {
                f.get();
            }
            return;
        }

        // Case C: fewer threads than unvisited neighbors (1 < threadsNo < m)
        if (1 < threadsNo && threadsNo < m) {
            int chunk = m / threadsNo;
            int rest = m % threadsNo;
            vector<future<void>> futures;
            futures.reserve(threadsNo);

            for (int t = 0; t < threadsNo; t++) {
                int startIndex = t * chunk + min(t, rest);
                int endIndex = startIndex + chunk + (t < rest ? 1 : 0);

                futures.push_back(async(
                    launch::async,
                    [&graph, start, step, &path, &visited, &unvisited,
                     startIndex, endIndex, &found, &solution, &solMutex]() {
                        vector<int> localPath = path;
                        vector<bool> localVisited = visited;

                        for (int k = startIndex; k < endIndex; k++) {
                            if (found.load()) break;

                            int next = unvisited[k];
                            localVisited[next] = true;
                            localPath[step] = next;

                            vector<int> result = solveSequential(
                                graph, start, next, step + 1, localPath, localVisited, found
                            );
                            if (!result.empty()) {
                                lock_guard<mutex> lock(solMutex);
                                solution = move(result);
                                break;
                            }

                            localVisited[next] = false;
                        }
                    }
                ));
            }

            for (auto& f : futures) {
                f.get();
            }
        }
    }

public:
    explicit DirectedGraph(int numVertices)
        : numVertices(numVertices),
          adj(numVertices),
          hasEdge(numVertices, vector<bool>(numVertices, false)),
          inDegree(numVertices, 0),
          outDegree(numVertices, 0) {}

    void generateWithCycle(unsigned int seed) {
        mt19937 rng(seed);

        // Create hidden Hamiltonian cycle
        vector<int> order(numVertices);
        iota(order.begin(), order.end(), 0);
        shuffle(order.begin(), order.end(), rng);

        for (int i = 0; i < numVertices; i++) {
            addEdge(order[i], order[(i + 1) % numVertices]);
        }

        // Ghouila-Houri theorem
        int minDegree = (numVertices + 1) / 2;
        uniform_real_distribution<double> probDist(0.0, 1.0);
        uniform_int_distribution<int> nodeDist(0, numVertices - 1);

        for (int i = 0; i < numVertices; i++) {
            for (int j = 0; j < numVertices; j++) {
                if (i != j && probDist(rng) < 0.6) {
                    addEdge(i, j);
                }
            }
        }

        // Validate degrees
        for (int i = 0; i < numVertices; i++) {
            while (inDegree[i] < minDegree) {
                addEdge(nodeDist(rng), i);
            }
        }

        for (int i = 0; i < numVertices; i++) {
            while (outDegree[i] < minDegree) {
                addEdge(i, nodeDist(rng));
            }
        }

        // Shuffle adjacency lists
        for (int i = 0; i < numVertices; i++) {
            shuffle(adj[i].begin(), adj[i].end(), rng);
        }
    }

    void generateWithoutCycle(unsigned int seed) {
        mt19937 rng(seed);

        // Separate nodes into 2 unequal sets
        vector<int> order(numVertices);
        iota(order.begin(), order.end(), 0);
        shuffle(order.begin(), order.end(), rng);

        vector<bool> inSetA(numVertices, false);
        int sizeA = (numVertices / 2) + 1;

        for (int i = 0; i < sizeA; i++) {
            inSetA[order[i]] = true;
        }

        // Add only A -> B or B -> A
        uniform_real_distribution<double> probDist(0.0, 1.0);
        for (int i = 0; i < numVertices; i++) {
            for (int j = 0; j < numVertices; j++) {
                if (inSetA[i] != inSetA[j] && probDist(rng) < 0.75) {
                    addEdge(i, j);
                }
            }
        }
    }

    static vector<int> runSequential(const DirectedGraph& graph, int start) {
        vector<int> path(graph.numVertices, 0);
        vector<bool> visited(graph.numVertices, false);
        atomic<bool> found(false);

        path[0] = start;
        visited[start] = true;

        return solveSequential(graph, start, start, 1, path, visited, found);
    }

    static vector<int> runParallel(const DirectedGraph& graph, int start, int threadsNo) {
        vector<int> path(graph.numVertices, 0);
        vector<bool> visited(graph.numVertices, false);
        atomic<bool> found(false);
        vector<int> solution;
        mutex solMutex;

        path[0] = start;
        visited[start] = true;

        solveParallel(graph, start, start, 1, path, visited, threadsNo, found, solution, solMutex);
        return solution;
    }
};

void printCycle(const vector<int>& cycle) {
    if (cycle.empty()) {
        cout << "No Hamiltonian cycle found.\n";
        return;
    }
    cout << "[";
    for (size_t i = 0; i < cycle.size(); i++) {
        cout << cycle[i] << (i + 1 < cycle.size() ? ", " : "");
    }
    cout << "]\n";
}



int main(int argc, char* argv[]) {
    int vertices = 18;
    int threads = 8;
    std::string graphType = "with";
    unsigned int seed = 12345;
    std::string mode = "par";

    if (argc > 1) {
        if (argv[1] == std::string("seq") || argv[1] == std::string("par")) {
            mode = argv[1];
        } else {
            vertices = std::stoi(argv[1]);
        }
    }

    if (argc > 2) threads = std::stoi(argv[2]);
    if (argc > 3) graphType = argv[3];
    if (argc > 4) seed = static_cast<unsigned int>(std::stoul(argv[4]));
    if (argc > 5) mode = argv[5];

    if (vertices < 3 || threads < 1 ||
        (graphType != "with" && graphType != "without") ||
        (mode != "seq" && mode != "par")) {
        return 1;
    }

    DirectedGraph graph(vertices);

    if (graphType == "with") {
        graph.generateWithCycle(seed);
    } else {
        graph.generateWithoutCycle(seed);
    }

    auto start = std::chrono::steady_clock::now();

    if (mode == "seq") {
        DirectedGraph::runSequential(graph, 0);
    } else {
        DirectedGraph::runParallel(graph, 0, threads);
    }

    auto end = std::chrono::steady_clock::now();

    double elapsedMs =
        std::chrono::duration<double, std::milli>(end - start).count();

    std::cout << std::fixed << std::setprecision(6)
              << elapsedMs << '\n';

    return 0;
}



