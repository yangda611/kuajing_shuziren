package com.aicontentfactory.interfaces.publish.dto;

import lombok.Data;

/**
 * Cookie 导入请求。
 * 用户通过浏览器开发者工具导出 Cookie JSON 后通过此接口导入。
 */
@Data
public class ImportCookiesRequest {
    /**
     * Cookie JSON 数组字符串。
     * 格式: [{"name":"sessionid","value":"xxx","domain":".douyin.com"}, ...]
     */
    private String cookies;
}
