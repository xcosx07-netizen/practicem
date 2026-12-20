package com.srt.practice;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

public class ScoreboardManager {

    private final PracticePlugin plugin;

    public ScoreboardManager(PracticePlugin plugin) {
        this.plugin = plugin;
    }

    public void updateLobbyBoard(Player p) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("lobby", Criteria.DUMMY, ChatColor.AQUA + "" + ChatColor.BOLD + "PRACTICE LOBBY");
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        PracticePlugin.PlayerStats st = plugin.getStats(p.getUniqueId());
        obj.getScore(ChatColor.GRAY + "Online: " + ChatColor.WHITE + Bukkit.getOnlinePlayers().size()).setScore(5);
        obj.getScore(ChatColor.GRAY + "Coins: " + ChatColor.GOLD + st.coins).setScore(4);
        obj.getScore(ChatColor.GRAY + "Level: " + ChatColor.GREEN + st.level).setScore(3);
        obj.getScore(ChatColor.GRAY + "Streak: " + ChatColor.YELLOW + st.streak).setScore(2);
        obj.getScore(ChatColor.DARK_GRAY + "world").setScore(1);

        p.setScoreboard(board);
    }

    public void updateMatchBoard(Player viewer, Player opponent, PracticePlugin.GameModeType mode, int seconds) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("match", Criteria.DUMMY, ChatColor.GOLD + mode.display);
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        int mins = seconds / 60;
        int secs = seconds % 60;
        String timeStr = String.format("%02d:%02d", mins, secs);

        obj.getScore(ChatColor.GRAY + "Time: " + ChatColor.WHITE + timeStr).setScore(5);
        obj.getScore(ChatColor.DARK_GRAY + "───────────").setScore(4);
        obj.getScore(ChatColor.GREEN + viewer.getName() + ChatColor.WHITE + " | " + ChatColor.RED + opponent.getName()).setScore(3);
        obj.getScore(ChatColor.DARK_GRAY + "───────────").setScore(2);
        obj.getScore(ChatColor.GRAY + "10:00 = Draw").setScore(1);

        viewer.setScoreboard(board);
    }
}
