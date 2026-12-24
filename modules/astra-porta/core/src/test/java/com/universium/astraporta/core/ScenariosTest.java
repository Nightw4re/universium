package com.universium.astraporta.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.core.address.Puzzle;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.core.connection.Reservations;
import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.core.energy.EnergyBuffer;
import com.universium.astraporta.core.energy.Meter;
import com.universium.astraporta.core.geometry.Cell;
import com.universium.astraporta.core.geometry.GateScanner;
import com.universium.astraporta.core.geometry.Passage;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.core.geometry.Vec;
import com.universium.astraporta.core.security.Access;
import com.universium.astraporta.core.security.RateLimit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The scenarios that the Rust port has to pass as well. */
class ScenariosTest {
    private static final GateScanner.Limits LIMITS = new GateScanner.Limits(32, 1024, 256);

    @Test
    void sharedScenarios() throws IOException {
        Path file = Path.of("").toAbsolutePath();
        while (!Files.exists(file.resolve("scenarios/rules.txt"))) {
            file = file.getParent();
        }
        int read = 0;
        for (String line : Files.readAllLines(file.resolve("scenarios/rules.txt"))) {
            if (!line.startsWith("#") && !line.isBlank()) {
                run(line, line.split("\\|"));
                read++;
            }
        }
        assertTrue(read > 40, "read " + read);
    }

    private static Map<Pos, Cell> drawing(String text) {
        String[] rows = text.split("/");
        Map<Pos, Cell> world = new HashMap<>();
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                Cell cell = switch (rows[row].charAt(column)) {
                    case 'C' -> Cell.CORE;
                    case 'N' -> Cell.NODE;
                    case 'F' -> Cell.FRAME;
                    case 'I' -> Cell.INTERFACE;
                    case 'X' -> Cell.FOREIGN;
                    default -> Cell.EMPTY;
                };
                world.put(new Pos(column, rows.length - 1 - row, 0), cell);
            }
        }
        return world;
    }

    private static ScanResult scan(String text) {
        Map<Pos, Cell> world = drawing(text);
        Pos core = world.entrySet().stream().filter(e -> e.getValue() == Cell.CORE).findFirst().orElseThrow().getKey();
        return GateScanner.scan(p -> world.getOrDefault(p, Cell.EMPTY), core, LIMITS);
    }

    private static Vec vec(String text) {
        String[] n = text.split(",");
        return new Vec(Double.parseDouble(n[0]), Double.parseDouble(n[1]), Double.parseDouble(n[2]));
    }

    private static Costs.Point point(String text) {
        String[] n = text.split(",");
        return new Costs.Point(n[0], Double.parseDouble(n[1]), Double.parseDouble(n[2]), Double.parseDouble(n[3]));
    }

    private static void run(String line, String[] p) {
        switch (p[0]) {
            case "address" -> assertEquals(p[2], Addresses.parse(p[1]).orElse("-"), line);
            case "split" -> assertEquals(p[3], Addresses.split(p[1], Integer.parseInt(p[2])).stream()
                    .map(Addresses.Fragment::text).collect(Collectors.joining(",")), line);
            case "puzzle" -> assertEquals(p[3], Puzzle.conceal(p[1], p[2]), line);
            case "scan" -> {
                ScanResult result = scan(p[1]);
                assertEquals(p[2], result.status().name(), line);
                if (!p[3].equals("-")) {
                    assertEquals(Integer.parseInt(p[3]), result.shape().area(), line);
                }
                if (!p[4].equals("-")) {
                    assertEquals(Integer.parseInt(p[4]), result.shape().blocks().size(), line);
                }
            }
            case "cost_same" -> assertEquals(Long.parseLong(p[4]), Costs.DEFAULT.sameDimension(
                    Double.parseDouble(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])), line);
            case "cost_between" -> assertEquals(Long.parseLong(p[5]), Costs.DEFAULT.betweenDimensions(point(p[1]),
                    point(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])), line);
            case "upkeep" -> assertEquals(Long.parseLong(p[2]),
                    Costs.DEFAULT.upkeepPerSecond(Long.parseLong(p[1])), line);
            case "meter" -> {
                Meter meter = new Meter();
                long total = 0;
                for (int i = 0; i < Integer.parseInt(p[4]); i++) {
                    total += meter.step(Long.parseLong(p[1]), Long.parseLong(p[2]), Long.parseLong(p[3]));
                }
                assertEquals(Long.parseLong(p[5]), total, line);
            }
            case "energy" -> {
                EnergyBuffer buffer = new EnergyBuffer(Long.parseLong(p[1]));
                for (String step : p[2].split(",")) {
                    String[] op = step.split(":");
                    long n = Long.parseLong(op[1]);
                    switch (op[0]) {
                        case "add" -> buffer.add(n);
                        case "take" -> buffer.take(n);
                        default -> buffer.resize(n);
                    }
                }
                assertEquals(Long.parseLong(p[3]), buffer.amount(), line);
            }
            case "reserve" -> {
                Reservations reservations = new Reservations();
                for (String step : p[1].split(",")) {
                    String[] op = step.split(":");
                    switch (op[0]) {
                        case "dial" -> reservations.dial(id(op[1]));
                        case "connect" -> reservations.connect(id(op[1]), id(op[2]));
                        default -> reservations.release(id(op[1]));
                    }
                }
                assertEquals(Integer.parseInt(p[2]), reservations.size(), line);
            }
            case "link" -> {
                Link.CloseReason reason = new Link(0).expired(Long.parseLong(p[1]), Long.parseLong(p[2]),
                        Long.parseLong(p[3]));
                assertEquals(p[4], reason == null ? "-" : reason.name(), line);
            }
            case "access" -> {
                Access access = new Access();
                UUID owner = id("1");
                UUID stranger = id("2");
                if (!p[1].equals("none")) {
                    access.owner(owner);
                }
                access.open(p[1].equals("open"));
                if (p[1].startsWith("member:")) {
                    access.grant(stranger, EnumSet.of(Access.Permission.valueOf(p[1].substring(7))));
                }
                assertEquals(p[4].equals("yes"), access.may(p[2].equals("owner") ? owner : stranger,
                        Access.Permission.valueOf(p[3].toUpperCase(Locale.ROOT))), line);
            }
            case "rate" -> {
                RateLimit limit = new RateLimit(Integer.parseInt(p[1]), Long.parseLong(p[2]));
                StringBuilder passed = new StringBuilder();
                for (String tick : p[3].split(",")) {
                    passed.append(limit.allow(id("1"), Long.parseLong(tick)) ? '1' : '0');
                }
                assertEquals(p[4], passed.toString(), line);
            }
            case "cross" -> assertEquals(p[4], Passage.crossing(scan(p[1]).shape(), vec(p[2]), vec(p[3]))
                    .map(c -> Integer.toString(c.sign())).orElse("-"), line);
            case "exit" -> assertEquals(p[7], Passage.exit(scan(p[1]).shape(), Integer.parseInt(p[2]),
                    new Passage.Relative(Double.parseDouble(p[3]), Double.parseDouble(p[4])),
                    Double.parseDouble(p[5]), Double.parseDouble(p[6]), feet -> true)
                    .map(v -> String.format(Locale.ROOT, "%.3f,%.3f,%.3f", v.x(), v.y(), v.z())).orElse("-"), line);
            default -> throw new IllegalArgumentException(line);
        }
    }

    private static UUID id(String number) {
        return new UUID(0, Long.parseLong(number));
    }
}
