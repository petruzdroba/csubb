package org.example;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class HamiltonianSequential {

    public static List<Integer> solve(
            DirectedGraph graph,
            int start,
            int curr,
            int step,
            List<Integer> path,
            boolean[] visited,
            AtomicBoolean found
    ) {
        if (found.get()) return new ArrayList<>();

        for (int next : graph.getNeighbors(curr)) {
            if (!visited[next]) {

                visited[next] = true;
                path.set(step, next);

                if (step == graph.getNumVertices() - 1) {

                    if (graph.hasEdge(next, start)
                            && found.compareAndSet(false, true)) {
                        return new ArrayList<>(path);
                    }

                } else {

                    List<Integer> result = solve(
                            graph, start, next, step + 1,
                            path, visited, found
                    );

                    if (!result.isEmpty()) return result;
                }

                visited[next] = false;
            }
        }

        return new ArrayList<>();
    }

    public static List<Integer> runSequential(
            DirectedGraph graph,
            int start
    ) {
        List<Integer> path = new ArrayList<>();

        for (int i = 0; i < graph.getNumVertices(); i++) {
            path.add(0);
        }

        boolean[] visited = new boolean[graph.getNumVertices()];
        AtomicBoolean found = new AtomicBoolean(false);

        path.set(0, start);
        visited[start] = true;

        return solve(
                graph, start, start, 1,
                path, visited, found
        );
    }
}