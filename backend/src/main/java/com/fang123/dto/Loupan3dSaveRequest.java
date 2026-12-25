package com.fang123.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/**
 * 保存小区3D场景请求（场景信息 + 楼栋列表，整体覆盖）
 */
@Data
public class Loupan3dSaveRequest {

    private Long loupanId;
    private String floorPlanImage;
    private Integer floorPlanWidth;
    private Integer floorPlanHeight;
    private BigDecimal scale;
    private List<Building> buildings;
    /** 道路列表（整体覆盖） */
    private List<Road> roads;

    @Data
    public static class Road {
        private Long id;
        /** 道路名称，如 10号大街、恒仁巷 */
        private String roadName;
        /** 道路轮廓多边形顶点，归一化坐标 0-1 */
        private List<Point> polygon;
        private Integer sort;
    }

    @Data
    public static class Building {
        /** 已有楼栋ID（更新时带），新建为 null */
        private Long id;
        private String buildingNo;
        private String buildingName;
        /** 底面轮廓多边形顶点，归一化坐标 0-1 */
        private List<Point> polygon;
        private Integer floorCount;
        private Integer unitCount;
        private Integer housesPerFloor;
        private BigDecimal floorHeight;
        private Integer sort;
    }

    @Data
    public static class Point {
        private Double x;
        private Double y;
    }
}
