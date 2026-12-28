package com.universium.astrafabrica.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The scenarios that the Rust port has to pass as well. */
class ScenariosTest {
    @Test
    void sharedScenarios() throws IOException {
        Path file = Path.of("").toAbsolutePath();
        while (!Files.exists(file.resolve("scenarios/rules.txt"))) {
            file = file.getParent();
        }
        List<String> wrong = new ArrayList<>();
        int read = 0;
        for (String line : Files.readAllLines(file.resolve("scenarios/rules.txt"))) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] sides = line.split(" = ");
            String actual = run(sides[0].split(" "));
            if (!actual.equals(sides[1])) {
                wrong.add(sides[0] + " = " + actual);
            }
            read++;
        }
        assertEquals("", String.join("\n", wrong));
        assertEquals(true, read > 50);
    }

    private static String run(String[] a) {
        return switch (a[0]) {
            case "tilt" -> number(Aim.tilt(Float.parseFloat(a[1])));
            case "turn" -> {
                double[] arm = numbers(a[1]);
                yield Arrays.stream(Aim.turn(arm[0], arm[1], arm[2], Float.parseFloat(a[2]), Float.parseFloat(a[3]),
                        Float.parseFloat(a[4]))).mapToObj(ScenariosTest::number).collect(Collectors.joining(","));
            }
            case "raised" -> "" + Charge.raised(whole(a[1]), whole(a[2]), (int) whole(a[3]));
            case "filled" -> "" + Charge.filled(whole(a[1]), whole(a[2]), whole(a[3]), whole(a[4]), whole(a[5]));
            case "tint" -> String.format("%06x", Charge.tint(whole(a[1]), whole(a[2])));
            case "surface" -> "" + Load.surface(Double.parseDouble(a[1]));
            case "passive" -> "" + Load.passive(whole(a[1]), (int) whole(a[2]), Double.parseDouble(a[3]));
            case "fireball" -> "" + Load.fireball((int) whole(a[1]), Double.parseDouble(a[2]));
            case "bullet" -> "" + Load.bullet(Double.parseDouble(a[1]));
            case "arrow" -> "" + Load.arrow(Double.parseDouble(a[1]));
            case "crossing" -> number(Barrier.crossing(ball(a[1]), list(a[2], ScenariosTest::ball), numbers(a[3]),
                    numbers(a[4]), Boolean.parseBoolean(a[5]), Boolean.parseBoolean(a[6])));
            case "entering" -> number(Barrier.entering(new HashSet<>(list(a[1], ScenariosTest::cell)), numbers(a[2]),
                    numbers(a[3]), numbers(a[4]), Boolean.parseBoolean(a[5]), Boolean.parseBoolean(a[6])));
            case "edges" -> joined(Edges.of(list(a[1], ScenariosTest::cell)).stream()
                    .map(e -> e.x() + "," + e.y() + "," + e.z() + "," + e.axis() + "," + e.length()));
            case "loose" -> {
                Set<Edges.Cell> held = new HashSet<>(list(a[2], ScenariosTest::cell));
                yield joined(Hanging.loose(new HashSet<>(list(a[1], ScenariosTest::cell)), held::contains).stream()
                        .sorted(Comparator.comparingInt(Edges.Cell::x).thenComparingInt(Edges.Cell::y)
                                .thenComparingInt(Edges.Cell::z))
                        .map(c -> c.x() + "," + c.y() + "," + c.z()));
            }
            case "sealed" -> {
                double[] at = numbers(a[1]);
                Set<Edges.Cell> open = new HashSet<>(list(a[3], ScenariosTest::cell));
                yield joined(Rooms.sealed((int) at[0], (int) at[1], (int) at[2], (int) whole(a[2]),
                                (x, y, z) -> open.contains(new Edges.Cell(x, y, z))).stream()
                        .map(c -> c.x() + "," + c.y() + "," + c.z()));
            }
            case "brakes" -> "" + Spin.brakes(whole(a[1]), (int) whole(a[2]));
            case "ends" -> "" + Spin.ends(whole(a[1]), (int) whole(a[2]));
            case "angle" -> number(Spin.angle(Double.parseDouble(a[1]), whole(a[2]), (int) whole(a[3])));
            case "turned" -> {
                Sweep.Cell at = Sweep.turned(flat(a[1]), (int) whole(a[2]));
                yield at.u() + "," + at.w();
            }
            case "path" -> joined(Sweep.path(flat(a[1]), (int) whole(a[2])).stream().map(c -> c.u() + "," + c.w()));
            case "torn" -> {
                Torn.Plan plan = Torn.plan(list(a[1], item -> {
                    String[] parts = item.split(":");
                    return new Torn.Place(whole(parts[0]), Torn.Found.valueOf(parts[1]));
                }));
                yield plan.moved() + ";" + joined(plan.change().stream().map(String::valueOf));
            }
            default -> throw new IllegalArgumentException(a[0]);
        };
    }

    private static <T> List<T> list(String text, Function<String, T> read) {
        return text.equals("-") ? List.of() : Arrays.stream(text.split(";")).map(read).toList();
    }

    private static String joined(java.util.stream.Stream<String> items) {
        String text = items.collect(Collectors.joining(";"));
        return text.isEmpty() ? "-" : text;
    }

    /** Six places, without the zeros behind: enough to tell answers apart, few enough to agree between languages. */
    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.6f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
        return text.equals("-0") ? "0" : text;
    }

    private static long whole(String text) {
        return Long.parseLong(text);
    }

    private static double[] numbers(String text) {
        return Arrays.stream(text.split(",")).mapToDouble(Double::parseDouble).toArray();
    }

    private static Edges.Cell cell(String text) {
        double[] n = numbers(text);
        return new Edges.Cell((int) n[0], (int) n[1], (int) n[2]);
    }

    private static Sweep.Cell flat(String text) {
        double[] n = numbers(text);
        return new Sweep.Cell((int) n[0], (int) n[1]);
    }

    private static Barrier.Ball ball(String text) {
        double[] n = numbers(text);
        return new Barrier.Ball(n[0], n[1], n[2], n[3]);
    }
}
