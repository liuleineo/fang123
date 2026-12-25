package com.fang123.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fang123.common.IdObfuscator;
import com.fang123.common.Result;
import com.fang123.dto.AiParseLoupan3dResult;
import com.fang123.dto.Loupan3dSaveRequest;
import com.fang123.entity.Loupan3d;
import com.fang123.entity.Loupan3dBuilding;
import com.fang123.entity.Loupan3dRoad;
import com.fang123.service.AiParseService;
import com.fang123.service.Loupan3dBuildingService;
import com.fang123.service.Loupan3dRoadService;
import com.fang123.service.Loupan3dService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class Loupan3dController {

    private final Loupan3dService loupan3dService;
    private final Loupan3dBuildingService buildingService;
    private final Loupan3dRoadService roadService;
    private final AiParseService aiParseService;
    private final ObjectMapper objectMapper;

    /** 管理端：AI 视觉识别小区平面图 */
    @PostMapping("/api/admin/loupan3d/ai-parse")
    public Result<AiParseLoupan3dResult> aiParse(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) return Result.badRequest("请上传小区平面图");
        try {
            return Result.success("识别完成", aiParseService.parseLoupan3d(file));
        } catch (Exception e) {
            return Result.error(500, "AI识别失败：" + e.getMessage());
        }
    }

    /** 管理端：保存小区3D场景（场景 + 楼栋整体覆盖） */
    @PostMapping("/api/admin/loupan3d/save")
    public Result<Map<String, Object>> save(@RequestBody Loupan3dSaveRequest req) {
        if (req == null || req.getLoupanId() == null) return Result.badRequest("请选择关联楼盘");

        // 1. 定位或创建场景
        Loupan3d scene = loupan3dService.getOne(new LambdaQueryWrapper<Loupan3d>()
                .eq(Loupan3d::getLoupanId, req.getLoupanId()).last("LIMIT 1"));
        if (scene == null) {
            scene = new Loupan3d();
            scene.setLoupanId(req.getLoupanId());
        }
        scene.setFloorPlanImage(req.getFloorPlanImage());
        scene.setFloorPlanWidth(req.getFloorPlanWidth());
        scene.setFloorPlanHeight(req.getFloorPlanHeight());
        scene.setScale(req.getScale());
        if (scene.getId() == null) loupan3dService.save(scene);
        else loupan3dService.updateById(scene);

        // 2. 删除旧楼栋，重建
        LambdaQueryWrapper<Loupan3dBuilding> dw = new LambdaQueryWrapper<>();
        dw.eq(Loupan3dBuilding::getLoupan3dId, scene.getId());
        List<Loupan3dBuilding> oldList = buildingService.list(dw);
        if (oldList != null && !oldList.isEmpty()) {
            buildingService.removeByIds(oldList.stream().map(Loupan3dBuilding::getId).toList());
        }

        int saved = 0;
        if (req.getBuildings() != null) {
            for (Loupan3dSaveRequest.Building b : req.getBuildings()) {
                if (b == null) continue;
                Loupan3dBuilding e = new Loupan3dBuilding();
                e.setLoupan3dId(scene.getId());
                e.setLoupanId(req.getLoupanId());
                e.setBuildingNo(b.getBuildingNo());
                e.setBuildingName(b.getBuildingName());
                e.setFloorCount(b.getFloorCount());
                e.setUnitCount(b.getUnitCount());
                e.setHousesPerFloor(b.getHousesPerFloor());
                e.setFloorHeight(b.getFloorHeight() == null ? new java.math.BigDecimal("3.00") : b.getFloorHeight());
                e.setSort(b.getSort() == null ? 0 : b.getSort());
                try {
                    e.setPolygon(objectMapper.writeValueAsString(b.getPolygon()));
                } catch (Exception ex) {
                    e.setPolygon("[]");
                }
                buildingService.save(e);
                saved++;
            }
        }

        // 3. 删除旧道路，重建
        LambdaQueryWrapper<Loupan3dRoad> rw = new LambdaQueryWrapper<>();
        rw.eq(Loupan3dRoad::getLoupan3dId, scene.getId());
        List<Loupan3dRoad> oldRoads = roadService.list(rw);
        if (oldRoads != null && !oldRoads.isEmpty()) {
            roadService.removeByIds(oldRoads.stream().map(Loupan3dRoad::getId).toList());
        }

        int savedRoads = 0;
        if (req.getRoads() != null) {
            for (Loupan3dSaveRequest.Road r : req.getRoads()) {
                if (r == null) continue;
                Loupan3dRoad e = new Loupan3dRoad();
                e.setLoupan3dId(scene.getId());
                e.setLoupanId(req.getLoupanId());
                e.setRoadName(r.getRoadName());
                e.setSort(r.getSort() == null ? 0 : r.getSort());
                try {
                    e.setPolygon(objectMapper.writeValueAsString(r.getPolygon()));
                } catch (Exception ex) {
                    e.setPolygon("[]");
                }
                roadService.save(e);
                savedRoads++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sceneId", scene.getId());
        result.put("buildings", saved);
        result.put("roads", savedRoads);
        return Result.success("保存成功", result);
    }

    /** 管理端：查询楼盘3D场景 + 楼栋 */
    @GetMapping("/api/admin/loupan3d")
    public Result<Map<String, Object>> get(@RequestParam Long loupanId) {
        return Result.success(buildScene(loupanId));
    }

    /** 公开端：查询楼盘3D场景 + 楼栋（encodedId） */
    @GetMapping("/api/public/loupans/{encodedId}/3d")
    public Result<Map<String, Object>> publicGet(@PathVariable String encodedId) {
        Long loupanId = IdObfuscator.decode(encodedId);
        if (loupanId == null) return Result.notFound("楼盘不存在");
        return Result.success(buildScene(loupanId));
    }

    /** 组装场景 + 楼栋（polygon 反序列化为 polygonData） */
    private Map<String, Object> buildScene(Long loupanId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Loupan3d scene = loupan3dService.getOne(new LambdaQueryWrapper<Loupan3d>()
                .eq(Loupan3d::getLoupanId, loupanId).last("LIMIT 1"));
        result.put("scene", scene);
        if (scene == null) {
            result.put("buildings", List.of());
            result.put("roads", List.of());
            return result;
        }
        List<Loupan3dBuilding> buildings = buildingService.list(new LambdaQueryWrapper<Loupan3dBuilding>()
                .eq(Loupan3dBuilding::getLoupan3dId, scene.getId())
                .orderByAsc(Loupan3dBuilding::getSort)
                .orderByAsc(Loupan3dBuilding::getId));
        for (Loupan3dBuilding b : buildings) {
            b.setPolygonData(parsePolygon(b.getPolygon()));
            b.setPolygon(null);
        }
        result.put("buildings", buildings);

        List<Loupan3dRoad> roads = roadService.list(new LambdaQueryWrapper<Loupan3dRoad>()
                .eq(Loupan3dRoad::getLoupan3dId, scene.getId())
                .orderByAsc(Loupan3dRoad::getSort)
                .orderByAsc(Loupan3dRoad::getId));
        for (Loupan3dRoad r : roads) {
            r.setPolygonData(parsePolygon(r.getPolygon()));
            r.setPolygon(null);
        }
        result.put("roads", roads);
        return result;
    }

    /** 多边形JSON → List<Map> */
    private List<Map<String, Object>> parsePolygon(String json) {
        if (!StringUtils.hasText(json)) return null;
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        } catch (Exception ignored) {
            return null;
        }
    }
}
