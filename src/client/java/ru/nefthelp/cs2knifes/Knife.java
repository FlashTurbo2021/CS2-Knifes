package ru.nefthelp.cs2knifes;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

public enum Knife {
    VANILLA, FOLDING, HOOK, TANTO, SHARD;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Identifier model() {
        return Identifier.fromNamespaceAndPath(KnifesClient.ID, id());
    }

    public Component label() {
        return Component.translatable("cs2_knifes.knife." + id());
    }
}
