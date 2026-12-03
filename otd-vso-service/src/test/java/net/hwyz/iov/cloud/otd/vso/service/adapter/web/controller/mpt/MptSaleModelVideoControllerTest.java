package net.hwyz.iov.cloud.otd.vso.service.adapter.web.controller.mpt;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.hwyz.iov.cloud.framework.common.exception.BusinessException;
import net.hwyz.iov.cloud.framework.web.context.SecurityContextHolder;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoResultVo;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoTicketVo;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.cmd.GenerateSaleModelVideoUploadCmd;
import net.hwyz.iov.cloud.otd.vso.service.application.service.SaleModelVideoAppService;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.VideoUploadFailedException;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.VideoUploadTicketInvalidException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MPT 销售车型视频上传契约测试（OTD-VSO-DSN-CR-018 §5 / §7）
 * <p>
 * 覆盖：视频/封面白名单与大小前置拒绝（不调应用服务）、操作人来自安全上下文而非请求头、
 * 响应不含 objectKey、凭证校验失败返回 201055、OSS 失败映射 201056 且不被 Controller 吞掉。
 *
 * @author VSO Team
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MPT 销售车型视频上传 - 参数校验/操作人/错误码")
class MptSaleModelVideoControllerTest {

    private static final String BASE = "/api/mpt/saleModel/v1/upload/video";
    private static final String OPERATOR_ID = "1001";

    @Mock
    private SaleModelVideoAppService saleModelVideoAppService;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        SecurityContextHolder.setUserId(OPERATOR_ID);
        mockMvc = MockMvcBuilders.standaloneSetup(new MptSaleModelVideoController(saleModelVideoAppService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.setLocalMap(new HashMap<>());
    }

    private String ticketBody(String fileName, String contentType, long size,
                              String coverName, String coverType, long coverSize) {
        try {
            HashMap<String, Object> body = new HashMap<>();
            body.put("originalFilename", fileName);
            body.put("contentType", contentType);
            body.put("size", size);
            body.put("coverOriginalFilename", coverName);
            body.put("coverContentType", coverType);
            body.put("coverSize", coverSize);
            return objectMapper.writeValueAsString(body);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    @DisplayName("申请凭证：合法请求转发应用服务，操作人取安全上下文，响应不含 objectKey")
    void should_create_ticket() throws Exception {
        SaleModelVideoTicketVo ticket = new SaleModelVideoTicketVo();
        ticket.setObjectId("OBJ1");
        ticket.setUploadUrl("https://cos.example.com/video");
        ticket.setHttpMethod("PUT");
        ticket.setContentType("video/mp4");
        ticket.setCoverUploadUrl("https://cos.example.com/cover");
        ticket.setCoverContentType("image/jpeg");
        ticket.setExpiresAt(System.currentTimeMillis() + 600000L);
        ticket.setUploadToken("token");
        when(saleModelVideoAppService.generateTicket(any(GenerateSaleModelVideoUploadCmd.class))).thenReturn(ticket);

        mockMvc.perform(post(BASE + "/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Operator-Id", "9999")
                        .content(ticketBody("car.mp4", "video/mp4", 1048576L, "cover.jpg", "image/jpeg", 2048L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.objectId").value("OBJ1"))
                .andExpect(jsonPath("$.data.coverUploadUrl").value("https://cos.example.com/cover"))
                .andExpect(jsonPath("$.data.coverContentType").value("image/jpeg"))
                .andExpect(jsonPath("$.data.objectKey").doesNotExist());

        ArgumentCaptor<GenerateSaleModelVideoUploadCmd> captor =
                ArgumentCaptor.forClass(GenerateSaleModelVideoUploadCmd.class);
        verify(saleModelVideoAppService).generateTicket(captor.capture());
        assertEquals(OPERATOR_ID, captor.getValue().getOperatorId());
        assertEquals("car.mp4", captor.getValue().getOriginalFilename());
        assertEquals("video/mp4", captor.getValue().getContentType());
        assertEquals("cover.jpg", captor.getValue().getCoverOriginalFilename());
        assertEquals("image/jpeg", captor.getValue().getCoverContentType());
    }

    @Test
    @DisplayName("申请凭证：视频 MIME 不在白名单时前置拒绝，不调用应用服务")
    void should_reject_unsupported_video_mime() throws Exception {
        mockMvc.perform(post(BASE + "/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ticketBody("car.avi", "video/avi", 1048576L, "cover.jpg", "image/jpeg", 2048L)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(saleModelVideoAppService);
    }

    @Test
    @DisplayName("申请凭证：视频超 500 MiB 时前置拒绝，不调用应用服务")
    void should_reject_video_too_large() throws Exception {
        mockMvc.perform(post(BASE + "/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ticketBody("car.mp4", "video/mp4", 524288001L, "cover.jpg", "image/jpeg", 2048L)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(saleModelVideoAppService);
    }

    @Test
    @DisplayName("申请凭证：封面缺失或白名单不合法时前置拒绝，不调用应用服务")
    void should_reject_invalid_cover() throws Exception {
        mockMvc.perform(post(BASE + "/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ticketBody("car.mp4", "video/mp4", 1048576L, "", "image/jpeg", 2048L)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(BASE + "/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ticketBody("car.mp4", "video/mp4", 1048576L, "cover.gif", "image/gif", 2048L)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(saleModelVideoAppService);
    }

    @Test
    @DisplayName("完成确认：转发 objectId、uploadToken 与安全上下文操作人")
    void should_complete_ticket() throws Exception {
        SaleModelVideoResultVo result = new SaleModelVideoResultVo();
        result.setObjectId("OBJ1");
        result.setAccessUrl("https://cdn.example.com/videos/a.mp4");
        result.setCoverAccessUrl("https://cdn.example.com/videos/a/cover.jpg");
        result.setStatus("UPLOADED");
        when(saleModelVideoAppService.complete(eq("OBJ1"), eq("token"), eq(OPERATOR_ID))).thenReturn(result);

        mockMvc.perform(post(BASE + "/tickets/OBJ1/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uploadToken\":\"token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessUrl").value("https://cdn.example.com/videos/a.mp4"))
                .andExpect(jsonPath("$.data.coverAccessUrl").value("https://cdn.example.com/videos/a/cover.jpg"));
    }

    @Test
    @DisplayName("完成确认：uploadToken 缺失时前置拒绝，不调用应用服务")
    void should_reject_missing_upload_token() throws Exception {
        mockMvc.perform(post(BASE + "/tickets/OBJ1/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uploadToken\":\"\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(saleModelVideoAppService);
    }

    @Test
    @DisplayName("完成确认：凭证无效异常不被 Controller 吞掉（201055）")
    void should_propagate_ticket_invalid() {
        when(saleModelVideoAppService.complete(anyString(), anyString(), anyString()))
                .thenThrow(new VideoUploadTicketInvalidException("上传凭证无效、已过期或已使用"));

        assertEquals("201055", assertBusinessErrorCode());
    }

    @Test
    @DisplayName("完成确认：OSS 失败异常向上抛出（201056），不伪造成功")
    void should_propagate_oss_failure() {
        when(saleModelVideoAppService.complete(anyString(), anyString(), anyString()))
                .thenThrow(new VideoUploadFailedException("完成视频上传确认失败"));

        assertEquals("201056", assertBusinessErrorCode());
    }

    /**
     * MockMvc 会把 Handler 抛出的业务异常包成 ServletException，这里沿 cause 链取回业务错误码
     */
    private String assertBusinessErrorCode() {
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(
                post(BASE + "/tickets/OBJ1/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uploadToken\":\"token\"}")).andReturn());
        return businessCodeOf(exception);
    }

    private String businessCodeOf(Throwable throwable) {
        Throwable cause = throwable;
        while (cause != null) {
            if (cause instanceof BusinessException businessException) {
                return businessException.getErrorCode().getCode();
            }
            cause = cause.getCause();
        }
        throw new AssertionError("未找到业务异常");
    }

    @Test
    @DisplayName("仅 MPT 路由暴露：Mobile 路径不存在")
    void should_not_expose_mobile_route() throws Exception {
        mockMvc.perform(post("/api/mobile/saleModel/v1/upload/video/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ticketBody("car.mp4", "video/mp4", 1048576L, "cover.jpg", "image/jpeg", 2048L)))
                .andExpect(status().isNotFound());
        verifyNoInteractions(saleModelVideoAppService);
    }

    @Test
    @DisplayName("未登录（无安全上下文操作人）时应用服务收到空操作人")
    void should_pass_blank_operator_when_context_missing() {
        SecurityContextHolder.setLocalMap(new HashMap<>());
        when(saleModelVideoAppService.generateTicket(any(GenerateSaleModelVideoUploadCmd.class)))
                .thenThrow(new VideoUploadFailedException("未获取到当前登录操作人，拒绝申请视频上传凭证"));

        ArgumentCaptor<GenerateSaleModelVideoUploadCmd> captor =
                ArgumentCaptor.forClass(GenerateSaleModelVideoUploadCmd.class);
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(post(BASE + "/tickets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(ticketBody("car.mp4", "video/mp4", 1048576L, "cover.jpg", "image/jpeg", 2048L))).andReturn());
        assertEquals("201056", businessCodeOf(exception));

        verify(saleModelVideoAppService).generateTicket(captor.capture());
        String operatorId = captor.getValue().getOperatorId();
        assertTrue(operatorId == null || operatorId.isBlank(), "未登录时不得下发任何操作人身份");
    }
}
