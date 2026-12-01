package com.starbank.api.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class JsonUtil {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private JsonUtil() {}
    public static String aJson(Object obj) { return GSON.toJson(obj); }
    public static <T> T desdeJson(String json, Class<T> tipo) { return GSON.fromJson(json, tipo); }
    public static <T> T desdeJson(InputStream in, Class<T> tipo) throws IOException {
        return GSON.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), tipo);
    }
    public static <T> T desdeJson(String json, Type tipo) { return GSON.fromJson(json, tipo); }
    public static <T> List<T> desdeJsonLista(String json, Class<T> tipo) {
        Type t = TypeToken.getParameterized(List.class, tipo).getType();
        return GSON.fromJson(json, t);
    }
}
