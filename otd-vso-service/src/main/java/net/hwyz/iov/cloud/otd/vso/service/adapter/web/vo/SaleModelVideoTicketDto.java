package net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 销售车型视频上传凭证申请请求（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 申请阶段由 VSO 前置校验，避免无效请求打到 EDD-OSS；最终以 OSS 对 COS 实际对象的核验结果为准。
 * 封面为必填声明：业务规则要求视频必带封面（REQ §4）。
 *
 * @author VSO Team
 */
@Data
public class SaleModelVideoTicketDto {

    /**
     * 视频原始文件名，去空白后非空且不超过 255 字符
     */
    @NotBlank(message = "视频原始文件名不能为空")
    @Size(max = 255, message = "视频原始文件名长度不能超过 255 字符")
    private String originalFilename;

    /**
     * 视频声明 MIME，仅 video/mp4、video/webm
     */
    @NotBlank(message = "视频 MIME 类型不能为空")
    @Pattern(regexp = "video/(mp4|webm)", message = "仅支持 video/mp4、video/webm")
    private String contentType;

    /**
     * 视频声明大小，1 ≤ size ≤ 500 MiB
     */
    @NotNull(message = "视频大小不能为空")
    @Min(value = 1, message = "视频大小必须大于 0")
    @Max(value = 524288000, message = "视频大小不能超过 500 MiB")
    private Long size;

    /**
     * 封面原始文件名
     */
    @NotBlank(message = "封面原始文件名不能为空")
    @Size(max = 255, message = "封面原始文件名长度不能超过 255 字符")
    private String coverOriginalFilename;

    /**
     * 封面声明 MIME，仅 image/jpeg、image/png、image/webp
     */
    @NotBlank(message = "封面 MIME 类型不能为空")
    @Pattern(regexp = "image/(jpeg|png|webp)", message = "封面仅支持 image/jpeg、image/png、image/webp")
    private String coverContentType;

    /**
     * 封面声明大小，1 ≤ size ≤ 10 MiB
     */
    @NotNull(message = "封面大小不能为空")
    @Min(value = 1, message = "封面大小必须大于 0")
    @Max(value = 10485760, message = "封面大小不能超过 10 MiB")
    private Long coverSize;
}
