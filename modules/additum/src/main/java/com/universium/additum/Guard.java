package com.universium.additum;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Checks for data that may come from a server. Everything here treats its input as hostile.
 * No Minecraft classes, so it can be tested alone.
 */
final class Guard {
    static final int MAX_DEFINITION = 256 * 1024;
    private static final int MAX_DEPTH = 16;
    private static final Pattern FILE = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    /** Windows treats these as devices in every folder, with any extension. */
    private static final Pattern DEVICE = Pattern.compile("(?i)con|prn|aux|nul|com[0-9]|lpt[0-9]");
    private static final Pattern LANGUAGE = Pattern.compile("[a-z]{2,8}(_[a-z0-9]{1,8})?");
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1,48}");

    /** A plain file name with the expected extension, never a path. */
    static boolean fileName(String name, String extension) {
        if (name == null || !name.endsWith(extension)) return false;
        String stem = name.substring(0, name.length() - extension.length());
        return FILE.matcher(stem).matches() && !DEVICE.matcher(stem).matches();
    }

    static boolean language(String code) {
        return LANGUAGE.matcher(code).matches() && !DEVICE.matcher(code).matches();
    }

    static boolean id(String id) {
        return id != null && ID.matcher(id).matches() && !DEVICE.matcher(id).matches();
    }

    /** A JSON object of bounded size and depth, without nulls or numbers that are not finite. */
    static JsonObject json(byte[] bytes, int maxBytes) throws IOException {
        if (bytes.length > maxBytes) throw new IOException("JSON is too large");
        String text = new String(bytes, StandardCharsets.UTF_8);
        int depth = 0;
        boolean string = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (string) {
                if (c == '\\') i++;
                else if (c == '"') string = false;
            } else if (c == '"') {
                string = true;
            } else if (c == '{' || c == '[') {
                if (++depth > MAX_DEPTH) throw new IOException("JSON is nested too deeply");
            } else if (c == '}' || c == ']') {
                depth--;
            } else if (c == '\'' || c == '/' || c == '#') {
                // Gson would accept these leniently and the depth count above would not follow.
                throw new IOException("not strict JSON");
            }
        }
        try {
            JsonObject object = JsonParser.parseString(text).getAsJsonObject();
            sound(object);
            return object;
        } catch (RuntimeException e) {
            throw new IOException("invalid JSON", e);
        }
    }

    private static void sound(JsonElement element) throws IOException {
        if (element.isJsonNull()) throw new IOException("null is not allowed in JSON");
        if (element.isJsonObject()) {
            for (var entry : element.getAsJsonObject().entrySet()) sound(entry.getValue());
        } else if (element.isJsonArray()) {
            for (var value : element.getAsJsonArray()) sound(value);
        } else if (element.getAsJsonPrimitive().isNumber() && !Double.isFinite(element.getAsDouble())) {
            throw new IOException("number out of range in JSON");
        }
    }

    static void range(float value, float min, float max, String what) throws IOException {
        // Written this way so that NaN fails.
        if (!(value >= min && value <= max)) throw new IOException(what + " must be between " + min + " and " + max);
    }

    static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }

    record Image(byte[] data, long pixels) {}

    /**
     * Decodes the whole image stream of a PNG and returns it rebuilt from the chunks that draw it. A damaged image
     * would otherwise only fail while the game loads resources.
     */
    static Image png(byte[] data, int maxSide) throws IOException {
        require(data.length >= 57 && number(data, 0, 4) == 0x89504E47L && number(data, 4, 4) == 0x0D0A1A0AL,
                "not a PNG image");
        ByteArrayOutputStream rebuilt = new ByteArrayOutputStream();
        rebuilt.write(data, 0, 8);
        ByteArrayOutputStream idat = new ByteArrayOutputStream();
        int width = 0;
        int height = 0;
        int depth = 0;
        int colour = 0;
        boolean palette = false;
        boolean end = false;
        int at = 8;
        while (!end) {
            require(at + 12 <= data.length, "damaged PNG image");
            long length = number(data, at, 4);
            require(length <= data.length - at - 12, "damaged PNG image");
            String type = new String(data, at + 4, 4, StandardCharsets.ISO_8859_1);
            int body = at + 8;
            CRC32 crc = new CRC32();
            crc.update(data, at + 4, (int) length + 4);
            require(crc.getValue() == number(data, body + (int) length, 4), "damaged PNG image");
            require((width != 0) != type.equals("IHDR"), "damaged PNG image");
            switch (type) {
                case "IHDR" -> {
                    require(length == 13, "damaged PNG image");
                    long w = number(data, body, 4);
                    long h = number(data, body + 4, 4);
                    require(w > 0 && h > 0 && w <= maxSide && h <= maxSide,
                            "image is larger than " + maxSide + " pixels");
                    width = (int) w;
                    height = (int) h;
                    depth = data[body + 8];
                    colour = data[body + 9];
                    boolean known = switch (colour) {
                        case 0 -> depth == 1 || depth == 2 || depth == 4 || depth == 8;
                        case 3 -> depth == 1 || depth == 2 || depth == 4 || depth == 8;
                        case 2, 4, 6 -> depth == 8;
                        default -> false;
                    };
                    require(known && data[body + 10] == 0 && data[body + 11] == 0 && data[body + 12] == 0,
                            "unsupported PNG format (use 8 bit, not interlaced)");
                }
                case "PLTE" -> {
                    require(length > 0 && length <= 768 && length % 3 == 0, "damaged PNG image");
                    palette = true;
                }
                case "tRNS" -> require(length <= 256, "damaged PNG image");
                case "IDAT" -> idat.write(data, body, (int) length);
                case "IEND" -> end = true;
                default -> require((data[at + 4] & 32) != 0, "unknown PNG chunk");
            }
            if (List.of("IHDR", "PLTE", "tRNS", "IDAT", "IEND").contains(type)) {
                rebuilt.write(data, at, (int) length + 12);
            }
            at = body + (int) length + 4;
        }
        require(colour != 3 || palette, "PNG without a palette");
        int channels = switch (colour) {
            case 2 -> 3;
            case 4 -> 2;
            case 6 -> 4;
            default -> 1;
        };
        inflate(idat.toByteArray(), 1 + ((long) width * channels * depth + 7) / 8, height);
        return new Image(rebuilt.toByteArray(), (long) width * height);
    }

    /** The compressed rows must be exactly as long as the header says, each with a known filter. */
    private static void inflate(byte[] compressed, long row, int rows) throws IOException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            while (!inflater.finished()) {
                int read = inflater.inflate(buffer);
                require(read > 0 || inflater.finished(), "damaged PNG image");
                require(total + read <= row * rows, "damaged PNG image");
                for (long start = (total + row - 1) / row * row; start < total + read; start += row) {
                    int filter = buffer[(int) (start - total)];
                    require(filter >= 0 && filter <= 4, "damaged PNG image");
                }
                total += read;
            }
            require(total == row * rows, "damaged PNG image");
        } catch (DataFormatException e) {
            throw new IOException("damaged PNG image", e);
        } finally {
            inflater.end();
        }
    }

    private static long number(byte[] data, int at, int bytes) {
        long value = 0;
        for (int i = 0; i < bytes; i++) value = value << 8 | (data[at + i] & 255);
        return value;
    }
}
