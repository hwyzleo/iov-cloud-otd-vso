package net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo;

import lombok.Data;

/**
 * 销售车型视频上传完成确认响应（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * {@code accessUrl} 与 {@code coverAccessUrl} 仅在对象状态达到 UPLOADED 时返回，
 * 分别回填至 {@code video} 与 {@code video_cover}。
 *
 * @author VSO Team
 */
@Data
public class SaleModelVideoResultVo {

    /**
     * 视频上传任务标识
     */
    private String objectId;

    /**
     * 视频公开访问地址
     */
    private String accessUrl;

    /**
     * 封面公开访问地址
     */
    private String coverAccessUrl;

    /**
     * 实际视频 MIME
     */
    private String contentType;

    /**
     * 实际视频字节数
     */
    private Long size;

    /**
     * 对象状态，正常为 UPLOADED
     */
    private String status;
}
