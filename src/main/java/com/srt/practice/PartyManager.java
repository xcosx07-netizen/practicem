package com.srt.practice;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public class PartyManager {

    private final PracticePlugin plugin;
    private final Map<UUID, Party> partiesByLeader = new HashMap<>();
    private final Map<UUID, UUID> playerToLeader = new HashMap<>();
    private final Map<UUID, UUID> partyInvites = new HashMap<>();

    public static final String PREFIX = ChatColor.AQUA + "Practice " + ChatColor.DARK_GRAY + "» " + ChatColor.GRAY;

    public PartyManager(PracticePlugin plugin) {
        this.plugin = plugin;
    }

    public static class Party {
        public final UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();

        public Party(UUID leader) {
            this.leader = leader;
            members.add(leader);
        }
    }

    public Party getPartyOf(UUID playerId) {
        UUID leader = playerToLeader.get(playerId);
        return leader == null ? null : partiesByLeader.get(leader);
    }

    public boolean isInParty(UUID playerId) {
        return playerToLeader.containsKey(playerId);
    }

    public boolean createParty(Player leader) {
        if (isInParty(leader.getUniqueId())) {
            leader.sendMessage(PREFIX + ChatColor.RED + "You are already in a party!");
            return false;
        }
        Party p = new Party(leader.getUniqueId());
        partiesByLeader.put(leader.getUniqueId(), p);
        playerToLeader.put(leader.getUniqueId(), leader.getUniqueId());
        plugin.givePartyHotbar(leader);
        leader.sendMessage(PREFIX + ChatColor.GREEN + "Party created! Invite players with /p invite <name>.");
        return true;
    }

    public void invite(Player leader, Player target) {
        Party p = partiesByLeader.get(leader.getUniqueId());
        if (p == null) {
            p = new Party(leader.getUniqueId());
            partiesByLeader.put(leader.getUniqueId(), p);
            playerToLeader.put(leader.getUniqueId(), leader.getUniqueId());
            plugin.givePartyHotbar(leader);
        }

        if (isInParty(target.getUniqueId())) {
            leader.sendMessage(PREFIX + ChatColor.RED + "This player is already in a party!");
            return;
        }

        partyInvites.put(target.getUniqueId(), leader.getUniqueId());
        leader.sendMessage(PREFIX + ChatColor.YELLOW + target.getName() + ChatColor.GREEN + " has been invited!");

        TextComponent base = new TextComponent(PREFIX);
        TextComponent inviteText = new TextComponent(rainbow("PARTY INVITE ") + ChatColor.WHITE + "from " + ChatColor.AQUA + leader.getName() + " ");

        TextComponent acceptBtn = new TextComponent(ChatColor.BOLD + "[ACCEPT]");
        acceptBtn.setColor(ChatColor.GREEN);
        acceptBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/party accept"));
        acceptBtn.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(ChatColor.GREEN + "Click to join " + leader.getName() + "'s party").create()));

        base.addExtra(inviteText);
        base.addExtra(acceptBtn);
        target.spigot().sendMessage(base);
    }

    public void acceptInvite(Player target) {
        if (isInParty(target.getUniqueId())) {
            target.sendMessage(PREFIX + ChatColor.RED + "This player is already in a party!");
            return;
        }
        UUID leaderId = partyInvites.remove(target.getUniqueId());
        if (leaderId == null) {
            target.sendMessage(PREFIX + ChatColor.RED + "You have no pending party invite.");
            return;
        }
        Party p = partiesByLeader.get(leaderId);
        if (p == null) {
            target.sendMessage(PREFIX + ChatColor.RED + "That party no longer exists.");
            return;
        }
        p.members.add(target.getUniqueId());
        playerToLeader.put(target.getUniqueId(), leaderId);
        plugin.givePartyHotbar(target);
        broadcast(p, PREFIX + ChatColor.GREEN + target.getName() + " joined the party (" + p.members.size() + " members).");
    }

    public void leave(Player player) {
        Party p = getPartyOf(player.getUniqueId());
        if (p == null) {
            player.sendMessage(PREFIX + ChatColor.RED + "You are not in a party.");
            return;
        }
        if (p.leader.equals(player.getUniqueId())) {
            disband(player);
            return;
        }
        p.members.remove(player.getUniqueId());
        playerToLeader.remove(player.getUniqueId());
        plugin.giveLobbyHotbar(player);
        player.sendMessage(PREFIX + ChatColor.YELLOW + "You left the party.");
        broadcast(p, PREFIX + ChatColor.GRAY + player.getName() + " left the party.");
    }

    public void disband(Player leader) {
        Party p = partiesByLeader.remove(leader.getUniqueId());
        if (p == null) {
            leader.sendMessage(PREFIX + ChatColor.RED + "Only the party leader can disband the party.");
            return;
        }
        for (UUID id : p.members) {
            playerToLeader.remove(id);
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                member.sendMessage(PREFIX + ChatColor.RED + "The party has been disbanded.");
                plugin.giveLobbyHotbar(member);
            }
        }
    }

    public boolean hasMinimumPlayers(Player leader) {
        Party p = partiesByLeader.get(leader.getUniqueId());
        if (p == null || p.members.size() < 2) {
            leader.sendMessage(PREFIX + ChatColor.RED + "You need at least 2 players in your party to start.");
            return false;
        }
        return true;
    }

    public void sendDuelRequest(Player sender, Player target) {
        if (plugin.getActiveMatches().containsKey(target.getUniqueId())) {
            sender.sendMessage(PREFIX + ChatColor.RED + target.getName() + " is already in a match!");
            return;
        }
        Party senderParty = getPartyOf(sender.getUniqueId());
        int count = senderParty == null ? 1 : senderParty.members.size();

        sender.sendMessage(PREFIX + ChatColor.GREEN + "Duel request sent to " + target.getName() + "!");

        TextComponent base = new TextComponent(PREFIX);
        TextComponent duelText = new TextComponent(rainbow("DUEL ") + ChatColor.WHITE + sender.getName()
                + ChatColor.GRAY + " (" + count + " in party) challenged you! ");
        TextComponent btn = new TextComponent(ChatColor.BOLD + "[ACCEPT]");
        btn.setColor(ChatColor.GREEN);
        btn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/party accept"));
        base.addExtra(duelText);
        base.addExtra(btn);
        target.spigot().sendMessage(base);
    }

    private String rainbow(String text) {
        ChatColor[] colors = {
                ChatColor.RED, ChatColor.GOLD, ChatColor.YELLOW,
                ChatColor.GREEN, ChatColor.AQUA, ChatColor.LIGHT_PURPLE
        };
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                sb.append(c);
                continue;
            }
            sb.append(colors[i % colors.length]).append(ChatColor.BOLD).append(c);
        }
        return sb.toString();
    }

    private void broadcast(Party p, String msg) {
        for (UUID id : p.members) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) member.sendMessage(msg);
        }
    }
}
