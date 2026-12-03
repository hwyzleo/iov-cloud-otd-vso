package net.hwyz.iov.cloud.otd.vso.service.common.exception;

/**
 * 销售车型展示媒体冲突异常（OTD-VSO-DSN-CR-018，INV-068）
 * <p>
 * 图片集与展示视频同时非空、视频缺封面、封面缺视频等保存期冲突。
 * 复用既有 {@code 201001 INVALID_PARAM} 语义，按参数类业务错误返回，不新增数字错误码。
 *
 * @author VSO Team
 */
public class SaleModelMediaConflictException extends VsoBaseException {

    public SaleModelMediaConflictException(String detail) {
        super(VsoErrorCode.INVALID_PARAM, detail);
    }
}
