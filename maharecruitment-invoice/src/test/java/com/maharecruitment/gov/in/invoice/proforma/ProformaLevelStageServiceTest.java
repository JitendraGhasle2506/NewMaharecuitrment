package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;

class ProformaLevelStageServiceTest {

    private static final ProformaActor LEVEL_ONE = new ProformaActor("app@x.org", 1, ProformaStage.APPROVE);

    private ProformaLevelStageRepository repository;
    private ProformaLevelStageService service;

    @BeforeEach
    void setUp() {
        repository = mock(ProformaLevelStageRepository.class);
        when(repository.findAll()).thenReturn(Map.of());
        service = new ProformaLevelStageService(repository, mock(com.maharecruitment.gov.in.auth.repository.UserRepository.class));
    }

    private static Map<Integer, LevelSetting> settings(ProformaStage l2, ProformaStage l3, ProformaStage l4,
            ProformaStage l5) {
        Map<Integer, LevelSetting> map = new LinkedHashMap<>();
        map.put(1, new LevelSetting(ProformaStage.APPROVE, true));
        map.put(2, new LevelSetting(l2, true));
        map.put(3, new LevelSetting(l3, true));
        map.put(4, new LevelSetting(l4, true));
        map.put(5, new LevelSetting(l5, true));
        return map;
    }

    @Test
    void defaultsApplyUntilSettingsAreStored() {
        assertThat(service.stages()).containsEntry(1, ProformaStage.APPROVE).containsEntry(2, ProformaStage.REVIEW)
                .containsEntry(3, ProformaStage.GENERATE).containsEntry(5, ProformaStage.GENERATE);
        assertThat(service.stageFor(9)).isEqualTo(ProformaStage.NONE);
    }

    @Test
    void storedSettingsOverrideDefaultsButLevelOneAlwaysApproves() {
        when(repository.findAll()).thenReturn(Map.of(1, new ProformaLevelStageRepository.StoredLevel("GENERATE", true), 3, new ProformaLevelStageRepository.StoredLevel("REVIEW", true), 4, new ProformaLevelStageRepository.StoredLevel("NONE", false)));
        assertThat(service.stageFor(1)).isEqualTo(ProformaStage.APPROVE);
        assertThat(service.stageFor(3)).isEqualTo(ProformaStage.REVIEW);
        assertThat(service.stageFor(4)).isEqualTo(ProformaStage.NONE);
    }

    @Test
    void taxInvoicePermissionIsStoredAndAtLeastOneLevelMustKeepIt() {
        when(repository.findAll()).thenReturn(Map.of(3, new ProformaLevelStageRepository.StoredLevel("GENERATE", false)));
        assertThat(service.settingFor(3).taxInvoice()).isFalse();
        assertThat(service.settingFor(4).taxInvoice()).isTrue();
        Map<Integer, LevelSetting> none = new LinkedHashMap<>();
        settings(ProformaStage.REVIEW, ProformaStage.GENERATE, ProformaStage.GENERATE, ProformaStage.GENERATE)
                .forEach((level, setting) -> none.put(level, new LevelSetting(setting.stage(), false)));
        assertThatThrownBy(() -> service.update(none, LEVEL_ONE)).isInstanceOf(TaxInvoiceException.class)
                .hasMessageContaining("tax invoices");
    }

    @Test
    void levelOneSavesAValidChange() {
        service.update(settings(ProformaStage.GENERATE, ProformaStage.REVIEW, ProformaStage.GENERATE,
                ProformaStage.NONE), LEVEL_ONE);
        verify(repository).upsert(3, ProformaStage.REVIEW, true, "app@x.org");
        verify(repository).upsert(5, ProformaStage.NONE, true, "app@x.org");
        verify(repository).upsert(1, ProformaStage.APPROVE, true, "app@x.org");
    }

    @Test
    void onlyLevelOneCanChangeSettings() {
        ProformaActor reviewer = new ProformaActor("rev@x.org", 2, ProformaStage.REVIEW);
        assertThatThrownBy(() -> service.update(settings(ProformaStage.REVIEW, ProformaStage.GENERATE,
                ProformaStage.GENERATE, ProformaStage.GENERATE), reviewer)).isInstanceOf(TaxInvoiceException.class);
        verify(repository, never()).upsert(anyInt(), any(), anyBoolean(), any());
    }

    @Test
    void everyStepMustStayCovered() {
        assertThatThrownBy(() -> service.update(settings(ProformaStage.GENERATE, ProformaStage.GENERATE,
                ProformaStage.GENERATE, ProformaStage.GENERATE), LEVEL_ONE))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("review");
        assertThatThrownBy(() -> service.update(settings(ProformaStage.REVIEW, ProformaStage.REVIEW,
                ProformaStage.REVIEW, ProformaStage.NONE), LEVEL_ONE))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("generate");
        verify(repository, never()).upsert(anyInt(), any(), anyBoolean(), any());
    }

    @Test
    void levelOneCannotBeMovedAwayFromApproving() {
        Map<Integer, LevelSetting> changed = settings(ProformaStage.REVIEW, ProformaStage.GENERATE,
                ProformaStage.GENERATE, ProformaStage.GENERATE);
        changed.put(1, new LevelSetting(ProformaStage.NONE, true));
        assertThatThrownBy(() -> service.update(changed, LEVEL_ONE)).isInstanceOf(TaxInvoiceException.class)
                .hasMessageContaining("Level 1 always approves");
    }

    @Test
    void missingChoiceIsRejected() {
        Map<Integer, LevelSetting> changed = settings(ProformaStage.REVIEW, ProformaStage.GENERATE,
                ProformaStage.GENERATE, ProformaStage.GENERATE);
        changed.put(4, new LevelSetting(null, true));
        assertThatThrownBy(() -> service.update(changed, LEVEL_ONE)).isInstanceOf(TaxInvoiceException.class)
                .hasMessageContaining("Level 4");
    }
}
