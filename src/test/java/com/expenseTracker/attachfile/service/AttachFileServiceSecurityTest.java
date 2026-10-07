package com.expenseTracker.attachfile.service;

import com.expenseTracker.attachfile.entity.AttachFile;
import com.expenseTracker.attachfile.entity.AttachFileId;
import com.expenseTracker.attachfile.repository.AttachFileRepository;
import com.expenseTracker.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 첨부파일 — 그룹ID 형식으로 경로 조작을 막고, 본인이 올린 파일만 조회·다운로드·삭제·추가할 수 있다 */
class AttachFileServiceSecurityTest {

    private static final String GROUP = "11111111-2222-3333-4444-555555555555";
    private static final String OWNER = "owner";
    private static final String OTHER = "intruder";
    private static final String NOT_FOUND = "파일을 찾을 수 없습니다.";

    @TempDir
    Path uploadDir;

    private AttachFileRepository repository;
    private AttachFileService service;

    @BeforeEach
    void setUp() {
        repository = mock(AttachFileRepository.class);
        service = new AttachFileService(repository);
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());
        ReflectionTestUtils.setField(service, "allowedExtensionsProp", "png,txt");
        ReflectionTestUtils.setField(service, "blockedExtensionsProp", "");
        ReflectionTestUtils.invokeMethod(service, "initExtensionRules");
    }

    private AttachFile file(String fileId, String uploader) {
        return AttachFile.builder()
                .id(AttachFileId.builder().fileGroupId(GROUP).fileId(fileId).build())
                .orgFileNm("a.txt").saveFileNm(fileId + ".txt").filePath(uploadDir.resolve("a.txt").toString())
                .fileExt("txt").sortSn(1).delAt("N").rgsUserId(uploader).build();
    }

    private static MockMultipartFile txt() {
        return new MockMultipartFile("files", "memo.txt", "text/plain", "hello".getBytes());
    }

    @Test
    void 그룹ID에_경로_조작이_들어가면_저장하지_않는다() {
        assertThatThrownBy(() -> service.upload("../../evil", List.of(txt()), OWNER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
        verify(repository, never()).saveAll(any());
        assertThat(uploadDir.getParent().resolve("evil")).doesNotExist();
    }

    @Test
    void 남이_올린_그룹에는_파일을_추가할_수_없다() {
        when(repository.findByIdFileGroupIdOrderBySortSn(GROUP)).thenReturn(List.of(file("f1", OWNER)));

        assertThatThrownBy(() -> service.upload(GROUP, List.of(txt()), OTHER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
        verify(repository, never()).saveAll(any());
    }

    @Test
    void 새_그룹은_업로드_폴더_안에_저장된다() throws Exception {
        var saved = service.upload(null, List.of(txt()), OWNER);

        Path groupDir = uploadDir.resolve(saved.getFirst().fileGroupId());
        try (var files = Files.list(groupDir)) {
            assertThat(files.count()).isEqualTo(1);
        }
    }

    @Test
    void 남의_그룹_목록은_볼_수_없다() {
        when(repository.findByIdFileGroupIdOrderBySortSn(GROUP)).thenReturn(List.of(file("f1", OWNER)));

        assertThat(service.findByGroup(GROUP, OWNER)).hasSize(1);
        assertThatThrownBy(() -> service.findByGroup(GROUP, OTHER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
    }

    @Test
    void 남의_파일은_다운로드하거나_삭제할_수_없다() {
        AttachFile f = file("f1", OWNER);
        when(repository.findById(AttachFileId.builder().fileGroupId(GROUP).fileId("f1").build())).thenReturn(Optional.of(f));

        assertThatThrownBy(() -> service.download(GROUP, "f1", OTHER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
        assertThatThrownBy(() -> service.delete(GROUP, "f1", OTHER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
        assertThat(f.getDelAt()).isEqualTo("N");

        service.delete(GROUP, "f1", OWNER);
        assertThat(f.getDelAt()).isEqualTo("Y");
    }

    @Test
    void 내역에_연결하는_그룹은_비었거나_본인_것이어야_한다() {
        when(repository.findByIdFileGroupIdOrderBySortSn(GROUP)).thenReturn(List.of(file("f1", OWNER)));

        service.validateGroupOwner(null, OTHER);
        service.validateGroupOwner(GROUP, OWNER);
        assertThatThrownBy(() -> service.validateGroupOwner(GROUP, OTHER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
    }

    @Test
    void 서버가_발급한_적_없는_그룹ID는_업로드나_연결에_쓸_수_없다() {
        when(repository.findByIdFileGroupIdOrderBySortSn(GROUP)).thenReturn(List.of());

        assertThatThrownBy(() -> service.upload(GROUP, List.of(txt()), OWNER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
        assertThatThrownBy(() -> service.validateGroupOwner(GROUP, OWNER))
                .isInstanceOf(BusinessException.class).hasMessage(NOT_FOUND);
    }

    @Test
    void 내역_삭제는_그룹에서_본인이_올린_파일만_지운다() {
        AttachFile mine = file("f1", OWNER);
        AttachFile others = file("f2", OTHER);
        when(repository.findByIdFileGroupIdOrderBySortSn(GROUP)).thenReturn(List.of(mine, others));

        service.deleteByGroup(GROUP, OWNER);

        assertThat(mine.getDelAt()).isEqualTo("Y");
        assertThat(others.getDelAt()).isEqualTo("N");
    }
}
