package net.hwyz.iov.cloud.otd.vso.service.application.dto.cmd;

import lombok.Builder;
import lombok.Data;

/**
 * 销售车型视频上传凭证申请命令（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 视频与封面均为必填声明：业务要求“视频必带封面”，封面在申请阶段一并签名，
 * 直传后由 EDD-OSS 在完成确认时对两者同时核验。
 *
 * @author VSO Team
 */
@Data
@Builder
public class GenerateSaleModelVideoUploadCmd {

    /**
     * 视频原始文件名
     */
    private String originalFilename;

    /**
     * 视频声明 MIME（video/mp4、video/webm）
     */
    private String contentType;

    /**
     * 视频声明大小（字节）
     */
    private Long size;

    /**
     * 封面原始文件名
     */
    private String coverOriginalFilename;

    /**
     * 封面声明 MIME（image/jpeg、image/png、image/webp）
     */
    private String coverContentType;

    /**
     * 封面声明大小（字节）
     */
    private Long coverSize;

    /**
     * 操作人 ID（来自安全上下文）
     */
    private String operatorId;
}
