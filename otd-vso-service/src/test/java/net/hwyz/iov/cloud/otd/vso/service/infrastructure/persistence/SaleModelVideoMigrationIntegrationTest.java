package net.hwyz.iov.cloud.otd.vso.service.infrastructure.persistence;

import net.hwyz.iov.cloud.otd.vso.service.BaseTest;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelCreateDto;
import net.hwyz.iov.cloud.otd.vso.service.adapter.web.vo.SaleModelUpdateDto;
import net.hwyz.iov.cloud.otd.vso.service.application.service.SaleModelAppService;
import net.hwyz.iov.cloud.otd.vso.service.common.exception.SaleModelMediaConflictException;
import net.hwyz.iov.cloud.otd.vso.service.infrastructure.persistence.po.SaleModelPo;
import net.hwyz.iov.cloud.otd.vso.service.domain.repository.SaleModelRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V1.44.0 数据库迁移与媒体持久化集成测试（OTD-VSO-DSN-CR-018 §3 / §7）
 * <p>
 * 断言：video / video_cover 两列以可空 VARCHAR(1024) 存在、历史/未配置行保持 NULL；
 * 保存视频与封面后可回读；清空视频后落库为 NULL（切换媒体类型不残留）；
 * 图片与视频并存时保存被拒（INV-068）。所有写入在事务内回滚。
 *
 * @author VSO Team
 */
@DisplayName("V1.44.0 迁移 - 销售车型展示视频列与互斥持久化")
class SaleModelVideoMigrationIntegrationTest extends BaseTest {

    private static final String USER_ID = "1";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SaleModelAppService saleModelAppService;

    @Autowired
    private SaleModelRepository saleModelRepository;

    @Test
    @DisplayName("video 与 video_cover 列存在、类型为 VARCHAR(1024) 且可空")
    void should_have_video_columns() {
        List<Map<String, Object>> columns = jdbcTemplate.queryForList("""
                SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'vso_sale_model'
                  AND COLUMN_NAME IN ('video', 'video_cover')
                ORDER BY COLUMN_NAME
                """);

        assertEquals(2, columns.size(), "V1.44.0 必须新增 video 与 video_cover 两列");
        for (Map<String, Object> column : columns) {
            assertEquals("varchar(1024)", String.valueOf(column.get("COLUMN_TYPE")).toLowerCase());
            assertEquals("YES", column.get("IS_NULLABLE"), "新增列必须可空，历史数据不回填");
            assertNull(column.get("COLUMN_DEFAULT"));
        }
    }

    @Test
    @DisplayName("迁移未回填历史数据：未显式赋值的新建行 video/video_cover 为 NULL")
    void should_keep_null_for_rows_without_video() {
        Long id = createSaleModel();

        SaleModelPo saved = saleModelRepository.findById(id).orElseThrow();
        assertNull(saved.getVideo());
        assertNull(saved.getVideoCover());
    }

    @Test
    @DisplayName("保存视频与封面后可回读，清空视频后落库为 NULL")
    void should_persist_and_clear_video() {
        Long id = createSaleModel();
        String videoUrl = "https://cdn.example.com/videos/" + id + ".mp4";
        String coverUrl = "https://cdn.example.com/videos/" + id + "/cover.jpg";

        SaleModelUpdateDto update = new SaleModelUpdateDto();
        update.setId(id);
        update.setSaleModelCode(existingCode);
        update.setImages(List.of());
        update.setVideo(videoUrl);
        update.setVideoCover(coverUrl);
        saleModelAppService.modifySaleModel(update, USER_ID);

        SaleModelPo withVideo = saleModelRepository.findById(id).orElseThrow();
        assertEquals(videoUrl, withVideo.getVideo());
        assertEquals(coverUrl, withVideo.getVideoCover());

        // 由视频切换回图片：清空视频与封面必须真正落库为 NULL，否则 INV-068 会被持久化层绕过
        SaleModelUpdateDto clear = new SaleModelUpdateDto();
        clear.setId(id);
        clear.setSaleModelCode(existingCode);
        clear.setImages(List.of("https://cdn.example.com/images/" + id + ".jpg"));
        clear.setVideo("");
        clear.setVideoCover("");
        saleModelAppService.modifySaleModel(clear, USER_ID);

        SaleModelPo cleared = saleModelRepository.findById(id).orElseThrow();
        assertNull(cleared.getVideo());
        assertNull(cleared.getVideoCover());
        assertTrue(cleared.getImages().contains("images/"));

        String columnVideo = jdbcTemplate.queryForObject(
                "SELECT video FROM vso_sale_model WHERE id = ?", String.class, id);
        assertNull(columnVideo, "清空视频后数据库列必须为 NULL");
    }

    @Test
    @DisplayName("库中已有图片集时提交视频被拒绝，且不产生视频数据")
    void should_reject_video_when_images_persisted() {
        Long id = createSaleModel();
        SaleModelUpdateDto withImages = new SaleModelUpdateDto();
        withImages.setId(id);
        withImages.setSaleModelCode(existingCode);
        withImages.setImages(List.of("https://cdn.example.com/images/a.jpg"));
        saleModelAppService.modifySaleModel(withImages, USER_ID);

        SaleModelUpdateDto withVideo = new SaleModelUpdateDto();
        withVideo.setId(id);
        withVideo.setSaleModelCode(existingCode);
        withVideo.setVideo("https://cdn.example.com/videos/a.mp4");
        withVideo.setVideoCover("https://cdn.example.com/videos/a/cover.jpg");

        SaleModelMediaConflictException exception = assertThrows(SaleModelMediaConflictException.class,
                () -> saleModelAppService.modifySaleModel(withVideo, USER_ID));
        assertEquals("201001", exception.getErrorCode().getCode());

        assertNull(saleModelRepository.findById(id).orElseThrow().getVideo());
    }

    private String existingCode;

    private Long createSaleModel() {
        long suffix = System.nanoTime();
        existingCode = "CR018_" + suffix;
        SaleModelCreateDto dto = new SaleModelCreateDto();
        dto.setSaleModelCode(existingCode);
        dto.setModelName("CR018 测试车型");
        dto.setCarlineCode("CR018_CARLINE_" + suffix);
        dto.setListingStatus("active");
        dto.setImages(List.of());
        Long id = saleModelAppService.createSaleModel(dto, USER_ID);
        assertNotNull(id);
        return id;
    }
}
