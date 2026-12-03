package net.hwyz.iov.cloud.otd.vso.service.adapter.web.controller.mpt;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.web.context.SecurityContextHolder;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoCompleteDto;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoResultVo;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoTicketDto;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelVideoTicketVo;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.cmd.GenerateSaleModelVideoUploadCmd;
import net.hwyz.iov.cloud.otd.vso.service.application.service.SaleModelVideoAppService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * MPT 销售车型视频上传薄封装接口（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 仅 MPT 路由暴露，Mobile 不注册同路径；不做业务判断、不直连 Feign、不吞异常。
 * 操作人一律取安全上下文，不接受 X-Operator-Id 请求头。
 *
 * @author VSO Team
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/saleModel/v1/upload/video")
public class MptSaleModelVideoController extends BaseController {

    private final SaleModelVideoAppService saleModelVideoAppService;

    /**
     * 申请视频与封面上传凭证（US-042）
     */
    @PostMapping("/tickets")
    public ApiResponse<SaleModelVideoTicketVo> createTicket(@Valid @RequestBody SaleModelVideoTicketDto dto) {
        String operatorId = SecurityContextHolder.getUserId();
        log.info("管理后台用户[{}]申请销售车型视频上传凭证，视频[{}] MIME[{}] 大小[{}] 封面MIME[{}] 封面大小[{}]",
                operatorId, dto.getOriginalFilename(), dto.getContentType(), dto.getSize(),
                dto.getCoverContentType(), dto.getCoverSize());
        return ApiResponse.ok(saleModelVideoAppService.generateTicket(GenerateSaleModelVideoUploadCmd.builder()
                .originalFilename(dto.getOriginalFilename())
                .contentType(dto.getContentType())
                .size(dto.getSize())
                .coverOriginalFilename(dto.getCoverOriginalFilename())
                .coverContentType(dto.getCoverContentType())
                .coverSize(dto.getCoverSize())
                .operatorId(operatorId)
                .build()));
    }

    /**
     * 完成视频与封面上传确认（US-042）
     */
    @PostMapping("/tickets/{objectId}/complete")
    public ApiResponse<SaleModelVideoResultVo> completeTicket(@PathVariable String objectId,
                                                              @Valid @RequestBody SaleModelVideoCompleteDto dto) {
        String operatorId = SecurityContextHolder.getUserId();
        log.info("管理后台用户[{}]确认销售车型视频上传，对象[{}]", operatorId, objectId);
        return ApiResponse.ok(saleModelVideoAppService.complete(objectId, dto.getUploadToken(), operatorId));
    }
}
