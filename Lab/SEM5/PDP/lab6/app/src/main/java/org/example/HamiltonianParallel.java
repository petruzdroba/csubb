package org.example;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class HamiltonianParallel {

    static class SolveTask extends RecursiveTask<List<Integer>> {

        private final DirectedGraph graph;
        private final int start;
        private final int curr;
        private final int step;
        private final List<Integer> path;
        private final boolean[] visited;
        private final int threadsNo;
        private final AtomicBoolean found;

        public SolveTask(
                DirectedGraph graph,
                int start,
                int curr,
                int step,
                List<Integer> path,
                boolean[] visited,
                int threadsNo,
                AtomicBoolean found) {
            this.graph = graph;
            this.start = start;
            this.curr = curr;
            this.step = step;
            this.path = path;
            this.visited = visited;
            this.threadsNo = threadsNo;
            this.found = found;
        }

        @Override
        protected List<Integer> compute() {

            if (found.get())
                return new ArrayList<>();

            List<Integer> unvisited = new ArrayList<>();

            for (int n : graph.getNeighbors(curr)) {
                if (!visited[n]) {
                    unvisited.add(n);
                }
            }

            if (unvisited.isEmpty())
                return new ArrayList<>();

            int m = unvisited.size();

            // Case A: no thread budget left or single choice
            if (threadsNo <= 1 || m == 1) {

                List<Integer> localPath = new ArrayList<>(path);
                boolean[] localVisited = visited.clone();

                return HamiltonianSequential.solve(
                        graph, start, curr, step,
                        localPath, localVisited, found);
            }

            // Case B: more (or equal) threads than unvisited neighbors
            if (threadsNo >= m) {

                int chunk = threadsNo / m;
                int rest = threadsNo % m;

                List<SolveTask> futures = new ArrayList<>();
                List<Integer> finalResult = new ArrayList<>();

                for (int i = 0; i < m; i++) {

                    int allocatedThreads = chunk + (i < rest ? 1 : 0);

                    List<Integer> nextPath = new ArrayList<>(path);
                    boolean[] nextVisited = visited.clone();

                    int next = unvisited.get(i);

                    nextPath.set(step, next);
                    nextVisited[next] = true;

                    SolveTask task = new SolveTask(
                            graph, start, next, step + 1,
                            nextPath, nextVisited,
                            allocatedThreads, found);

                    if (i < m - 1) {
                        task.fork();
                        futures.add(task);
                    } else {
                        finalResult = task.compute();
                    }
                }

                for (SolveTask task : futures) {
                    List<Integer> result = task.join();

                    if (!result.isEmpty()) {
                        finalResult = result;
                    }
                }

                return finalResult;
            }

            // Case C: fewer threads than unvisited neighbors
            // (1 < threadsNo < m)

            int chunk = m / threadsNo;
            int rest = m % threadsNo;

            List<ChunkTask> futures = new ArrayList<>();

            for (int t = 0; t < threadsNo; t++) {

                int startIndex = t * chunk + Math.min(t, rest);
                int endIndex = startIndex + chunk + (t < rest ? 1 : 0);

                ChunkTask task = new ChunkTask(
                        graph, start, step,
                        path, visited, unvisited,
                        startIndex, endIndex, found);

                task.fork();
                futures.add(task);
            }

            for (ChunkTask task : futures) {
                List<Integer> result = task.join();

                if (!result.isEmpty()) {
                    return result;
                }
            }

            return new ArrayList<>();
        }
    }

    // Case C: one task processes a chunk of neighbors sequentially
    static class ChunkTask extends RecursiveTask<List<Integer>> {

        private final DirectedGraph graph;
        private final int start;
        private final int step;
        private final List<Integer> path;
        private final boolean[] visited;
        private final List<Integer> unvisited;
        private final int startIndex;
        private final int endIndex;
        private final AtomicBoolean found;

        public ChunkTask(
                DirectedGraph graph,
                int start,
                int step,
                List<Integer> path,
                boolean[] visited,
                List<Integer> unvisited,
                int startIndex,
                int endIndex,
                AtomicBoolean found) {
            this.graph = graph;
            this.start = start;
            this.step = step;
            this.path = path;
            this.visited = visited;
            this.unvisited = unvisited;
            this.startIndex = startIndex;
            this.endIndex = endIndex;
            this.found = found;
        }

        @Override
        protected List<Integer> compute() {

            List<Integer> localPath = new ArrayList<>(path);
            boolean[] localVisited = visited.clone();

            for (int k = startIndex; k < endIndex; k++) {

                if (found.get())
                    break;

                int next = unvisited.get(k);

                localVisited[next] = true;
                localPath.set(step, next);

                List<Integer> result = HamiltonianSequential.solve(
                        graph, start, next, step + 1,
                        localPath, localVisited, found);

                if (!result.isEmpty()) {
                    return result;
                }

                localVisited[next] = false;
            }

            return new ArrayList<>();
        }
    }

    public static List<Integer> runParallel(
            DirectedGraph graph,
            int start,
            int threadsNo) {
        List<Integer> path = new ArrayList<>();

        for (int i = 0; i < graph.getNumVertices(); i++) {
            path.add(0);
        }

        boolean[] visited = new boolean[graph.getNumVertices()];
        AtomicBoolean found = new AtomicBoolean(false);

        path.set(0, start);
        visited[start] = true;

        try (ForkJoinPool pool = new ForkJoinPool(threadsNo)) {
            return pool.invoke(
                    new SolveTask(
                            graph, start, start, 1,
                            path, visited, threadsNo, found));
        }
    }
}