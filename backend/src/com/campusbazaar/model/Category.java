package com.campusbazaar.model;

import com.campusbazaar.common.Jsonable;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 商品分类实体，对应数据库中的 categories 表。 */
public class Category implements Jsonable {
    /** 分类主键 ID。 */
    private long id;
    /** 分类名称。 */
    private String name;
    /** 排序权重，数字越小越靠前。 */
    private int sortOrder;
    /** 创建时间。 */
    private LocalDateTime createdAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("sortOrder", sortOrder);
        map.put("createdAt", createdAt);
        return map;
    }
}
