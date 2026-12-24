package com.berry.backend.modules.game.simulation.trader;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 商人商品配置（买入价/卖出价；buyPrice=0 表示商人不卖该物品，sellPrice=0 表示不收购）。
 */
public final class TraderConfig {

    public record Good(String itemId, int buyPrice, int sellPrice) {
        public Good {
            if (itemId == null || itemId.isBlank() || buyPrice < 0 || sellPrice < 0) {
                throw new IllegalArgumentException("Invalid trader good: " + itemId);
            }
        }
    }

    private final Map<String, Good> goods;

    public TraderConfig(Map<String, Good> goods) {
        this.goods = Collections.unmodifiableMap(new LinkedHashMap<>(goods));
    }

    public Good good(String itemId) {
        return goods.get(itemId);
    }

    public Map<String, Good> goods() {
        return goods;
    }

    public boolean hasGood(String itemId) {
        return goods.containsKey(itemId);
    }

}
