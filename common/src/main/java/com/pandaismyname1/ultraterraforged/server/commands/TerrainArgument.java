package com.pandaismyname1.ultraterraforged.server.commands;

import java.util.List;
import java.util.stream.Stream;

import com.google.common.collect.ImmutableList;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import com.pandaismyname1.ultraterraforged.client.data.UTFTranslationKeys;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.Terrain;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.TerrainType;

// A plain word argument with server-side suggestions rather than a custom ArgumentType,
// so the command tree stays vanilla-compatible and clients don't need the mod installed
public class TerrainArgument {
    public static final DynamicCommandExceptionType ERROR_INVALID_VALUE = new DynamicCommandExceptionType(input -> Component.translatable(UTFTranslationKeys.TERRAIN_ARGUMENT_INVALID, input));
    // volcano_pipe, the lava lake in a crater, can be located too
    private static final List<Terrain> BLACKLIST = ImmutableList.of(TerrainType.NONE);

    public static RequiredArgumentBuilder<CommandSourceStack, String> terrain(String name) {
    	return Commands.argument(name, StringArgument.word()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> {
    		return SuggestionContext.suggest(getTerrainTypeNames(), builder);
    	}));
    }

    public static Terrain getTerrain(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
    	String terrainName = StringArgument.getString(ctx, name);
    	Terrain terrain = TerrainType.get(terrainName);
    	if (terrain == null || BLACKLIST.contains(terrain)) {
    		throw ERROR_INVALID_VALUE.create(terrainName);
    	}
    	return terrain;
    }

    private static Stream<String> getTerrainTypeNames() {
    	return TerrainType.REGISTRY.stream().filter((type) -> !BLACKLIST.contains(type)).map(Terrain::getName);
    }
}
