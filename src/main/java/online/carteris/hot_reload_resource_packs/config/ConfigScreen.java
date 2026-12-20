package online.carteris.hot_reload_resource_packs.config;

import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;

public class ConfigScreen {

    public final static String defaultKey = "option.hrrp.config.";

    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Texts.translatable(defaultKey + "title"))
                .setSavingRunnable(Config::save);

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        var general = builder.getOrCreateCategory(
                Texts.translatable(defaultKey + "general")
        );

        general.addEntry(entryBuilder
                .startBooleanToggle(
                        Texts.translatable(defaultKey + "general.enable"),
                        Config.INSTANCE.enable
                )
                .setDefaultValue(true)
                .setSaveConsumer(v -> Config.INSTANCE.enable = v)
                .build());

        general.addEntry(entryBuilder
                .startIntField(
                        Texts.translatable(defaultKey + "general.reload_delay"),
                        Config.INSTANCE.reloadDelay
                )
                .setDefaultValue(Config.DEFAULT_RELOAD_DELAY)
                .setMin(Config.MIN_RELOAD_DELAY)
                .setMax(Config.MAX_RELOAD_DELAY)
                .setSaveConsumer(v -> Config.INSTANCE.reloadDelay = v)
                .build());

        return builder.build();
    }
}
