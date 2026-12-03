package net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

/**
 * 手机销售车型
 *
 * @author hwyz_leo
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SaleModelMp {

    /**
     * 销售车型代码
     */
    private String saleModelCode;

    /**
     * Carline 编码
     */
    private String carlineCode;

    /**
     * Carline 名称
     */
    private String carlineName;

    /**
     * 销售车型名称
     */
    private String modelName;

    /**
     * 起售价（派生字段，取该 SaleModel 下当前可售 Variant 的 min(variantPrice)）
     */
    private BigDecimal startingPrice;

    /**
     * 意向金价格（派生字段，取该 SaleModel 下当前可售 Variant 的 min(earnestMoneyPrice)）
     */
    private BigDecimal earnestMoneyPrice;

    /**
     * 销售车型图片集
     */
    private List<String> images;

    /**
     * 车型展示视频公开访问 URL（OTD-VSO-DSN-CR-018，与图片集互斥，无视频时返回 null）
     */
    private String video;

    /**
     * 车型展示视频封面公开访问 URL（App 用作视频底图，无视频时返回 null）
     */
    @JsonProperty("video_cover")
    private String videoCover;

    /**
     * 卖点文案
     */
    private String marketingCopy;

    /**
     * 车型图标
     */
    private String icon;

    /**
     * 排序权重
     */
    private Integer sortWeight;

}
