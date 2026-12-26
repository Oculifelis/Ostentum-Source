package com.ostentum.entity;

import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonObject;
import com.ostentum.Ostentum;

/**
 * The numbers behind each pet, read from {@code data/<namespace>/ostentum/pets/<name>.json} and keyed by {@code "pet"}
 * (the pet's entity id). The jar ships every pet's values there; a pack file merges over them field by field, and each
 * call passes the shipped value as its fallback.
 */
public final class PetData {
    public static final DataTable<JsonObject> TABLE = DataTables.registerJson(Ostentum.id("pets"), "ostentum/pets")
        .keyField("pet").synced();

    /** Loads the class, so the table is registered before data loads. */
    public static void init() { }

    public static double get(String pet, String field, double fallback) {
        return TABLE.number(Ostentum.id(pet), field, fallback);
    }

    public static int get(String pet, String field, int fallback) {
        return (int) Math.round(TABLE.number(Ostentum.id(pet), field, fallback));
    }

    private PetData() { }
}
