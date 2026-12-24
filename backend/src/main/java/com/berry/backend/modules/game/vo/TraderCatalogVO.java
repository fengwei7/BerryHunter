package com.berry.backend.modules.game.vo;

import java.util.List;

public record TraderCatalogVO(long rubles, List<TraderGoodVO> goods) {
}
