package fr.dailychaos;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class Relics {
    private Relics() {}

    public static final Item RIFT_COMPASS = register("rift_compass");
    public static final Item POCKET_SEED = register("pocket_seed");
    public static final Item SPATIAL_FOLD = register("spatial_fold");
    public static final Item PHOENIX_HEART = register("phoenix_heart");
    public static final Item UNSTABLE_CUBE = register("unstable_cube");
    public static final Item LUCK_PRISM = register("luck_prism");

    private static Item register(String path) {
        Identifier id = Identifier.fromNamespaceAndPath(DailyChaos.MOD_ID, path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties().setId(key)));
    }

    public static void initialize() {
        // Calling this method loads and registers every relic.
    }
}
