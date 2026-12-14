
package org.example;

import java.util.List;

public class Main {

    public static void main(String[] args) {

        int vertices = 18;
        int threads = 8;
        String graphType = "with";
        long seed = 12345;
        String mode = "par";

        if (args.length > 0) {
            if (args[0].equals("seq") || args[0].equals("par")) {
                mode = args[0];
            } else {
                vertices = Integer.parseInt(args[0]);
            }
        }

        if (args.length > 1) threads = Integer.parseInt(args[1]);
        if (args.length > 2) graphType = args[2];
        if (args.length > 3) seed = Long.parseLong(args[3]);
        if (args.length > 4) mode = args[4];


        DirectedGraph graph = new DirectedGraph(vertices);

        if (graphType.equals("with")) {
            graph.generateWithCycle(seed);
        } else {
            graph.generateWithoutCycle(seed);
        }

        long start = System.nanoTime();

        List<Integer> result;

        if (mode.equals("seq")) {
            result = HamiltonianSequential.runSequential(graph, 0);
        } else {
            result = HamiltonianParallel.runParallel(graph, 0, threads);
        }

        long end = System.nanoTime();

        double elapsedMs = (end - start) / 1_000_000.0;

        System.out.printf("%.6f%n", elapsedMs);
    }
}
