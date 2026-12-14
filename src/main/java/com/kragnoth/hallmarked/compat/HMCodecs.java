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
 * ingredients (inlays, uniques). Items are a static registry, so this works on both sides; tags resolve once bound.
 */
public final class HMCodecs {

	public static final RegistryOps<JsonElement> JSON_OPS =
		RegistryOps.create(JsonOps.INSTANCE, HolderLookup.Provider.create(Stream.of(BuiltInRegistries.ITEM)));

	private HMCodecs() {}
}
