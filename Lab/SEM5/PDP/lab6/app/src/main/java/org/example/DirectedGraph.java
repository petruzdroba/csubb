package org.example;

import java.util.*;

public class DirectedGraph {
    private final int numVertices;
    private final List<List<Integer>> adj;
    private final boolean[][] hasEdge;
    private final int[] inDegree;
    private final int[] outDegree;

    private void addEdge(int u, int v) {
        if (u != v && !hasEdge[u][v]) {
            hasEdge[u][v] = true;
            adj.get(u).add(v);
            outDegree[u]++;
            inDegree[v]++;
        }
    }

    public List<Integer> getNeighbors(int u) {
        return adj.get(u);
    }

    public DirectedGraph(int numVertices) {
        this.numVertices = numVertices;
        adj = new ArrayList<>();
        hasEdge = new boolean[numVertices][numVertices];
        inDegree = new int[numVertices];
        outDegree = new int[numVertices];

        for (int i = 0; i < numVertices; i++) {
            adj.add(new ArrayList<>());
        }
    }

    public int getNumVertices() {
        return numVertices;
    }

    public boolean hasEdge(int u, int v) {
        return hasEdge[u][v];
    }

    public void generateWithCycle(Long seed) {
        Random random = new Random(seed);

        // Create hidden Hamiltonian cycle
        List<Integer> order = new ArrayList<>();

        for (int i = 0; i < numVertices; i++) {
            order.add(i);
        }

        Collections.shuffle(order, random);

        for (int i = 0; i < numVertices; i++) {
            addEdge(order.get(i), order.get((i + 1) % numVertices));
        }

        // Ghouila-Houri theorem
        int minDegree = (numVertices + 1) / 2;

        for (int i = 0; i < numVertices; i++) {
            for (int j = 0; j < numVertices; j++) {
                if (i != j && random.nextDouble() < 0.6) {
                    addEdge(i, j);
                }
            }
        }

        // Validate degrees
        for (int i = 0; i < numVertices; i++) {
            while (inDegree[i] < minDegree) {
                addEdge(random.nextInt(numVertices), i);
            }
        }

        for (int i = 0; i < numVertices; i++) {
            while (outDegree[i] < minDegree) {
                addEdge(i, random.nextInt(numVertices));
            }
        }

        // Shuffle adjacency lists
        for (int i = 0; i < numVertices; i++) {
            Collections.shuffle(adj.get(i), random);
        }
    }

    public void generateWithoutCycle(Long seed) {
        Random random = new Random(seed);

        // Separate nodes into 2 unequal sets
        List<Integer> order = new ArrayList<>();

        for (int i = 0; i < numVertices; i++) {
            order.add(i);
        }

        Collections.shuffle(order, random);

        boolean[] inSetA = new boolean[numVertices];
        int sizeA = (numVertices / 2) + 1;

        for (int i = 0; i < sizeA; i++) {
            inSetA[order.get(i)] = true;
        }

        // Add only A -> B or B -> A
        for (int i = 0; i < numVertices; i++) {
            for (int j = 0; j < numVertices; j++) {
                if (inSetA[i] != inSetA[j] && random.nextDouble() < 0.75) {
                    addEdge(i, j);
                }
            }
        }
    }
}