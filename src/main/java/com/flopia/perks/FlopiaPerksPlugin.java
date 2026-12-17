package com.flopia.perks;

import com.flopia.perks.command.PerksAdminCommand;
import com.flopia.perks.command.PerksCommand;
import com.flopia.perks.listener.PerksListener;
import com.flopia.perks.luckperms.LuckPermsHook;
import com.flopia.perks.model.PlayerDataStore;
import com.flopia.perks.service.GlowService;
import com.flopia.perks.service.ParticleService;
import com.flopia.perks.service.PerksManager;
import com.flopia.perks.service.RankService;
import com.flopia.perks.util.Messages;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.UUID;

public final class FlopiaPerksPlugin extends JavaPlugin {

    private PlayerDataStore store;
    private PerksManager manager;
    private EventSubscription<UserDataRecalculateEvent> recalcSubscription;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        File playersFile = new File(getDataFolder(), "players.yml");
        if (!playersFile.exists()) {
            saveResource("players.yml", false);
        }

        LuckPerms api;
        try {
            api = LuckPermsProvider.get();
        } catch (IllegalStateException ex) {
            getLogger().severe("LuckPerms не загружен — FlopiaPerks отключён.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        LuckPermsHook luckPerms = new LuckPermsHook(api);

        Messages messages = new Messages(this);
        ParticleService particles = new ParticleService();
        RankService ranks = new RankService(this, luckPerms, particles);
        ranks.load(getConfig());

        store = new PlayerDataStore(playersFile, getLogger());
        store.load();

        GlowService glow = new GlowService();
        glow.cleanupTeams();
        manager = new PerksManager(this, ranks, store, glow, particles);

        PluginCommand perks = getCommand("perks");
        if (perks != null) {
            PerksCommand executor = new PerksCommand(this, manager, messages, store, ranks);
            perks.setExecutor(executor);
            perks.setTabCompleter(executor);
        }
        PluginCommand admin = getCommand("perksadmin");
        if (admin != null) {
            PerksAdminCommand executor = new PerksAdminCommand(this, manager, messages, store, ranks);
            admin.setExecutor(executor);
            admin.setTabCompleter(executor);
        }

        getServer().getPluginManager().registerEvents(new PerksListener(this, manager), this);

        // Если права игрока изменились в LuckPerms, пока он на сервере, настройки пересчитываются сразу.
        recalcSubscription = api.getEventBus().subscribe(this, UserDataRecalculateEvent.class, this::onUserRecalculate);

        manager.startParticleTask();
        for (Player player : getServer().getOnlinePlayers()) {
            manager.refresh(player);
        }
        getLogger().info("FlopiaPerks " + getPluginMeta().getVersion() + " включён.");
    }

    @Override
    public void onDisable() {
        if (recalcSubscription != null) {
            recalcSubscription.close();
        }
        if (manager != null) {
            manager.shutdown();
        }
        if (store != null) {
            store.saveAndClose();
        }
    }

    private void onUserRecalculate(UserDataRecalculateEvent event) {
        UUID id = event.getUser().getUniqueId();
        if (!isEnabled()) {
            return;
        }
        getServer().getScheduler().runTask(this, () -> {
            Player player = getServer().getPlayer(id);
            if (player != null && manager != null) {
                manager.refresh(player);
            }
        });
    }
}
