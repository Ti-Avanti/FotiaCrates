package gg.fotia.crates.reward;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Random;

/**
 * Shared weight calculations for reward previews and animation frames.
 */
public final class RewardProbability {

    private RewardProbability() {
    }

    public static double percentage(Reward reward, List<? extends Reward> rewards) {
        if (reward == null) {
            return 0.0;
        }

        return percentage(reward, totalWeight(rewards));
    }

    public static double percentage(Reward reward, double totalWeight) {
        if (reward == null || totalWeight <= 0.0 || !Double.isFinite(totalWeight)) return 0.0;

        return positiveWeight(reward.getChance()) / totalWeight * 100.0;
    }

    public static String format(double percentage) {
        if (!Double.isFinite(percentage) || percentage <= 0.0) {
            return "0%";
        }

        BigDecimal precise = BigDecimal.valueOf(percentage);
        BigDecimal rounded = precise.setScale(2, RoundingMode.HALF_UP);
        if (rounded.signum() == 0) {
            rounded = precise.round(new MathContext(2, RoundingMode.HALF_UP));
        }
        String value = rounded
                .stripTrailingZeros()
                .toPlainString();
        return value + "%";
    }

    public static String formatWeight(double weight) {
        return Double.isFinite(weight)
                ? BigDecimal.valueOf(weight).stripTrailingZeros().toPlainString() : "0";
    }

    public static Reward select(List<? extends Reward> rewards, Random random) {
        if (rewards == null || rewards.isEmpty()) {
            return null;
        }

        double totalWeight = totalWeight(rewards);
        if (totalWeight <= 0.0 || !Double.isFinite(totalWeight)) return null;

        double roll = random.nextDouble() * totalWeight;
        double cumulative = 0.0;
        Reward lastEligible = null;
        for (Reward reward : rewards) {
            double weight = positiveWeight(reward.getChance());
            if (weight == 0) continue;
            lastEligible = reward;
            cumulative += weight;
            if (roll < cumulative) {
                return reward;
            }
        }

        // 浮点舍入也不能把奖品落到权重为零的末项。
        return lastEligible;
    }

    public static double totalWeight(List<? extends Reward> rewards) {
        if (rewards == null) {
            return 0.0;
        }

        return rewards.stream()
                .mapToDouble(reward -> positiveWeight(reward.getChance()))
                .sum();
    }

    private static double positiveWeight(double weight) {
        return Double.isFinite(weight) && weight > 0.0 ? weight : 0.0;
    }
}
