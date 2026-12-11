package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

final class ArmorProjection {
    private ArmorProjection() {}

    static JsonObject front() {
        var projection = new JsonObject();
        projection.addProperty("width", 24);
        projection.addProperty("height", 36);
        var slots = new JsonObject();
        // Source rectangles are the front-face UVs of the vanilla 64 x 32 humanoid armor layer.
        var head = face(8, 8, 8, 8, 8, 1, false);
        var body = face(20, 20, 8, 12, 8, 10, false);
        var rightLeg = face(4, 20, 4, 12, 8, 22, false);
        var leftLeg = face(4, 20, 4, 12, 12, 22, true);
        slots.add("head", faces(head, face(40, 8, 8, 8, 8, 1, false)));
        slots.add("chest", faces(body, face(44, 20, 4, 12, 3, 9, false), face(44, 20, 4, 12, 17, 9, true)));
        slots.add("legs", faces(body, rightLeg, leftLeg));
        slots.add("feet", faces(rightLeg, leftLeg));
        projection.add("slots", slots);
        projection.add("mannequin", faces(head, body, face(44, 20, 4, 12, 4, 10, false),
                face(44, 20, 4, 12, 16, 10, true), rightLeg, leftLeg));
        return projection;
    }

    private static JsonArray faces(JsonArray... entries) {
        var rows = new JsonArray();
        for (var entry : entries) {
            rows.add(entry);
        }
        return rows;
    }

    private static JsonArray face(int u, int v, int width, int height, int x, int y, boolean mirrored) {
        var face = new JsonArray();
        for (int value : new int[]{u, v, width, height, x, y}) {
            face.add(value);
        }
        face.add(mirrored);
        return face;
    }

}
