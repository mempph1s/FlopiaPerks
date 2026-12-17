package com.flopia.perks.service;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Свечение игрока. Цвет контура задаётся цветом команды (team) на главном скорборде,
 * поэтому для каждого цвета создаётся служебная команда с префиксом "fp_".
 */
public final class GlowService {

    private static final String PREFIX = "fp_";

    public static NamedTextColor color(String name) {
        return name == null ? null : NamedTextColor.NAMES.value(name.toLowerCase(Locale.ROOT));
    }

    public static boolean isValidColor(String name) {
        return color(name) != null;
    }

    public void apply(Player player, String colorName) {
        NamedTextColor color = color(colorName);
        if (color == null) {
            remove(player);
            return;
        }
        Scoreboard board = board();
        String teamName = PREFIX + colorName.toLowerCase(Locale.ROOT);
        Team team = board.getTeam(teamName);
        if (team == null) {
            team = board.registerNewTeam(teamName);
        }
        team.color(color);

        String entry = player.getName();
        for (Team other : new ArrayList<>(board.getTeams())) {
            if (other.getName().startsWith(PREFIX) && !other.getName().equals(teamName)) {
                other.removeEntry(entry);
            }
        }
        if (!team.hasEntry(entry)) {
            team.addEntry(entry);
        }
        player.setGlowing(true);
    }

    public void remove(Player player) {
        String entry = player.getName();
        for (Team team : new ArrayList<>(board().getTeams())) {
            if (team.getName().startsWith(PREFIX)) {
                team.removeEntry(entry);
            }
        }
        player.setGlowing(false);
    }

    /** Удаляет все служебные команды (при включении и выключении плагина). */
    public void cleanupTeams() {
        for (Team team : new ArrayList<>(board().getTeams())) {
            if (team.getName().startsWith(PREFIX)) {
                team.unregister();
            }
        }
    }

    private Scoreboard board() {
        return Bukkit.getScoreboardManager().getMainScoreboard();
    }
}
