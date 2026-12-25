package com.fang123.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@TableName("loupan_3d_building")
public class Loupan3dBuilding implements Serializable {
    private static final long serialVersionUID = 1L;
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 3D场景ID（数字导致驼峰映射错位，需显式指定列名 loupan_3d_id） */
    @TableField("loupan_3d_id")
    private Long loupan3dId;
    private Long loupanId;
    /** 楼栋号（关联一房一价 building_no） */
    private String buildingNo;
    /** 楼栋显示名，如1号楼 */
    private String buildingName;
    /** 底面轮廓多边形JSON：[{x,y}]，归一化坐标0-1相对平面图 */
    private String polygon;
    /** 层数 */
    private Integer floorCount;
    /** 单元数 */
    private Integer unitCount;
    /** 每层户数（整层） */
    private Integer housesPerFloor;
    /** 层高m */
    private BigDecimal floorHeight;
    private Integer sort;

    /** 底面轮廓多边形解析结果（输出用，非数据库字段） */
    @TableField(exist = false)
    private List<Map<String, Object>> polygonData;

    @TableLogic(value = "0", delval = "1")
    @TableField("deleted")
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
