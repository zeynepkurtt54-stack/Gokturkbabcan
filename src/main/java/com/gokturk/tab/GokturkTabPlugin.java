package com.gokturk.tab;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class GokturkTabPlugin extends JavaPlugin implements Listener {

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.legacySection();

    private static final List<String> WAVE_FRAMES = Arrays.asList(
            "§6§l^ §e§lGöktürkSmp §6§l^",
            "§e§l» §6§lGöktürkSmp §e§l«",
            "§c§lv §e§lGöktürkSmp §c§lv",
            "§a§l• §b§lGöktürkSmp §a§l•"
    );

    private Object luckPermsApi;
    private String tabHeader;
    private String tabFooterTemplate;
    private boolean useLpTags;
    private boolean addStarAndCrescent;
    private int animStep = 0;

    @Override
    public void onEnable() {
        setupDefaultConfig();
        loadConfigValues();
        hookLuckPerms();

        Bukkit.getPluginManager().registerEvents(this, this);

        for (Player online : Bukkit.getOnlinePlayers()) {
            applyTabToPlayer(online);
        }

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            animStep = (animStep + 1) % WAVE_FRAMES.size();
            for (Player online : Bukkit.getOnlinePlayers()) {
                applyTabToPlayer(online);
            }
        }, 10L, 10L);
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    private void setupDefaultConfig() {
        FileConfiguration cfg = getConfig();
        cfg.addDefault("ayarlar.tab-ust", "&6&lGöktürk");
        cfg.addDefault("ayarlar.tab-alt", "&fAktif Oyuncu: &a%online%\n&bhttps://discord.gg/aMeUUxyef &fadresine gelip rank alabilirsiniz!\n&e/vip &fyaz ve &a3 günlük vip &fkazan!");
        cfg.addDefault("ayarlar.lp-tab-kullan", true);
        cfg.addDefault("ayarlar.ay-yildiz-ekle", false);
        cfg.options().copyDefaults(true);
        saveConfig();
    }

    private void loadConfigValues() {
        FileConfiguration cfg = getConfig();
        tabHeader = color(cfg.getString("ayarlar.tab-ust", "&6&lGöktürk"));
        tabFooterTemplate = cfg.getString(
                "ayarlar.tab-alt",
                "&fAktif Oyuncu: &a%online%\n&bhttps://discord.gg/aMeUUxyef &fadresine gelip rank alabilirsiniz!\n&e/vip &fyaz ve &a3 günlük vip &fkazan!"
        );
        useLpTags = cfg.getBoolean("ayarlar.lp-tab-kullan", true);
        addStarAndCrescent = cfg.getBoolean("ayarlar.ay-yildiz-ekle", false);
    }

    private void hookLuckPerms() {
        try {
            Plugin lp = Bukkit.getPluginManager().getPlugin("LuckPerms");
            if (lp != null) {
                Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider");
                Method getMethod = providerClass.getMethod("get");
                luckPermsApi = getMethod.invoke(null);
            }
        } catch (Throwable ignored) {
            luckPermsApi = null;
        }
    }

    private String color(String text) {
        return text == null ? "" : text.replace("&", "§");
    }

    private String getLpTag(Player player) {
        if (!useLpTags || luckPermsApi == null) {
            return "";
        }
        try {
            Method getUserManager = luckPermsApi.getClass().getMethod("getUserManager");
            Object userManager = getUserManager.invoke(luckPermsApi);
            Method getUser = userManager.getClass().getMethod("getUser", UUID.class);
            Object user = getUser.invoke(userManager, player.getUniqueId());
            if (user != null) {
                Object cachedData = user.getClass().getMethod("getCachedData").invoke(user);
                Object metaData = cachedData.getClass().getMethod("getMetaData").invoke(cachedData);
                String prefix = (String) metaData.getClass().getMethod("getPrefix").invoke(metaData);
                String suffix = (String) metaData.getClass().getMethod("getSuffix").invoke(metaData);

                StringBuilder sb = new StringBuilder();
                if (prefix != null && !prefix.isEmpty()) {
                    sb.append(color(prefix));
                }
                if (suffix != null && !suffix.isEmpty()) {
                    sb.append(color(suffix));
                }
                return sb.toString().trim();
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private String buildFooterForPlayer(Player player) {
        int onlineCount = Bukkit.getOnlinePlayers().size();
        String parsed = tabFooterTemplate
                .replace("%online%", String.valueOf(onlineCount))
                .replace("%oyuncu_sayisi%", String.valueOf(onlineCount));
        return color(parsed);
    }

    private void applyTabToPlayer(Player player) {
        if (!player.isOnline()) {
            return;
        }

        String lpTag = getLpTag(player);
        String symbol = addStarAndCrescent ? "§c☾★ " : "";
        String gokturkAnimTag = WAVE_FRAMES.get(animStep);
        String lpPart = lpTag.isEmpty() ? "" : lpTag + " ";
        String fullTabName = symbol + gokturkAnimTag + " " + lpPart + "§f" + player.getName();

        player.playerListName(SERIALIZER.deserialize(fullTabName));
        player.sendPlayerListHeaderAndFooter(
                SERIALIZER.deserialize(tabHeader),
                SERIALIZER.deserialize(buildFooterForPlayer(player))
        );
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this, () -> applyTabToPlayer(event.getPlayer()), 5L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().toLowerCase(Locale.ROOT).equals("tabreload")) {
            return false;
        }
        if (!sender.isOp() && !sender.hasPermission("gokturk.tab.reload")) {
            sender.sendMessage("§cBu komutu sadece yetkililer kullanabilir.");
            return true;
        }
        reloadConfig();
        loadConfigValues();
        hookLuckPerms();
        for (Player online : Bukkit.getOnlinePlayers()) {
            applyTabToPlayer(online);
        }
        sender.sendMessage("§aTAB ve LuckPerms tag ayarlari yenilendi.");
        return true;
    }
                      }
