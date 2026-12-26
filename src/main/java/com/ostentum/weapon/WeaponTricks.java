package com.ostentum.weapon;

import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonObject;
import com.ostentum.Ostentum;
import net.minecraftforge.registries.RegistryObject;

/**
 * The numbers behind the tricks of the scythes, flail and throwing weapons added with Fundamentum's weapon types
 * (sniffer, copper and amethyst scythes, comet flail, prismarine knives, ender shuriken), read from
 * {@code data/<namespace>/ostentum/weapon_tricks/<name>.json} and keyed by {@code "item"}. A pack file merges over the
 * shipped one field by field; every call passes the shipped value as its fallback. Damage, reach and moves stay in
 * Fundamentum's own scythe, flail and thrown tables.
 */
public final class WeaponTricks {
    public static final DataTable<JsonObject> TABLE = DataTables.registerJson(Ostentum.id("weapon_tricks"),
        "ostentum/weapon_tricks").keyField("item");

    /** Loads the class, so the table is registered before data loads. */
    static void init() { }

    static double get(RegistryObject<?> item, String field, double fallback) {
        return TABLE.number(item.getId(), field, fallback);
    }

    static int get(RegistryObject<?> item, String field, int fallback) {
        return (int) Math.round(TABLE.number(item.getId(), field, fallback));
    }

    private WeaponTricks() { }
}
