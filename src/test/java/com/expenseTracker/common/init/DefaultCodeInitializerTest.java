package com.expenseTracker.common.init;

import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.entity.CodeGroup;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeGroupRepository;
import com.expenseTracker.code.repository.CodeRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 서버 시작 시 공통코드는 '없는 것만' 추가하고, 이미 있는 코드는 건드리지 않는다 */
class DefaultCodeInitializerTest {

    @Test
    void 빈_DB면_모든_그룹과_코드를_넣는다() {
        CodeGroupRepository groupRepo = mock(CodeGroupRepository.class);
        CodeRepository codeRepo = mock(CodeRepository.class);
        when(groupRepo.findById(anyString())).thenReturn(Optional.empty());
        when(groupRepo.save(any(CodeGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(codeRepo.existsById(any(CodeId.class))).thenReturn(false);

        new DefaultCodeInitializer(groupRepo, codeRepo).run(null);

        ArgumentCaptor<CodeGroup> groups = ArgumentCaptor.forClass(CodeGroup.class);
        verify(groupRepo, atLeastOnce()).save(groups.capture());
        assertThat(groups.getAllValues()).extracting(CodeGroup::getGroupId)
                .containsExactly("ROLE", "LOGLEVEL", "ACCOUNTTYPE", "EXPENSECYCLE", "CATEGORY", "INCOMETYPE", "ISSUER", "EXPENSESTATUS");

        ArgumentCaptor<Code> codes = ArgumentCaptor.forClass(Code.class);
        verify(codeRepo, atLeastOnce()).save(codes.capture());
        assertThat(codes.getAllValues()).hasSize(3 + 4 + 3 + 8 + 13 + 5 + 19 + 2);
        // '기타' 카테고리는 항상 마지막 순서
        assertThat(codes.getAllValues()).filteredOn(c -> c.getId().getCodeId().equals("CATEGORY_006"))
                .singleElement().extracting(Code::getSortSn).isEqualTo(99);
    }

    @Test
    void 이미_있는_그룹과_코드는_건드리지_않고_빠진_코드만_넣는다() {
        CodeGroupRepository groupRepo = mock(CodeGroupRepository.class);
        CodeRepository codeRepo = mock(CodeRepository.class);
        when(groupRepo.findById(anyString())).thenAnswer(inv ->
                Optional.of(CodeGroup.builder().groupId(inv.getArgument(0)).groupNm("기존").build()));
        // CATEGORY_011(생활)만 없는 상태
        when(codeRepo.existsById(any(CodeId.class))).thenAnswer(inv ->
                !((CodeId) inv.getArgument(0)).getCodeId().equals("CATEGORY_011"));

        new DefaultCodeInitializer(groupRepo, codeRepo).run(null);

        verify(groupRepo, never()).save(any());
        ArgumentCaptor<Code> codes = ArgumentCaptor.forClass(Code.class);
        verify(codeRepo).save(codes.capture());
        assertThat(codes.getValue().getId().getCodeId()).isEqualTo("CATEGORY_011");
        assertThat(codes.getValue().getCodeNm()).isEqualTo("생활");
        assertThat(List.of(codes.getValue().getUseAt())).containsExactly("Y");
    }
}
