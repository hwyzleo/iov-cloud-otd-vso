package net.hwyz.iov.cloud.otd.vso.service.common.exception;

/**
 * 视频上传凭证无效异常（OTD-VSO-DSN-CR-018 §5）
 * <p>
 * 凭证缺失、已过期、操作人不一致或已被消费。按设计复用 CR-003 的
 * {@code 201055 IMAGE_UPLOAD_TICKET_INVALID} 数字码（媒体上传共用），不新增数字错误码。
 *
 * @author VSO Team
 */
public class VideoUploadTicketInvalidException extends VsoBaseException {

    public VideoUploadTicketInvalidException(String message) {
        super(VsoErrorCode.IMAGE_UPLOAD_TICKET_INVALID, message);
    }
}
