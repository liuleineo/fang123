package com.fang123.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("loupan_3d")
public class Loupan3d implements Serializable {
    private static final long serialVersionUID = 1L;
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long loupanId;
    /** 小区平面图URL（识别底图） */
    private String floorPlanImage;
    /** 平面图宽度px */
    private Integer floorPlanWidth;
    /** 平面图高度px */
    private Integer floorPlanHeight;
    /** 比例尺：每像素对应实际米数 */
    private BigDecimal scale;
    @TableLogic(value = "0", delval = "1")
    @TableField("deleted")
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
