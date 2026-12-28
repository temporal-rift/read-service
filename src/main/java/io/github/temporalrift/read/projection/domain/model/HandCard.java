package io.github.temporalrift.read.projection.domain.model;

import java.util.UUID;

public record HandCard(UUID cardInstanceId, String cardType, String grade) {

    public boolean isPlayable(Phase phase, int eraNumber, int maxEras) {
        return switch (cardType) {
            case "TRACE" -> !(phase == Phase.ACTION_ROUND_1 && eraNumber == 1);
            case "JAM", "SCAN", "INTERCEPT" -> phase != Phase.ACTION_ROUND_3;
            case "STALL" -> eraNumber < maxEras && (phase == Phase.ACTION_ROUND_1 || phase == Phase.ACTION_ROUND_2);
            case "STABILIZE", "DETONATE" ->
                phase != Phase.ACTION_ROUND_1 && phase != Phase.ACTION_ROUND_2 && phase != Phase.ACTION_ROUND_3;
            default -> true;
        };
    }

    public HandCard(UUID cardInstanceId, String cardType) {
        this(cardInstanceId, cardType, "I");
    }
}
