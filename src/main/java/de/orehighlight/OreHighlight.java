package de.orehighlight;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class OreHighlight implements ClientModInitializer {
	// Hier kannst du Bloecke hinzufuegen oder entfernen
	private static final Set<Block> ORES = Set.of(
			Blocks.ANCIENT_DEBRIS,
			Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
			Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
			Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE,
			Blocks.SPAWNER);

	private static final int YELLOW = 0xFFFFFF00; // Farbe: ARGB
	private static final int CHUNK_RADIUS = 4;    // Suchradius in Chunks
	private static final int MAX_BOXES = 500;     // Schutz gegen Lags

	private final List<BlockPos> found = new ArrayList<>();
	private boolean enabled = true;
	private int timer = 0;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("orehighlight", "main"));
		KeyMapping toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.orehighlight.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggle.consumeClick()) {
				enabled = !enabled;
				timer = 0;
				if (client.player != null) {
					client.player.displayClientMessage(
							Component.literal("Highlight: " + (enabled ? "AN" : "AUS")), true);
				}
			}
			if (!enabled || client.level == null || client.player == null) {
				found.clear();
				timer = 0;
				return;
			}
			// Nur einmal pro Sekunde neu suchen
			if (timer-- <= 0) {
				scan(client);
				timer = 20;
			}
			for (BlockPos pos : found) {
				Gizmos.cuboid(new AABB(pos), GizmoStyle.stroke(YELLOW, 2.5f)).setAlwaysOnTop();
			}
		});
	}

	private void scan(Minecraft client) {
		found.clear();
		BlockPos player = client.player.blockPosition();
		int centerX = player.getX() >> 4;
		int centerZ = player.getZ() >> 4;

		for (int cx = centerX - CHUNK_RADIUS; cx <= centerX + CHUNK_RADIUS; cx++) {
			for (int cz = centerZ - CHUNK_RADIUS; cz <= centerZ + CHUNK_RADIUS; cz++) {
				LevelChunk chunk = client.level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) continue;

				// Kisten, Faesser, Shulker, Enderkisten
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
							|| be instanceof ShulkerBoxBlockEntity || be instanceof EnderChestBlockEntity) {
						found.add(be.getBlockPos());
					}
				}

				// Erze
				LevelChunkSection[] sections = chunk.getSections();
				for (int i = 0; i < sections.length; i++) {
					LevelChunkSection section = sections[i];
					if (section.hasOnlyAir() || !section.maybeHas(s -> ORES.contains(s.getBlock()))) continue;
					int baseY = client.level.getSectionYFromSectionIndex(i) << 4;
					for (int x = 0; x < 16; x++) {
						for (int y = 0; y < 16; y++) {
							for (int z = 0; z < 16; z++) {
								BlockState state = section.getBlockState(x, y, z);
								if (ORES.contains(state.getBlock())) {
									found.add(new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z));
								}
							}
						}
					}
				}
			}
		}

		// Die naechsten zuerst behalten
		found.sort(Comparator.comparingDouble(p -> p.distSqr(player)));
		if (found.size() > MAX_BOXES) found.subList(MAX_BOXES, found.size()).clear();
	}
}
