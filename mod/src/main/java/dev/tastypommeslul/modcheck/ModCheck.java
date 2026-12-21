package dev.tastypommeslul.modcheck;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public class ModCheck implements ModInitializer {
    public static final String MOD_ID = "modcheck";

    @Override
    public void onInitialize() {

    }

    public static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(MOD_ID, name);
    }
}
