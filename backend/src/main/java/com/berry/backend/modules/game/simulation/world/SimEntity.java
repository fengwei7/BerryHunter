package com.berry.backend.modules.game.simulation.world;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 模拟实体：只持有身份与纯数据组件，不含业务逻辑。
 */
public final class SimEntity {

    private final long id;
    private final String code;
    private final EntityType type;
    private final Map<Class<?>, Object> components = new LinkedHashMap<>();

    public SimEntity(long id, String code, EntityType type) {
        this.id = id;
        this.code = code;
        this.type = type;
    }

    public long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public EntityType getType() {
        return type;
    }

    public <T> T get(Class<T> type) {
        return type.cast(components.get(type));
    }

    public <T> T require(Class<T> type) {
        T component = get(type);
        if (component == null) {
            throw new IllegalStateException("Missing component " + type.getSimpleName() + " on entity " + code);
        }
        return component;
    }

    public <T> void put(Class<T> type, T component) {
        components.put(type, component);
    }
}
