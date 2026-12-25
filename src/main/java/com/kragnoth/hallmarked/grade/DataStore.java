package com.kragnoth.hallmarked.grade;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.Hallmarked;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.Nullable;

/**
 * A name-keyed set of JSON definitions loaded from {@code data/<namespace>/<folder>/}.
 * Hallmarked's own files load first so any other namespace can override an entry by name.
 * Held as one immutable snapshot; mirrored to clients over the network.
 */
public final class DataStore<T> {
    private static final Gson GSON = new Gson();

    private final String folder;
    private final BiFunction<Identifier, JsonObject, T> parser;
    private final Function<T, String> nameOf;
    private final Function<T, JsonObject> sourceOf;
    private volatile Map<String, T> byName = Map.of();
    /** What a remote server last sent (client only; null once this side loads its own data): see {@link #reparseWire}. */
    @Nullable private volatile List<String> wire;
    /** Bumped whenever any store's contents change (reload or sync); lets derived caches know they are stale. */
    private static final java.util.concurrent.atomic.AtomicInteger GENERATION = new java.util.concurrent.atomic.AtomicInteger();

    public static int generation() {
        return GENERATION.get();
    }

    public DataStore(String folder, BiFunction<Identifier, JsonObject, T> parser,
                     Function<T, String> nameOf, Function<T, JsonObject> sourceOf) {
        this.folder = folder;
        this.parser = parser;
        this.nameOf = nameOf;
        this.sourceOf = sourceOf;
    }

    public Collection<T> all() {
        return byName.values();
    }

    @Nullable
    public T get(@Nullable String name) {
        return name == null ? null : byName.get(name);
    }

    private void set(List<T> ordered) {
        Map<String, T> map = new LinkedHashMap<>();
        for (T t : ordered) {
            map.remove(nameOf.apply(t));
            map.put(nameOf.apply(t), t);
        }
        byName = java.util.Collections.unmodifiableMap(map); // keep load order (Map.copyOf scrambles it per JVM)
        GENERATION.incrementAndGet();
    }

    public SimpleJsonResourceReloadListener<JsonElement> loader() {
        return new SimpleJsonResourceReloadListener<JsonElement>(net.minecraft.util.ExtraCodecs.JSON,
                net.minecraft.resources.FileToIdConverter.json(folder)) {
            @Override
            protected void apply(Map<Identifier, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
                com.kragnoth.hallmarked.compat.HMCodecs.during(getRegistryLookup(), () -> load(files));
            }

            private void load(Map<Identifier, JsonElement> files) {
                List<Map.Entry<Identifier, JsonElement>> entries = new ArrayList<>(files.entrySet());
                entries.sort(Comparator
                        .comparing((Map.Entry<Identifier, JsonElement> e) -> !e.getKey().getNamespace().equals(Hallmarked.MODID))
                        .thenComparing(e -> e.getKey().toString()));
                List<T> loaded = new ArrayList<>();
                int skippedForMods = 0;
                java.util.Set<String> disabled = new java.util.HashSet<>();
                for (var e : entries) {
                    try {
                        JsonObject json = e.getValue().getAsJsonObject();
                        // "requires_mods": [...] keeps an entry out entirely unless every listed mod is installed.
                        if (!requiredModsPresent(json)) {
                            skippedForMods++;
                            continue;
                        }
                        // {"name": "...", "enabled": false} switches off an entry (including built-ins) by name.
                        if (json.has("enabled") && !json.get("enabled").getAsBoolean()) {
                            if (json.has("name")) disabled.add(json.get("name").getAsString());
                            continue;
                        }
                        loaded.add(parser.apply(e.getKey(), json));
                    } catch (Exception ex) {
                        Hallmarked.LOG.error("Skipping malformed {} entry {}: {}", folder, e.getKey(), ex.getMessage());
                    }
                }
                loaded.removeIf(t -> disabled.contains(nameOf.apply(t)));
                wire = null;
                set(loaded);
                Hallmarked.LOG.info("Loaded {} {}{}", byName.size(), folder,
                        skippedForMods > 0 ? " (" + skippedForMods + " skipped: required mods not installed)" : "");
            }
        };
    }

    private static boolean requiredModsPresent(JsonObject json) {
        if (!json.has("requires_mods")) return true;
        for (JsonElement m : json.getAsJsonArray("requires_mods")) {
            if (!net.neoforged.fml.ModList.get().isLoaded(m.getAsString())) return false;
        }
        return true;
    }

    public List<String> toWire() {
        List<String> out = new ArrayList<>();
        for (T t : byName.values()) out.add(sourceOf.apply(t).toString());
        return out;
    }

    /** Replaces the contents with what the server sent. A bad entry is skipped, so it can't cost the client the rest. */
    public void fromWire(List<String> jsons) {
        wire = jsons;
        List<T> list = new ArrayList<>();
        for (String s : jsons) {
            try {
                list.add(parser.apply(Hallmarked.id("synced"), GSON.fromJson(s, JsonObject.class)));
            } catch (RuntimeException ex) {
                Hallmarked.LOG.warn("Couldn't read a synced {} entry: {}", folder, ex.getMessage());
            }
        }
        set(list);
    }

    /**
     * Reads the synced entries again. On /reload the server sends this data before its tags, so an ingredient naming a
     * tag that is new in that reload only resolves once the tags have arrived.
     */
    public void reparseWire() {
        List<String> w = wire;
        if (w != null) fromWire(w);
    }
}
