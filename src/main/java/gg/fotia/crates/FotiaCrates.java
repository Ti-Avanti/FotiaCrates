package gg.fotia.crates;

import gg.fotia.crates.animation.AnimationManager;
import gg.fotia.crates.command.CrateCommand;
import gg.fotia.crates.config.ConfigManager;
import gg.fotia.crates.crate.CrateManager;
import gg.fotia.crates.crate.CrateLocation;
import gg.fotia.crates.crate.CrateBlockInteraction;
import gg.fotia.crates.crate.CrateBlockPlacement;
import gg.fotia.crates.hook.CustomBlockSupport;
import gg.fotia.crates.hook.CraftEngineAccess;
import gg.fotia.crates.hook.CraftEngineBlockSupport;
import gg.fotia.crates.hook.CraftEngineListener;
import gg.fotia.crates.hook.EnchantmentSlotsHook;
import gg.fotia.crates.hook.ItemsAdderBlockSupport;
import gg.fotia.crates.crate.CratePresentationManager;
import gg.fotia.crates.crate.OpenSessionManager;
import gg.fotia.crates.data.AsyncPlayerDataManager;
import gg.fotia.crates.database.DatabaseManager;
import gg.fotia.crates.gui.GuiManager;
import gg.fotia.crates.history.HistoryManager;
import gg.fotia.crates.hologram.HologramManager;
import gg.fotia.crates.hook.FotiaCratesExpansion;
import gg.fotia.crates.key.KeyManager;
import gg.fotia.crates.key.distribution.KeyDistributionManager;
import gg.fotia.crates.lang.LanguageManager;
import gg.fotia.crates.listener.BlockListener;
import gg.fotia.crates.listener.EntityInteractPacketListener;
import gg.fotia.crates.listener.GuiListener;
import gg.fotia.crates.listener.ModelLifecycleListener;
import gg.fotia.crates.listener.PlayerListener;
import gg.fotia.crates.modelengine.ModelEngineManager;
import gg.fotia.crates.particle.ParticleManager;
import gg.fotia.crates.pity.PityManager;
import gg.fotia.crates.reward.PendingRewardManager;
import gg.fotia.crates.reward.RewardItemDeliveryService;
import gg.fotia.crates.reward.settlement.RewardSettlementCoordinator;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class FotiaCrates extends JavaPlugin {

    private static FotiaCrates instance;
    private ConfigManager configManager;
    private LanguageManager languageManager;
    private DatabaseManager databaseManager;
    private CrateManager crateManager;
    private KeyManager keyManager;
    private gg.fotia.crates.key.CrateKeyNetwork keyNetwork;
    private KeyDistributionManager keyDistributionManager;
    private GuiManager guiManager;
    private HistoryManager historyManager;
    private PityManager pityManager;
    private AsyncPlayerDataManager asyncPlayerDataManager;
    private ModelEngineManager modelEngineManager;
    private PendingRewardManager pendingRewardManager;
    private RewardItemDeliveryService rewardItemDeliveryService;
    private EnchantmentSlotsHook enchantmentSlots;
    private RewardSettlementCoordinator rewardSettlementCoordinator;
    private HologramManager hologramManager;
    private ParticleManager particleManager;
    private AnimationManager animationManager;
    private OpenSessionManager openSessionManager;
    private CratePresentationManager cratePresentationManager;
    private EntityInteractPacketListener entityInteractPacketListener;
    private Economy economy;
    private CustomBlockSupport customBlockSupport = CustomBlockSupport.NONE;

    private CraftEngineAccess craftEngine = CraftEngineAccess.NONE;
    public CraftEngineAccess getCraftEngine() { return craftEngine; }

    public CustomBlockSupport getCustomBlockSupport() { return customBlockSupport; }

    @Override
    public void onEnable() {
        instance = this;

        // 加载配置
        configManager = new ConfigManager(this);
        configManager.loadConfigs();
        enchantmentSlots = new EnchantmentSlotsHook(this);

        // 加载多语言系统
        languageManager = new LanguageManager(this);

        // 初始化数据库
        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            getLogger().severe("Failed to initialize database! Disabling plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        asyncPlayerDataManager = new AsyncPlayerDataManager(this);

        // 初始化管理器
        keyManager = new KeyManager(this);
        keyDistributionManager = new KeyDistributionManager(this);
        if (getServer().getPluginManager().isPluginEnabled("CraftEngine")) {
            craftEngine = new CraftEngineBlockSupport(this);
        }
        crateManager = new CrateManager(this);
        guiManager = new GuiManager(this);
        historyManager = new HistoryManager(this);
        pityManager = new PityManager(this);
        modelEngineManager = new ModelEngineManager(this);
        pendingRewardManager = new PendingRewardManager(this);
        rewardItemDeliveryService = new RewardItemDeliveryService(this);
        try {
            rewardSettlementCoordinator = new RewardSettlementCoordinator(this);
        } catch (java.io.IOException | java.sql.SQLException | IllegalArgumentException exception) {
            getLogger().severe("Could not initialize durable reward settlement: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        hologramManager = new HologramManager(this);
        particleManager = new ParticleManager(this);
        animationManager = new AnimationManager(this);
        openSessionManager = new OpenSessionManager();
        cratePresentationManager = new CratePresentationManager(this);
        keyDistributionManager.start();
        asyncPlayerDataManager.start();
        keyNetwork = new gg.fotia.crates.key.CrateKeyNetwork(this, rewardSettlementCoordinator.journal().ownerId());
        keyNetwork.start();

        // 加载抽奖箱
        crateManager.loadCrates();

        // 加载抽奖箱位置
        crateManager.loadLocations();
        modelEngineManager.startHealthCheck();
        particleManager.start();

        // 延迟生成模型和全息显示（等待世界加载完成）
        getServer().getScheduler().runTaskLater(this, () -> {
            // 为已放置的宝箱生成模型
            spawnAllCrateModels();
            // 创建全息显示
            hologramManager.createAllHolograms();
        }, 40L); // 延迟2秒

        // 设置Vault经济
        setupEconomy();

        // 注册命令
        CrateCommand crateCommand = new CrateCommand(this);
        getCommand("crate").setExecutor(crateCommand);
        getCommand("crate").setTabCompleter(crateCommand);

        // 注册监听器
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        CrateBlockInteraction blockInteraction = new CrateBlockInteraction(this);
        CrateBlockPlacement blockPlacement = new CrateBlockPlacement(this);
        if (getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            ItemsAdderBlockSupport itemsAdder = new ItemsAdderBlockSupport(this, blockInteraction, blockPlacement);
            getServer().getPluginManager().registerEvents(itemsAdder, this);
            customBlockSupport = itemsAdder;
            getLogger().info("ItemsAdder custom block support enabled.");
        }
        if (craftEngine != CraftEngineAccess.NONE) {
            getServer().getPluginManager().registerEvents(new CraftEngineListener(this, blockInteraction, blockPlacement), this);
            customBlockSupport = CustomBlockSupport.combine(customBlockSupport, craftEngine);
        }
        getServer().getPluginManager().registerEvents(new BlockListener(this, blockInteraction, blockPlacement), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new ModelLifecycleListener(this), this);

        // 注册PacketEvents数据包监听器（用于模型左键预览）
        entityInteractPacketListener = new EntityInteractPacketListener(this);
        entityInteractPacketListener.register();
        enchantmentSlots.registerPreviewPackets();

        // 注册PlaceholderAPI扩展
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new FotiaCratesExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered!");
        }

        getLogger().info("FotiaCrates has been enabled!");
    }

    @Override
    public void onDisable() {
        craftEngine.closeAll();
        if (enchantmentSlots != null) enchantmentSlots.close();
        if (keyNetwork != null) keyNetwork.close();
        if (rewardSettlementCoordinator != null) rewardSettlementCoordinator.beginShutdown();
        if (entityInteractPacketListener != null) {
            entityInteractPacketListener.unregister();
        }
        if (cratePresentationManager != null) cratePresentationManager.cancelAll();
        if (animationManager != null) {
            animationManager.close();
        }
        if (guiManager != null) guiManager.getFutureMenus().close();
        if (openSessionManager != null) {
            openSessionManager.clear();
        }
        if (hologramManager != null) {
            hologramManager.cleanup();
        }
        if (particleManager != null) {
            particleManager.cancel();
        }
        if (modelEngineManager != null) {
            modelEngineManager.cleanup();
        }
        if (pendingRewardManager != null) {
            pendingRewardManager.beginShutdown();
        }
        if (keyDistributionManager != null) {
            keyDistributionManager.shutdown();
        }
        boolean persistenceStopped = true;
        if (asyncPlayerDataManager != null) {
            persistenceStopped = asyncPlayerDataManager.shutdown();
        }
        if (rewardSettlementCoordinator != null && persistenceStopped) {
            rewardSettlementCoordinator.finishShutdown();
        }
        if (pendingRewardManager != null) {
            if (persistenceStopped) {
                pendingRewardManager.flushPendingInserts();
            } else if (pendingRewardManager.getUnflushedInsertCount() > 0) {
                getLogger().severe("Could not safely flush "
                        + pendingRewardManager.getUnflushedInsertCount()
                        + " pending reward inserts because the persistence worker is still running.");
            }
        }
        if (crateManager != null) crateManager.shutdownConfigurationStore();
        if (keyManager != null) keyManager.shutdownConfigurationWriter();
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("FotiaCrates has been disabled!");
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            getLogger().warning("Vault not found! Economy features will be disabled.");
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            getLogger().warning("No economy provider found! Economy features will be disabled.");
            return false;
        }
        economy = rsp.getProvider();
        getLogger().info("Vault economy hooked successfully!");
        return true;
    }

    public void sendReloadResult(org.bukkit.command.CommandSender sender) {
        String key = crateManager.hasLoadErrors() ? "reload-failed" : "reload-success";
        var placeholders = LanguageManager.placeholders("crates", String.join(", ", crateManager.getLoadErrors()));
        if (sender instanceof org.bukkit.entity.Player player) languageManager.send(player, key, placeholders);
        else sender.sendMessage(languageManager.getMessage(key, placeholders));
    }

    public void reload() {
        reload(null);
    }

    public void reload(org.bukkit.command.CommandSender sender) {
        var previousLocations = crateManager.getCrateLocations();
        crateManager.reloadLocations(() -> {
            applyReload(previousLocations);
            if (sender != null) sendReloadResult(sender);
        }, key -> {
            if (sender != null) sender.sendMessage(languageManager.getMessage(key));
        });
    }

    private void applyReload(List<CrateLocation> previousLocations) {
        animationManager.cancelWorldDraws();
        cratePresentationManager.cancelAll();
        craftEngine.closeAll();
        configManager.loadConfigs();
        cratePresentationManager.models().tracks().reload();
        languageManager.reload();
        keyManager.reload();
        crateManager.loadCrates();
        guiManager.reload();
        hologramManager.reload();
        particleManager.restart();
        asyncPlayerDataManager.reload();
        if (keyNetwork != null) keyNetwork.start();
        keyDistributionManager.refreshOnlinePlayers();
        modelEngineManager.reconcileLoadedModels(previousLocations);
        modelEngineManager.restartHealthCheck();
    }

    /**
     * 为所有已放置的宝箱生成模型
     */
    private void spawnAllCrateModels() {
        modelEngineManager.reconcileLoadedModels(null);
    }

    public RewardSettlementCoordinator getRewardSettlementCoordinator() {
        return rewardSettlementCoordinator;
    }

    public CratePresentationManager getCratePresentationManager() {
        return cratePresentationManager;
    }

    public static FotiaCrates getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public LanguageManager getLanguageManager() {
        return languageManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public CrateManager getCrateManager() {
        return crateManager;
    }

    public KeyManager getKeyManager() {
        return keyManager;
    }

    public KeyDistributionManager getKeyDistributionManager() {
        return keyDistributionManager;
    }

    public GuiManager getGuiManager() {
        return guiManager;
    }

    public HistoryManager getHistoryManager() {
        return historyManager;
    }

    public PityManager getPityManager() {
        return pityManager;
    }

    public AsyncPlayerDataManager getAsyncPlayerDataManager() {
        return asyncPlayerDataManager;
    }

    public ModelEngineManager getModelEngineManager() {
        return modelEngineManager;
    }

    public PendingRewardManager getPendingRewardManager() {
        return pendingRewardManager;
    }

    public RewardItemDeliveryService getRewardItemDeliveryService() {
        return rewardItemDeliveryService;
    }

    public EnchantmentSlotsHook getEnchantmentSlots() {
        return enchantmentSlots;
    }

    public HologramManager getHologramManager() {
        return hologramManager;
    }

    public ParticleManager getParticleManager() {
        return particleManager;
    }

    public AnimationManager getAnimationManager() {
        return animationManager;
    }

    public OpenSessionManager getOpenSessionManager() {
        return openSessionManager;
    }

    public Economy getEconomy() {
        return economy;
    }

    public boolean hasEconomy() {
        return economy != null;
    }
}
