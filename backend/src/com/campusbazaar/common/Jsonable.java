package com.campusbazaar.common;

import java.util.Map;

/**
 * 可直接转换为 JSON 对象的数据接口。
 * 实体类实现该接口后，JsonUtil 无需依赖第三方库即可将其序列化为 JSON。
 */
public interface Jsonable {
    /** 将当前对象的属性按顺序放入 Map 中，供 JsonUtil 序列化使用。 */
    Map<String, Object> toMap();
}
