package com.tom.createores.cc;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.tom.createores.CreateOreExcavation;

import dan200.computercraft.api.turtle.TurtleUpgradeSerialiser;

public class CCRegistration {
	private static final DeferredRegister<TurtleUpgradeSerialiser<?>> TURTLE_UPGRADES = DeferredRegister.create(TurtleUpgradeSerialiser.REGISTRY_ID, CreateOreExcavation.MODID);

	public static final RegistryObject<TurtleUpgradeSerialiser<OreVeinFinderTurtle>> VEIN_FINDER = TURTLE_UPGRADES.register("vein_finder",
			() -> TurtleUpgradeSerialiser.simpleWithCustomItem(OreVeinFinderTurtle::new));

	public static void init() {
		TURTLE_UPGRADES.register(FMLJavaModLoadingContext.get().getModEventBus());
	}
}
