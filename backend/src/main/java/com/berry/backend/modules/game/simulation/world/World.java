package com.berry.backend.modules.game.simulation.world;

import com.berry.backend.modules.game.simulation.protocol.GameDefaults;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 房间世界：实体集合使用 LinkedHashMap 保证确定性遍历顺序。
 */
public final class World {

    private final Map<Long, SimEntity> entities = new LinkedHashMap<>();
    private final Map<String, SimEntity> entitiesByCode = new LinkedHashMap<>();
    private long nextEntityId = 1L;

    public SimEntity spawn(EntityType type) {
        long id = nextEntityId++;
        String code = "ent-" + id;
        SimEntity entity = new SimEntity(id, code, type);
        entities.put(id, entity);
        entitiesByCode.put(code, entity);
        return entity;
    }

    public SimEntity getById(long id) {
        return entities.get(id);
    }

    public SimEntity getByCode(String code) {
        return entitiesByCode.get(code);
    }

    public Collection<SimEntity> entities() {
        return Collections.unmodifiableCollection(entities.values());
    }

    public void remove(SimEntity entity) {
        if (entity == null) {
            return;
        }
        entities.remove(entity.getId());
        entitiesByCode.remove(entity.getCode());
    }

    public int size() {
        return entities.size();
    }
}
