package com.universium.additum;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What every item of the mod can configure: its name, icon and the ways to get it. */
public class Obtainable {
    public Map<String, String> name = new LinkedHashMap<>();
    /** A PNG file name in config/additum/icons, or a texture id such as minecraft:item/netherite_helmet. */
    public String icon = "minecraft:item/netherite_helmet";
    /** Ordinary datapack recipes; "result" is filled in with this item. */
    public List<JsonObject> recipes = new ArrayList<>();
    public List<Loot> loot = new ArrayList<>();
    public List<Drop> drops = new ArrayList<>();
    /** Particles it gives off while carried along, worn or set down. */
    public List<Emitter> particles = new ArrayList<>();
    /** Present: the item can be set down as a block. */
    public Place place;

    public static final class Loot {
        public String table;
        public float chance = 1.0f;
    }

    public static final class Drop {
        public String entity;
        public float chance = 1.0f;
    }
}
