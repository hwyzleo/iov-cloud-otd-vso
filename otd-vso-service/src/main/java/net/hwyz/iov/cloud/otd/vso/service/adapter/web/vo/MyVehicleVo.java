package net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 我的车辆 VO（合并心愿单和订单）
 * 用于首页列表展示，包含缩略信息
 *
 * @author VSO Team
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyVehicleVo {

    private String id;
    private String type;
    private String displayName;
    private Integer state;

    /**
     * 车辆 VIN（心愿单为空；订单未交付车辆时为空）
     */
    private String vin;
    private List<String> saleModelImages;
    private BigDecimal totalPrice;
    private String saleModelDesc;

    /**
     * 配置编码（OTD-VSO-DSN-CR-019）
     * <p>
     * 空值语义：{@code null} 表示无配置，或订单无车辆快照；此时 App 应回退使用
     * {@link #saleModelImages} 营销图，不可伪造。
     */
    private String configurationCode;

    /**
     * 车型编码（OTD-VSO-DSN-CR-019）
     * <p>
     * 空值语义：{@code null} 表示缺失，不得伪造。
     */
    private String modelCode;

    /**
     * 版本编码（OTD-VSO-DSN-CR-019）
     * <p>
     * 空值语义：{@code null} 表示未定 / 通用。
     */
    private String variantCode;

    /**
     * 选项编码列表（OTD-VSO-DSN-CR-019）
     * <p>
     * 保留源顺序；空值语义：{@code null} 表示无选装（不伪造空数组）。
     */
    private List<String> optionCodes;

    /**
     * 车体颜色选项编码（OTD-VSO-DSN-CR-019）
     * <p>
     * 由选装明细按 {@code optionFamilyCode == OF_EXT_BODY_COLOR} 精确且唯一匹配派生；
     * 空值语义：取不到、不唯一或明细缺失时为 {@code null}，App 仍可用
     * {@link #configurationCode} 主路径解析车体图。
     */
    private String bodyColorOptionCode;

}
