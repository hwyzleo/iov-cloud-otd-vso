package net.hwyz.iov.cloud.otd.vso.service.adapter.web.assembler;

import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.MyVehicleVo;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.result.OrderListResult;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.result.WishlistListResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 我的车辆 Assembler（合并心愿单和订单）
 *
 * @author VSO Team
 */
@Mapper
public interface MyVehicleAssembler {

    /**
     * 车体颜色选装族编码（OTD-VSO-DSN-CR-019）
     * <p>
     * 以 MDM 契约为准硬编码；若 MDM 调整族码需同步修改此处。
     */
    String OF_EXT_BODY_COLOR = "OF_EXT_BODY_COLOR";

    MyVehicleAssembler INSTANCE = Mappers.getMapper(MyVehicleAssembler.class);

    @Mapping(target = "id", source = "wishlistId")
    @Mapping(target = "type", constant = "WISHLIST")
    @Mapping(target = "state", expression = "java(100)")
    @Mapping(target = "displayName", source = "displayName")
    @Mapping(target = "saleModelImages", source = "saleModelImages")
    @Mapping(target = "totalPrice", source = "totalPrice")
    @Mapping(target = "saleModelDesc", source = "saleModelDesc")
    @Mapping(target = "configurationCode", source = "configurationCode")
    @Mapping(target = "modelCode", source = "modelCode")
    @Mapping(target = "variantCode", source = "variantCode")
    @Mapping(target = "optionCodes", source = "optionCodes")
    @Mapping(target = "bodyColorOptionCode",
            expression = "java(deriveBodyColorOptionCodeFromWishlist(wishlist.getOptionDetails()))")
    MyVehicleVo fromWishlist(WishlistListResult wishlist);

    @Mapping(target = "id", source = "orderNo")
    @Mapping(target = "type", constant = "ORDER")
    @Mapping(target = "state", source = "orderState")
    @Mapping(target = "displayName", source = "displayName")
    @Mapping(target = "vin", source = "deliveryVin")
    @Mapping(target = "saleModelImages", source = "saleModelImages")
    @Mapping(target = "totalPrice", source = "totalPrice")
    @Mapping(target = "saleModelDesc", source = "saleModelDesc")
    @Mapping(target = "configurationCode", source = "configurationCode")
    @Mapping(target = "modelCode", source = "modelCode")
    @Mapping(target = "variantCode", source = "variantCode")
    @Mapping(target = "optionCodes", source = "optionCodes")
    @Mapping(target = "bodyColorOptionCode",
            expression = "java(deriveBodyColorOptionCodeFromOrder(order.getOptionBreakdown()))")
    MyVehicleVo fromOrder(OrderListResult order);

    List<MyVehicleVo> fromWishlistList(List<WishlistListResult> wishlists);

    List<MyVehicleVo> fromOrderList(List<OrderListResult> orders);

    /**
     * 由心愿单选装明细派生车体颜色选项编码（OTD-VSO-DSN-CR-019）
     *
     * @param optionDetails 心愿单选装明细，可为 {@code null}
     * @return 唯一匹配的车体颜色选项编码；明细为 {@code null}、无匹配或不唯一时返回 {@code null}
     */
    default String deriveBodyColorOptionCodeFromWishlist(List<WishlistListResult.OptionDetail> optionDetails) {
        if (optionDetails == null) {
            return null;
        }
        List<String> matched = optionDetails.stream()
                .filter(detail -> detail != null && OF_EXT_BODY_COLOR.equals(detail.getOptionFamilyCode()))
                .map(WishlistListResult.OptionDetail::getOptionCode)
                .collect(Collectors.toList());
        return uniqueBodyColorOptionCode(matched);
    }

    /**
     * 由订单选装明细派生车体颜色选项编码（OTD-VSO-DSN-CR-019）
     *
     * @param optionBreakdown 订单选装明细，可为 {@code null}
     * @return 唯一匹配的车体颜色选项编码；明细为 {@code null}、无匹配或不唯一时返回 {@code null}
     */
    default String deriveBodyColorOptionCodeFromOrder(
            List<net.hwyz.iov.cloud.otd.vso.service.domain.model.shared.VehicleInfo.OptionBreakdownItem> optionBreakdown) {
        if (optionBreakdown == null) {
            return null;
        }
        List<String> matched = optionBreakdown.stream()
                .filter(item -> item != null && OF_EXT_BODY_COLOR.equals(item.getOptionFamilyCode()))
                .map(net.hwyz.iov.cloud.otd.vso.service.domain.model.shared.VehicleInfo.OptionBreakdownItem::getOptionCode)
                .collect(Collectors.toList());
        return uniqueBodyColorOptionCode(matched);
    }

    /**
     * 唯一性判定：恰好一个匹配时返回其编码，否则返回 {@code null}（不抛异常、不伪造空串）
     */
    default String uniqueBodyColorOptionCode(List<String> matchedCodes) {
        if (matchedCodes == null || matchedCodes.size() != 1) {
            return null;
        }
        String code = matchedCodes.get(0);
        return (code == null || code.isBlank()) ? null : code;
    }

}
