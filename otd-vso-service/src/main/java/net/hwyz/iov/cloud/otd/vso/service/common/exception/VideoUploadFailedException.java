package net.hwyz.iov.cloud.otd.vso.service.common.exception;

/**
 * 视频上传申请或完成确认失败异常（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 用于 EDD-OSS 调用失败、Redis 绑定不可用、对象状态未达 UPLOADED 等场景，禁止返回半成品地址。
 * 按设计复用 CR-003 的 {@code 201056 IMAGE_UPLOAD_FAILED} 数字码（媒体上传共用），不新增数字错误码。
 *
 * @author VSO Team
 */
public class VideoUploadFailedException extends VsoBaseException {

    public VideoUploadFailedException(String message) {
        super(VsoErrorCode.IMAGE_UPLOAD_FAILED, message);
    }
}
