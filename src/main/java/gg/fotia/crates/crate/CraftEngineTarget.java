package gg.fotia.crates.crate;

import java.util.UUID;

/** 方块按注册 ID 校验，家具还需匹配持久化的主体实体。 */
public record CraftEngineTarget(String id, UUID entityId) {
    public static CraftEngineTarget read(String id, String entity) {
        if (id == null || id.isBlank()) return null;
        return new CraftEngineTarget(id, entity == null ? null : UUID.fromString(entity));
    }
}
