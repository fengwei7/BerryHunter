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

    public static TraderConfig defaults() {
        Map<String, Good> goods = new LinkedHashMap<>();
        goods.put("ak74m", new Good("ak74m", 32000, 16000));
        goods.put("pm", new Good("pm", 6500, 3000));
        goods.put("ammo_545", new Good("ammo_545", 900, 300));
        goods.put("ammo_918", new Good("ammo_918", 480, 150));
        goods.put("bandage", new Good("bandage", 300, 80));
        goods.put("m4a1", new Good("m4a1", 28000, 14000));
        goods.put("mp5", new Good("mp5", 12000, 6000));
        goods.put("ammo_556", new Good("ammo_556", 1000, 350));
        goods.put("ammo_919", new Good("ammo_919", 400, 130));
        goods.put("gold_chain", new Good("gold_chain", 0, 1200));
        goods.put("hard_drive", new Good("hard_drive", 0, 800));
        goods.put("dog_tag_scav", new Good("dog_tag_scav", 0, 500));
        goods.put("dog_tag_boss", new Good("dog_tag_boss", 0, 1500));
        return new TraderConfig(goods);
    }
}
