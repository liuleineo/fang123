package com.fang123.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fang123.config.AiProperties;
import com.fang123.config.TokenHubProperties;
import com.fang123.dto.AiParseHuxingResult;
import com.fang123.dto.AiParseCustomerResult;
import com.fang123.dto.AiParseHuxingResult.HuxingFields;
import com.fang123.dto.AiParseResult;
import com.fang123.dto.AiParseResult.ParsedFields;
import com.fang123.dto.AiParseTupaiLandResult;
import com.fang123.dto.AiParseTupaiLandResult.TupaiLandFields;
import com.fang123.dto.AiParsePresaleResult;
import com.fang123.dto.AiParsePresaleResult.PresaleFields;
import com.fang123.dto.AiParseYfyjResult;
import com.fang123.dto.AiParseYfyjResult.YfyjFields;
import com.fang123.dto.AiParseRealDealResult;
import com.fang123.dto.AiParseLoupan3dResult;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.ocr.v20181119.OcrClient;
import com.tencentcloudapi.ocr.v20181119.models.GeneralBasicOCRRequest;
import com.tencentcloudapi.ocr.v20181119.models.GeneralBasicOCRResponse;
import com.tencentcloudapi.ocr.v20181119.models.ItemCoord;
import com.tencentcloudapi.ocr.v20181119.models.TextDetection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiParseService {

    private final AiProperties aiProperties;
    private final TokenHubProperties tokenHubProperties;
    private final CosService cosService;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    /** AI 解析提示词 */
    private static final String PARSE_PROMPT = """
            你是一个楼盘信息提取助手。请从以下OCR识别的文本中提取楼盘信息，返回严格的JSON格式（不要包含```json标记，直接返回纯JSON）。

            需要提取的字段（无法确定的设为null）：
            {
              "projectName": "楼盘名称",
              "shortName": "楼盘简称",
              "district": "行政区（如余杭区、西湖区）",
              "plate": "板块（如未来科技城、钱江世纪城）",
              "avgUnitPrice": "均价，元/㎡，纯数字",
              "areaMin": "最小户型面积，㎡，纯数字",
              "areaMax": "最大户型面积，㎡，纯数字",
              "buildArea": "总建面，㎡，纯数字",
              "landArea": "占地面积，㎡，纯数字",
              "projectCompany": "开发公司",
              "brandList": "开发品牌，多个用逗号分隔",
              "projectAddress": "楼盘地址",
              "salesAddress": "售楼部位置/售楼处地址",
              "houseType": "楼盘类型：1=住宅,2=公寓,3=商铺,4=别墅",
              "decorateType": "装修类型：1=精装,2=毛坯,3=简装",
              "buildingTotal": "楼栋总数，纯数字",
              "houseTotal": "总户数，纯数字",
              "greenRate": "绿地率，%，纯数字",
              "plotRatio": "容积率，纯数字",
              "propertyCompany": "物业公司",
              "openingDate": "开盘时间，格式YYYY-MM-DD",
              "deliveryDate": "交房时间，格式YYYY-MM-DD",
              "salesTel": "售楼电话",
              "propertyRightYear": "产权年限，纯数字",
              "minTotalPrice": "最低总价，万元，纯数字",
              "maxTotalPrice": "最高总价，万元，纯数字",
              "priceTag": "价格标签，如改善、刚需",
              "landNo": "宗地编号",
              "landPrice": "拿地总价，万元，纯数字",
              "landUnitPrice": "楼面价，元/㎡，纯数字",
              "propertyFeeHigh": "小高/洋房物业费，元/㎡·月，纯数字",
              "propertyFeeVilla": "排屋别墅物业费，元/㎡·月，纯数字",
              "parkTotal": "总车位数，纯数字",
              "parkSellNum": "可售车位数，纯数字",
              "parkRatio": "车位配比，文本格式如1:1.2",
              "facadeMaterial": "外立面材料",
              "selfHoldRate": "自持率，%，纯数字",
              "floorHeightMin": "最低层高，m，纯数字",
              "floorHeightMax": "最高层高，m，纯数字",
              "floorMin": "最低楼层数，纯数字",
              "floorMax": "最高楼层数，纯数字",
              "longitude": "经度",
              "latitude": "纬度",
              "eduSupport": "教育配套",
              "trafficSupport": "交通配套",
              "medicalSupport": "医疗配套",
              "businessSupport": "商业配套",
              "viewSupport": "景观配套",
              "communityFacility": "小区配套",
              "showHouseDesc": "样板房说明"
            }

            规则：
            1. 只返回JSON，不要有任何其他文字
            2. 无法确定的字段值设为null
            3. 数字型字段只返回数字，严格去掉任何单位（元、㎡、万、%等）
            4. 如果看到范围值如"90-140㎡"，areaMin=90, areaMax=140
            5. 文本型字段保持原文

            OCR文本：
            """;

    /**
     * 上传图片到 COS，调用 OCR 识别文字，调用 TokenHub 大模型解析楼盘字段
     */
    public AiParseResult parse(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请至少上传一张图片");
        }

        List<String> imageUrls = new ArrayList<>();
        StringBuilder ocrTextBuilder = new StringBuilder();

        for (int i = 0; i < files.length; i++) {
            MultipartFile file = files[i];
            try {
                byte[] imageBytes = file.getBytes();
                String imageBase64 = Base64.getEncoder().encodeToString(imageBytes);

                try {
                    String url = cosService.uploadFile(file, "ai-loupan");
                    imageUrls.add(url);
                    log.info("AI parse: image {} uploaded to COS", i + 1);
                } catch (Exception e) {
                    log.error("AI parse: COS upload failed for image {}", i + 1, e);
                    imageUrls.add(null);
                }

                String text = doOcrWithBase64(imageBase64);
                ocrTextBuilder.append("【图片").append(i + 1).append("】\n").append(text).append("\n\n");
                log.info("AI parse: OCR done for image {}, {} chars", i + 1, text.length());
            } catch (Exception e) {
                log.error("AI parse: failed for image {}", i + 1, e);
                ocrTextBuilder.append("【图片").append(i + 1).append("】处理失败：").append(e.getMessage()).append("\n\n");
            }
        }

        String ocrText = ocrTextBuilder.toString().trim();
        if (ocrText.isEmpty()) {
            throw new RuntimeException("所有图片OCR识别均失败，请检查图片清晰度");
        }

        // 调用 TokenHub 大模型解析
        ParsedFields fields;
        try {
            fields = doTokenHubParse(ocrText);
            log.info("AI parse: TokenHub parsing done");
        } catch (Exception e) {
            log.error("AI parse: TokenHub parsing failed", e);
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }

        AiParseResult result = new AiParseResult();
        result.setImageUrls(imageUrls);
        result.setOcrText(ocrText);
        result.setFields(fields);
        // OCR 完成后删除 COS 临时图片
        imageUrls.forEach(cosService::deleteByUrl);
        return result;
    }

    /** 调用腾讯云 OCR 通用印刷体识别（base64 方式） */
    private String doOcrWithBase64(String imageBase64) throws TencentCloudSDKException {
        Credential cred = new Credential(aiProperties.getSecretId(), aiProperties.getSecretKey());
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint("ocr.tencentcloudapi.com");
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        OcrClient client = new OcrClient(cred, aiProperties.getRegion(), clientProfile);

        GeneralBasicOCRRequest req = new GeneralBasicOCRRequest();
        req.setImageBase64(imageBase64);

        GeneralBasicOCRResponse resp = client.GeneralBasicOCR(req);
        StringBuilder sb = new StringBuilder();
        if (resp.getTextDetections() != null) {
            for (var detection : resp.getTextDetections()) {
                if (detection.getDetectedText() != null) {
                    sb.append(detection.getDetectedText()).append("\n");
                }
            }
        }
        return sb.toString().trim();
    }

    // ============ 户型 AI 解析 ============

    /** 户型解析提示词 */
    private static final String HUXING_PARSE_PROMPT = """
            你是一个楼盘户型信息提取助手。以下是从户型资料图片 OCR 得到的文本，可能来自同一张长截图中的多个户型卡片。请提取出所有户型，返回严格的 JSON。

            返回格式：
            {
              "huxings": [
                {
                  "huxingName": "户型名称/编号，如 B2-1、C1-1、105㎡三房两厅",
                  "area": "建筑面积㎡，纯数字",
                  "insideArea": "套内面积㎡，纯数字",
                  "insideAreaWithGift": "套内面积（含赠送）㎡，纯数字；没有则为null",
                  "roomNum": "卧室数量，纯数字",
                  "hallNum": "厅数量，纯数字",
                  "toiletNum": "卫生间数量，纯数字",
                  "balconyNum": "阳台数量，纯数字",
                  "orientation": "朝向 如南北",
                  "floorType": "产品类型：0=高层,1=小高层,2=洋房,3=叠墅,4=排屋；不确定为null",
                  "unitPrice": "单价元/㎡，纯数字",
                  "totalPriceStart": "总价起步万元，纯数字",
                  "totalPriceEnd": "总价封顶万元，纯数字",
                  "isShowHouse": "是否有样板间：0=无,1=有；不确定为null"
                }
              ]
            }

            规则：
            1. 只返回JSON，不要有任何额外文字或代码块标记
            2. 一张图可能包含多个户型卡片，典型写法是「面积㎡·户型编号-几室几厅几卫」，如「139㎡·B2-1-4室2厅2卫」「169㎡·C1-1-5室2厅3卫」。每个卡片单独输出一条，全部提取，严禁合并或只取第一个
            3. huxingName 优先用卡片上的户型编号（如 B2-1、C1-1）；没有编号时用「面积+房型」命名，如「89㎡三房两厅一卫」
            4. area 取建筑面积（如 139）；insideArea 只取套内面积数字（如 122.2），不要把「97%」这类得房率写进任何数字字段；文本出现「含赠送」的套内面积时填入 insideAreaWithGift
            5. roomNum/hallNum/toiletNum/balconyNum 从「4室2厅2卫」解析，缺失为null
            6. 「畅舒/宽敞/豪华/舒适/良好/优秀/较亮/平晾/暂无/有/动线/空间/采光/通风」等是评价标签，不是户型名或面积，一律忽略，不得作为任何字段的值
            7. 忽略户型平面图内部的文字：房间名（主卧、次卧、客厅、餐厅、厨房、卫生间、阳台、书房）、尺寸标注（3.6×4.2、3900×4200）、开间进深、家具名称、图例、指北针等，这些都不是户型字段
            8. 无法确定的字段设为null；数字字段只返回数字，去掉㎡、万、元、% 等单位
            9. 禁止输出任何图片、图片URL、户型图相关字段
            10. 不要提取户型标签（如 三开间朝南、南北通透、畅舒、宽敞），返回结果中不要出现 tag 字段

            OCR文本：
            """;

    /** 上传图片 → OCR → TokenHub 解析多个户型 */
    public AiParseHuxingResult parseHuxings(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请至少上传一张图片");
        }

        List<String> imageUrls = new ArrayList<>();
        StringBuilder ocrTextBuilder = new StringBuilder();

        for (int i = 0; i < files.length; i++) {
            MultipartFile file = files[i];
            try {
                byte[] imageBytes = file.getBytes();
                String imageBase64 = Base64.getEncoder().encodeToString(imageBytes);
                try {
                    String url = cosService.uploadFile(file, "ai-huxing");
                    imageUrls.add(url);
                } catch (Exception e) {
                    log.error("AI huxing: COS upload failed for image {}", i + 1, e);
                    imageUrls.add(null);
                }
                String text = doOcrWithBase64(imageBase64);
                ocrTextBuilder.append("【图片").append(i + 1).append("】\n").append(text).append("\n\n");
            } catch (Exception e) {
                log.error("AI huxing: failed for image {}", i + 1, e);
            }
        }

        String ocrText = ocrTextBuilder.toString().trim();
        if (ocrText.isEmpty()) throw new RuntimeException("所有图片OCR识别均失败");

        List<HuxingFields> huxings;
        try {
            huxings = doTokenHubHuxingParse(ocrText);
        } catch (Exception e) {
            log.error("AI huxing: TokenHub parsing failed", e);
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }

        AiParseHuxingResult result = new AiParseHuxingResult();
        result.setImageUrls(imageUrls);
        result.setOcrText(ocrText);
        result.setHuxings(huxings);
        imageUrls.forEach(cosService::deleteByUrl);
        return result;
    }

    /** 调用 TokenHub 解析户型数组 */
    private List<HuxingFields> doTokenHubHuxingParse(String ocrText) throws JsonProcessingException {
        String url = tokenHubProperties.getBaseUrl() + "/chat/completions";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokenHubProperties.getApiKey());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", tokenHubProperties.getModel());
        body.put("stream", false);
        body.put("temperature", 0.1);

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", "你是一个专业的户型信息提取助手。请严格按照JSON格式返回提取结果。"));
        messages.add(Map.of("role", "user", "content", HUXING_PARSE_PROMPT + ocrText));
        body.put("messages", messages);

        ResponseEntity<Map> response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        @SuppressWarnings("unchecked")
        String content = (String) ((Map<String, Object>) ((List<Map<String, Object>>) response.getBody().get("choices")).get(0).get("message")).get("content");

        content = content.trim();
        if (content.startsWith("```json")) content = content.substring(7);
        if (content.startsWith("```")) content = content.substring(3);
        if (content.endsWith("```")) content = content.substring(0, content.length() - 3);
        content = content.trim();

        @SuppressWarnings("unchecked")
        Map<String, Object> respMap = objectMapper.readValue(content, Map.class);
        return objectMapper.convertValue(respMap.get("huxings"),
                objectMapper.getTypeFactory().constructCollectionType(List.class, HuxingFields.class));
    }

    /** 调用 TokenHub OpenAI 兼容接口解析楼盘字段 */
    private ParsedFields doTokenHubParse(String ocrText) throws JsonProcessingException {
        String url = tokenHubProperties.getBaseUrl() + "/chat/completions";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokenHubProperties.getApiKey());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", tokenHubProperties.getModel());
        body.put("stream", false);
        body.put("temperature", 0.1);

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content",
                "你是一个专业的楼盘信息提取助手。请严格按照JSON格式返回提取结果，不要添加任何额外的文字或标记。"));
        messages.add(Map.of("role", "user", "content", PARSE_PROMPT + ocrText));
        body.put("messages", messages);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        log.debug("TokenHub request: model={}, text length={}", tokenHubProperties.getModel(), ocrText.length());
        ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.getBody().get("choices");
        @SuppressWarnings("unchecked")
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        String content = (String) message.get("content");
        log.debug("TokenHub response: {}", content);

        // 清理可能的 markdown 代码块标记
        content = content.trim();
        if (content.startsWith("```json")) content = content.substring(7);
        if (content.startsWith("```")) content = content.substring(3);
        if (content.endsWith("```")) content = content.substring(0, content.length() - 3);
        content = content.trim();

        // 先读成 Map，对数字字段做宽松清洗（AI 可能返回带单位/文字），再转换，避免反序列化报错
        @SuppressWarnings("unchecked")
        Map<String, Object> respMap = objectMapper.readValue(content, Map.class);
        normalizeLoupanFields(respMap);
        return objectMapper.convertValue(respMap, ParsedFields.class);
    }

    // ============ 楼盘字段类型归一化 ============

    private static final List<String> INT_FIELDS = List.of(
            "avgUnitPrice", "areaMin", "areaMax", "houseTotal", "buildingTotal", "propertyRightYear",
            "minTotalPrice", "maxTotalPrice", "landUnitPrice", "parkTotal", "parkSellNum",
            "floorMin", "floorMax", "houseType", "decorateType");
    private static final List<String> LONG_FIELDS = List.of("buildArea", "landArea", "landPrice");
    private static final List<String> DECIMAL_FIELDS = List.of(
            "greenRate", "plotRatio", "propertyFeeHigh", "propertyFeeVilla", "selfHoldRate",
            "floorHeightMin", "floorHeightMax", "longitude", "latitude");

    /** 归一化 AI 返回的楼盘字段：数字字段去除单位/文字，枚举字段中文映射为数字 */
    private void normalizeLoupanFields(Map<String, Object> map) {
        if (map.get("houseType") instanceof String hs) {
            map.put("houseType", switch (hs) {
                case "住宅" -> 1; case "公寓" -> 2; case "商铺" -> 3; case "别墅" -> 4; default -> null;
            });
        }
        if (map.get("decorateType") instanceof String ds) {
            map.put("decorateType", switch (ds) {
                case "精装" -> 1; case "毛坯" -> 2; case "简装" -> 3; default -> null;
            });
        }
        for (String key : INT_FIELDS) map.put(key, toInteger(map.get(key)));
        for (String key : LONG_FIELDS) map.put(key, toLong(map.get(key)));
        for (String key : DECIMAL_FIELDS) map.put(key, toDecimal(map.get(key)));
    }

    /** 提取纯数字（保留小数点/负号），转 Integer（有小数四舍五入） */
    private Integer toInteger(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).replaceAll("[^0-9.\\-]", "").trim();
        if (s.isEmpty() || "-".equals(s) || ".".equals(s)) return null;
        try { return (int) Math.round(Double.parseDouble(s)); } catch (NumberFormatException e) { return null; }
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).replaceAll("[^0-9.\\-]", "").trim();
        if (s.isEmpty() || "-".equals(s) || ".".equals(s)) return null;
        try { return Math.round(Double.parseDouble(s)); } catch (NumberFormatException e) { return null; }
    }

    private BigDecimal toDecimal(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).replaceAll("[^0-9.\\-]", "").trim();
        if (s.isEmpty() || "-".equals(s) || ".".equals(s)) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }

    // ============ 土拍地块 AI 解析 ============

    private static final String TUPAI_PARSE_PROMPT = """
            你是一个土拍地块信息提取助手。请从以下OCR识别的文本中提取地块信息，返回严格的JSON格式。

            {
              "landName": "地块名称",
              "landNo": "宗地编号",
              "district": "行政区（如余杭区）",
              "plate": "板块（如未来科技城）",
              "landScope": "四至范围",
              "landStatus": "状态：0=待出让,1=已出让,2=流拍",
              "winnerCompany": "竞得方企业",
              "landUseType": "土地用途（如住宅、商住）",
              "landYear": "土地使用年限，纯数字",
              "landArea": "占地面积㎡，纯数字",
              "buildAreaLimit": "最大可建面积㎡，纯数字",
              "plotRatio": "容积率，纯数字",
              "startPrice": "起价，万元，纯数字",
              "dealPrice": "成交价，万元，纯数字",
              "floorUnitPrice": "楼面单价，元/㎡，纯数字",
              "premiumRate": "溢价率，%，纯数字",
              "dealDate": "成交日期，格式YYYY-MM-DD",
              "longitude": "经度",
              "latitude": "纬度"
            }

            规则：只返回JSON，数字去单位，无法确定的为null。

            OCR文本：
            """;

    public AiParseTupaiLandResult parseTupaiLand(MultipartFile[] files) {
        String ocrText = doOcrBatch(files, "ai-tupai")[0];
        TupaiLandFields fields;
        try {
            String resp = callTokenHub(TUPAI_PARSE_PROMPT + ocrText, "土拍地块信息提取助手");
            fields = objectMapper.readValue(resp, TupaiLandFields.class);
        } catch (Exception e) {
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }
        AiParseTupaiLandResult r = new AiParseTupaiLandResult();
        r.setOcrText(ocrText); r.setFields(fields);
        return r;
    }

    // ============ 一房一价 AI 解析（批量） ============

    private static final String YFYJ_PARSE_PROMPT = """
            你是一个楼盘一房一价信息提取助手。请从以下OCR识别的文本中提取所有房源信息，返回严格的JSON格式。

            {
              "yfyjList": [
                {
                  "buildingNo": "楼栋号，只返回纯数字，如2（不要2号楼）",
                  "unitNo": "单元号，只返回纯数字，如1",
                  "roomNo": "房号，只返回纯数字，如701（不要701室）",
                  "area": "建筑面积㎡，纯数字",
                  "recordUnitPrice": "备案单价，元/㎡，纯数字",
                  "recordTotalPrice": "备案总价，元，纯数字",
                  "houseStatus": "状态：0=未售,1=认购,2=已售,3=抵押,4=保留",
                  "remark": "备注"
                }
              ]
            }

            规则：只返回JSON，yfyjList为数组，数字去单位，无法确定的为null。

            OCR文本：
            """;

    private static final List<String> YFYJ_INT_FIELDS = List.of("recordUnitPrice", "recordTotalPrice", "houseStatus");

    /** 归一化 AI 返回的一房一价字段：数字字段去单位/文字并四舍五入取整，避免 Integer 反序列化失败 */
    private void normalizeYfyjFields(Map<String, Object> row) {
        if (row == null) return;
        for (String key : YFYJ_INT_FIELDS) row.put(key, toInteger(row.get(key)));
        if (row.get("area") != null) row.put("area", toDecimal(row.get("area")));
    }

    public AiParseYfyjResult parseYfyj(MultipartFile[] files) {
        String ocrText = doOcrBatch(files, "ai-yfyj")[0];
        List<YfyjFields> list;
        try {
            String resp = callTokenHub(YFYJ_PARSE_PROMPT + ocrText, "一房一价信息提取助手");
            @SuppressWarnings("unchecked")
            Map<String, Object> respMap = objectMapper.readValue(resp, Map.class);
            Object raw = respMap.get("yfyjList");
            if (raw instanceof List<?> rows) {
                for (Object o : rows) {
                    if (o instanceof Map<?, ?> rowMap) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> row = (Map<String, Object>) rowMap;
                        normalizeYfyjFields(row);
                    }
                }
            }
            list = objectMapper.convertValue(raw,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, YfyjFields.class));
        } catch (Exception e) {
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }
        AiParseYfyjResult r = new AiParseYfyjResult();
        r.setOcrText(ocrText); r.setYfyjList(list);
        return r;
    }

    // ============ 预售证 AI 解析 ============

    private static final String PRESALE_PARSE_PROMPT = """
            你是预售许可证信息提取助手。输入是杭州住保房管局"商品房预售证公示"图片的 OCR 结果：
            第一行是大标题（预售证编号），下面是公示表格，同一行的单元格之间用 " | " 分隔，表头通常为：
            开发公司 | 开发项目名 | 房屋坐落位置 | 用途 | 预售证号 | 公示日期 | 核发日期

            OCR 示例：
            杭房预许字（2026）第00622号
            开发公司 | 开发项目名 | 房屋坐落位置 | 用途 | 预售证号 | 公示日期 | 核发日期
            杭州越运房地产开发有限公司 | 杭政储出【2025】105号地块商品住宅（设配套公建）11#、12#楼 | 风华锦澜里11幢、12幢 | 住宅 | 202600622 | 2026-10-16 | 2026-10-19

            对应提取结果：
            {
              "projectName": "杭政储出【2025】105号地块商品住宅（设配套公建）11#、12#楼",
              "permitNoStr": "杭房预许字（2026）第00622号",
              "permitNo": "202600622",
              "developCompany": "杭州越运房地产开发有限公司",
              "publicityDate": "2026-10-16",
              "issueDate": "2026-10-19",
              "location": "风华锦澜里11幢、12幢"
            }

            字段映射规则（务必区分易混字段）：
            1. permitNoStr：大标题（如"杭房预许字（2026）第00622号"或"杭售许字(2026)第00453号"）整行；全角半角括号按原文保留。
            2. permitNo：表格"预售证号"列的纯数字（如 202600622）；若该列缺失，则由 permitNoStr 推导（括号内年份 + "第X号"的X，保留前导零，如（2026）第00622号 → 202600622）。permitNo 只输出数字。
            3. projectName：表头"开发项目名"整格内容（通常是"杭政储出【20XX】XXX号地块商品住宅（设配套公建）11#、12#楼"这类长文本），即使很长也完整保留，不要截断。
            4. location：表头"房屋坐落位置"整格内容（通常是"案名+幢号"，如"风华锦澜里11幢、12幢"）。不要把"开发项目名"的内容填到这里，两者不同。
            5. developCompany：表头"开发公司"。
            6. publicityDate=公示日期，issueDate=核发日期，统一输出 YYYY-MM-DD（"2026年10月16日"、"2026.10.16"、"2026/10/16" 都要转成 "2026-10-16"）。
            7. saleAddress=销售部地址、salePhone=销售部电话、onlineSaleArea=网上预(销)售总面积（纯数字，去单位）；公示表里没有这些列时为 null。
            8. 只返回JSON；OCR 可能把一个格子拆成几段，请按表头顺序与 " | " 分隔符把各列对齐后再提取，无法确定的字段为 null。

            OCR文本：
            """;

    public AiParsePresaleResult parsePresale(MultipartFile[] files) {
        if (files == null || files.length == 0) throw new IllegalArgumentException("请至少上传一张图片");
        // 公示图是表格：用坐标重组行（单元格间 " | " 分隔），比逐行纯文本的列对应准确得多
        StringBuilder ocrTextBuilder = new StringBuilder();
        for (int i = 0; i < files.length; i++) {
            try {
                String text = doOcrStructured(Base64.getEncoder().encodeToString(files[i].getBytes()));
                ocrTextBuilder.append("【图片").append(i + 1).append("】\n").append(text).append("\n\n");
            } catch (Exception e) {
                log.error("Presale OCR failed for image {}", i + 1, e);
            }
        }
        String ocrText = ocrTextBuilder.toString().trim();
        if (ocrText.isEmpty()) throw new RuntimeException("所有图片OCR识别均失败，请检查图片清晰度");

        PresaleFields fields;
        try {
            String resp = callTokenHub(PRESALE_PARSE_PROMPT + ocrText, "预售证信息提取助手");
            // 先读成 Map 做宽松清洗（LLM 可能返回带单位的数字、中文日期），再转换，避免反序列化失败
            @SuppressWarnings("unchecked")
            Map<String, Object> respMap = objectMapper.readValue(resp, Map.class);
            normalizePresaleFields(respMap);
            fields = objectMapper.convertValue(respMap, PresaleFields.class);
        } catch (Exception e) {
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }
        AiParsePresaleResult r = new AiParsePresaleResult();
        r.setOcrText(ocrText); r.setFields(fields);
        return r;
    }

    /**
     * 表格类图片的 OCR：利用返回坐标把文字块聚成"行"，行内按 X 排序、单元格用 " | " 分隔。
     * 通用印刷体 OCR 默认输出的文本顺序对表格不友好（列头与数据失去对应关系），
     * 按坐标重排后大模型可以直接按列读取，解析准确率显著提升。
     */
    private String doOcrStructured(String imageBase64) throws TencentCloudSDKException {
        Credential cred = new Credential(aiProperties.getSecretId(), aiProperties.getSecretKey());
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint("ocr.tencentcloudapi.com");
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        OcrClient client = new OcrClient(cred, aiProperties.getRegion(), clientProfile);

        GeneralBasicOCRRequest req = new GeneralBasicOCRRequest();
        req.setImageBase64(imageBase64);
        GeneralBasicOCRResponse resp = client.GeneralBasicOCR(req);

        List<TextDetection> detections = resp.getTextDetections() == null
                ? List.<TextDetection>of() : Arrays.asList(resp.getTextDetections());
        if (detections.isEmpty()) return "";

        List<TextDetection> sorted = new ArrayList<>(detections);
        sorted.sort(Comparator.comparingLong(d -> d.getItemPolygon().getY()));

        List<String> lines = new ArrayList<>();
        List<TextDetection> currentRow = new ArrayList<>();
        long rowY = -1, rowH = 0;
        for (TextDetection d : sorted) {
            ItemCoord c = d.getItemPolygon();
            long height = c.getHeight() == null ? 0 : c.getHeight();
            // 与当前行基准 Y 的偏差小于行高的 60% 视为同一行（表格单元格高度接近）
            if (rowY >= 0 && c.getY() != null && Math.abs(c.getY() - rowY) <= Math.max(height, rowH) * 0.6) {
                currentRow.add(d);
                continue;
            }
            if (!currentRow.isEmpty()) lines.add(joinOcrRow(currentRow));
            currentRow = new ArrayList<>();
            currentRow.add(d);
            rowY = c.getY() == null ? 0 : c.getY();
            rowH = height;
        }
        if (!currentRow.isEmpty()) lines.add(joinOcrRow(currentRow));
        return String.join("\n", lines);
    }

    /** 行内按 X 坐标从左到右排序，单元格之间用 " | " 连接 */
    private String joinOcrRow(List<TextDetection> row) {
        return row.stream()
                .sorted(Comparator.comparingLong(d -> d.getItemPolygon().getX()))
                .map(TextDetection::getDetectedText)
                .collect(Collectors.joining(" | "));
    }

    /** 归一化预售证字段：日期统一 YYYY-MM-DD、证号只留数字并兜底推导、面积去单位 */
    private void normalizePresaleFields(Map<String, Object> m) {
        // 证号字符串去掉空白（OCR/LLM 可能在中间夹空格，如"杭房预许字（2026） 第00622号"）
        if (m.get("permitNoStr") instanceof String s) {
            m.put("permitNoStr", s.replaceAll("\\s+", ""));
        }
        // permitNo 只留数字；为空时从 permitNoStr 推导（全角/半角括号都兼容）
        String permitNoDigits = m.get("permitNo") == null
                ? "" : String.valueOf(m.get("permitNo")).replaceAll("[^0-9]", "");
        if (permitNoDigits.isEmpty() && m.get("permitNoStr") instanceof String s) {
            Matcher y = Pattern.compile("[（(](\\d{4})[）)]").matcher(s);
            Matcher n = Pattern.compile("第(\\d+)号").matcher(s);
            if (y.find() && n.find()) permitNoDigits = y.group(1) + n.group(1);
        }
        m.put("permitNo", permitNoDigits.isEmpty() ? null : permitNoDigits);
        m.put("publicityDate", normalizeDateText(m.get("publicityDate")));
        m.put("issueDate", normalizeDateText(m.get("issueDate")));
        m.put("onlineSaleArea", toDecimal(m.get("onlineSaleArea")));
    }

    /** 中文/分隔符日期统一为 YYYY-MM-DD，识别不出来时原样返回交给前端兜底 */
    private String normalizeDateText(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        Matcher m = Pattern.compile("(\\d{4})\\s*[年\\-/\\.]\\s*(\\d{1,2})\\s*[月\\-/\\.]\\s*(\\d{1,2})").matcher(s);
        if (m.find()) {
            return "%s-%02d-%02d".formatted(m.group(1), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        }
        Matcher m8 = Pattern.compile("(\\d{4})(\\d{2})(\\d{2})").matcher(s);
        if (m8.find()) return "%s-%s-%s".formatted(m8.group(1), m8.group(2), m8.group(3));
        return s;
    }

    // ============ 通用方法 ============

    /** OCR 识别多张图片，返回 [ocrText, uploadedUrls] */
    private String[] doOcrBatch(MultipartFile[] files, String cosFolder) {
        if (files == null || files.length == 0) throw new IllegalArgumentException("请至少上传一张图片");
        StringBuilder ocrTextBuilder = new StringBuilder();
        List<String> urls = new ArrayList<>();
        for (int i = 0; i < files.length; i++) {
            try {
                byte[] bytes = files[i].getBytes();
                String text = doOcrWithBase64(Base64.getEncoder().encodeToString(bytes));
                ocrTextBuilder.append("【图片").append(i + 1).append("】\n").append(text).append("\n\n");
                try { urls.add(cosService.uploadFile(files[i], cosFolder)); } catch (Exception ignored) { urls.add(null); }
            } catch (Exception e) {
                log.error("OCR batch failed for image {}", i + 1, e);
            }
        }
        String ocrText = ocrTextBuilder.toString().trim();
        if (ocrText.isEmpty()) throw new RuntimeException("所有图片OCR识别均失败");
        // OCR 完成后删除 COS 临时图片
        urls.forEach(cosService::deleteByUrl);
        return new String[]{ocrText};
    }

    // ============ 真实成交 AI 解析 ============

    /** 真实成交解析提示词 */
    private static final String REAL_DEAL_PARSE_PROMPT = """
            你是一个房产成交信息提取助手。请从以下用户提供的成交播报文本中提取真实成交信息，返回严格的JSON格式（不要包含```json标记，直接返回纯JSON）。

            返回格式必须是：
            {
              "fields": {
                "communityName": "小区名称（如：潮映华岸府），无法确定则null",
                "buildingNo": "楼栋号，纯数字字符串（如房号2-1-602中的2），无法确定则null",
                "unitNo": "单元号，纯数字字符串（如房号2-1-602中的1），无法确定则null",
                "roomNo": "房号（如：2-1-602），无法确定则null",
                "houseArea": "房源面积，㎡，纯数字，无法确定则null",
                "listingPrice": "挂牌价格（业主挂牌价），万元，纯数字，若文本包含否则null",
                "dealPrice": "成交价格，万元，纯数字，无法确定则null",
                "remark": "备注（如：带双车位、含车位等），无则null",
                "dealDate": "成交日期，YYYY-MM-DD格式（如文本是8.6则补全年份，如2026-08-06），无法确定则null",
                "district": "行政区（从地址中推断），无法确定则null",
                "plate": "板块（从地址中推断），无法确定则null",
                "loupanId": "楼盘ID（若文本包含，纯数字），否则null",
                "yfyj": "一手买入价格，万元，纯数字，若文本包含否则null"
              }
            }

            规则：
            1. 只返回这个JSON结构，必须包含"fields"字段，不要有任何其他文字
            2. 只提取上述字段，不要返回维护门店、完整地址等其他无关信息
            3. 无法确定的字段值设为null
            4. 数字型字段只返回数字，严格去掉任何单位（元、万、㎡等）
            5. 成交价格如果包含备注（如"1950万带双车位"），把数字放入dealPrice，备注文字放入remark
            6. communityName 从地址中提取小区名，roomNo 提取房号
            7. listingPrice 为挂牌价（"挂牌价格/挂牌价/报价/委托价"），dealPrice 为最终成交价，两者不要混淆；文本无挂牌价时 listingPrice 为 null
            8. 房号如为「楼栋-单元-室号」（如2-1-602）或「X幢X单元X室」「X号楼X单元X室」，拆出 buildingNo（如2）、unitNo（如1）放到对应字段，roomNo 保留原房号文本；若只有楼栋和室号没有单元号（如7-602），buildingNo=7、unitNo=null

            用户提供的成交播报文本：
            """;

    /**
     * 从用户提供的文本中解析真实成交字段（调用 TokenHub 大模型）
     */
    public AiParseRealDealResult parseRealDealFromText(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("请提供成交播报文本");
        }
        String prompt = REAL_DEAL_PARSE_PROMPT + text;
        try {
            String content = callTokenHub(prompt, "房产成交信息提取助手");
            JsonNode root = objectMapper.readTree(content);
            normalizeRealDealNumbers(root);
            AiParseRealDealResult result = objectMapper.treeToValue(root, AiParseRealDealResult.class);
            // 兼容：若AI未返回fields包装，直接把整个内容当字段对象
            if (result.getFields() == null) {
                AiParseRealDealResult.RealDealFields fields =
                        objectMapper.treeToValue(root, AiParseRealDealResult.RealDealFields.class);
                if (fields != null && fields.getCommunityName() != null) {
                    result.setFields(fields);
                }
            }
            result.setRawText(text.trim());
            return result;
        } catch (Exception e) {
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }
    }

    /** 真实成交的数值字段：AI 可能返回「2180万」这类字符串，统一去单位转为数字 */
    private static final List<String> REAL_DEAL_NUM_FIELDS =
            List.of("houseArea", "listingPrice", "dealPrice", "yfyj", "loupanId");

    private void normalizeRealDealNumbers(JsonNode root) {
        if (root == null) return;
        JsonNode fields = root.has("fields") && root.get("fields").isObject() ? root.get("fields") : root;
        if (!(fields instanceof ObjectNode obj)) return;
        for (String key : REAL_DEAL_NUM_FIELDS) {
            JsonNode v = obj.get(key);
            if (v == null || !v.isTextual()) continue;
            String raw = v.asText();
            if (raw.isBlank() || "null".equalsIgnoreCase(raw)) {
                obj.putNull(key);
                continue;
            }
            if ("loupanId".equals(key)) {
                Long id = toLong(raw);
                if (id == null) obj.putNull(key); else obj.put(key, id);
            } else {
                BigDecimal num = toDecimal(raw);
                if (num == null) obj.putNull(key); else obj.put(key, num);
            }
        }
    }

    // ============ 客户信息 AI 解析（图片识别） ============

    /** 客户信息解析提示词 */
    private static final String CUSTOMER_PARSE_PROMPT = """
            你是一个客户信息提取助手。请从以下OCR识别的文本中提取客户信息，返回严格的JSON格式（不要包含```json标记，直接返回纯JSON）。

            需要提取的字段（无法确定的设为null）：
            {
              "name": "客户姓名",
              "phone": "手机号，只保留数字，如13800138000",
              "intention": "购房意向等级：高/中/低，根据文本中的意向描述或需求强烈程度判断，无法确定则null",
              "remark": "备注/购房需求描述，保留关键信息"
            }

            规则：
            1. 只返回这个JSON结构，不要有任何其他文字
            2. 无法确定的字段值设为null
            3. phone 只保留11位数字，去掉空格、横线等符号；若识别到多个号码，取第一个
            4. intention 只能为 高/中/低 三选一，识别到"意向高/意向强烈/急需购房"等映射为"高"
            5. remark 提炼客户的核心需求，如购房预算、意向区域、户型偏好等

            OCR文本：
            """;

    /**
     * 上传客户资料图片（名片、登记表、聊天截图等）→ OCR → TokenHub 解析客户字段
     */
    public AiParseCustomerResult parseCustomer(MultipartFile[] files) {
        String ocrText = doOcrBatch(files, "ai-customer")[0];
        AiParseCustomerResult.CustomerFields fields;
        try {
            String resp = callTokenHub(CUSTOMER_PARSE_PROMPT + ocrText, "客户信息提取助手");
            fields = objectMapper.readValue(resp, AiParseCustomerResult.CustomerFields.class);
        } catch (Exception e) {
            throw new RuntimeException("AI解析失败: " + e.getMessage());
        }
        AiParseCustomerResult r = new AiParseCustomerResult();
        r.setOcrText(ocrText);
        r.setFields(fields);
        return r;
    }

    // ============ 客户 AI 沟通文案 ============

    /** 客户 AI 沟通文案提示词 */
    private static final String CUSTOMER_COPY_PROMPT = """
            你是杭州房产销售界的销冠，拥有丰富的客户沟通经验和出色的销售技巧。

            请根据以下客户信息，为客户制定一段新的沟通文案（用于微信或电话触达客户），要求：
            1. 结合客户姓名、备注（购房需求）、历史跟进记录，把握客户心理
            2. 语气亲切自然、专业可信，体现对客户的关注和贴心
            3. 文案控制在200字以内
            4. 直接输出文案内容即可，不要任何解释、标题或额外文字

            客户信息：
            """;

    /**
     * 根据客户信息生成 AI 沟通文案（销冠身份，100字内）
     */
    public String suggestCustomerCopy(String customerName, String remark, List<String> followUpList) {
        StringBuilder info = new StringBuilder();
        info.append("客户姓名：").append(customerName != null ? customerName : "未知").append("\n");
        info.append("客户备注/需求：").append(remark != null && !remark.isBlank() ? remark : "无").append("\n");
        info.append("历史跟进记录：\n");
        if (followUpList == null || followUpList.isEmpty()) {
            info.append("暂无跟进记录\n");
        } else {
            for (int i = 0; i < followUpList.size(); i++) {
                info.append(i + 1).append(". ").append(followUpList.get(i)).append("\n");
            }
        }

        String url = tokenHubProperties.getBaseUrl() + "/chat/completions";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokenHubProperties.getApiKey());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", tokenHubProperties.getModel());
        body.put("stream", false);
        body.put("temperature", 0.7);
        body.put("messages", List.of(
            Map.of("role", "system", "content",
                    "你是杭州房产销售界的销冠，沟通能力强、深谙客户心理。请直接输出给客户的沟通文案，不要任何多余文字。"),
            Map.of("role", "user", "content", CUSTOMER_COPY_PROMPT + info)
        ));

        ResponseEntity<Map> response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        @SuppressWarnings("unchecked")
        String content = (String) ((Map<String, Object>) ((List<Map<String, Object>>) response.getBody().get("choices")).get(0).get("message")).get("content");
        content = content == null ? "" : content.trim();
        if (content.startsWith("```")) content = content.replaceAll("```(?:json|text)?", "").replace("```", "").trim();
        return content;
    }

    // ============ 3D 楼盘：AI 视觉识别小区平面图 ============

    private static final String LOUPAN3D_PARSE_PROMPT = """
            你是一个小区总平面图识别助手。请从这张小区总平面图中识别每一栋住宅楼的位置、轮廓和层数，用于生成3D小区模型。

            返回严格JSON：
            {
              "buildings": [
                {
                  "buildingNo": "楼栋编号，只返回数字字符串，如图上标注的1、2、3",
                  "buildingName": "楼栋显示名，如1号楼",
                  "polygon": [{"x":0.12,"y":0.35}, {"x":0.20,"y":0.35}, {"x":0.20,"y":0.45}, {"x":0.12,"y":0.45}],
                  "floorCount": 18,
                  "unitCount": 1,
                  "housesPerFloor": 4
                }
              ]
            }

            规则：
            1. 只返回JSON，不要任何其他文字或代码块标记
            2. polygon 是楼栋底面轮廓多边形的顶点（4个点，矩形/平行四边形），坐标归一化到0-1：x=顶点横坐标/图片宽度，y=顶点纵坐标/图片高度；按顺时针或逆时针顺序闭合
            3. 每一栋楼单独输出一条，全部识别，不要遗漏
            4. 重要：输入图可能是带透视的鸟瞰效果图/3D渲染图。polygon 只能取楼栋**屋顶（楼顶平面）**的四个角，绝对不能把立面的高度包含进去（不要把屋顶到地面的整栋楼剪影当成轮廓）。楼栋是东西向展开的板楼：取屋顶较长的两条边作为长边，长边基本水平略向右下倾斜；短边（进深）明显短于长边，约为长边的1/3~2/5
            5. polygon 点的顺序：前两个点必须是屋顶北侧（靠上/靠后）那条长边的左、右两个角，后两个点是南侧（靠下/靠前）长边的右、左两个角，即 [西北, 东北, 东南, 西南]
            6. floorCount 为层数：图上标注了就用标注值；否则根据立面楼层横线估算（高塔约26-30层，中高层约17-20层，低层约8-14层），不要所有楼栋都用同一个默认值
            7. unitCount 为单元数，housesPerFloor 为整层户数（如常见两梯四户=4），图上无法判断时用合理默认值
            8. 只识别楼栋本体，忽略道路、绿化、车位、文字标注、指北针、图例、围墙等
            9. 无法确定的字段设为null
            """;

    /** 上传小区平面图 → 视觉大模型识别楼栋（底图保留到 COS 用于校对） */
    public AiParseLoupan3dResult parseLoupan3d(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请上传小区平面图");
        byte[] imageBytes;
        try {
            imageBytes = file.getBytes();
        } catch (Exception e) {
            throw new RuntimeException("读取图片失败: " + e.getMessage());
        }
        String imageBase64 = Base64.getEncoder().encodeToString(imageBytes);

        String floorPlanImage;
        try {
            floorPlanImage = cosService.uploadFile(file, "ai-loupan3d");
        } catch (Exception e) {
            log.error("AI loupan3d: COS upload failed", e);
            throw new RuntimeException("平面图上传失败: " + e.getMessage());
        }

        List<AiParseLoupan3dResult.Building> buildings;
        try {
            String resp = callTokenHubVision(LOUPAN3D_PARSE_PROMPT, imageBase64, mimeType(file));
            @SuppressWarnings("unchecked")
            Map<String, Object> respMap = objectMapper.readValue(resp, Map.class);
            Object raw = respMap.get("buildings");
            if (!(raw instanceof List<?> rows)) raw = List.of();
            for (Object o : (List<?>) raw) {
                if (o instanceof Map<?, ?> bm) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> b = (Map<String, Object>) bm;
                    b.put("floorCount", toInteger(b.get("floorCount")));
                    b.put("unitCount", toInteger(b.get("unitCount")));
                    b.put("housesPerFloor", toInteger(b.get("housesPerFloor")));
                    if (b.get("polygon") instanceof List<?> pts) {
                        for (Object p : pts) {
                            if (p instanceof Map<?, ?> pm) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> pm2 = (Map<String, Object>) pm;
                                pm2.put("x", clamp01(toDecimal(pm2.get("x"))));
                                pm2.put("y", clamp01(toDecimal(pm2.get("y"))));
                            }
                        }
                    }
                }
            }
            buildings = objectMapper.convertValue(raw,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, AiParseLoupan3dResult.Building.class));
        } catch (Exception e) {
            log.error("AI loupan3d: vision parse failed", e);
            throw new RuntimeException("AI识别失败: " + e.getMessage());
        }

        AiParseLoupan3dResult result = new AiParseLoupan3dResult();
        result.setFloorPlanImage(floorPlanImage);
        result.setBuildings(buildings);
        // 读取图片宽高，供前端底图对齐与坐标换算
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (img != null) {
                result.setImageWidth(img.getWidth());
                result.setImageHeight(img.getHeight());
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    /** 调用 TokenHub 视觉模型（OpenAI 兼容 image_url 格式），返回清理后的 content */
    private String callTokenHubVision(String prompt, String imageBase64, String mime) throws JsonProcessingException {
        String url = tokenHubProperties.getBaseUrl() + "/chat/completions";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokenHubProperties.getApiKey());

        String model = tokenHubProperties.getVisionModel() != null && !tokenHubProperties.getVisionModel().isBlank()
                ? tokenHubProperties.getVisionModel() : tokenHubProperties.getModel();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", false);
        body.put("temperature", 0.1);

        List<Map<String, Object>> content = new ArrayList<>();
        content.add(Map.of("type", "text", "text", prompt));
        content.add(Map.of("type", "image_url", "image_url", Map.of("url", "data:" + mime + ";base64," + imageBase64)));

        body.put("messages", List.of(
                Map.of("role", "system", "content", "你是小区平面图识别助手，请严格按照JSON格式返回提取结果。"),
                Map.of("role", "user", "content", content)
        ));

        ResponseEntity<Map> response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        @SuppressWarnings("unchecked")
        String contentStr = (String) ((Map<String, Object>) ((List<Map<String, Object>>) response.getBody().get("choices")).get(0).get("message")).get("content");
        contentStr = contentStr.trim();
        if (contentStr.startsWith("```json")) contentStr = contentStr.substring(7);
        if (contentStr.startsWith("```")) contentStr = contentStr.substring(3);
        if (contentStr.endsWith("```")) contentStr = contentStr.substring(0, contentStr.length() - 3);
        return contentStr.trim();
    }

    /** 推断图片 MIME 类型（默认 jpeg） */
    private String mimeType(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name != null) {
            String l = name.toLowerCase();
            if (l.endsWith(".png")) return "image/png";
            if (l.endsWith(".gif")) return "image/gif";
            if (l.endsWith(".webp")) return "image/webp";
            if (l.endsWith(".bmp")) return "image/bmp";
        }
        return "image/jpeg";
    }

    /** 将数值钳制到 0-1（归一化坐标） */
    private BigDecimal clamp01(BigDecimal v) {
        if (v == null) return null;
        double d = v.doubleValue();
        if (d < 0) d = 0;
        if (d > 1) d = 1;
        return BigDecimal.valueOf(d);
    }

    /** 调用 TokenHub，返回清理后的 content */
    private String callTokenHub(String prompt, String sysRole) throws JsonProcessingException {
        String url = tokenHubProperties.getBaseUrl() + "/chat/completions";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokenHubProperties.getApiKey());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", tokenHubProperties.getModel());
        body.put("stream", false);
        body.put("temperature", 0.1);
        body.put("messages", List.of(
            Map.of("role", "system", "content", "你是" + sysRole + "。请严格按照JSON格式返回提取结果，不要添加任何额外的文字或标记。"),
            Map.of("role", "user", "content", prompt)
        ));

        ResponseEntity<Map> response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        @SuppressWarnings("unchecked")
        String content = (String) ((Map<String, Object>) ((List<Map<String, Object>>) response.getBody().get("choices")).get(0).get("message")).get("content");
        content = content.trim();
        if (content.startsWith("```json")) content = content.substring(7);
        if (content.startsWith("```")) content = content.substring(3);
        if (content.endsWith("```")) content = content.substring(0, content.length() - 3);
        return content.trim();
    }
}
