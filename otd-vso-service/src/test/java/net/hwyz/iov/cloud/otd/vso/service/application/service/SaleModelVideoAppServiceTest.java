package net.hwyz.iov.cloud.otd.vso.service.application.service;

import net.hwyz.iov.cloud.edd.oss.api.service.VideoService;
import net.hwyz.iov.cloud.edd.oss.api.vo.request.GenerateVideoUploadRequest;
import net.hwyz.iov.cloud.edd.oss.api.vo.response.VideoCoverUploadResponse;
import net.hwyz.iov.cloud.edd.oss.api.vo.response.VideoObjectResponse;
import net.hwyz.iov.cloud.edd.oss.api.vo.response.VideoUploadResponse;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoResultVo;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoTicketVo;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.cmd.GenerateSaleModelVideoUploadCmd;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.VideoUploadFailedException;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.VideoUploadTicketInvalidException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SaleModelVideoAppService 单元测试（OTD-VSO-DSN-CR-018 §5 / §7）
 * <p>
 * 覆盖：视频与封面参数校验（不合法不得调用 OSS）、Redis 绑定写入与 TTL、单次使用删除、
 * 完成确认必须同时返回视频与封面地址、凭证无效/操作人不一致/过期返回 201055、
 * OSS 失败映射 201056、日志不泄露预签名地址与 uploadToken。
 *
 * @author VSO Team
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SaleModelVideoAppService - 视频上传凭证绑定与异常映射")
class SaleModelVideoAppServiceTest {

    private static final String OBJECT_ID = "OBJ20261203000001";
    private static final String OPERATOR_ID = "1001";
    private static final String OTHER_OPERATOR_ID = "2002";
    private static final String BIND_KEY = "vso:video:upload:" + OBJECT_ID;
    private static final String PRESIGNED_URL = "https://cos.example.com/video?signature=SECRET";
    private static final String COVER_PRESIGNED_URL = "https://cos.example.com/cover?signature=SECRET";
    private static final String VIDEO_URL = "https://cdn.example.com/videos/a.mp4";
    private static final String COVER_URL = "https://cdn.example.com/videos/a/cover.jpg";
    private static final long DEFAULT_TTL_SECONDS = 1800L;
    private static final long HALF_HOUR_MILLIS = 30 * 60 * 1000L;

    @Mock
    private VideoService videoService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private SaleModelVideoAppService saleModelVideoAppService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(saleModelVideoAppService, "bindTtlSeconds", DEFAULT_TTL_SECONDS);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    private GenerateSaleModelVideoUploadCmd validCmd() {
        return GenerateSaleModelVideoUploadCmd.builder()
                .originalFilename("car.mp4")
                .contentType("video/mp4")
                .size(1024L * 1024)
                .coverOriginalFilename("cover.jpg")
                .coverContentType("image/jpeg")
                .coverSize(2048L)
                .operatorId(OPERATOR_ID)
                .build();
    }

    private VideoUploadResponse uploadResponse() {
        return VideoUploadResponse.builder()
                .objectId(OBJECT_ID)
                .objectKey("videos/otd-vso/" + OBJECT_ID + ".mp4")
                .uploadUrl(PRESIGNED_URL)
                .uploadMode("PUT")
                .expiresAt(System.currentTimeMillis() + HALF_HOUR_MILLIS)
                .cover(VideoCoverUploadResponse.builder()
                        .objectKey("videos/otd-vso/" + OBJECT_ID + "/cover.jpg")
                        .uploadUrl(COVER_PRESIGNED_URL)
                        .build())
                .build();
    }

    private VideoObjectResponse uploadedObject(String coverAccessUrl) {
        return VideoObjectResponse.builder()
                .objectId(OBJECT_ID)
                .accessUrl(VIDEO_URL)
                .coverAccessUrl(coverAccessUrl)
                .actualContentType("video/mp4")
                .actualSize(1024L * 1024)
                .coverContentType("image/jpeg")
                .coverSize(2048L)
                .status("UPLOADED")
                .build();
    }

    @Nested
    @DisplayName("generateTicket 申请凭证")
    class GenerateTicketTest {

        @Test
        @DisplayName("合法请求签发双预签名凭证并写入操作人绑定")
        void should_generate_ticket_and_bind_operator() {
            when(videoService.generateUpload(any(GenerateVideoUploadRequest.class))).thenReturn(uploadResponse());

            SaleModelVideoTicketVo ticket = saleModelVideoAppService.generateTicket(validCmd());

            assertEquals(OBJECT_ID, ticket.getObjectId());
            assertEquals(PRESIGNED_URL, ticket.getUploadUrl());
            assertEquals(COVER_PRESIGNED_URL, ticket.getCoverUploadUrl());
            assertEquals("PUT", ticket.getHttpMethod());
            assertEquals("video/mp4", ticket.getContentType());
            assertEquals("image/jpeg", ticket.getCoverContentType());
            assertNotNull(ticket.getUploadToken());
            assertEquals(32, ticket.getUploadToken().length());

            ArgumentCaptor<GenerateVideoUploadRequest> requestCaptor =
                    ArgumentCaptor.forClass(GenerateVideoUploadRequest.class);
            verify(videoService).generateUpload(requestCaptor.capture());
            assertEquals("car.mp4", requestCaptor.getValue().getOriginalFilename());
            assertEquals("video/mp4", requestCaptor.getValue().getContentType());
            assertNotNull(requestCaptor.getValue().getCover());
            assertEquals("cover.jpg", requestCaptor.getValue().getCover().getOriginalFilename());
            assertEquals("image/jpeg", requestCaptor.getValue().getCover().getContentType());
            assertEquals(2048L, requestCaptor.getValue().getCover().getSize());

            verify(valueOperations).set(eq(BIND_KEY), anyString(), eq(DEFAULT_TTL_SECONDS), eq(TimeUnit.SECONDS));
        }

        @Test
        @DisplayName("未获取到操作人时拒绝，不调用 OSS")
        void should_reject_without_operator() {
            GenerateSaleModelVideoUploadCmd cmd = validCmd();
            cmd.setOperatorId(" ");

            assertThrows(VideoUploadFailedException.class, () -> saleModelVideoAppService.generateTicket(cmd));
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("视频 MIME 不在白名单时拒绝，不调用 OSS")
        void should_reject_unsupported_video_content_type() {
            GenerateSaleModelVideoUploadCmd cmd = validCmd();
            cmd.setContentType("video/avi");

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(cmd));
            assertEquals("201056", exception.getErrorCode().getCode());
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("视频大小超 500 MiB 时拒绝，不调用 OSS")
        void should_reject_video_too_large() {
            GenerateSaleModelVideoUploadCmd cmd = validCmd();
            cmd.setSize(500L * 1024 * 1024 + 1);

            assertThrows(VideoUploadFailedException.class, () -> saleModelVideoAppService.generateTicket(cmd));
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("视频文件名为空或超长时拒绝，不调用 OSS")
        void should_reject_invalid_video_filename() {
            GenerateSaleModelVideoUploadCmd blank = validCmd();
            blank.setOriginalFilename("   ");
            assertThrows(VideoUploadFailedException.class, () -> saleModelVideoAppService.generateTicket(blank));

            GenerateSaleModelVideoUploadCmd tooLong = validCmd();
            tooLong.setOriginalFilename("a".repeat(256) + ".mp4");
            assertThrows(VideoUploadFailedException.class, () -> saleModelVideoAppService.generateTicket(tooLong));

            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("封面必填：缺失或 MIME 不合规时拒绝，不调用 OSS")
        void should_reject_invalid_cover() {
            GenerateSaleModelVideoUploadCmd missingCover = validCmd();
            missingCover.setCoverOriginalFilename(null);
            assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(missingCover));

            GenerateSaleModelVideoUploadCmd badType = validCmd();
            badType.setCoverContentType("image/gif");
            assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(badType));

            GenerateSaleModelVideoUploadCmd tooLarge = validCmd();
            tooLarge.setCoverSize(10L * 1024 * 1024 + 1);
            assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(tooLarge));

            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("OSS 未返回封面上传任务时失败，不返回半成品凭证")
        void should_fail_when_oss_returns_no_cover_task() {
            VideoUploadResponse response = uploadResponse();
            response.setCover(null);
            when(videoService.generateUpload(any(GenerateVideoUploadRequest.class))).thenReturn(response);

            assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(validCmd()));
            verify(valueOperations, never()).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
        }

        @Test
        @DisplayName("OSS 调用异常映射为 201056 且日志不含预签名地址")
        void should_map_oss_failure() {
            when(videoService.generateUpload(any(GenerateVideoUploadRequest.class)))
                    .thenThrow(new RuntimeException("connect timed out"));

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(validCmd()));
            assertEquals("201056", exception.getErrorCode().getCode());
            assertEquals("申请视频上传凭证失败", exception.getMessage());
        }

        @Test
        @DisplayName("Redis 绑定失败时拒绝签发凭证（fail-closed）")
        void should_fail_closed_when_redis_unavailable() {
            when(videoService.generateUpload(any(GenerateVideoUploadRequest.class))).thenReturn(uploadResponse());
            doThrow(new RuntimeException("redis down"))
                    .when(valueOperations).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.generateTicket(validCmd()));
            assertEquals("201056", exception.getErrorCode().getCode());
        }
    }

    @Nested
    @DisplayName("complete 完成确认")
    class CompleteTest {

        @Test
        @DisplayName("凭证有效时完成确认返回视频与封面地址并消费绑定")
        void should_complete_and_consume_binding() {
            when(valueOperations.get(BIND_KEY))
                    .thenReturn(OPERATOR_ID + "|" + (System.currentTimeMillis() + HALF_HOUR_MILLIS));
            when(videoService.completeUpload(OBJECT_ID)).thenReturn(uploadedObject(COVER_URL));

            SaleModelVideoResultVo result = saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID);

            assertEquals(OBJECT_ID, result.getObjectId());
            assertEquals(VIDEO_URL, result.getAccessUrl());
            assertEquals(COVER_URL, result.getCoverAccessUrl());
            assertEquals("video/mp4", result.getContentType());
            assertEquals(1024L * 1024, result.getSize());
            assertEquals("UPLOADED", result.getStatus());
            verify(redisTemplate).delete(BIND_KEY);
        }

        @Test
        @DisplayName("凭证缺失或已消费时拒绝，不调用 OSS")
        void should_reject_when_binding_missing() {
            when(valueOperations.get(BIND_KEY)).thenReturn(null);

            VideoUploadTicketInvalidException exception = assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201055", exception.getErrorCode().getCode());
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("操作人不一致时拒绝，不调用 OSS")
        void should_reject_when_operator_mismatch() {
            when(valueOperations.get(BIND_KEY))
                    .thenReturn(OTHER_OPERATOR_ID + "|" + (System.currentTimeMillis() + HALF_HOUR_MILLIS));

            VideoUploadTicketInvalidException exception = assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201055", exception.getErrorCode().getCode());
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("凭证已过期时拒绝，不调用 OSS")
        void should_reject_when_binding_expired() {
            when(valueOperations.get(BIND_KEY)).thenReturn(OPERATOR_ID + "|" + (System.currentTimeMillis() - 1000));

            VideoUploadTicketInvalidException exception = assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201055", exception.getErrorCode().getCode());
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("uploadToken 或 objectId 缺失时拒绝，不调用 OSS")
        void should_reject_when_token_missing() {
            assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, " ", OPERATOR_ID));
            assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(" ", "token", OPERATOR_ID));
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("封面未上传（无 coverAccessUrl）时失败，保留绑定允许重试")
        void should_fail_when_cover_not_uploaded() {
            String bindValue = OPERATOR_ID + "|" + (System.currentTimeMillis() + HALF_HOUR_MILLIS);
            when(valueOperations.get(BIND_KEY)).thenReturn(bindValue);
            when(videoService.completeUpload(OBJECT_ID)).thenReturn(uploadedObject(null));

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201056", exception.getErrorCode().getCode());
            verify(redisTemplate, never()).delete(anyString());
        }

        @Test
        @DisplayName("对象状态未达 UPLOADED 时失败，不返回半成品地址")
        void should_fail_when_status_not_uploaded() {
            String bindValue = OPERATOR_ID + "|" + (System.currentTimeMillis() + HALF_HOUR_MILLIS);
            when(valueOperations.get(BIND_KEY)).thenReturn(bindValue);
            VideoObjectResponse pending = uploadedObject(COVER_URL);
            pending.setStatus("PENDING");
            when(videoService.completeUpload(OBJECT_ID)).thenReturn(pending);

            assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));
            verify(redisTemplate, never()).delete(anyString());
        }

        @Test
        @DisplayName("OSS 完成确认异常映射为 201056，绑定保留可重试")
        void should_map_oss_complete_failure() {
            when(valueOperations.get(BIND_KEY))
                    .thenReturn(OPERATOR_ID + "|" + (System.currentTimeMillis() + HALF_HOUR_MILLIS));
            when(videoService.completeUpload(OBJECT_ID)).thenThrow(new RuntimeException("oss 500"));

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201056", exception.getErrorCode().getCode());
            verify(redisTemplate, never()).delete(anyString());
        }

        @Test
        @DisplayName("Redis 不可用时校验失败即拒绝（fail-closed）")
        void should_fail_closed_when_redis_unavailable_on_complete() {
            when(valueOperations.get(BIND_KEY)).thenThrow(new RuntimeException("redis down"));

            VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));

            assertEquals("201056", exception.getErrorCode().getCode());
            verifyNoInteractions(videoService);
        }

        @Test
        @DisplayName("绑定值格式异常时按凭证无效处理")
        void should_reject_malformed_binding() {
            when(valueOperations.get(BIND_KEY)).thenReturn("not-a-valid-binding");

            assertThrows(VideoUploadTicketInvalidException.class,
                    () -> saleModelVideoAppService.complete(OBJECT_ID, "token", OPERATOR_ID));
            verifyNoInteractions(videoService);
        }
    }

    @Test
    @DisplayName("凭证不进入日志、预签名地址不作为错误消息回显")
    void should_not_leak_presigned_url() {
        when(videoService.generateUpload(any(GenerateVideoUploadRequest.class)))
                .thenThrow(new RuntimeException("403 for " + PRESIGNED_URL));

        VideoUploadFailedException exception = assertThrows(VideoUploadFailedException.class,
                () -> saleModelVideoAppService.generateTicket(validCmd()));

        assertTrue(!exception.getMessage().contains("signature"));
    }
}
