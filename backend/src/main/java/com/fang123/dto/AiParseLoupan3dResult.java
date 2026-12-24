package com.fang123.dto;

import lombok.Data;
import java.util.List;

/**
 * AI 视觉识别小区平面图的结果
 */
@Data
public class AiParseLoupan3dResult {

    /** 平面图 URL（保留作为校对底图） */
    private String floorPlanImage;
    /** 平面图宽度px */
    private Integer imageWidth;
    /** 平面图高度px */
    private Integer imageHeight;
    /** 识别出的楼栋列表 */
    private List<Building> buildings;

    @Data
    public static class Building {
        private String buildingNo;
        private String buildingName;
        /** 楼栋底面轮廓多边形顶点，归一化坐标 0-1 */
        private List<Point> polygon;
        private Integer floorCount;
        private Integer unitCount;
        private Integer housesPerFloor;
    }

    @Data
    public static class Point {
        private Double x;
        private Double y;
    }
}
