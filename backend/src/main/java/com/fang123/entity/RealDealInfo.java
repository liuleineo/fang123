package com.fang123.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("real_deal_info")
public class RealDealInfo implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private LocalDate dealDate;
    private String district;
    private String plate;
    private String communityName;
    /** 楼栋号，如 7 */
    private String buildingNo;
    /** 单元号 */
    private String unitNo;
    private String roomNo;
    private BigDecimal houseArea;
    /** 挂牌价，单位万元 */
    private BigDecimal listingPrice;
    private BigDecimal dealPrice;
    private String remark;
    private BigDecimal yfyj;
    private Long loupanId;
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
