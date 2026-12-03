package net.hwyz.iov.cloud.otd.vso.service.application.service;

import net.hwyz.iov.cloud.framework.common.exception.BusinessException;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelCreateDto;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelUpdateDto;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.SaleModelMediaConflictException;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.VsoErrorCode;
import net.hwyz.iov.cloud.otd.vso.service.domain.repository.OrderRepository;
import net.hwyz.iov.cloud.otd.vso.service.domain.repository.SaleModelRepository;
import net.hwyz.iov.cloud.otd.vso.service.domain.repository.WishlistRepository;
import net.hwyz.iov.cloud.otd.vso.service.infrastructure.persistence.po.SaleModelPo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 销售车型展示媒体互斥校验单元测试（OTD-VSO-DSN-CR-018 §4 / §7，INV-068）
 * <p>
 * 覆盖：图片与视频不可同时非空、视频必带封面、封面必伴随视频、两者皆空允许、
 * 修改时按“合并后的有效状态”判定（避免只传视频导致与库中图片集并存）、
 * 失败统一使用既有 {@code 201001}（不新增数字错误码）、清空视频落库为 NULL。
 *
 * @author VSO Team
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SaleModelAppService - 图片/视频互斥校验（INV-068）")
class SaleModelAppServiceSaveMutualExclusionTest {

    private static final String USER_ID = "1001";
    private static final String SALE_MODEL_CODE = "TEST_MODEL";
    private static final Long SALE_MODEL_ID = 1L;
    private static final String VIDEO_URL = "https://cos.example.com/videos/a.mp4";
    private static final String COVER_URL = "https://cos.example.com/videos/a/cover.jpg";
    private static final String IMAGE_URL = "https://cos.example.com/images/a.jpg";

    @Mock
    private SaleModelRepository saleModelRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private WishlistRepository wishlistRepository;

    @InjectMocks
    private SaleModelAppService saleModelAppService;

    private SaleModelCreateDto createDto(List<String> images, String video, String videoCover) {
        SaleModelCreateDto dto = new SaleModelCreateDto();
        dto.setSaleModelCode(SALE_MODEL_CODE);
        dto.setModelName("测试车型");
        dto.setCarlineCode("CARLINE_001");
        dto.setImages(images);
        dto.setVideo(video);
        dto.setVideoCover(videoCover);
        return dto;
    }

    private SaleModelUpdateDto updateDto(List<String> images, String video, String videoCover) {
        SaleModelUpdateDto dto = new SaleModelUpdateDto();
        dto.setId(SALE_MODEL_ID);
        dto.setSaleModelCode(SALE_MODEL_CODE);
        dto.setImages(images);
        dto.setVideo(video);
        dto.setVideoCover(videoCover);
        return dto;
    }

    private SaleModelPo existing(String imagesJson, String video, String videoCover) {
        return SaleModelPo.builder()
                .id(SALE_MODEL_ID)
                .saleModelCode(SALE_MODEL_CODE)
                .images(imagesJson)
                .video(video)
                .videoCover(videoCover)
                .build();
    }

    private void stubCreate() {
        lenient().when(saleModelRepository.existsBySaleModelCodeExcludeId(SALE_MODEL_CODE, null)).thenReturn(false);
        lenient().when(saleModelRepository.insert(any(SaleModelPo.class))).thenAnswer(invocation -> {
            SaleModelPo po = invocation.getArgument(0);
            po.setId(SALE_MODEL_ID);
            return 1;
        });
    }

    private void stubUpdate(SaleModelPo existing) {
        lenient().when(saleModelRepository.existsBySaleModelCodeExcludeId(SALE_MODEL_CODE, SALE_MODEL_ID))
                .thenReturn(false);
        lenient().when(saleModelRepository.findById(SALE_MODEL_ID)).thenReturn(Optional.of(existing));
        lenient().when(saleModelRepository.update(any(SaleModelPo.class))).thenReturn(1);
    }

    @Nested
    @DisplayName("createSaleModel 保存校验")
    class CreateTest {

        @Test
        @DisplayName("图片集与视频同时非空时拒绝保存")
        void should_reject_when_images_and_video_both_present() {
            stubCreate();

            SaleModelMediaConflictException exception = assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.createSaleModel(
                            createDto(List.of(IMAGE_URL), VIDEO_URL, COVER_URL), USER_ID));

            assertEquals("201001", exception.getErrorCode().getCode());
            verify(saleModelRepository, never()).insert(any(SaleModelPo.class));
        }

        @Test
        @DisplayName("视频非空但封面为空时拒绝保存")
        void should_reject_when_video_present_without_cover() {
            stubCreate();

            SaleModelMediaConflictException exception = assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.createSaleModel(createDto(null, VIDEO_URL, null), USER_ID));

            assertEquals("201001", exception.getErrorCode().getCode());
            verify(saleModelRepository, never()).insert(any(SaleModelPo.class));
        }

        @Test
        @DisplayName("封面非空但视频为空时拒绝保存")
        void should_reject_when_cover_present_without_video() {
            stubCreate();

            SaleModelMediaConflictException exception = assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.createSaleModel(createDto(null, "", COVER_URL), USER_ID));

            assertEquals("201001", exception.getErrorCode().getCode());
            verify(saleModelRepository, never()).insert(any(SaleModelPo.class));
        }

        @Test
        @DisplayName("图片与视频皆空允许保存，且空白视频归一为 NULL")
        void should_allow_when_both_empty() {
            stubCreate();

            assertDoesNotThrow(() -> saleModelAppService.createSaleModel(
                    createDto(new ArrayList<>(), "  ", ""), USER_ID));

            ArgumentCaptor<SaleModelPo> captor = ArgumentCaptor.forClass(SaleModelPo.class);
            verify(saleModelRepository).insert(captor.capture());
            assertNull(captor.getValue().getVideo());
            assertNull(captor.getValue().getVideoCover());
        }

        @Test
        @DisplayName("仅视频与封面（无图片）允许保存")
        void should_allow_video_with_cover_only() {
            stubCreate();

            assertDoesNotThrow(() -> saleModelAppService.createSaleModel(
                    createDto(null, VIDEO_URL, COVER_URL), USER_ID));

            ArgumentCaptor<SaleModelPo> captor = ArgumentCaptor.forClass(SaleModelPo.class);
            verify(saleModelRepository).insert(captor.capture());
            assertEquals(VIDEO_URL, captor.getValue().getVideo());
            assertEquals(COVER_URL, captor.getValue().getVideoCover());
        }

        @Test
        @DisplayName("仅图片（无视频）允许保存")
        void should_allow_images_only() {
            stubCreate();

            assertDoesNotThrow(() -> saleModelAppService.createSaleModel(
                    createDto(List.of(IMAGE_URL), null, null), USER_ID));
        }

        @Test
        @DisplayName("互斥失败使用既有参数错误码，不新增数字错误码")
        void should_reuse_invalid_param_code() {
            stubCreate();

            BusinessException exception = assertThrows(BusinessException.class,
                    () -> saleModelAppService.createSaleModel(
                            createDto(List.of(IMAGE_URL), VIDEO_URL, COVER_URL), USER_ID));

            assertEquals("201001", exception.getErrorCode().getCode());
            assertEquals(VsoErrorCode.INVALID_PARAM.getMessage(), exception.getErrorCode().getMessage());
        }
    }

    @Nested
    @DisplayName("modifySaleModel 保存校验（合并库中有效状态）")
    class ModifyTest {

        @Test
        @DisplayName("库中已有图片集，仅提交视频时拒绝保存")
        void should_reject_when_existing_images_conflict_with_new_video() {
            stubUpdate(existing("[\"" + IMAGE_URL + "\"]", null, null));

            SaleModelMediaConflictException exception = assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.modifySaleModel(updateDto(null, VIDEO_URL, COVER_URL), USER_ID));

            assertEquals("201001", exception.getErrorCode().getCode());
            verify(saleModelRepository, never()).update(any(SaleModelPo.class));
        }

        @Test
        @DisplayName("库中已有视频，仅提交图片集时拒绝保存")
        void should_reject_when_existing_video_conflict_with_new_images() {
            stubUpdate(existing(null, VIDEO_URL, COVER_URL));

            assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.modifySaleModel(updateDto(List.of(IMAGE_URL), null, null), USER_ID));

            verify(saleModelRepository, never()).update(any(SaleModelPo.class));
        }

        @Test
        @DisplayName("由视频切换为图片：清空视频与封面后允许保存并以 NULL 落库")
        void should_allow_switching_from_video_to_images() {
            stubUpdate(existing(null, VIDEO_URL, COVER_URL));

            assertDoesNotThrow(() -> saleModelAppService.modifySaleModel(
                    updateDto(List.of(IMAGE_URL), "", ""), USER_ID));

            ArgumentCaptor<SaleModelPo> captor = ArgumentCaptor.forClass(SaleModelPo.class);
            verify(saleModelRepository).update(captor.capture());
            assertNull(captor.getValue().getVideo());
            assertNull(captor.getValue().getVideoCover());
        }

        @Test
        @DisplayName("由图片切换为视频：清空图片集后允许保存")
        void should_allow_switching_from_images_to_video() {
            stubUpdate(existing("[\"" + IMAGE_URL + "\"]", null, null));

            assertDoesNotThrow(() -> saleModelAppService.modifySaleModel(
                    updateDto(new ArrayList<>(), VIDEO_URL, COVER_URL), USER_ID));
        }

        @Test
        @DisplayName("未提交视频字段时保持既有视频，不误判清空")
        void should_keep_existing_video_when_field_absent() {
            stubUpdate(existing(null, VIDEO_URL, COVER_URL));

            assertDoesNotThrow(() -> saleModelAppService.modifySaleModel(
                    updateDto(null, null, null), USER_ID));

            ArgumentCaptor<SaleModelPo> captor = ArgumentCaptor.forClass(SaleModelPo.class);
            verify(saleModelRepository).update(captor.capture());
            assertEquals(VIDEO_URL, captor.getValue().getVideo());
            assertEquals(COVER_URL, captor.getValue().getVideoCover());
        }

        @Test
        @DisplayName("库中视频存在但封面缺失的脏数据，保存时要求补封面")
        void should_reject_incomplete_legacy_media_state() {
            stubUpdate(existing(null, VIDEO_URL, null));

            assertThrows(SaleModelMediaConflictException.class,
                    () -> saleModelAppService.modifySaleModel(updateDto(null, null, null), USER_ID));

            verify(saleModelRepository, never()).update(any(SaleModelPo.class));
        }
    }
}
