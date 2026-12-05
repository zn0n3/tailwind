package dev.zn0n.tailwind;

import dev.zn0n.tailwind.config.TailwindConfig;
import dev.zn0n.tailwind.render.snow.TailwindSnow;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Tailwind implements ClientModInitializer {
	public static final String MOD_ID = "tailwind";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final TailwindConfig CONFIG = TailwindConfig.createAndLoad();

	@Override
	public void onInitializeClient() {
		WorldRenderEvents.AFTER_ENTITIES.register(TailwindSnow::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TailwindSnow.reset());
		ClientTickEvents.END_WORLD_TICK.register(TailwindSnow::tick);
	}

	public static Identifier identify(String path) {
		return Identifier.of(MOD_ID, path);
	}

	public static Identifier tex(String path, String name, boolean png) {
		return identify(String.format("textures/%s/%s%s", path, name, png ? ".png" : ""));
	}

	public static Identifier tex(String path, String name) {
		return tex(path, name, true);
	}
}
