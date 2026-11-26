package com.fang123.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fang123.entity.Loupan;
import com.fang123.entity.LoupanTupaiLand;
import com.fang123.mapper.LoupanTupaiLandMapper;
import com.fang123.service.LoupanService;
import com.fang123.service.LoupanTupaiLandService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoupanTupaiLandServiceImpl extends ServiceImpl<LoupanTupaiLandMapper, LoupanTupaiLand> implements LoupanTupaiLandService {

    /** 售楼状态：0 待售（与 Loupan.salesStatus 一致：0待售 1在售 2售罄 3已交付） */
    private static final int SALES_STATUS_PENDING = 0;
    /** project_name 列长度 */
    private static final int PROJECT_NAME_MAX_LEN = 100;
    /** project_address 列长度 */
    private static final int ADDRESS_MAX_LEN = 200;

    private final LoupanService loupanService;

    /**
     * 新增地块后自动生成同名楼盘（销售状态：待售），并与地块双向绑定。
     * <p>
     * 覆盖所有新增入口：管理端新建/AI新建（POST /api/admin/tupai-lands）、
     * 通过 resourceId 批量导入（POST /api/admin/tupai-lands/fetch-by-resource）。
     * 若地块已手动关联楼盘（loupanId 非空），则不再重复创建。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(LoupanTupaiLand entity) {
        boolean saved = baseMapper.insert(entity) > 0;
        if (saved) {
            createLoupanIfAbsent(entity);
        }
        return saved;
    }

    /** 按地块信息创建同名待售楼盘，并回写地块的 loupanId */
    private void createLoupanIfAbsent(LoupanTupaiLand land) {
        if (land == null || land.getId() == null) return;
        if (land.getLoupanId() != null) {
            log.info("地块 {} 已关联楼盘 {}，跳过自动创建", land.getId(), land.getLoupanId());
            return;
        }
        if (!StringUtils.hasText(land.getLandName())) {
            log.warn("地块 {} 名称为空，跳过自动创建楼盘", land.getId());
            return;
        }

        String projectName = truncate(land.getLandName(), PROJECT_NAME_MAX_LEN);
        if (!projectName.equals(land.getLandName())) {
            log.warn("地块 {} 名称超过 {} 字，楼盘名已截断：{}", land.getId(), PROJECT_NAME_MAX_LEN, projectName);
        }

        Loupan loupan = new Loupan();
        loupan.setLandId(land.getId());
        loupan.setProjectName(projectName);
        // 待售
        loupan.setSalesStatus(SALES_STATUS_PENDING);
        // 以下为 NOT NULL 且无默认值的列，必须显式赋值，避免插入报错
        loupan.setLandNo(defaultStr(land.getLandNo()));
        loupan.setDistrict(defaultStr(land.getDistrict()));
        loupan.setPlate(defaultStr(land.getPlate()));
        loupan.setSalesAddress("");
        loupan.setProjectAddress(truncate(defaultStr(land.getLandScope()), ADDRESS_MAX_LEN));
        loupan.setPropertyCompany("");
        loupan.setProjectCompany(defaultStr(land.getWinnerCompany()));
        loupan.setBrandList("");
        // 地块已有的客观数据直接带过来，减少后续人工录入
        loupan.setLandArea(toLong(land.getLandArea()));
        loupan.setBuildArea(toLong(land.getBuildAreaLimit()));
        loupan.setPlotRatio(land.getPlotRatio());
        loupan.setLandPrice(land.getDealPrice());
        loupan.setLandUnitPrice(land.getFloorUnitPrice());
        loupan.setLandBuyDate(land.getDealDate());
        loupan.setLongitude(land.getLongitude());
        loupan.setLatitude(land.getLatitude());

        loupanService.save(loupan);

        // 回写地块的关联楼盘ID（只更新该字段，其余保持原值）
        LoupanTupaiLand patch = new LoupanTupaiLand();
        patch.setId(land.getId());
        patch.setLoupanId(loupan.getId());
        baseMapper.updateById(patch);
        land.setLoupanId(loupan.getId());

        log.info("地块 {}（{}）自动生成待售楼盘 {}（id={}）", land.getId(), land.getLandName(), projectName, loupan.getId());
    }

    private String defaultStr(String val) {
        return val == null ? "" : val;
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return "";
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private Long toLong(BigDecimal val) {
        return val == null ? null : val.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
