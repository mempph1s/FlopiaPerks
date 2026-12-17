package com.flopia.perks.luckperms;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.platform.PlayerAdapter;
import org.bukkit.entity.Player;

/** Проверка прав игрока напрямую через LuckPerms API. */
public final class LuckPermsHook {

    private final PlayerAdapter<Player> adapter;

    public LuckPermsHook(LuckPerms api) {
        this.adapter = api.getPlayerAdapter(Player.class);
    }

    /** true, если у игрока выдано право node (учитываются группы, контексты и наследование LuckPerms). */
    public boolean has(Player player, String node) {
        try {
            return adapter.getPermissionData(player).checkPermission(node).asBoolean();
        } catch (IllegalStateException userNotLoaded) {
            return false;
        }
    }
}
