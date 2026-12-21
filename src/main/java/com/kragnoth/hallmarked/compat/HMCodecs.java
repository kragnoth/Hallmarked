package com.kragnoth.hallmarked.compat;

import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;

/**
 * 26.1.2: Ingredient is HolderSet-based and its codec needs registry-aware ops for tag ingredients
 * ({@code "#c:ingots/copper"}); plain JsonOps only parses single items. Used by Hallmarked's own data files that hold
 * ingredients (inlays, uniques). Items are a static registry, so their own lookup works once tags are bound (the
 * client reading synced data). While the server loads its data they aren't bound yet: a tag is only known to the
 * reload's registry lookup, so {@link #during} makes that the one in use.
 */
public final class HMCodecs {

	private static final RegistryOps<JsonElement> BOUND =
		RegistryOps.create(JsonOps.INSTANCE, HolderLookup.Provider.create(Stream.of(BuiltInRegistries.ITEM)));

	private static final ThreadLocal<RegistryOps<JsonElement>> RELOAD = new ThreadLocal<>();

	private HMCodecs() {}

	/** The ops to parse ingredients with: the running reload's, else the item registry's. */
	public static RegistryOps<JsonElement> jsonOps() {
		RegistryOps<JsonElement> reload = RELOAD.get();
		return reload != null ? reload : BOUND;
	}

	/** Runs {@code parse} with ingredients resolved against {@code registries}, the reload's registry lookup. */
	public static void during(HolderLookup.Provider registries, Runnable parse) {
		RELOAD.set(registries.createSerializationContext(JsonOps.INSTANCE));
		try {
			parse.run();
		} finally {
			RELOAD.remove();
		}
	}
}
