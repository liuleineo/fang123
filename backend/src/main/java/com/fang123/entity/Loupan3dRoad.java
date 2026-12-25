package com.fang123.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@TableName("loupan_3d_road")
public class Loupan3dRoad implements Serializable {
    private static final long serialVersionUID = 1L;
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 3D场景ID（数字导致驼峰映射错位，需显式指定列名 loupan_3d_id） */
    @TableField("loupan_3d_id")
    private Long loupan3dId;
    private Long loupanId;
    /** 道路名称，如 10号大街、恒仁巷 */
    private String roadName;
    /** 道路轮廓多边形JSON：[{x,y}]，归一化坐标0-1相对平面图 */
    private String polygon;
    private Integer sort;

    /** 道路轮廓多边形解析结果（输出用，非数据库字段） */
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
