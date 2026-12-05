package net.hwyz.iov.cloud.otd.vso.service.adapter.web.assembler;

import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.MyVehicleVo;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.result.OrderListResult;
import net.hwyz.iov.cloud.otd.vso.service.application.dto.result.WishlistListResult;
import net.hwyz.iov.cloud.otd.vso.service.domain.model.shared.VehicleInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 我的车辆车体图定位字段映射测试（OTD-VSO-DSN-CR-019）
 * <p>
 * 覆盖：心愿单/订单四字段直接映射、快照缺失全 {@code null}、{@code bodyColorOptionCode}
 * 唯一匹配 / 不唯一 / 缺失 / 明细为 {@code null} 四分支，以及其它族码不误匹配。
 *
 * @author VSO Team
 */
@DisplayName("我的车辆车体图定位字段映射（CR-019）")
class MyVehicleAssemblerTest {

    private static final String BODY_COLOR_FAMILY = "OF_EXT_BODY_COLOR";

    @Test
    @DisplayName("心愿单路径：四字段正确映射且 optionCodes 顺序保留")
    void shouldMapWishlistPositionFields() {
        WishlistListResult wishlist = WishlistListResult.builder()
                .wishlistId("W1")
                .configurationCode("CFG-001")
                .modelCode("MODEL-001")
                .variantCode("VARIANT-001")
                .optionCodes(Arrays.asList("OPT-B", "OPT-A", "OPT-C"))
                .optionDetails(new ArrayList<>(List.of(
                        optionDetail(BODY_COLOR_FAMILY, "BC-RED"),
                        optionDetail("OF_INT_SEAT", "SEAT-BLACK"))))
                .build();

        MyVehicleVo vo = MyVehicleAssembler.INSTANCE.fromWishlist(wishlist);

        assertThat(vo.getConfigurationCode()).isEqualTo("CFG-001");
        assertThat(vo.getModelCode()).isEqualTo("MODEL-001");
        assertThat(vo.getVariantCode()).isEqualTo("VARIANT-001");
        assertThat(vo.getOptionCodes()).containsExactly("OPT-B", "OPT-A", "OPT-C");
        assertThat(vo.getBodyColorOptionCode()).isEqualTo("BC-RED");
    }

    @Test
    @DisplayName("订单路径：四字段正确映射且 bodyColorOptionCode 由 optionBreakdown 派生")
    void shouldMapOrderPositionFields() {
        OrderListResult order = OrderListResult.builder()
                .orderNo("VSO2612050001")
                .orderState(200)
                .configurationCode("CFG-002")
                .modelCode("MODEL-002")
                .variantCode("VARIANT-002")
                .optionCodes(List.of("OPT-D", "OPT-E"))
                .optionBreakdown(List.of(
                        optionBreakdownItem("OF_INT_SEAT", "SEAT-WHITE"),
                        optionBreakdownItem(BODY_COLOR_FAMILY, "BC-BLUE")))
                .build();

        MyVehicleVo vo = MyVehicleAssembler.INSTANCE.fromOrder(order);

        assertThat(vo.getConfigurationCode()).isEqualTo("CFG-002");
        assertThat(vo.getModelCode()).isEqualTo("MODEL-002");
        assertThat(vo.getVariantCode()).isEqualTo("VARIANT-002");
        assertThat(vo.getOptionCodes()).containsExactly("OPT-D", "OPT-E");
        assertThat(vo.getBodyColorOptionCode()).isEqualTo("BC-BLUE");
    }

    @Test
    @DisplayName("订单快照缺失：四字段与派生字段全为 null，且不出现空串伪值")
    void shouldKeepPositionFieldsNullWhenOrderSnapshotMissing() {
        // enrichOrderListResults 在快照缺失分支只回填 desc/images/price，其余保持 null
        OrderListResult order = OrderListResult.builder()
                .orderNo("VSO2612050002")
                .orderState(100)
                .saleModelDesc("")
                .saleModelImages(List.of())
                .build();

        MyVehicleVo vo = MyVehicleAssembler.INSTANCE.fromOrder(order);

        assertThat(vo.getConfigurationCode()).isNull();
        assertThat(vo.getModelCode()).isNull();
        assertThat(vo.getVariantCode()).isNull();
        assertThat(vo.getOptionCodes()).isNull();
        assertThat(vo.getBodyColorOptionCode()).isNull();
        assertThat(vo.getConfigurationCode()).isNotEqualTo("");
        assertThat(vo.getModelCode()).isNotEqualTo("");
        assertThat(vo.getVariantCode()).isNotEqualTo("");
    }

    @Test
    @DisplayName("bodyColorOptionCode：不唯一匹配返回 null（心愿单/订单一致）")
    void shouldReturnNullWhenBodyColorNotUnique() {
        WishlistListResult wishlist = WishlistListResult.builder()
                .wishlistId("W2")
                .optionDetails(List.of(
                        optionDetail(BODY_COLOR_FAMILY, "BC-RED"),
                        optionDetail(BODY_COLOR_FAMILY, "BC-BLUE")))
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromWishlist(wishlist).getBodyColorOptionCode()).isNull();

        OrderListResult order = OrderListResult.builder()
                .orderNo("VSO2612050003")
                .optionBreakdown(List.of(
                        optionBreakdownItem(BODY_COLOR_FAMILY, "BC-RED"),
                        optionBreakdownItem(BODY_COLOR_FAMILY, "BC-BLUE")))
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromOrder(order).getBodyColorOptionCode()).isNull();
    }

    @Test
    @DisplayName("bodyColorOptionCode：无车体颜色族码（含其它族码）返回 null")
    void shouldReturnNullWhenBodyColorMissing() {
        WishlistListResult wishlist = WishlistListResult.builder()
                .wishlistId("W3")
                .optionDetails(List.of(
                        optionDetail("OF_INT_SEAT", "SEAT-BLACK"),
                        optionDetail("OF_EXT_WHEEL", "WHEEL-19")))
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromWishlist(wishlist).getBodyColorOptionCode()).isNull();

        OrderListResult order = OrderListResult.builder()
                .orderNo("VSO2612050004")
                .optionBreakdown(List.of(optionBreakdownItem("OF_INT_SEAT", "SEAT-BLACK")))
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromOrder(order).getBodyColorOptionCode()).isNull();
    }

    @Test
    @DisplayName("bodyColorOptionCode：选装明细为 null 返回 null 且不抛异常")
    void shouldReturnNullWhenOptionDetailsNull() {
        WishlistListResult wishlist = WishlistListResult.builder()
                .wishlistId("W4")
                .optionDetails(null)
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromWishlist(wishlist).getBodyColorOptionCode()).isNull();

        OrderListResult order = OrderListResult.builder()
                .orderNo("VSO2612050005")
                .optionBreakdown(null)
                .build();
        assertThat(MyVehicleAssembler.INSTANCE.fromOrder(order).getBodyColorOptionCode()).isNull();
    }

    private static WishlistListResult.OptionDetail optionDetail(String familyCode, String optionCode) {
        return WishlistListResult.OptionDetail.builder()
                .optionFamilyCode(familyCode)
                .optionCode(optionCode)
                .build();
    }

    private static VehicleInfo.OptionBreakdownItem optionBreakdownItem(String familyCode, String optionCode) {
        VehicleInfo.OptionBreakdownItem item = new VehicleInfo.OptionBreakdownItem();
        item.setOptionFamilyCode(familyCode);
        item.setOptionCode(optionCode);
        return item;
    }
}
