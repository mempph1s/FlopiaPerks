package com.flopia.perks.util;

import com.flopia.perks.FlopiaPerksPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import org.bukkit.command.CommandSender;

import java.util.Locale;

/** Загрузка и отправка сообщений из секции messages в config.yml (формат MiniMessage). */
public final class Messages {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    /** Ограниченный MiniMessage для текстов, которые вводят игроки: только цвета и оформление. */
    public static final MiniMessage USER_MM = MiniMessage.builder()
            .tags(TagResolver.builder()
                    .resolvers(
                            StandardTags.color(),
                            StandardTags.decorations(),
                            StandardTags.gradient(),
                            StandardTags.rainbow(),
                            StandardTags.reset())
                    .build())
            .build();

    private final FlopiaPerksPlugin plugin;

    public Messages(FlopiaPerksPlugin plugin) {
        this.plugin = plugin;
    }

    public Component raw(String key, TagResolver... resolvers) {
        String template = plugin.getConfig().getString("messages." + key);
        if (template == null) {
            template = "<red>[missing message: " + key + "]";
        }
        return MM.deserialize(template, resolvers);
    }

    public Component prefixed(String key, TagResolver... resolvers) {
        return Component.text()
                .append(raw("prefix"))
                .append(raw(key, resolvers))
                .build();
    }

    public void send(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(prefixed(key, resolvers));
    }

    public void sendRaw(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(raw(key, resolvers));
    }

    /** Строка «Название: значение». */
    public void sendLine(CommandSender to, String labelKey, Component value) {
        to.sendMessage(raw("line", ph("label", raw(labelKey)), ph("value", value)));
    }

    public static Component parse(String miniMessage) {
        return MM.deserialize(miniMessage);
    }

    public static TagResolver ph(String name, String value) {
        return Placeholder.unparsed(name, value);
    }

    public static TagResolver ph(String name, Component value) {
        return Placeholder.component(name, value);
    }

    public static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
