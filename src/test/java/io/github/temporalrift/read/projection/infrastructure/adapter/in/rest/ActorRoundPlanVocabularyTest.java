package io.github.temporalrift.read.projection.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.temporalrift.asyncapi.actorroundplanevents.GeneratedChannelContract;
import io.github.temporalrift.read.projection.domain.model.DeclarationOffer;
import io.github.temporalrift.read.projection.domain.model.RoundPlan;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.ActorRoundPlanDeclaration;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.CardCategory;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.RoundSlotTarget;
import io.github.temporalrift.read.projection.infrastructure.adapter.in.rest.v1.model.SpecialAction;

class ActorRoundPlanVocabularyTest {
    @Test
    void everySupportedReceiptChoiceCanBeServedByTheProjectionContract() {
        assertVocabulary(
                GeneratedChannelContract.Slot.values(), RoundPlan.Slot.values(), RoundSlotTarget.SlotEnum.values());
        assertVocabulary(
                GeneratedChannelContract.CardCategory.values(), RoundPlan.CardCategory.values(), CardCategory.values());
        assertVocabulary(
                GeneratedChannelContract.SpecialAction.values(),
                RoundPlan.SpecialAction.values(),
                SpecialAction.values());
        assertVocabulary(
                GeneratedChannelContract.Mode.values(),
                DeclarationOffer.Mode.values(),
                ActorRoundPlanDeclaration.ModeEnum.values());
    }

    private static void assertVocabulary(Enum<?>[] receipt, Enum<?>[] domain, Enum<?>[] rest) {
        assertThat(names(domain)).containsExactlyInAnyOrderElementsOf(names(receipt));
        assertThat(names(rest)).containsAll(names(domain));
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values)
                .map(Enum::name)
                .filter(name -> !"UNKNOWN".equals(name))
                .toList();
    }
}
