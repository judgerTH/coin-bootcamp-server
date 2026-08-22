package com.coinbootcamp.be.dto;

import java.util.List;

/** myUserId를 같이 내려주는 이유: 프론트가 쓰는 X-User-Id는 그냥 dev 식별용 원값이고
 * (예: "1") 실제 DB userId(예: 2)와 다를 수 있어서, "내 순위"를 하이라이트하려면
 * 서버가 로그인한 사람의 진짜 userId를 알려줘야 한다. */
public record RankingResponse(
        List<RankingEntryDto> entries,
        Long myUserId
) {
}
