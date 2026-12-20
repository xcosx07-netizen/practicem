package com.srt.practice;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class PracticePlugin extends JavaPlugin implements Listener {

    public enum GameModeType {
        CRYSTAL("Crystal PvP", Material.END_CRYSTAL),
        MACE("Mace", Material.MACE);

        public final String display;
        public final Material icon;

        GameModeType(String display, Material icon) {
            this.display = display;
            this.icon = icon;
        }
    }

    private File spawnsFile;
    private FileConfiguration spawnsCfg;

    private final Map<UUID, PlayerStats> statsMap = new HashMap<>();
    private final Map<GameModeType, Queue<UUID>> queues = new EnumMap<>(GameModeType.class);
    private final Map<UUID, MatchSession> activeMatches = new HashMap<>();

    private PartyManager partyManager;
    private ScoreboardManager scoreboardManager;

    @Override
    public void onEnable() {
        for (GameModeType mode : GameModeType.values()) {
            queues.put(mode, new LinkedList<>());
        }
        saveDefaultSpawns();
        this.partyManager = new PartyManager(this);
        this.scoreboardManager = new ScoreboardManager(this);
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    public void giveLobbyHotbar(Player p) {
        p.getInventory().clear();
        p.getInventory().setItem(0, namedItem(Material.DIAMOND_SWORD, ChatColor.AQUA + "Play / Queue"));
        p.getInventory().setItem(4, namedItem(Material.NAME_TAG, ChatColor.GREEN + "Create Party"));
        p.getInventory().setItem(7, namedItem(Material.NETHER_STAR, ChatColor.GOLD + "Win Effects Shop"));
        p.getInventory().setItem(8, namedItem(Material.BOOK, ChatColor.YELLOW + "Kit Editor"));
    }

    public void givePartyHotbar(Player p) {
        p.getInventory().clear();
        p.getInventory().setItem(0, namedItem(Material.DIAMOND_AXE, ChatColor.GOLD + "Party Modes (Split / FFA / Duel)"));
        p.getInventory().setItem(4, namedItem(Material.REDSTONE_TORCH, ChatColor.RED + "Send Duel / Players"));
        p.getInventory().setItem(8, namedItem(Material.BARRIER, ChatColor.DARK_RED + "Leave Party"));
    }

    private ItemStack namedItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    public void openEffectsShop(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, ChatColor.GOLD + "Effects Shop");
        PlayerStats st = getStats(p.getUniqueId());

        inv.setItem(11, shopItem(Material.BLAZE_POWDER, "Flame Aura", 150, st.coins));
        inv.setItem(13, shopItem(Material.RED_DYE, "Heart Trail", 250, st.coins));
        inv.setItem(15, shopItem(Material.TOTEM_OF_UNDYING, "Totem Burst", 400, st.coins));
        p.openInventory(inv);
    }

    private ItemStack shopItem(Material mat, String name, int price, int coins) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA + name);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Price: " + ChatColor.GOLD + price + " Coins",
                ChatColor.GRAY + "Your Coins: " + ChatColor.YELLOW + coins
        ));
        item.setItemMeta(meta);
        return item;
    }

    public void openPartyModesGui(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, ChatColor.GOLD + "Party Modes");
        inv.setItem(11, namedItem(Material.IRON_SWORD, ChatColor.AQUA + "Party Split"));
        inv.setItem(13, namedItem(Material.TNT, ChatColor.RED + "Party FFA"));
        inv.setItem(15, namedItem(Material.DIAMOND_SWORD, ChatColor.LIGHT_PURPLE + "Party vs Party Duel"));
        p.openInventory(inv);
    }

    public void openDuelHeadsGui(Player p) {
        Inventory inv = Bukkit.createInventory(null, 54, ChatColor.RED + "Send Duel");
        int slot = 0;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(p) || slot >= 54) continue;
            boolean inMatch = activeMatches.containsKey(target.getUniqueId());
            if (inMatch) {
                inv.setItem(slot++, namedItem(Material.SKELETON_SKULL, ChatColor.GRAY + target.getName() + " (In Match)"));
            } else {
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta meta = (SkullMeta) head.getItemMeta();
                meta.setOwningPlayer(target);
                meta.setDisplayName(ChatColor.GREEN + target.getName() + ChatColor.GRAY + " - Click to Duel");
                head.setItemMeta(meta);
                inv.setItem(slot++, head);
            }
        }
        p.openInventory(inv);
    }

    public void openQueueGui(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, ChatColor.DARK_AQUA + "Practice Queue");
        ItemStack blueGlass = namedItem(Material.BLUE_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, blueGlass);

        PlayerStats st = getStats(p.getUniqueId());
        inv.setItem(11, modeItem(GameModeType.CRYSTAL, st));
        inv.setItem(15, modeItem(GameModeType.MACE, st));
        p.openInventory(inv);
    }

    private ItemStack modeItem(GameModeType mode, PlayerStats st) {
        ItemStack item = new ItemStack(mode.icon);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + mode.display);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Queue: " + ChatColor.AQUA + queues.get(mode).size(),
                ChatColor.GRAY + "Coins: " + ChatColor.YELLOW + st.coins,
                ChatColor.GRAY + "Streak: " + ChatColor.GREEN + st.streak,
                ChatColor.GRAY + "Wins: " + ChatColor.WHITE + st.wins
        ));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (item == null) return;
        Player p = e.getPlayer();

        switch (item.getType()) {
            case DIAMOND_SWORD -> {
                if (!partyManager.isInParty(p.getUniqueId())) openQueueGui(p);
            }
            case NAME_TAG -> partyManager.createParty(p);
            case NETHER_STAR -> openEffectsShop(p);
            case BOOK -> p.sendMessage(PartyManager.PREFIX + ChatColor.YELLOW + "Kit Editor is ready for your modes.");
            case DIAMOND_AXE -> openPartyModesGui(p);
            case REDSTONE_TORCH -> openDuelHeadsGui(p);
            case BARRIER -> partyManager.leave(p);
            default -> {}
        }
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        ItemStack current = e.getCurrentItem();
        if (current == null) return;

        if (title.equals(ChatColor.DARK_AQUA + "Practice Queue")) {
            e.setCancelled(true);
            if (current.getType() == Material.END_CRYSTAL) { p.closeInventory(); joinQueue(p, GameModeType.CRYSTAL); }
            if (current.getType() == Material.MACE) { p.closeInventory(); joinQueue(p, GameModeType.MACE); }
        } else if (title.equals(ChatColor.GOLD + "Effects Shop")) {
            e.setCancelled(true);
            PlayerStats st = getStats(p.getUniqueId());
            int price = switch (current.getType()) {
                case BLAZE_POWDER -> 150;
                case RED_DYE -> 250;
                case TOTEM_OF_UNDYING -> 400;
                default -> -1;
            };
            if (price > 0) {
                if (st.coins >= price) {
                    st.coins -= price;
                    st.selectedEffect = current.getItemMeta().getDisplayName();
                    p.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "Purchased & equipped: " + st.selectedEffect);
                } else {
                    p.sendMessage(PartyManager.PREFIX + ChatColor.RED + "Not enough coins!");
                }
            }
        } else if (title.equals(ChatColor.GOLD + "Party Modes")) {
            e.setCancelled(true);
            if (partyManager.hasMinimumPlayers(p)) {
                p.closeInventory();
                p.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "Starting party mode: " + current.getItemMeta().getDisplayName());
            }
        } else if (title.equals(ChatColor.RED + "Send Duel")) {
            e.setCancelled(true);
            if (current.getType() == Material.PLAYER_HEAD) {
                SkullMeta meta = (SkullMeta) current.getItemMeta();
                if (meta.getOwningPlayer() != null) {
                    Player target = Bukkit.getPlayer(meta.getOwningPlayer().getUniqueId());
                    if (target != null) {
                        p.closeInventory();
                        partyManager.sendDuelRequest(p, target);
                    }
                }
            }
        }
    }

    public void joinQueue(Player p, GameModeType mode) {
        Queue<UUID> q = queues.get(mode);
        if (q.contains(p.getUniqueId())) return;
        q.add(p.getUniqueId());
        p.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "Joined " + mode.display + " queue (20s).");

        if (q.size() >= 2) {
            Player p1 = Bukkit.getPlayer(q.poll());
            Player p2 = Bukkit.getPlayer(q.poll());
            if (p1 != null && p2 != null) {
                MatchSession session = new MatchSession(this, mode, p1, p2);
                activeMatches.put(p1.getUniqueId(), session);
                activeMatches.put(p2.getUniqueId(), session);
                session.startCountdownThenMatch();
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        MatchSession session = activeMatches.get(victim.getUniqueId());
        if (session != null) {
            Player killer = victim.getKiller();
            if (killer != null) session.finishWin(killer, victim);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Location lobby = getLocation("lobby");
        if (lobby != null) p.teleport(lobby);
        giveLobbyHotbar(p);
        scoreboardManager.updateLobbyBoard(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        queues.values().forEach(q -> q.remove(id));
        MatchSession match = activeMatches.remove(id);
        if (match != null) match.handleDisconnect(e.getPlayer());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;

        if (cmd.getName().equalsIgnoreCase("queue")) { openQueueGui(p); return true; }

        if (cmd.getName().equalsIgnoreCase("party")) {
            if (args.length == 0) return true;
            switch (args[0].toLowerCase()) {
                case "create" -> partyManager.createParty(p);
                case "invite" -> {
                    if (args.length >= 2) {
                        Player t = Bukkit.getPlayer(args[1]);
                        if (t != null) partyManager.invite(p, t);
                        else p.sendMessage(PartyManager.PREFIX + ChatColor.RED + "Player not found.");
                    }
                }
                case "accept" -> partyManager.acceptInvite(p);
                case "leave" -> partyManager.leave(p);
                case "disband" -> partyManager.disband(p);
            }
            return true;
        }

        if (cmd.getName().equalsIgnoreCase("prac")) {
            if (args.length == 0) { openQueueGui(p); return true; }
            if (args[0].equalsIgnoreCase("setlobby")) { setLocation("lobby", p.getLocation()); p.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "Lobby spawn saved."); }
            else if (args[0].equalsIgnoreCase("setspawn") && args.length >= 3) {
                setLocation(args[1].toLowerCase() + ".p" + args[2], p.getLocation());
                p.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "Arena spawn saved.");
            } else if (args[0].equalsIgnoreCase("stats")) {
                PlayerStats st = getStats(p.getUniqueId());
                p.sendMessage(PartyManager.PREFIX + ChatColor.AQUA + "Wins: " + st.wins + " | Losses: " + st.losses + " | Streak: " + st.streak + " | Coins: " + st.coins + " | Level: " + st.level);
            }
        }
        return true;
    }

    private void saveDefaultSpawns() {
        spawnsFile = new File(getDataFolder(), "spawns.yml");
        if (!spawnsFile.exists()) {
            getDataFolder().mkdirs();
            try { spawnsFile.createNewFile(); } catch (IOException ignored) {}
        }
        spawnsCfg = YamlConfiguration.loadConfiguration(spawnsFile);
    }

    public void setLocation(String key, Location loc) {
        spawnsCfg.set(key + ".world", loc.getWorld().getName());
        spawnsCfg.set(key + ".x", loc.getX());
        spawnsCfg.set(key + ".y", loc.getY());
        spawnsCfg.set(key + ".z", loc.getZ());
        spawnsCfg.set(key + ".yaw", loc.getYaw());
        spawnsCfg.set(key + ".pitch", loc.getPitch());
        try { spawnsCfg.save(spawnsFile); } catch (IOException ignored) {}
    }

    public Location getLocation(String key) {
        if (!spawnsCfg.contains(key + ".world")) return null;
        World w = Bukkit.getWorld(spawnsCfg.getString(key + ".world"));
        if (w == null) return null;
        return new Location(w, spawnsCfg.getDouble(key + ".x"), spawnsCfg.getDouble(key + ".y"), spawnsCfg.getDouble(key + ".z"),
                (float) spawnsCfg.getDouble(key + ".yaw"), (float) spawnsCfg.getDouble(key + ".pitch"));
    }

    public PlayerStats getStats(UUID id) { return statsMap.computeIfAbsent(id, k -> new PlayerStats()); }
    public Map<UUID, MatchSession> getActiveMatches() { return activeMatches; }
    public ScoreboardManager getScoreboardManager() { return scoreboardManager; }

    public static class PlayerStats {
        public int coins = 0, xp = 0, level = 1, wins = 0, losses = 0, streak = 0;
        public String selectedEffect = "None";

        public void addWinXp(int amount) {
            xp += amount;
            while (xp >= 500) { xp -= 500; level++; }
        }
    }
}
