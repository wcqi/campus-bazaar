package com.campusbazaar.model;

import com.campusbazaar.common.Jsonable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 商品实体，对应数据库中的 products 表。 */
public class Product implements Jsonable {
    /** 商品主键。 */
    private long id;
    /** 发布商品的卖家用户 ID。 */
    private long sellerId;
    /** 商品所属分类 ID。 */
    private long categoryId;
    /** 商品标题。 */
    private String title;
    /** 商品详细描述。 */
    private String description;
    /** 商品价格，使用 BigDecimal 避免浮点数精度误差。 */
    private BigDecimal price;
    /** 校园内的交易地点。 */
    private String campusLocation;
    /** 商品图片地址。 */
    private String imageUrl;
    /** 商品状态；新建对象默认处于在售状态。 */
    private String status = "ON_SALE";
    /** 下架原因；商品未下架时通常为空。 */
    private String offShelfReason;
    /** 商品创建时间。 */
    private LocalDateTime createdAt;
    /** 商品最后更新时间。 */
    private LocalDateTime updatedAt;
    /** 卖家展示昵称（联表查询 users 获得，非 products 表字段）。 */
    private String sellerNickname;
    /** 卖家联系方式（联表查询 users 获得，非 products 表字段）。 */
    private String sellerContact;

    /** 获取商品主键。 */
    public long getId() { return id; }
    /** 设置商品主键。 */
    public void setId(long id) { this.id = id; }
    public long getSellerId() { return sellerId; }
    public void setSellerId(long sellerId) { this.sellerId = sellerId; }
    public long getCategoryId() { return categoryId; }
    public void setCategoryId(long categoryId) { this.categoryId = categoryId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCampusLocation() { return campusLocation; }
    public void setCampusLocation(String campusLocation) { this.campusLocation = campusLocation; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOffShelfReason() { return offShelfReason; }
    public void setOffShelfReason(String offShelfReason) { this.offShelfReason = offShelfReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getSellerNickname() { return sellerNickname; }
    public void setSellerNickname(String sellerNickname) { this.sellerNickname = sellerNickname; }
    public String getSellerContact() { return sellerContact; }
    public void setSellerContact(String sellerContact) { this.sellerContact = sellerContact; }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("sellerId", sellerId);
        map.put("sellerNickname", sellerNickname);
        map.put("sellerContact", sellerContact);
        map.put("categoryId", categoryId);
        map.put("title", title);
        map.put("description", description);
        map.put("price", price);
        map.put("campusLocation", campusLocation);
        map.put("imageUrl", imageUrl);
        map.put("status", status);
        map.put("offShelfReason", offShelfReason);
        map.put("createdAt", createdAt);
        map.put("updatedAt", updatedAt);
        return map;
    }
}
