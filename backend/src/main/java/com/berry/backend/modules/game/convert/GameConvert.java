package com.berry.backend.modules.game.convert;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.vo.HideoutVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 游戏模块 Entity → VO 转换
 */
@Mapper(componentModel = "spring")
public interface GameConvert {

    /**
     * PlayerHideout + PlayerCharacter → HideoutVO
     * <p>
     * 字段名一致时自动映射；PlayerHideout 提供 rubles/hideoutLevel 等，
     * PlayerCharacter 提供 healthMax/staminaMax 等。
     */
    @Mapping(source = "hideout.rubles", target = "rubles")
    @Mapping(source = "hideout.hideoutLevel", target = "hideoutLevel")
    @Mapping(source = "hideout.facilityLevels", target = "facilityLevels")
    @Mapping(source = "hideout.safeBoxSize", target = "safeBoxSize")
    @Mapping(source = "hideout.stashItems", target = "stashItems")
    @Mapping(source = "hideout.loadoutPresets", target = "loadoutPresets")
    @Mapping(source = "hideout.version", target = "version")
    @Mapping(source = "character.healthMax", target = "healthMax")
    @Mapping(source = "character.staminaMax", target = "staminaMax")
    @Mapping(source = "character.carryWeightMax", target = "carryWeightMax")
    @Mapping(source = "character.skills", target = "skills")
    @Mapping(source = "character.stats", target = "stats")
    HideoutVO toHideoutVO(PlayerHideout hideout, PlayerCharacter character);
}
