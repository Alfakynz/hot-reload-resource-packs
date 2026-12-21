package online.carteris.hot_reload_resource_packs.config;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class Texts {
    private Texts() {}

    public static Component translatable(String key) {
        return Component.nullToEmpty(I18n.get(key));
    }
}
