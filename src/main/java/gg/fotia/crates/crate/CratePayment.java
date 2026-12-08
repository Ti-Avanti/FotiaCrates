package gg.fotia.crates.crate;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.lang.LanguageManager;
import net.milkbowl.vault.economy.Economy;
import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;

/** 菜单和结算共用同一份报价；余额只按可支付的整抽次数计算。 */
public final class CratePayment {
    public record Quote(CrateOpenPrices.Price price, int paidDraws, int keyDraws, int missingKeys, String failure) {
        public BigDecimal amount() { return price.total(paidDraws); }

        int paidDrawsFor(int awarded) {
            return price.keyFirst() ? Math.max(0, awarded - keyDraws) : Math.min(awarded, paidDraws);
        }

        public void sendFailure(FotiaCrates plugin, Player player) {
            sendFailure(plugin, player, failure, paidDraws);
        }

        void sendFailure(FotiaCrates plugin, Player player, String reason, int currencyDraws) {
            var lang = plugin.getLanguageManager();
            lang.send(player, reason, LanguageManager.placeholders("amount", price.total(currencyDraws).toPlainString(),
                    "currency", lang.getRawMessage(player, "currency-" + price.currency().key()),
                    "keys", Integer.toString(keyDraws), "missing", Integer.toString(missingKeys)));
        }
    }

    public static Quote quote(FotiaCrates plugin, Player player, CrateOpenPrices.Price price, int draws, int ownedKeys) {
        int priorityKeys = price.keyFirst() ? Math.min(draws, ownedKeys) : 0;
        int currencyDraws = draws - priorityKeys;
        if (currencyDraws == 0) return new Quote(price, 0, priorityKeys, 0, null);

        try {
            Wallet wallet = wallet(plugin, player, price.currency());
            if (price.keyFirst() || !price.keyFallback()) {
                String failure = paymentFailure(wallet, price.total(currencyDraws));
                return new Quote(price, currencyDraws, priorityKeys, 0, failure);
            }

            int funded = 0;
            if (wallet != null) {
                BigDecimal total = price.total(draws);
                if (!wallet.supports(price.unit())) {
                    return new Quote(price, draws, 0, 0, "payment-invalid-amount");
                }
                BigDecimal balance = wallet.balance().max(BigDecimal.ZERO);
                funded = balance.compareTo(total) >= 0 ? draws : balance.divideToIntegralValue(price.unit()).intValueExact();
            }
            int keys = draws - funded;
            int missing = Math.max(0, keys - ownedKeys);
            String failure = missing == 0 ? null : wallet == null ? "payment-unavailable-keys" : "payment-shortfall";
            return new Quote(price, funded, keys, missing, failure);
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().log(Level.WARNING, "Could not read " + price.currency().key() + " balance for " + player.getUniqueId(), exception);
            return new Quote(price, currencyDraws, priorityKeys, 0, "payment-failed");
        }
    }

    record Debit(String failure, BooleanSupplier refund) {
        static Debit failed(String message) { return new Debit(message, null); }
        static Debit paid(BooleanSupplier refund) { return new Debit(null, refund); }

        void refund(FotiaCrates plugin, UUID playerId, CrateOpenPrices.Price price, int draws) {
            String error = "Could not refund " + price.total(draws).toPlainString() + " "
                    + price.currency().key() + " to " + playerId;
            try {
                if (!refund.getAsBoolean()) plugin.getLogger().severe(error);
            } catch (RuntimeException | LinkageError exception) {
                plugin.getLogger().log(Level.SEVERE, error, exception);
            }
        }
    }

    static CompletableFuture<Debit> chargePoints(FotiaCrates plugin, UUID player, int amount) {
        try {
            return PointsAccount.charge(plugin, player, amount);
        } catch (RuntimeException | LinkageError error) {
            plugin.getLogger().log(Level.WARNING, "PlayerPoints payment unavailable", error);
            return CompletableFuture.completedFuture(Debit.failed("payment-unavailable"));
        }
    }

    static Debit withdraw(FotiaCrates plugin, Player player, CrateOpenPrices.Price price, int draws) {
        BigDecimal total = price.total(draws);
        try {
            Wallet wallet = wallet(plugin, player, price.currency());
            String failure = paymentFailure(wallet, total);
            if (failure != null) return Debit.failed(failure);
            if (!(wallet instanceof VaultAccount vault) || !vault.take(total)) return Debit.failed("payment-failed");
            return Debit.paid(() -> vault.refund(total));
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().log(Level.WARNING, "Could not charge " + player.getUniqueId()
                    + " " + total.toPlainString() + " " + price.currency().key(), exception);
            return Debit.failed("payment-failed");
        }
    }

    private static String paymentFailure(Wallet wallet, BigDecimal total) {
        if (wallet == null) return "payment-unavailable";
        if (!wallet.supports(total)) return "payment-invalid-amount";
        return wallet.balance().compareTo(total) < 0 ? "payment-insufficient" : null;
    }

    private interface Wallet {
        BigDecimal balance();
        boolean supports(BigDecimal total);
    }

    private static Wallet wallet(FotiaCrates plugin, Player player, CrateOpenPrices.Currency currency) {
        var plugins = plugin.getServer().getPluginManager();
        return switch (currency) {
            case MONEY -> plugins.isPluginEnabled("Vault") ? VaultAccount.find(plugin, player) : null;
            case POINTS -> plugins.isPluginEnabled("PlayerPoints") ? PointsAccount.find(player.getUniqueId()) : null;
        };
    }

    private record VaultAccount(Economy economy, Player player) implements Wallet {
        static Wallet find(FotiaCrates plugin, Player player) {
            var registration = plugin.getServer().getServicesManager().getRegistration(Economy.class);
            return registration == null ? null : new VaultAccount(registration.getProvider(), player);
        }

        public BigDecimal balance() { return BigDecimal.valueOf(economy.getBalance(player)); }

        public boolean supports(BigDecimal total) {
            int digits = economy.fractionalDigits();
            return Double.isFinite(total.doubleValue()) && (digits < 0 || total.stripTrailingZeros().scale() <= digits);
        }

        public boolean take(BigDecimal total) {
            double amount = total.doubleValue();
            return economy.has(player, amount) && economy.withdrawPlayer(player, amount).transactionSuccess();
        }

        public boolean refund(BigDecimal total) { return economy.depositPlayer(player, total.doubleValue()).transactionSuccess(); }
    }

    private record PointsAccount(PlayerPointsAPI points, UUID playerId) implements Wallet {
        static Wallet find(UUID playerId) {
            return new PointsAccount(PlayerPoints.getInstance().getAPI(), playerId);
        }

        private static boolean usesFotiaOrders() {
            return PlayerPoints.getInstance().getDescription().getVersion().contains("-fotia");
        }

        public BigDecimal balance() {
            int available = usesFotiaOrders() ? points.available(playerId, "FotiaCrates") : points.look(playerId);
            return BigDecimal.valueOf(available);
        }
        public boolean supports(BigDecimal total) { return total.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0; }
        static CompletableFuture<Debit> charge(FotiaCrates plugin, UUID player, int amount) {
            var api = PlayerPoints.getInstance().getAPI();
            if (usesFotiaOrders()) return FotiaOrders.charge(plugin, api, player, amount);
            if (api.look(player) < amount) return CompletableFuture.completedFuture(Debit.failed("payment-insufficient"));
            if (!api.take(player, amount)) return CompletableFuture.completedFuture(Debit.failed("payment-failed"));
            return CompletableFuture.completedFuture(Debit.paid(() -> api.give(player, amount)));
        }
    }

    // 订单回执类型仅存在于 Fotia 版，单独加载，避免标准版在链接时缺少该类型。
    private static final class FotiaOrders {
        static CompletableFuture<Debit> charge(FotiaCrates plugin, PlayerPointsAPI api, UUID player, int amount) {
            UUID order = UUID.randomUUID();
            return api.spendAsync(player, order, amount, "Crate", "FotiaCrates", true).handle((receipt, error) -> {
                if (error != null) {
                    if ("insufficient".equals(error.getMessage())) return Debit.failed("payment-insufficient");
                    plugin.getLogger().log(Level.WARNING, "Crate payment failed " + order, error);
                    return Debit.failed("payment-failed");
                }
                return Debit.paid(() -> {
                    api.refundSpendAsync(player, order, amount, "FotiaCrates").whenComplete((refund, failure) -> {
                        if (failure != null) plugin.getLogger().log(Level.SEVERE, "Crate refund failed " + order, failure);
                    });
                    return true;
                });
            });
        }
    }
}
