package stage1.explore;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import lab3.Schedule;
import stage1.data.Flights;

public final class LayoutBench {
    record FlightRecord(int departure, int arrival, int from, int to, int price) {
    }

    public static void main(String[] args) throws Exception {
        String variant = args[0];
        boolean shuffled = args[1].equals("random");
        Path file = Path.of(args.length > 2 ? args[2] : "../data/schedule.bin");
        Schedule schedule = Schedule.open(file);
        int flightCount = schedule.nFlights;
        int[] order = new int[flightCount];
        for (int i = 0; i < flightCount; i++) {
            order[i] = i;
        }
        Random random = new Random(1);
        for (int i = flightCount - 1; shuffled && i > 0; i--) {
            int j = random.nextInt(i + 1);
            int swap = order[i];
            order[i] = order[j];
            order[j] = swap;
        }
        long startNanos = System.nanoTime();
        Pass pass = switch (variant) {
            case "schedule" -> () -> {
                long sum = 0;
                for (int flight : order) {
                    sum += schedule.arr(flight) - schedule.dep(flight) + schedule.to(flight);
                }
                return sum;
            };
            case "arrays" -> {
                Flights flights = Flights.load(file);
                yield () -> {
                    long sum = 0;
                    for (int flight : order) {
                        sum += flights.arrival[flight] - flights.departure[flight] + flights.to[flight];
                    }
                    return sum;
                };
            }
            case "packed" -> {
                int[] packed = new int[flightCount * 5];
                for (int flight = 0; flight < flightCount; flight++) {
                    packed[flight * 5] = schedule.dep(flight);
                    packed[flight * 5 + 1] = schedule.arr(flight);
                    packed[flight * 5 + 2] = schedule.from(flight);
                    packed[flight * 5 + 3] = schedule.to(flight);
                    packed[flight * 5 + 4] = schedule.price(flight);
                }
                yield () -> {
                    long sum = 0;
                    for (int flight : order) {
                        int base = flight * 5;
                        sum += packed[base + 1] - packed[base] + packed[base + 3];
                    }
                    return sum;
                };
            }
            case "records" -> {
                FlightRecord[] records = new FlightRecord[flightCount];
                for (int flight = 0; flight < flightCount; flight++) {
                    records[flight] = new FlightRecord(schedule.dep(flight), schedule.arr(flight), schedule.from(flight),
                            schedule.to(flight), schedule.price(flight));
                }
                yield () -> {
                    long sum = 0;
                    for (int flight : order) {
                        FlightRecord record = records[flight];
                        sum += record.arrival() - record.departure() + record.to();
                    }
                    return sum;
                };
            }
            default -> throw new IllegalArgumentException(variant);
        };
        long prepareMs = (System.nanoTime() - startNanos) / 1_000_000;
        long checksum = 0;
        for (int warmup = 0; warmup < 5; warmup++) {
            checksum = pass.run();
        }
        long[] us = new long[7];
        for (int run = 0; run < us.length; run++) {
            long runStartNanos = System.nanoTime();
            checksum = pass.run();
            us[run] = (System.nanoTime() - runStartNanos) / 1_000;
        }
        Arrays.sort(us);
        Runtime runtime = Runtime.getRuntime();
        System.gc();
        long heapMb = (runtime.totalMemory() - runtime.freeMemory()) >> 20;
        System.out.printf("%-8s %-10s prepare %4d ms, pass median %6d us (min %d, max %d), heap %d MB, check %d%n",
                variant, args[1], prepareMs, us[us.length / 2], us[0], us[us.length - 1], heapMb, checksum);
    }

    interface Pass {
        long run();
    }
}
