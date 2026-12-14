package com.kragnoth.hallmarked.recipe;

import java.util.Collection;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 26.1.2: recipes live only on the server (1.21.1's {@code level.getRecipeManager()} on the client is gone). The
 * reforge material recipes are sent to clients in {@code OnDatapackSyncEvent} (see Hallmarked) and kept here from
 * {@code RecipesReceivedEvent} (see ClientEvents), so the anvil screen and JEI still see them.
 */
public final class HMRecipeAccess {

	private static RecipeMap clientRecipes = RecipeMap.EMPTY;

	private HMRecipeAccess() {}

	public static void setClientRecipes(RecipeMap recipes) {
		clientRecipes = recipes;
	}

	@SuppressWarnings("unchecked")
	public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> byType(Level level,
		RecipeType<T> type) {
		if (level instanceof ServerLevel serverLevel)
			return serverLevel.recipeAccess().getRecipes().stream()
				.filter(h -> h.value().getType() == type)
				.map(h -> (RecipeHolder<T>) h)
				.toList();
		if (level.isClientSide()) return clientRecipes.byType(type);
		return List.of();
	}

	/** Synced recipes of a type on the client (JEI). */
	public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> clientByType(RecipeType<T> type) {
		return clientRecipes.byType(type);
	}
}
