/*
 * Copyright (C) 2016 MCME
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.mcmiddleearth.guidebook;

import com.mcmiddleearth.guidebook.area.AreaFolder;
import com.mcmiddleearth.guidebook.area.AreaMarkers;
import com.mcmiddleearth.guidebook.area.AreaStore;
import com.mcmiddleearth.guidebook.command.DuplicateNotice;
import com.mcmiddleearth.guidebook.command.GuidebookRootBrigadier;
import com.mcmiddleearth.guidebook.events.GuidebookSendEvent;
import com.mcmiddleearth.guidebook.text.ReloadReport;
import com.mcmiddleearth.guidebook.webmap.NoWebMap;
import com.mcmiddleearth.guidebook.webmap.WebMap;
import com.mcmiddleearth.guidebook.webmap.dynmap.DynmapWebMap;
import com.mcmiddleearth.guidebook.welcome.ChatDisplay;
import com.mcmiddleearth.guidebook.welcome.ChosenDisplayNotice;
import com.mcmiddleearth.guidebook.welcome.ConfigUpgrade;
import com.mcmiddleearth.guidebook.welcome.DisplayRegistry;
import com.mcmiddleearth.guidebook.welcome.DisplaySwitchboard;
import com.mcmiddleearth.guidebook.welcome.OptedOutYamlFile;
import com.mcmiddleearth.guidebook.welcome.Watchman;
import com.mcmiddleearth.guidebook.welcome.WatchmanListener;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.InstantSource;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * @author Eriol_Eandur
 */
public class GuidebookPlugin extends JavaPlugin {

    private static final long INITIAL_DELAY_TICKS = 0L;
    private static final long INTERVAL_TICKS = 20L;

    private static GuidebookPlugin pluginInstance;

    private WebMap webMap = new NoWebMap();

    private AreaStore areaStore;

    private DisplaySwitchboard displaySwitchboard;
    private Watchman watchman;

    public static GuidebookPlugin getPluginInstance() {
        return pluginInstance;
    }

    @Override
    public void onEnable() {
        pluginInstance = this;
        useWebMap();
        areaStore = new AreaStore(
                new AreaFolder(getDataFolder()),
                webMap.layer(AreaMarkers.LAYER_ID, AreaMarkers.LAYER_LABEL, true),
                getLogger());
        ReloadReport.forLog(areaStore.reload()).forEach(getLogger()::info);

        startWatchman();

        // Register the command with the description and aliases declared as annotations
        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            GuidebookRootBrigadier.register(event.registrar());
        });

        getLogger().info("Enabled!");
    }

    @Override
    public void onDisable() {
        if (watchman != null) {
            watchman.close();
        }
        webMap.close();
    }

    /**
     * The server's Display, public so the Edit dialog can preview a Description as it shows it. Other plugins register
     * theirs through the {@link DisplayRegistry} service instead.
     */
    public DisplaySwitchboard getDisplaySwitchboard() {
        return displaySwitchboard;
    }

    /** Reads config.yml again and has Welcomes use the Display it now chooses (ADR 0010). */
    public void reloadDisplay() {
        reloadConfig();
        displaySwitchboard.choose(chosenDisplay());
    }

    private String chosenDisplay() {
        return getConfig().getString(DisplaySwitchboard.CONFIG_KEY, DisplaySwitchboard.CHAT);
    }

    /** Holds every Area, keeping its file and its marker on the Web map up to date. */
    public AreaStore getAreaStore() {
        return areaStore;
    }

    /** Notices players entering Areas and gives them their Welcomes. */
    public Watchman getWatchman() {
        return watchman;
    }

    /** config.yml as it is in Guidebook's jar. */
    private YamlConfiguration shippedConfig() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(getResource("config.yml"), "config.yml is missing from Guidebook's jar"),
                StandardCharsets.UTF_8));
    }

    private void useWebMap() {
        if (getServer().getPluginManager().isPluginEnabled("dynmap")) {
            webMap = DynmapWebMap.create();
            getLogger().info("Drawing Guidebook areas on Dynmap.");
        } else {
            getLogger().info("Dynmap isn't running, so Guidebook areas aren't drawn on a Web map.");
        }
    }

    private void startWatchman() {
        OptedOutYamlFile optedOutFile = new OptedOutYamlFile(getDataFolder(), getLogger());
        // Before config.yml is first read, since Bukkit keeps what it read then
        saveDefaultConfig();
        ConfigUpgrade.run(getDataFolder(), optedOutFile, shippedConfig(), getLogger());

        displaySwitchboard = new DisplaySwitchboard(chosenDisplay(), new ChatDisplay(this), getLogger());
        // Bukkit drops it when Guidebook disables
        getServer()
                .getServicesManager()
                .register(DisplayRegistry.class, displaySwitchboard, this, ServicePriority.Normal);

        watchman = new Watchman(
                displaySwitchboard,
                (player, areaName) -> {
                    GuidebookSendEvent event = new GuidebookSendEvent(player, areaName);
                    event.callEvent();
                    return event.isCancelled();
                },
                InstantSource.system(),
                (ticks, task) -> getServer().getScheduler().runTaskLater(this, task, ticks),
                optedOutFile);

        getServer().getPluginManager().registerEvents(new WatchmanListener(watchman), this);
        getServer().getPluginManager().registerEvents(new ChosenDisplayNotice(displaySwitchboard, this), this);
        getServer().getPluginManager().registerEvents(new DuplicateNotice(areaStore, this), this);
        getServer()
                .getScheduler()
                .scheduleSyncRepeatingTask(
                        this,
                        () -> watchman.tick(areaStore.all(), Bukkit.getOnlinePlayers()),
                        INITIAL_DELAY_TICKS,
                        INTERVAL_TICKS);
    }
}
