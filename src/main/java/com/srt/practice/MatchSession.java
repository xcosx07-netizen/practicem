package com.srt.practice;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class MatchSession {

    private final PracticePlugin plugin;
    private final PracticePlugin.GameModeType mode;
    private final Player p1;
    private final Player p2;

    private int savedLevel1, savedLevel2;
    private float savedExp1, savedExp2;
    private int elapsedSeconds = 0;
    private boolean finished = false;

    public MatchSession(PracticePlugin plugin, PracticePlugin.GameModeType mode, Player p1, Player p2) {
        this.plugin = plugin;
        this.mode = mode;
        this.p1 = p1;
        this.p2 = p2;
    }

    public PracticePlugin.GameModeType getMode() {
        return mode;
    }

    public void startCountdownThenMatch() {
        new BukkitRunnable() {
            int wait = 20;

            @Override
            public void run() {
                if (!p1.isOnline() || !p2.isOnline()) {
                    cancelMatch("Match cancelled because a player disconnected.");
                    cancel();
                    return;
                }
                if (wait <= 0) {
                    cancel();
                    beginMatch();
                    return;
                }
                p1.sendActionBar(ChatColor.YELLOW + "Teleporting in " + ChatColor.WHITE + wait + "s");
                p2.sendActionBar(ChatColor.YELLOW + "Teleporting in " + ChatColor.WHITE + wait + "s");
                wait--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void beginMatch() {
        Location loc1 = plugin.getLocation(mode.name().toLowerCase() + ".p1");
        Location loc2 = plugin.getLocation(mode.name().toLowerCase() + ".p2");

        savedLevel1 = p1.getLevel();
        savedExp1 = p1.getExp();
        savedLevel2 = p2.getLevel();
        savedExp2 = p2.getExp();

        p1.setLevel(0);
        p1.setExp(0f);
        p2.setLevel(0);
        p2.setExp(0f);

        if (loc1 != null) p1.teleport(loc1);
        if (loc2 != null) p2.teleport(loc2);

        giveKit(p1);
        giveKit(p2);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (finished || !p1.isOnline() || !p2.isOnline()) {
                    cancel();
                    return;
                }
                elapsedSeconds++;
                plugin.getScoreboardManager().updateMatchBoard(p1, p2, mode, elapsedSeconds);
                plugin.getScoreboardManager().updateMatchBoard(p2, p1, mode, elapsedSeconds);

                if (elapsedSeconds >= 600) {
                    finishDraw();
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private ItemStack enchant(ItemStack item, Enchantment ench, int level) {
        if (item == null) return null;
        item.addUnsafeEnchantment(ench, level);
        return item;
    }

    private ItemStack splashPotion(PotionEffectType type, int durationTicks, int amp, int amount) {
        ItemStack pot = new ItemStack(Material.SPLASH_POTION, amount);
        PotionMeta meta = (PotionMeta) pot.getItemMeta();
        if (meta != null) {
            meta.addCustomEffect(new PotionEffect(type, durationTicks, amp), true);
            pot.setItemMeta(meta);
        }
        return pot;
    }

    private void giveKit(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();

        if (mode == PracticePlugin.GameModeType.CRYSTAL) {
            // Armor (Netherite)
            inv.setHelmet(enchant(new ItemStack(Material.NETHERITE_HELMET), Enchantment.PROTECTION, 4));
            inv.setChestplate(enchant(new ItemStack(Material.NETHERITE_CHESTPLATE), Enchantment.PROTECTION, 4));
            inv.setLeggings(enchant(new ItemStack(Material.NETHERITE_LEGGINGS), Enchantment.BLAST_PROTECTION, 4));
            inv.setBoots(enchant(new ItemStack(Material.NETHERITE_BOOTS), Enchantment.PROTECTION, 4));
            inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));

            // Hotbar (slots 0..8)
            inv.setItem(0, enchant(new ItemStack(Material.NETHERITE_SWORD), Enchantment.SHARPNESS, 5));
            inv.setItem(1, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(2, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 64));
            inv.setItem(3, new ItemStack(Material.OBSIDIAN, 64));
            inv.setItem(4, new ItemStack(Material.END_CRYSTAL, 64));
            inv.setItem(5, new ItemStack(Material.CROSSBOW));
            inv.setItem(6, new ItemStack(Material.ENDER_CHEST, 64));
            inv.setItem(7, new ItemStack(Material.GLOWSTONE, 64));
            inv.setItem(8, new ItemStack(Material.TOTEM_OF_UNDYING));

            // Row 1 (slots 9..17)
            inv.setItem(9, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(10, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(11, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 64));
            inv.setItem(12, new ItemStack(Material.OBSIDIAN, 64));
            inv.setItem(13, new ItemStack(Material.END_CRYSTAL, 64));
            inv.setItem(14, new ItemStack(Material.TIPPED_ARROW, 64));
            inv.setItem(15, splashPotion(PotionEffectType.INSTANT_HEALTH, 1, 1, 64));
            inv.setItem(16, splashPotion(PotionEffectType.REGENERATION, 900, 1, 64));
            inv.setItem(17, new ItemStack(Material.SHIELD));

            // Row 2 (slots 18..26)
            inv.setItem(18, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(19, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            for (int s = 20; s <= 25; s++) inv.setItem(s, new ItemStack(Material.TOTEM_OF_UNDYING));
            inv.setItem(26, enchant(new ItemStack(Material.NETHERITE_AXE), Enchantment.EFFICIENCY, 5));

            // Row 3 (slots 27..35)
            inv.setItem(27, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(28, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            for (int s = 29; s <= 34; s++) inv.setItem(s, new ItemStack(Material.TOTEM_OF_UNDYING));
            inv.setItem(35, enchant(new ItemStack(Material.NETHERITE_PICKAXE), Enchantment.EFFICIENCY, 5));
        } else {
            // Mace Kit (from screenshot 2: Netherite armor + Elytra in hotbar, Mace, Wind Charges, Potions)
            inv.setHelmet(enchant(new ItemStack(Material.NETHERITE_HELMET), Enchantment.PROTECTION, 4));
            inv.setChestplate(enchant(new ItemStack(Material.NETHERITE_CHESTPLATE), Enchantment.PROTECTION, 4));
            inv.setLeggings(enchant(new ItemStack(Material.NETHERITE_LEGGINGS), Enchantment.PROTECTION, 4));
            inv.setBoots(enchant(new ItemStack(Material.NETHERITE_BOOTS), Enchantment.PROTECTION, 4));
            inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));

            // Hotbar (slots 0..8)
            inv.setItem(0, enchant(new ItemStack(Material.NETHERITE_SWORD), Enchantment.SHARPNESS, 5));
            inv.setItem(1, splashPotion(PotionEffectType.INSTANT_HEALTH, 1, 1, 1));
            inv.setItem(2, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(3, new ItemStack(Material.WIND_CHARGE, 64));
            inv.setItem(4, new ItemStack(Material.ELYTRA));
            inv.setItem(5, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 64));
            inv.setItem(6, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(7, enchant(new ItemStack(Material.MACE), Enchantment.DENSITY, 5));
            inv.setItem(8, new ItemStack(Material.TOTEM_OF_UNDYING));

            // Row 1 (slots 9..17)
            inv.setItem(9, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(10, enchant(new ItemStack(Material.NETHERITE_AXE), Enchantment.SHARPNESS, 5));
            inv.setItem(11, splashPotion(PotionEffectType.INSTANT_HEALTH, 1, 1, 1));
            inv.setItem(12, splashPotion(PotionEffectType.INSTANT_HEALTH, 1, 1, 1));
            inv.setItem(13, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(14, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(15, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(16, new ItemStack(Material.WIND_CHARGE, 64));
            inv.setItem(17, enchant(new ItemStack(Material.MACE), Enchantment.DENSITY, 5));

            // Row 2 (slots 18..26)
            inv.setItem(18, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            inv.setItem(19, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(20, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(21, new ItemStack(Material.SHULKER_BOX));
            inv.setItem(22, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(23, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(24, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(25, splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            inv.setItem(26, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 64));

            // Row 3 (slots 27..35)
            inv.setItem(27, new ItemStack(Material.RESPAWN_ANCHOR, 16));
            for (int s = 28; s <= 34; s++) {
                inv.setItem(s, (s % 2 == 0)
                        ? splashPotion(PotionEffectType.INSTANT_HEALTH, 1, 1, 1)
                        : splashPotion(PotionEffectType.SPEED, 1800, 1, 1));
            }
            inv.setItem(35, new ItemStack(Material.SHIELD));
        }
    }

    public void finishWin(Player winner, Player loser) {
        if (finished) return;
        finished = true;

        PracticePlugin.PlayerStats wStats = plugin.getStats(winner.getUniqueId());
        PracticePlugin.PlayerStats lStats = plugin.getStats(loser.getUniqueId());

        wStats.wins++;
        wStats.streak++;
        wStats.coins += 25;
        wStats.addWinXp(135);
        lStats.losses++;
        lStats.streak = 0;

        winner.spawnParticle(Particle.TOTEM_OF_UNDYING, winner.getLocation().add(0, 1, 0), 40);
        winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);

        winner.sendMessage(PartyManager.PREFIX + ChatColor.GREEN + "You won! +135 XP and +25 Coins");
        loser.sendMessage(PartyManager.PREFIX + ChatColor.RED + "You lost the match.");

        returnToLobby();
    }

    private void finishDraw() {
        if (finished) return;
        finished = true;
        p1.sendMessage(PartyManager.PREFIX + ChatColor.YELLOW + "Time limit reached (10:00) — Draw!");
        p2.sendMessage(PartyManager.PREFIX + ChatColor.YELLOW + "Time limit reached (10:00) — Draw!");
        returnToLobby();
    }

    public void handleDisconnect(Player left) {
        if (finished) return;
        Player other = left.getUniqueId().equals(p1.getUniqueId()) ? p2 : p1;
        if (other.isOnline()) {
            finishWin(other, left);
        }
    }

    private void cancelMatch(String reason) {
        finished = true;
        if (p1.isOnline()) p1.sendMessage(PartyManager.PREFIX + ChatColor.RED + reason);
        if (p2.isOnline()) p2.sendMessage(PartyManager.PREFIX + ChatColor.RED + reason);
        returnToLobby();
    }

    private void returnToLobby() {
        plugin.getActiveMatches().remove(p1.getUniqueId());
        plugin.getActiveMatches().remove(p2.getUniqueId());

        Location lobby = plugin.getLocation("lobby");
        restoreAndSend(p1, savedLevel1, savedExp1, lobby);
        restoreAndSend(p2, savedLevel2, savedExp2, lobby);
    }

    private void restoreAndSend(Player p, int lvl, float exp, Location lobby) {
        if (!p.isOnline()) return;
        p.getInventory().clear();
        p.setLevel(lvl);
        p.setExp(exp);
        if (lobby != null) p.teleport(lobby);
        plugin.giveLobbyHotbar(p);
        plugin.getScoreboardManager().updateLobbyBoard(p);
    }
}
