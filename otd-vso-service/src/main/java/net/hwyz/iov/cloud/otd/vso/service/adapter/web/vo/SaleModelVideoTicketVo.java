package net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo;

import lombok.Data;

/**
 * 销售车型视频上传凭证响应（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 不下发视频与封面的 objectKey，减少内部键暴露；uploadToken 用于完成确认时绑定归属校验。
 * 封面 Content-Type 由 VSO 回显声明值，前端直传时必须原样携带（预签名按该值签发）。
 *
 * @author VSO Team
 */
@Data
public class SaleModelVideoTicketVo {

    /**
     * 视频上传任务标识
     */
    private String objectId;

    /**
     * 视频 COS PUT 预签名地址
     */
    private String uploadUrl;

    /**
     * 视频上传方法，固定 PUT
     */
    private String httpMethod;

    /**
     * 视频直传必须原样携带的 Content-Type
     */
    private String contentType;

    /**
     * 封面 COS PUT 预签名地址
     */
    private String coverUploadUrl;

    /**
     * 封面直传必须原样携带的 Content-Type
     */
    private String coverContentType;

    /**
     * 预签名过期时间（epoch 毫秒）
     */
    private Long expiresAt;

    /**
     * 上传凭证，完成确认时必须原样提交
     */
    private String uploadToken;
}
